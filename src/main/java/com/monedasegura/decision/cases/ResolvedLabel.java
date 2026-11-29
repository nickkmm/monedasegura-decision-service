package com.monedasegura.decision.cases;

import java.util.Map;

/**
 * A resolved case's label with the {@code features_json} of its transaction's ORIGINAL decision.
 */
public record ResolvedLabel(CaseLabel label, Map<String, Object> features) {

}
