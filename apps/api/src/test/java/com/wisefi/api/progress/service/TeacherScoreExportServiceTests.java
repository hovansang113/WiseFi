package com.wisefi.api.progress.service;

import java.io.ByteArrayInputStream;
import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.List;
import java.util.Optional;

import com.wisefi.api.attempt.entity.AttemptResultEntity;
import com.wisefi.api.grading.integration.groq.GroqFeedbackClient;
import com.wisefi.api.grading.service.AutomaticResultView;
import com.wisefi.api.progress.repository.TeacherProgressRepository;
import com.wisefi.api.progress.repository.TeacherProgressRepository.AssignmentScoreRow;
import com.wisefi.api.progress.repository.TeacherProgressRepository.ClassroomRow;
import com.wisefi.api.progress.repository.TeacherProgressRepository.StudentAttemptRow;
import org.apache.pdfbox.Loader;
import org.apache.pdfbox.text.PDFTextStripper;
import org.apache.poi.ss.usermodel.WorkbookFactory;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.test.util.ReflectionTestUtils;
import tools.jackson.databind.ObjectMapper;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class TeacherScoreExportServiceTests {
	private static final long TEACHER_ID = 10L;
	private static final long CLASS_ID = 101L;
	private static final long ASSIGNMENT_ID = 501L;
	private static final Instant ASSIGNED_AT = Instant.parse("2026-12-20T08:00:00Z");
	private static final Instant SUBMITTED_AT = Instant.parse("2026-12-20T09:15:00Z");

	private TeacherProgressRepository repository;
	private TeacherScoreExportService service;

	@BeforeEach
	void setUp() {
		repository = mock(TeacherProgressRepository.class);
		service = new TeacherScoreExportService(
				repository, new AutomaticResultView(new ObjectMapper(), mock(GroqFeedbackClient.class)));

		when(repository.findClassroomForTeacher(TEACHER_ID, CLASS_ID))
				.thenReturn(Optional.of(new ClassroomRow(CLASS_ID, "ENG-10A · English 10A", 4)));
		when(repository.findAssignmentsForClass(TEACHER_ID, CLASS_ID))
				.thenReturn(List.of(new AssignmentScoreRow(
						ASSIGNMENT_ID, "Unit 4 Exam", "exam", ASSIGNED_AT, 3, 2, 2, 8.0)));

		AttemptResultEntity sentOne = readyResult(9001L, "8.5", "8.5", "sent");
		AttemptResultEntity sentTwo = readyResult(9002L, "6.5", "6.5", "sent");
		AttemptResultEntity approvedNotSent = readyResult(9003L, "9.5", "9.5", "approved");
		AttemptResultEntity pendingReview = readyResult(9004L, null, "4.5", "pending_review");

		when(repository.findRosterAttemptsForAssignment(CLASS_ID, ASSIGNMENT_ID)).thenReturn(List.of(
				new StudentAttemptRow(7L, "Hồ Văn Tiết", 9001L, "submitted", SUBMITTED_AT, sentOne),
				new StudentAttemptRow(8L, "Nguyễn Minh Anh", 9002L, "timed_out", SUBMITTED_AT, sentTwo),
				new StudentAttemptRow(9L, "Trần Chưa Gửi", 9003L, "submitted", SUBMITTED_AT, approvedNotSent),
				new StudentAttemptRow(10L, "Lê Chờ Duyệt", 9004L, "submitted", SUBMITTED_AT, pendingReview),
				new StudentAttemptRow(11L, "Phạm Chưa Nộp", null, null, null, null)));
	}

	@Test
	void summaryCountsOnlyApprovedAndReleasedAmongSubmitted() {
		var summary = service.getExportSummary(TEACHER_ID, CLASS_ID, ASSIGNMENT_ID).orElseThrow();

		assertEquals("ENG-10A", summary.classCode());
		assertEquals("Unit 4 Exam", summary.assignmentTitle());
		assertEquals(2, summary.approvedReleasedCount());
		assertEquals(4, summary.totalSubmittedCount());
	}

	@Test
	void csvExportContainsUtf8BomRequiredColumnsAndExcludesUnapproved() {
		var file = service.exportScores(TEACHER_ID, CLASS_ID, ASSIGNMENT_ID, "csv").orElseThrow();
		String csv = new String(file.content(), StandardCharsets.UTF_8);

		assertTrue(csv.startsWith("\uFEFF"));
		assertTrue(csv.contains("Họ và tên,Mã học viên,Tổng điểm,Trạng thái duyệt,Thời gian nộp"));
		assertTrue(csv.contains("Hồ Văn Tiết,HV-007,8.5,Đã duyệt & công bố,"));
		assertTrue(csv.contains("Nguyễn Minh Anh,HV-008,"));
		assertFalse(csv.contains("Trần Chưa Gửi"));
		assertFalse(csv.contains("Lê Chờ Duyệt"));
		assertFalse(csv.contains("4.5"));
	}

	@Test
	void xlsxExportBuildsValidWorkbookWithApprovedRowsAndStats() throws Exception {
		var file = service.exportScores(TEACHER_ID, CLASS_ID, ASSIGNMENT_ID, "xlsx").orElseThrow();
		try (var workbook = WorkbookFactory.create(new ByteArrayInputStream(file.content()))) {
			var sheet = workbook.getSheet("Bảng điểm");
			assertEquals("Họ và tên", sheet.getRow(2).getCell(0).getStringCellValue());
			assertEquals("Hồ Văn Tiết", sheet.getRow(3).getCell(0).getStringCellValue());
			assertEquals(8.5, sheet.getRow(3).getCell(2).getNumericCellValue());
			assertEquals("Nguyễn Minh Anh", sheet.getRow(4).getCell(0).getStringCellValue());
			assertEquals(6.5, sheet.getRow(4).getCell(2).getNumericCellValue());
			assertTrue(sheet.getRow(6).getCell(2).getStringCellValue().contains("TB: 7.5"));
		}
	}

	@Test
	void pdfExportIncludesClassAssignmentSummaryStatsAndApprovedRows() throws Exception {
		var file = service.exportScores(TEACHER_ID, CLASS_ID, ASSIGNMENT_ID, "pdf").orElseThrow();
		try (var doc = Loader.loadPDF(file.content())) {
			String text = new PDFTextStripper().getText(doc);
			assertTrue(text.contains("ENG-10A"));
			assertTrue(text.contains("Unit 4 Exam"));
			assertTrue(text.contains("7.5"));
			assertTrue(text.contains("6.5"));
			assertTrue(text.contains("8.5"));
			assertTrue(text.contains("Hồ Văn Tiết"));
			assertFalse(text.contains("Lê Chờ Duyệt"));
		}
	}

	private static AttemptResultEntity readyResult(
			long attemptId, String teacherScore, String aiDraftScore, String reviewStatus) {
		String itemResults = "{\"version\":1,\"reviewCount\":0,\"possiblePoints\":10,"
				+ "\"sections\":[{\"label\":\"Reading\",\"correct\":4,\"incorrect\":1,\"blank\":0,\"review\":0},"
				+ "{\"label\":\"Writing\",\"correct\":3,\"incorrect\":1,\"blank\":1,\"review\":0}],"
				+ "\"topics\":[],\"items\":{}}";
		AttemptResultEntity entity = new AttemptResultEntity(
				attemptId,
				teacherScore != null ? new BigDecimal(teacherScore) : null,
				7, 2, 1, itemResults, SUBMITTED_AT, true);
		ReflectionTestUtils.setField(entity, "reviewStatus", reviewStatus);
		if (teacherScore != null) {
			ReflectionTestUtils.setField(entity, "teacherScore", new BigDecimal(teacherScore));
		}
		if (aiDraftScore != null) {
			ReflectionTestUtils.setField(entity, "aiDraftScore", new BigDecimal(aiDraftScore));
		}
		return entity;
	}
}
