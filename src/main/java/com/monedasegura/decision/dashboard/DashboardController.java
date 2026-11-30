package com.monedasegura.decision.dashboard;

import com.monedasegura.decision.web.FieldValidationException;
import java.time.Duration;
import java.time.Instant;
import java.time.OffsetDateTime;
import java.util.List;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
public class DashboardController {

	static final Duration DEFAULT_WINDOW = Duration.ofHours(24);

	private final DashboardService dashboard;

	public DashboardController(DashboardService dashboard) {
		this.dashboard = dashboard;
	}

	/** {@code to} defaults to now and {@code from} to 24 h before {@code to}; {@code from == to} is an empty window. */
	@GetMapping("/dashboard/metrics")
	@PreAuthorize("hasAuthority('DASHBOARD_READ')")
	public DashboardMetrics metrics(
			@RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) OffsetDateTime from,
			@RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) OffsetDateTime to) {
		Instant now = Instant.now();
		Instant end = to == null ? now : to.toInstant();
		Instant start = from == null ? end.minus(DEFAULT_WINDOW) : from.toInstant();
		if (start.isAfter(end)) {
			throw new FieldValidationException(
					List.of(new FieldValidationException.Item("from", "must not be after to")));
		}
		return dashboard.metrics(start, end, now);
	}

}
