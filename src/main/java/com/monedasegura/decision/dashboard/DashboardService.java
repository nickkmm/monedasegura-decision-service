package com.monedasegura.decision.dashboard;

import com.monedasegura.decision.cases.CaseStatus;
import com.monedasegura.decision.cases.FraudCaseRepository;
import com.monedasegura.decision.dashboard.DashboardMetrics.Alert;
import com.monedasegura.decision.dashboard.DashboardMetrics.AlertType;
import com.monedasegura.decision.dashboard.DashboardMetrics.Latency;
import com.monedasegura.decision.dashboard.DashboardMetrics.Verdicts;
import com.monedasegura.decision.feature.OnlineStoreStatus;
import com.monedasegura.decision.model.ModelRegistry;
import com.monedasegura.decision.model.ModelStatus;
import com.monedasegura.decision.model.ModelVersionResponse;
import com.monedasegura.decision.model.ModelVersionResponse.Check;
import com.monedasegura.decision.scoring.ScoringHealth;
import com.monedasegura.decision.scoring.ScoringStatus;
import io.github.resilience4j.circuitbreaker.CircuitBreaker;
import java.time.Instant;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.stream.Collectors;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Service;

/**
 * Builds the dashboard metrics. It only reads: the decision stats come from one aggregate query over the ORIGINAL
 * decisions in {@code [from, to)}, and the alerts from the model registry and the scoring and Redis state this
 * instance holds.
 */
@Service
public class DashboardService {

	private static final String DECISION_STATS = """
			SELECT count(*) AS decisions,
			    count(*) FILTER (WHERE verdict = 'APPROVE') AS approve,
			    count(*) FILTER (WHERE verdict = 'REVIEW') AS review,
			    count(*) FILTER (WHERE verdict = 'BLOCK') AS block,
			    count(*) FILTER (WHERE degraded) AS degraded,
			    percentile_cont(0.5) WITHIN GROUP (ORDER BY latency_ms) AS p50,
			    percentile_cont(0.95) WITHIN GROUP (ORDER BY latency_ms) AS p95,
			    percentile_cont(0.99) WITHIN GROUP (ORDER BY latency_ms) AS p99
			FROM decision
			WHERE kind = 'ORIGINAL' AND decided_at >= :from AND decided_at < :to
			""";

	private final JdbcClient jdbc;

	private final FraudCaseRepository cases;

	private final ModelRegistry models;

	private final ScoringStatus scoringStatus;

	private final ScoringHealth scoringHealth;

	private final OnlineStoreStatus onlineStore;

	public DashboardService(JdbcClient jdbc, FraudCaseRepository cases, ModelRegistry models,
			ScoringStatus scoringStatus, ScoringHealth scoringHealth, OnlineStoreStatus onlineStore) {
		this.jdbc = jdbc;
		this.cases = cases;
		this.models = models;
		this.scoringStatus = scoringStatus;
		this.scoringHealth = scoringHealth;
		this.onlineStore = onlineStore;
	}

	/** {@code now} is the request time, used as the {@code at} of the Redis alert. */
	public DashboardMetrics metrics(Instant from, Instant to, Instant now) {
		DecisionStats stats = jdbc.sql(DECISION_STATS)
			.param("from", utc(from))
			.param("to", utc(to))
			.query((rs, rowNum) -> new DecisionStats(rs.getLong("decisions"), rs.getLong("approve"),
					rs.getLong("review"), rs.getLong("block"), rs.getLong("degraded"), (Double) rs.getObject("p50"),
					(Double) rs.getObject("p95"), (Double) rs.getObject("p99")))
			.single();
		long openCases = cases.countByStatusIn(List.of(CaseStatus.OPEN, CaseStatus.IN_REVIEW));
		return new DashboardMetrics(from, to, stats.decisions(),
				new Verdicts(stats.approve(), stats.review(), stats.block()),
				new Latency(round(stats.p50()), round(stats.p95()), round(stats.p99())),
				stats.decisions() == 0 ? 0 : (double) stats.degraded() / stats.decisions(), openCases,
				models.active().orElse(null), alerts(now));
	}

	private List<Alert> alerts(Instant now) {
		List<Alert> alerts = new ArrayList<>();
		qualityGateFailed().ifPresent(alerts::add);
		scoringUnavailable().ifPresent(alerts::add);
		if (onlineStore.status() == OnlineStoreStatus.Status.UNAVAILABLE) {
			alerts.add(new Alert(AlertType.REDIS_UNAVAILABLE, "The Redis online feature store is unavailable", now));
		}
		return alerts;
	}

	private Optional<Alert> qualityGateFailed() {
		return models.newest()
			.filter(model -> model.status() == ModelStatus.CANDIDATE && model.qualityGate() != null
					&& !model.qualityGate().passed())
			.map(model -> new Alert(AlertType.QUALITY_GATE_FAILED,
					"Quality gate failed for " + model.version() + ": " + failedChecks(model), model.trainedAt()));
	}

	private static String failedChecks(ModelVersionResponse model) {
		List<Check> checks = model.qualityGate().checks() == null ? List.of() : model.qualityGate().checks();
		return checks.stream().filter(check -> !check.passed()).map(Check::name).collect(Collectors.joining(", "));
	}

	/** One alert for both causes; when both apply, {@code at} is the earlier of the times they began. */
	private Optional<Alert> scoringUnavailable() {
		boolean breakerOpen = scoringStatus.state() == CircuitBreaker.State.OPEN;
		ScoringHealth.Snapshot health = scoringHealth.snapshot();
		boolean noModel = health.checkedAt() != null && health.activeModel() == null;
		if (breakerOpen && noModel) {
			Instant openedAt = scoringStatus.lastStateChangeAt();
			Instant since = health.noActiveModelSince();
			return Optional.of(new Alert(AlertType.SCORING_UNAVAILABLE,
					"The scoring circuit breaker is open and the scoring-service has no active model",
					since.isBefore(openedAt) ? since : openedAt));
		}
		if (breakerOpen) {
			return Optional.of(new Alert(AlertType.SCORING_UNAVAILABLE, "The scoring circuit breaker is open",
					scoringStatus.lastStateChangeAt()));
		}
		if (noModel) {
			return Optional.of(new Alert(AlertType.SCORING_UNAVAILABLE, "The scoring-service has no active model",
					health.noActiveModelSince()));
		}
		return Optional.empty();
	}

	private static long round(Double percentile) {
		return percentile == null ? 0 : Math.round(percentile);
	}

	private static OffsetDateTime utc(Instant instant) {
		return instant.atOffset(ZoneOffset.UTC);
	}

	private record DecisionStats(long decisions, long approve, long review, long block, long degraded, Double p50,
			Double p95, Double p99) {

	}

}
