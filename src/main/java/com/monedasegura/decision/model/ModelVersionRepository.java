package com.monedasegura.decision.model;

import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface ModelVersionRepository extends JpaRepository<ModelVersion, UUID> {

	// model_version.version is not unique: take the first match.
	Optional<ModelVersion> findFirstByVersion(String version);

}
