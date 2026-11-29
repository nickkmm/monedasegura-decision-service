package com.monedasegura.decision.rule;

/**
 * A problem in a rule condition, shaped like the {@code errors} items of a problem response.
 */
public record ConditionError(String field, String message) {

}
