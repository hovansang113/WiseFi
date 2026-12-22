package com.wisefi.api.class_management.repository;

import java.util.List;
import java.util.Optional;

import com.wisefi.api.class_management.dto.response.ClassroomSummary;
import com.wisefi.api.class_management.entity.ClassroomEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface ClassroomRepository extends JpaRepository<ClassroomEntity, Long> {
    boolean existsByJoinCodeHash(String joinCodeHash);

    Optional<ClassroomEntity> findByJoinCodeHash(String joinCodeHash);

    @Query("""
            select new com.wisefi.api.class_management.dto.response.ClassroomSummary(
                c.id, c.name,
                (select count(m.id.studentId) from ClassroomMemberEntity m where m.id.classroomId = c.id),
                c.createdAt, c.subjectLevel, c.academicYear, c.term)
            from ClassroomEntity c
            where c.teacherId = :teacherId
            order by c.createdAt desc, c.id desc
            """)
    List<ClassroomSummary> findSummariesByTeacherId(@Param("teacherId") long teacherId);
}
