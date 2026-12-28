package com.wisefi.api.pre_exam.service;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.Optional;

import com.wisefi.api.pre_exam.repository.StudentPreExamRepository;
import com.wisefi.api.pre_exam.repository.StudentPreExamRepository.PreExamAssignmentRow;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import tools.jackson.databind.ObjectMapper;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class StudentPreExamServiceTests {
	private static final Instant FIXED_NOW = Instant.parse("2026-12-24T03:00:00Z");

	private StudentPreExamRepository repository;
	private ObjectMapper mapper;
	private StudentPreExamService service;

	@BeforeEach
	void setUp() {
		repository = mock(StudentPreExamRepository.class);
		mapper = new ObjectMapper();
		service = new StudentPreExamService(repository, mapper, Clock.fixed(FIXED_NOW, ZoneOffset.UTC));
	}

	@Test
	void returnsExamMetadataWordRangeAndMonitoringRulesWithoutLeakingQuestions() {
		var row = new PreExamAssignmentRow(
				501L,
				101L,
				"ENG-10A · Tiếng Anh 10 - Lớp A",
				"Đinh Thị Mừng",
				"Unit 4 Midterm Writing Exam",
				null,
				"""
						[
						  {
						    "id": "q1",
						    "type": "ESSAY",
						    "prompt": "SECRET PROMPT: Write an essay of 120-150 words about community service."
						  }
						]
						""",
				"exam",
				1800,
				Instant.parse("2026-12-23T08:00:00Z"),
				null,
				Instant.parse("2026-12-26T14:00:00Z"),
				true,
				true,
				true,
				false,
				null,
				null,
				null
		);
		when(repository.findAssignmentForStudent(7L, 501L)).thenReturn(Optional.of(row));

		var info = service.getPreExamInfo(7L, 501L).orElseThrow();

		assertEquals("exam", info.mode());
		assertEquals("not_started", info.status());
		assertEquals(1800, info.durationSeconds());
		assertEquals(120, info.wordCountMin());
		assertEquals(150, info.wordCountMax());
		assertTrue(info.monitorTab());
		assertTrue(info.cameraRequired());
		assertFalse(info.monitorFullscreen());
		assertFalse(info.lockedBeforeStart());

		String serialized = mapper.writeValueAsString(info);
		assertFalse(serialized.contains("SECRET PROMPT"));
	}

	@Test
	void locksExamAndMasksWordMetadataWhenScheduledStartIsInTheFuture() {
		Instant futureStart = Instant.parse("2026-12-24T05:30:00Z");
		var row = new PreExamAssignmentRow(
				505L,
				101L,
				"ENG-10A · Tiếng Anh 10 - Lớp A",
				"Đinh Thị Mừng",
				"Final Scheduled Exam",
				"{\"sections\":[{\"code\":\"WRITING\",\"wordCount\":100}]}",
				"[{\"id\":\"q1\",\"type\":\"ESSAY\",\"prompt\":\"CONFIDENTIAL EXAM TOPIC 100-140 words\"}]",
				"exam",
				3600,
				Instant.parse("2026-12-23T08:00:00Z"),
				futureStart,
				Instant.parse("2026-12-25T08:00:00Z"),
				true,
				true,
				true,
				true,
				null,
				null,
				null
		);
		when(repository.findAssignmentForStudent(7L, 505L)).thenReturn(Optional.of(row));

		var info = service.getPreExamInfo(7L, 505L).orElseThrow();

		assertTrue(info.lockedBeforeStart());
		assertEquals(futureStart, info.scheduledStartAt());
		assertEquals(FIXED_NOW, info.serverTime());
		assertNull(info.wordCountMin());
		assertNull(info.wordCountMax());
	}

	@Test
	void practiceModeDisablesCameraAndTabMonitoringRequirements() {
		var row = new PreExamAssignmentRow(
				502L,
				101L,
				"ENG-10A · Tiếng Anh 10 - Lớp A",
				"Đinh Thị Mừng",
				"Daily Routine Writing Practice",
				"{\"sections\":[{\"code\":\"WRITING\",\"wordCount\":80}]}",
				"[]",
				"practice",
				null,
				Instant.parse("2026-12-23T08:00:00Z"),
				null,
				Instant.parse("2026-12-28T14:00:00Z"),
				true,
				true,
				true,
				true,
				null,
				null,
				null
		);
		when(repository.findAssignmentForStudent(7L, 502L)).thenReturn(Optional.of(row));

		var info = service.getPreExamInfo(7L, 502L).orElseThrow();

		assertEquals("practice", info.mode());
		assertFalse(info.cameraRequired());
		assertFalse(info.monitorTab());
		assertFalse(info.monitorFullscreen());
		assertNull(info.durationSeconds());
		assertEquals(80, info.wordCountMin());
		assertEquals(80, info.wordCountMax());
	}
}
