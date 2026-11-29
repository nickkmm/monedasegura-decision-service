package com.monedasegura.decision.feature;

import java.util.List;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
public class FeatureController {

	@GetMapping("/features")
	@PreAuthorize("hasAuthority('RULE_READ')")
	public List<FeatureDefinition> listFeatures() {
		return FeatureCatalog.all();
	}

}
