package com.wisefi.api.proctor.repository;

import java.time.Instant;
import java.util.List;

import com.wisefi.api.proctor.dto.ProctorTimelineRow;
import com.wisefi.api.proctor.dto.TeacherProctorStudentStatusRow;
import com.wisefi.api.proctor.dto.TeacherProctorEventCountRow;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface TeacherProctorReviewRepository extends JpaRepository<com.wisefi.api.proctor.entity.ProctorEventEntity, Long> {
	@Query(value = """
			select u.id as studentId, u.full_name as studentName, t.id as attemptId, t.status as attemptStatus,
			       case when a.monitor_camera = false then 'not_required' else coalesce((select pe.event_type from proctor_events pe
			                 where pe.attempt_id = t.id and pe.event_type in ('camera_started', 'camera_recovered', 'camera_stopped', 'camera_interrupted')
			                 order by pe.received_at desc, pe.id desc limit 1), 'unknown') end as cameraStatus,
			       (select count(*) from proctor_events pe
			        where pe.attempt_id = t.id and pe.event_type in (
			          'tab_hidden', 'fullscreen_exited', 'focus_lost', 'face_not_detected',
		          'head_turned_away', 'gaze_away', 'multiple_faces', 'camera_stopped', 'camera_interrupted',
		          'eyes_closed', 'eyes_not_detected')) as anomalyCount,
			       (select max(pe.received_at) from proctor_events pe where pe.attempt_id = t.id) as latestEventAt
			from assignments a
			join classrooms c on c.id = a.classroom_id
			join classroom_members cm on cm.classroom_id = c.id
			join users u on u.id = cm.student_id
			left join attempts t on t.assignment_id = a.id and t.student_id = u.id
			where a.id = :assignmentId and c.teacher_id = :teacherId
			order by u.full_name, u.id
			""", nativeQuery = true)
	List<TeacherProctorStudentStatusRow> findStudentStatuses(
			@Param("assignmentId") long assignmentId, @Param("teacherId") long teacherId);

	@Query(value = """
			select e.event_type as eventType,
			       count(distinct e.id) as eventCount,
			       count(ev.id) as evidenceCount
			from proctor_events e
			join attempts t on t.id = e.attempt_id
			join assignments a on a.id = t.assignment_id
			join classrooms c on c.id = a.classroom_id
			left join proctor_evidence ev on ev.event_id = e.id and ev.attempt_id = t.id
			where a.id = :assignmentId and c.teacher_id = :teacherId
			  and (:studentId is null or t.student_id = :studentId)
			group by e.event_type
			order by e.event_type
			""", nativeQuery = true)
	List<TeacherProctorEventCountRow> countEventsByType(
			@Param("assignmentId") long assignmentId,
			@Param("teacherId") long teacherId,
			@Param("studentId") Long studentId);

	@Query(value = """
			select new com.wisefi.api.proctor.dto.ProctorTimelineRow(
				e.id, t.id, student.fullName, e.eventType, e.observedAt, e.receivedAt, e.durationMs, e.signalData,
				(select count(ev) from ProctorEvidenceEntity ev where ev.eventId = e.id))
			from ProctorEventEntity e
			join com.wisefi.api.attempt.entity.AttemptEntity t on t.id = e.attemptId
			join com.wisefi.api.assignment.entity.AssignmentEntity a on a.id = t.assignmentId
			join com.wisefi.api.class_management.entity.ClassroomEntity c on c.id = a.classroomId
			join com.wisefi.api.user.entity.UserEntity student on student.id = t.studentId
			where a.id = :assignmentId and c.teacherId = :teacherId
			  and (:eventType is null or e.eventType = :eventType)
			  and (:studentId is null or t.studentId = :studentId)
			  and (:hasEvidence = false or exists (select ev.id from ProctorEvidenceEntity ev where ev.eventId = e.id))
			  and (:fromTime is null or e.receivedAt >= :fromTime)
			  and (:toTime is null or e.receivedAt <= :toTime)
			""",
		countQuery = """
			select count(e)
			from ProctorEventEntity e
			join com.wisefi.api.attempt.entity.AttemptEntity t on t.id = e.attemptId
			join com.wisefi.api.assignment.entity.AssignmentEntity a on a.id = t.assignmentId
			join com.wisefi.api.class_management.entity.ClassroomEntity c on c.id = a.classroomId
			where a.id = :assignmentId and c.teacherId = :teacherId
			  and (:eventType is null or e.eventType = :eventType)
			  and (:studentId is null or t.studentId = :studentId)
			  and (:hasEvidence = false or exists (select ev.id from ProctorEvidenceEntity ev where ev.eventId = e.id))
			  and (:fromTime is null or e.receivedAt >= :fromTime)
			  and (:toTime is null or e.receivedAt <= :toTime)
			""")
	Page<ProctorTimelineRow> findTimeline(
			@Param("assignmentId") long assignmentId,
			@Param("teacherId") long teacherId,
			@Param("studentId") Long studentId,
			@Param("eventType") String eventType,
			@Param("hasEvidence") boolean hasEvidence,
			@Param("fromTime") Instant fromTime,
			@Param("toTime") Instant toTime,
			Pageable pageable);
}
