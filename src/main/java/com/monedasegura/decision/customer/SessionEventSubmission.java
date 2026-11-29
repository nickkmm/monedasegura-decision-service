package com.monedasegura.decision.customer;

/** The result of {@link SessionEventService#submit}; {@code replay} when the idempotency key was already stored. */
public record SessionEventSubmission(SessionEventResponse event, boolean replay) {

}
