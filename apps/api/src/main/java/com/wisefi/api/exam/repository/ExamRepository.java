package com.wisefi.api.exam.repository;

import com.wisefi.api.exam.entity.ExamEntity;
import org.springframework.data.jpa.repository.JpaRepository;

public interface ExamRepository extends JpaRepository<ExamEntity, Long> {}
