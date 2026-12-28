package com.wisefi.api.proctor.repository;

import com.wisefi.api.proctor.entity.ProctorEvidenceAccessAuditEntity;
import org.springframework.data.jpa.repository.JpaRepository;

public interface ProctorEvidenceAccessAuditRepository extends JpaRepository<ProctorEvidenceAccessAuditEntity, Long> {
}
