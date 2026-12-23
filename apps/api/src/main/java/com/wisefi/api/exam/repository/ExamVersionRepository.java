package com.wisefi.api.exam.repository;

import com.wisefi.api.exam.entity.ExamVersionEntity;
import org.springframework.data.jpa.repository.JpaRepository;

public interface ExamVersionRepository extends JpaRepository<ExamVersionEntity, Long> {
}
