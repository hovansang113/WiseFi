package com.wisefi.api.class_management;

import java.util.List;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface ClassroomRepository extends JpaRepository<ClassroomEntity, Long> {
    boolean existsByJoinCodeHash(String joinCodeHash);

    @Query("""
            select new com.wisefi.api.class_management.ClassroomSummary(
                c.id, c.name, count(m), c.createdAt, c.subjectLevel, c.academicYear, c.term)
            from ClassroomEntity c
            left join c.members m
            where c.teacher.id = :teacherId
            group by c.id, c.name, c.createdAt, c.subjectLevel, c.academicYear, c.term
            order by c.createdAt desc, c.id desc
            """)
    List<ClassroomSummary> findSummariesByTeacherId(@Param("teacherId") long teacherId);
}
