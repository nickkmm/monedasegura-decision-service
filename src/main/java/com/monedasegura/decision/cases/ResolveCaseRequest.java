package com.monedasegura.decision.cases;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

/** The body of {@code POST /cases/{caseId}/resolve}. */
public record ResolveCaseRequest(@NotNull CaseLabel label, @Size(max = 2000) String notes) {
}
