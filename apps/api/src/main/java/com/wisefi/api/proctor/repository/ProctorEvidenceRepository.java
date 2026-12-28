package com.wisefi.api.proctor.repository;

import java.util.Optional;
import java.util.List;

import com.wisefi.api.proctor.entity.ProctorEvidenceEntity;
import org.springframework.data.jpa.repository.JpaRepository;

public interface ProctorEvidenceRepository extends JpaRepository<ProctorEvidenceEntity, Long> {
	long countByEventId(long eventId);

	Optional<ProctorEvidenceEntity> findByEventIdAndSha256(long eventId, String sha256);

	List<ProctorEvidenceEntity> findAllByEventIdOrderByEvidenceNo(long eventId);

	Optional<ProctorEvidenceEntity> findByIdAndEventId(long id, long eventId);
}
