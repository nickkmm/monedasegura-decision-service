package com.monedasegura.decision.model;

import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface ModelVersionRepository extends JpaRepository<ModelVersion, UUID> {

	List<ModelVersion> findAllByOrderByTrainedAtDesc();

	List<ModelVersion> findByStatus(ModelStatus status);

	Optional<ModelVersion> findFirstByStatusOrderByTrainedAtDesc(ModelStatus status);

}
