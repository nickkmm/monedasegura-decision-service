package com.monedasegura.decision.model;

import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

public interface ModelVersionRepository extends JpaRepository<ModelVersion, UUID> {

	List<ModelVersion> findAllByOrderByTrainedAtDesc();

	Optional<ModelVersion> findFirstByOrderByTrainedAtDesc();

	List<ModelVersion> findByStatus(ModelStatus status);

	Optional<ModelVersion> findFirstByStatusOrderByTrainedAtDesc(ModelStatus status);

	// model_version.version is not unique: take the first match.
	Optional<ModelVersion> findFirstByVersion(String version);

	@Query("SELECT m.version FROM ModelVersion m")
	List<String> findAllVersions();

}
