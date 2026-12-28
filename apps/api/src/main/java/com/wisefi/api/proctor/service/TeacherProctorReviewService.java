package com.wisefi.api.proctor.service;

import java.time.Duration;
import java.time.Instant;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

import com.wisefi.api.assignment.repository.AssignmentRepository;
import com.wisefi.api.attempt.repository.AttemptRepository;
import com.wisefi.api.proctor.dto.ProctorEvidenceAccessResponse;
import com.wisefi.api.proctor.dto.TeacherProctorEvidenceMetadata;
import com.wisefi.api.proctor.dto.ProctorTimelineItem;
import com.wisefi.api.proctor.dto.TeacherProctorStudentStatus;
import com.wisefi.api.proctor.dto.TeacherProctorEventCount;
import com.wisefi.api.proctor.dto.TeacherProctorEventSummary;
import com.wisefi.api.proctor.repository.ProctorEvidenceAccessAuditRepository;
import com.wisefi.api.proctor.repository.ProctorEvidenceRepository;
import com.wisefi.api.proctor.repository.ProctorEventRepository;
import com.wisefi.api.proctor.repository.TeacherProctorReviewRepository;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;
import tools.jackson.databind.ObjectMapper;

@Service
public class TeacherProctorReviewService {
	private static final Duration DOWNLOAD_TTL = Duration.ofMinutes(5);
	private static final Duration MAX_FILTER_RANGE = Duration.ofDays(31);
	private static final Set<String> EVENT_TYPES = Set.of(
			"tab_hidden", "tab_visible", "focus_lost", "focus_returned", "share_granted", "share_stopped", "share_interrupted",
			"camera_started", "camera_stopped", "camera_interrupted", "camera_recovered",
			"fullscreen_exited", "fullscreen_entered", "face_not_detected", "face_detected",
			"head_turned_away", "head_returned", "gaze_away", "gaze_returned",
			"multiple_faces", "face_count_normal", "eyes_closed", "eyes_opened", "eyes_not_detected", "eyes_detected");
	private final boolean enabled;
	private final AssignmentRepository assignments;
	private final TeacherProctorReviewRepository timeline;
	private final AttemptRepository attempts;
	private final ProctorEventRepository events;
	private final ProctorEvidenceRepository evidence;
	private final ProctorEvidenceAccessAuditRepository audits;
	private final CloudinaryEvidenceStorage storage;
	private final ObjectMapper mapper;

	public TeacherProctorReviewService(
			@Value("${wisefi.proctor-review.enabled:true}") boolean enabled,
			AssignmentRepository assignments,
			TeacherProctorReviewRepository timeline,
			AttemptRepository attempts,
			ProctorEventRepository events,
			ProctorEvidenceRepository evidence,
			ProctorEvidenceAccessAuditRepository audits,
			CloudinaryEvidenceStorage storage,
			ObjectMapper mapper) {
		this.enabled = enabled;
		this.assignments = assignments;
		this.timeline = timeline;
		this.attempts = attempts;
		this.events = events;
		this.evidence = evidence;
		this.audits = audits;
		this.storage = storage;
		this.mapper = mapper;
	}

	@Transactional(readOnly = true)
	public Page<ProctorTimelineItem> getTimeline(long teacherId, long assignmentId, int page, int size,
			String eventType, Long studentId, boolean hasEvidence, Instant from, Instant to) {
		requireEnabled();
		requireOwnedAssignment(teacherId, assignmentId);
		if (from != null && to != null && from.isAfter(to)) {
			throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Khoảng thời gian lọc không hợp lệ.");
		}
		String normalizedEventType = eventType == null || eventType.isBlank() ? null : eventType.strip().toLowerCase(java.util.Locale.ROOT);
		if (normalizedEventType != null && !EVENT_TYPES.contains(normalizedEventType)) {
			throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Loại sự kiện lọc không hợp lệ.");
		}
		if (from != null && to != null && Duration.between(from, to).compareTo(MAX_FILTER_RANGE) > 0) {
			throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Khoảng lọc tối đa là 31 ngày.");
		}
		var pageable = PageRequest.of(page, size, Sort.by(Sort.Order.desc("receivedAt"), Sort.Order.desc("id")));
		return timeline.findTimeline(assignmentId, teacherId, studentId, normalizedEventType, hasEvidence, from, to, pageable)
				.map(row -> new ProctorTimelineItem(row.id(), row.attemptId(), row.studentName(), row.eventType(),
						row.observedAt(), row.receivedAt(), row.durationMs(), decodeSignal(row.signalData()), row.evidenceCount()));
	}

	@Transactional(readOnly = true)
	public TeacherProctorEventSummary getEventSummary(long teacherId, long assignmentId, Long studentId) {
		requireEnabled();
		requireOwnedAssignment(teacherId, assignmentId);
		List<TeacherProctorEventCount> counts = timeline.countEventsByType(assignmentId, teacherId, studentId).stream()
				.map(row -> new TeacherProctorEventCount(row.getEventType(), row.getEventCount(), row.getEvidenceCount()))
				.toList();
		long totalEvents = counts.stream().mapToLong(TeacherProctorEventCount::eventCount).sum();
		long totalEvidence = counts.stream().mapToLong(TeacherProctorEventCount::evidenceCount).sum();
		return new TeacherProctorEventSummary(totalEvents, totalEvidence, counts);
	}

	@Transactional(readOnly = true)
	public List<TeacherProctorStudentStatus> getStudentStatuses(long teacherId, long assignmentId) {
		requireEnabled();
		requireOwnedAssignment(teacherId, assignmentId);
		return timeline.findStudentStatuses(assignmentId, teacherId).stream()
				.map(row -> new TeacherProctorStudentStatus(row.getStudentId(), row.getStudentName(), row.getAttemptId(),
						row.getAttemptStatus(), cameraStatus(row.getCameraStatus()), row.getAnomalyCount(), row.getLatestEventAt()))
				.toList();
	}

	private static String cameraStatus(String eventType) {
		return switch (eventType) {
			case "camera_started", "camera_recovered" -> "active";
			case "camera_stopped", "camera_interrupted" -> "inactive";
			case "not_required" -> "not_required";
			default -> "unknown";
		};
	}

	@Transactional(readOnly = true)
	public List<TeacherProctorEvidenceMetadata> getEvidence(long teacherId, long assignmentId, long eventId) {
		requireEnabled();
		requireOwnedAssignment(teacherId, assignmentId);
		var event = events.findById(eventId).orElseThrow(TeacherProctorReviewService::notFound);
		var attempt = attempts.findById(event.getAttemptId()).orElseThrow(TeacherProctorReviewService::notFound);
		if (attempt.getAssignmentId() != assignmentId) throw notFound();
		return evidence.findAllByEventIdOrderByEvidenceNo(eventId).stream()
				.map(item -> new TeacherProctorEvidenceMetadata(item.getId(), item.getFormat(),
						item.getByteSize(), item.getWidth(), item.getHeight()))
				.toList();
	}

	@Transactional(noRollbackFor = ResponseStatusException.class)
	public EvidenceAccessResult getEvidenceAccess(long teacherId, long assignmentId, long eventId, long evidenceId) {
		requireEnabled();
		requireOwnedAssignment(teacherId, assignmentId);
		var event = events.findById(eventId).orElse(null);
		if (event == null) {
			auditDenied(teacherId, assignmentId, null, eventId, evidenceId);
			throw notFound();
		}
		var attempt = attempts.findById(event.getAttemptId()).orElseThrow(TeacherProctorReviewService::notFound);
		if (attempt.getAssignmentId() != assignmentId) {
			auditDenied(teacherId, assignmentId, attempt.getId(), eventId, evidenceId);
			throw notFound();
		}
		var item = evidence.findByIdAndEventId(evidenceId, eventId).orElse(null);
		if (item == null) {
			auditDenied(teacherId, assignmentId, attempt.getId(), eventId, evidenceId);
			throw notFound();
		}
		Instant now = Instant.now();
		if (!storage.isConfigured()) {
			audits.save(new com.wisefi.api.proctor.entity.ProctorEvidenceAccessAuditEntity(
					teacherId, assignmentId, attempt.getId(), eventId, evidenceId, "cloudinary_unavailable", now));
			return new EvidenceAccessResult(null, null, false);
		}
		Instant expiresAt = now.plus(DOWNLOAD_TTL);
		try {
			String url = storage.privateDownloadUrl(item.getPublicId(), item.getFormat(), expiresAt);
			audits.save(new com.wisefi.api.proctor.entity.ProctorEvidenceAccessAuditEntity(
					teacherId, assignmentId, attempt.getId(), eventId, evidenceId, "issued", now));
			return new EvidenceAccessResult(url, expiresAt, true);
		} catch (Exception exception) {
			audits.save(new com.wisefi.api.proctor.entity.ProctorEvidenceAccessAuditEntity(
					teacherId, assignmentId, attempt.getId(), eventId, evidenceId, "failed", now));
			return new EvidenceAccessResult(null, null, false);
		}
	}

	private void auditDenied(long teacherId, long assignmentId, Long attemptId, Long eventId, Long evidenceId) {
		audits.save(new com.wisefi.api.proctor.entity.ProctorEvidenceAccessAuditEntity(
				teacherId, assignmentId, attemptId, eventId, evidenceId, "denied", Instant.now()));
	}

	private Map<String, Double> decodeSignal(String signalData) {
		if (signalData == null || signalData.isBlank()) return null;
		try {
			Map<?, ?> raw = mapper.readValue(signalData, Map.class);
			var values = new LinkedHashMap<String, Double>();
			for (var entry : raw.entrySet()) {
				if (entry.getKey() instanceof String key && entry.getValue() instanceof Number value) {
					values.put(key, value.doubleValue());
				}
			}
			return values;
		} catch (RuntimeException exception) {
			return null;
		}
	}

	private void requireOwnedAssignment(long teacherId, long assignmentId) {
		if (!assignments.existsOwnedByTeacher(assignmentId, teacherId)) throw notFound();
	}

	private void requireEnabled() {
		if (!enabled) throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Không tìm thấy dữ liệu giám sát.");
	}

	private static ResponseStatusException notFound() {
		return new ResponseStatusException(HttpStatus.NOT_FOUND, "Không tìm thấy dữ liệu giám sát.");
	}

	public record EvidenceAccessResult(String url, Instant expiresAt, boolean available) {}
}
