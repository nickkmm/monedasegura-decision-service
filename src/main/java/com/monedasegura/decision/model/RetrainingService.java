package com.monedasegura.decision.model;

import com.monedasegura.decision.cases.CaseStatus;
import com.monedasegura.decision.cases.FraudCaseRepository;
import com.monedasegura.decision.model.ModelVersionResponse.Check;
import com.monedasegura.decision.model.ModelVersionResponse.QualityGate;
import com.monedasegura.decision.rbac.AppUserRepository;
import com.monedasegura.decision.scoring.Metrics;
import com.monedasegura.decision.scoring.RetrainOutcome;
import com.monedasegura.decision.scoring.RetrainRequest;
import com.monedasegura.decision.scoring.ScoringModelClient;
import com.monedasegura.decision.scoring.TrainedModel;
import com.monedasegura.decision.scoring.TrainingRow;
import com.monedasegura.decision.web.ConflictException;
import com.monedasegura.decision.web.ServiceUnavailableException;
import java.time.Instant;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.locks.ReentrantLock;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;
import tools.jackson.databind.json.JsonMapper;

/**
 * The only way to retrain (docs/model.md section 8): one run at a time per instance. It sends the training set to
 * {@code POST /retrain} outside any transaction, registers the result as a {@code CANDIDATE} with its quality gate
 * and activates it only when the gate passed.
 */
@Service
public class RetrainingService {

	private static final Logger log = LoggerFactory.getLogger(RetrainingService.class);

	private static final Pattern VERSION = Pattern.compile("v(\\d+)");

	private static final int RANDOM_SEED = 42;

	private static final double RECALL_TOLERANCE = 0.02;

	// So a candidate at exactly active - 0.02 passes despite floating-point error.
	private static final double EPSILON = 1e-9;

	private static final String NO_ACTIVE = "No active model (bootstrap)";

	private final ReentrantLock runLock = new ReentrantLock();

	private final ModelVersionRepository models;

	private final FraudCaseRepository cases;

	private final AppUserRepository users;

	private final TrainingSetBuilder trainingSet;

	private final ScoringModelClient scoringModelClient;

	private final ModelActivationService activation;

	private final ModelRegistry registry;

	private final RetrainingProperties properties;

	private final JsonMapper jsonMapper;

	private final TransactionTemplate transaction;

	private final TransactionTemplate readOnlyTransaction;

	public RetrainingService(ModelVersionRepository models, FraudCaseRepository cases, AppUserRepository users,
			TrainingSetBuilder trainingSet, ScoringModelClient scoringModelClient, ModelActivationService activation,
			ModelRegistry registry, RetrainingProperties properties, JsonMapper jsonMapper,
			PlatformTransactionManager transactionManager) {
		this.models = models;
		this.cases = cases;
		this.users = users;
		this.trainingSet = trainingSet;
		this.scoringModelClient = scoringModelClient;
		this.activation = activation;
		this.registry = registry;
		this.properties = properties;
		this.jsonMapper = jsonMapper;
		this.transaction = new TransactionTemplate(transactionManager);
		this.readOnlyTransaction = new TransactionTemplate(transactionManager);
		this.readOnlyTransaction.setReadOnly(true);
	}

	/** {@code userId} is null for a scheduled run. */
	public ModelVersionResponse run(ModelTrigger trigger, UUID userId) {
		if (!runLock.tryLock()) {
			throw new ConflictException("A retraining run is already in progress");
		}
		try {
			String version = nextVersion();
			List<TrainingRow> rows = trainingSet.build();
			log.info("Retraining {} ({}) with {} rows", version, trigger, rows.size());
			RetrainOutcome outcome = scoringModelClient
				.retrain(new RetrainRequest(version, trigger, rows, null, RANDOM_SEED));
			TrainedModel trained = switch (outcome) {
				case RetrainOutcome.Trained t -> t.model();
				case RetrainOutcome.Unavailable unavailable -> throw new ServiceUnavailableException(
						"The scoring-service could not train " + version + ": " + unavailable.detail());
				case RetrainOutcome.VersionExists exists ->
					throw new ConflictException("The scoring-service rejected " + version + ": " + exists.detail());
				case RetrainOutcome.Rejected rejected ->
					throw new ConflictException("The scoring-service rejected " + version + ": " + rejected.detail());
			};
			Candidate candidate = transaction.execute(status -> register(version, trigger, userId, trained));
			log.info("Model version {} registered as CANDIDATE; quality gate passed: {}", version,
					candidate.gate().passed());
			if (candidate.gate().passed()) {
				return activation.activate(candidate.id());
			}
			return readOnlyTransaction
				.execute(status -> registry.describe(models.findById(candidate.id()).orElseThrow()));
		}
		finally {
			runLock.unlock();
		}
	}

	private String nextVersion() {
		long highest = 0;
		for (String version : models.findAllVersions()) {
			Matcher matcher = VERSION.matcher(version);
			if (matcher.matches()) {
				highest = Math.max(highest, Long.parseLong(matcher.group(1)));
			}
		}
		return "v" + (highest + 1);
	}

	private Candidate register(String version, ModelTrigger trigger, UUID userId, TrainedModel trained) {
		QualityGate gate = qualityGate(trained.metrics());
		ModelVersion model = new ModelVersion();
		model.setVersion(version);
		model.setTrigger(trigger);
		model.setTrainedBy(userId == null ? null : users.getReferenceById(userId));
		model.setAlgorithm(trained.algorithm());
		model.setArtifactUri(trained.artifactUri());
		model.setArtifactSha256(trained.sha256());
		model.setStatus(ModelStatus.CANDIDATE);
		model.setTrainedAt(trained.trainedAt() == null ? Instant.now() : trained.trainedAt());
		model.setMetricsJson(metricsJson(trained.metrics(), gate));
		models.save(model);
		return new Candidate(model.getId(), gate);
	}

	private QualityGate qualityGate(Metrics candidate) {
		Optional<ModelVersion> active = models.findFirstByStatusOrderByTrainedAtDesc(ModelStatus.ACTIVE);
		if (active.isEmpty()) {
			return new QualityGate(true, List.of(new Check("MIN_NEW_LABELS", true, NO_ACTIVE),
					new Check("PR_AUC_NOT_WORSE", true, NO_ACTIVE), new Check("RECALL_NOT_WORSE", true, NO_ACTIVE)));
		}
		ModelVersion current = active.get();
		long newLabels = cases.countByStatusAndResolvedAtAfter(CaseStatus.RESOLVED, current.getTrainedAt());
		double activePrAuc = number(current, "prAuc");
		double activeRecall = number(current, "recall");
		List<Check> checks = List.of(
				new Check("MIN_NEW_LABELS", newLabels >= properties.minNewLabels(),
						String.format(Locale.ROOT, "%d cases resolved since %s; need %d", newLabels,
								current.getVersion(), properties.minNewLabels())),
				new Check("PR_AUC_NOT_WORSE", candidate.prAuc() >= activePrAuc,
						String.format(Locale.ROOT, "candidate %.4f vs active %.4f", candidate.prAuc(), activePrAuc)),
				new Check("RECALL_NOT_WORSE", candidate.recall() >= activeRecall - RECALL_TOLERANCE - EPSILON,
						String.format(Locale.ROOT, "candidate %.4f vs active %.4f - %.2f", candidate.recall(),
								activeRecall, RECALL_TOLERANCE)));
		return new QualityGate(checks.stream().allMatch(Check::passed), checks);
	}

	private static double number(ModelVersion model, String metric) {
		return ((Number) model.getMetricsJson().get(metric)).doubleValue();
	}

	private Map<String, Object> metricsJson(Metrics metrics, QualityGate gate) {
		Map<String, Object> json = new LinkedHashMap<>();
		json.put("prAuc", metrics.prAuc());
		if (metrics.rocAuc() != null) {
			json.put("rocAuc", metrics.rocAuc());
		}
		json.put("precision", metrics.precision());
		json.put("recall", metrics.recall());
		json.put("rows", metrics.rows());
		json.put("positives", metrics.positives());
		json.put("featureImportance", metrics.featureImportance());
		json.put("qualityGate", jsonMapper.convertValue(gate, Map.class));
		return json;
	}

	private record Candidate(UUID id, QualityGate gate) {

	}

}
