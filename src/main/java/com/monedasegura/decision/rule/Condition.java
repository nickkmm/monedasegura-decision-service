package com.monedasegura.decision.rule;

/**
 * One comparison of a rule, {@code feature op value}, shaped like {@code Condition} in decision-api.yaml.
 */
public record Condition(String feature, String op, Object value) {

}
