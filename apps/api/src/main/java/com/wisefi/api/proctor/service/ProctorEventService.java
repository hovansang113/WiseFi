package com.wisefi.api.proctor.service;

import java.time.Duration;
import java.time.Instant;
import java.util.Map;
import java.util.Set;

import com.wisefi.api.attempt.repository.AttemptRepository;
import com.wisefi.api.assignment.entity.AssignmentEntity;
import com.wisefi.api.assignment.repository.AssignmentRepository;
import com.wisefi.api.proctor.dto.ProctorEventRequest;
import com.wisefi.api.proctor.dto.ProctorEventResponse;
import com.wisefi.api.proctor.entity.ProctorEventEntity;
import com.wisefi.api.proctor.repository.ProctorEventRepository;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.support.GeneratedKeyHolder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;
import tools.jackson.core.JacksonException;
import tools.jackson.databind.ObjectMapper;

@Service
public class ProctorEventService {
	private static final Duration MAX_AGE = Duration.ofDays(1);
	private static final Duration FUTURE_TOLERANCE = Duration.ofMinutes(5);
	private static final Duration RATE_WINDOW = Duration.ofHours(1);
	private static final long MAX_EVENTS_PER_ATTEMPT_PER_HOUR = 240;
	private static final Map<String, MonitorKind> EVENT_MONITORS = Map.ofEntries(
			Map.entry("tab_hidden", MonitorKind.TAB), Map.entry("tab_visible", MonitorKind.TAB),
			Map.entry("focus_lost", MonitorKind.TAB), Map.entry("focus_returned", MonitorKind.TAB),
			Map.entry("camera_started", MonitorKind.CAMERA), Map.entry("camera_stopped", MonitorKind.CAMERA),
			Map.entry("camera_interrupted", MonitorKind.CAMERA), Map.entry("camera_recovered", MonitorKind.CAMERA),
			Map.entry("fullscreen_exited", MonitorKind.FULLSCREEN), Map.entry("fullscreen_entered", MonitorKind.FULLSCREEN),
			Map.entry("face_not_detected", MonitorKind.CAMERA), Map.entry("face_detected", MonitorKind.CAMERA),
			Map.entry("head_turned_away", MonitorKind.CAMERA), Map.entry("head_returned", MonitorKind.CAMERA),
			Map.entry("gaze_away", MonitorKind.CAMERA), Map.entry("gaze_returned", MonitorKind.CAMERA),
			Map.entry("multiple_faces", MonitorKind.CAMERA), Map.entry("face_count_normal", MonitorKind.CAMERA),
			Map.entry("eyes_closed", MonitorKind.CAMERA), Map.entry("eyes_opened", MonitorKind.CAMERA),
			Map.entry("eyes_not_detected", MonitorKind.CAMERA), Map.entry("eyes_detected", MonitorKind.CAMERA));
	private static final Set<String> SIGNAL_KEYS = Set.of("yaw", "pitch", "gazeScore", "confidence", "faceCount");

	private final AttemptRepository attempts;
	private final AssignmentRepository assignments;
	private final ProctorEventRepository events;
	private final JdbcTemplate jdbc;
	private final ObjectMapper mapper;

	public ProctorEventService(AttemptRepository attempts, AssignmentRepository assignments,
			ProctorEventRepository events, JdbcTemplate jdbc, ObjectMapper mapper) {
		this.attempts = attempts;
		this.assignments = assignments;
		this.events = events;
		this.jdbc = jdbc;
		this.mapper = mapper;
	}

	@Transactional
	public ProctorEventResponse record(long studentId, long attemptId, ProctorEventRequest request) {
		var attempt = attempts.findByIdWithLock(attemptId).orElseThrow(ProctorEventService::notFound);
		if (attempt.getStudentId() != studentId) throw notFound();
		if (!"in_progress".equals(attempt.getStatus())) {
			throw new ResponseStatusException(HttpStatus.CONFLICT, "Chỉ ghi sự kiện cho bài thi đang làm.");
		}
		var assignment = assignments.findById(attempt.getAssignmentId()).orElseThrow(ProctorEventService::notFound);
		if (!"exam".equals(assignment.getMode())) throw notFound();

		String eventType = request.eventType().strip().toLowerCase(java.util.Locale.ROOT);
		MonitorKind kind = EVENT_MONITORS.get(eventType);
		if (kind == null || !enabled(assignment, kind)) {
			throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Loại sự kiện không được bật cho bài thi này.");
		}
		Instant now = Instant.now();
		if (request.observedAt().isAfter(now.plus(FUTURE_TOLERANCE))
				|| request.observedAt().isBefore(now.minus(MAX_AGE))
				|| (attempt.getStartedAt() != null && request.observedAt().isBefore(attempt.getStartedAt().minus(FUTURE_TOLERANCE)))) {
			throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Thời điểm sự kiện không hợp lệ.");
		}
		var existing = events.findByAttemptIdAndClientEventId(attemptId, request.clientEventId());
		if (existing.isPresent()) return toResponse(existing.get());
		if (events.countByAttemptIdAndReceivedAtAfter(attemptId, now.minus(RATE_WINDOW))
				>= MAX_EVENTS_PER_ATTEMPT_PER_HOUR) {
			throw new ResponseStatusException(HttpStatus.TOO_MANY_REQUESTS,
					"Bài thi đã đạt giới hạn log giám sát trong một giờ.");
		}
		String signalData = encodeSignal(request.signal());
		ProctorEventEntity event = persistIdempotently(attemptId, eventType, request, now, signalData);
		return new ProctorEventResponse(event.getId(), event.getClientEventId(), event.getEventType(),
				event.getObservedAt(), event.getReceivedAt(), event.getDurationMs());
	}

	private static ProctorEventResponse toResponse(ProctorEventEntity event) {
		return new ProctorEventResponse(event.getId(), event.getClientEventId(), event.getEventType(),
				event.getObservedAt(), event.getReceivedAt(), event.getDurationMs());
	}

	private ProctorEventEntity persistIdempotently(long attemptId, String eventType,
			ProctorEventRequest request, Instant now, String signalData) {
		try {
			var keys = new GeneratedKeyHolder();
			jdbc.update(connection -> {
				var statement = connection.prepareStatement("""
						INSERT INTO proctor_events
							(attempt_id, event_type, client_event_id, observed_at, received_at, duration_ms, signal_data)
						VALUES (?, ?, ?, ?, ?, ?, ?)
						ON DUPLICATE KEY UPDATE id = LAST_INSERT_ID(id)
						""", new String[] {"id"});
				statement.setLong(1, attemptId);
				statement.setString(2, eventType);
				statement.setString(3, request.clientEventId());
				statement.setTimestamp(4, java.sql.Timestamp.from(request.observedAt()));
				statement.setTimestamp(5, java.sql.Timestamp.from(now));
				if (request.durationMs() == null) statement.setNull(6, java.sql.Types.INTEGER);
				else statement.setLong(6, request.durationMs());
				if (signalData == null) statement.setNull(7, java.sql.Types.VARCHAR);
				else statement.setString(7, signalData);
				return statement;
			}, keys);
			Number id = keys.getKey();
			if (id == null) throw new IllegalStateException("The event insert did not return an ID.");
			return events.findById(id.longValue()).orElseThrow(() -> new IllegalStateException("Persisted event was not found."));
		} catch (DataIntegrityViolationException exception) {
			return events.findByAttemptIdAndClientEventId(attemptId, request.clientEventId())
					.orElseThrow(() -> exception);
		}
	}

	private String encodeSignal(Map<String, Double> signal) {
		if (signal == null || signal.isEmpty()) return null;
		if (signal.size() > 8 || !SIGNAL_KEYS.containsAll(signal.keySet())) {
			throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Signal metadata không hợp lệ.");
		}
		for (var entry : signal.entrySet()) {
			Double value = entry.getValue();
			if (value == null || !Double.isFinite(value)) {
				throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Signal metadata không hợp lệ.");
			}
			boolean valid = switch (entry.getKey()) {
				case "yaw", "pitch" -> value >= -90 && value <= 90;
				case "confidence", "gazeScore" -> value >= 0 && value <= 1;
				case "faceCount" -> value >= 0 && value <= 2;
				default -> false;
			};
			if (!valid) throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Signal metadata không hợp lệ.");
		}
		try {
			return mapper.writeValueAsString(signal);
		} catch (JacksonException exception) {
			throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Signal metadata không hợp lệ.", exception);
		}
	}

	static boolean enabled(AssignmentEntity assignment, MonitorKind kind) {
		return switch (kind) {
			case TAB -> assignment.isMonitorTab();
			case CAMERA -> assignment.isMonitorCamera();
			case FULLSCREEN -> assignment.isMonitorFullscreen();
		};
	}

	private static ResponseStatusException notFound() {
		return new ResponseStatusException(HttpStatus.NOT_FOUND, "Không tìm thấy bài thi đang làm.");
	}

	enum MonitorKind { TAB, CAMERA, FULLSCREEN }
}
