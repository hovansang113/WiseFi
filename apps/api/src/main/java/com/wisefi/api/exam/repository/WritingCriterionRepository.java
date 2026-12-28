package com.wisefi.api.exam.repository;

import java.util.List;
import java.util.Optional;

import com.wisefi.api.exam.entity.WritingCriterionEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;

public interface WritingCriterionRepository extends JpaRepository<WritingCriterionEntity, Long> {
	List<WritingCriterionEntity> findAllByTeacherIdOrderByIdDesc(long teacherId);

	Optional<WritingCriterionEntity> findByIdAndTeacherId(long id, long teacherId);

	@Modifying
	@Query("delete from WritingCriterionEntity c where c.id = :id and c.teacherId = :teacherId")
	int deleteOwned(long id, long teacherId);
}
