package com.wisefi.api.dashboard.service;

import static org.junit.jupiter.api.Assertions.assertEquals;

import org.junit.jupiter.api.Test;

class TeacherDashboardServiceTests {

	@Test
	void resolvesAssignmentStatusesForDashboardBadges() {
		assertEquals("in_progress", TeacherDashboardService.resolveAssignmentStatus("exam", 2, 0, 10, 10));
		assertEquals("pending_review", TeacherDashboardService.resolveAssignmentStatus("practice", 0, 5, 12, 7));
		assertEquals("pending_review", TeacherDashboardService.resolveAssignmentStatus("exam", 0, 3, 20, 17));
		assertEquals("graded", TeacherDashboardService.resolveAssignmentStatus("practice", 0, 0, 28, 27));
		assertEquals("grading_failed", TeacherDashboardService.resolveAssignmentStatus("practice", 0, 0, 28, 0));
		assertEquals("assigned", TeacherDashboardService.resolveAssignmentStatus("exam", 0, 0, 0, 0));
	}

	@Test
	void formatsClassroomCodeAndDisplayName() {
		assertEquals("ENG-10A", TeacherDashboardService.extractCode("ENG-10A · Tiếng Anh 10A HK2", 1L));
		assertEquals("Tiếng Anh 10A HK2", TeacherDashboardService.extractDisplayName("ENG-10A · Tiếng Anh 10A HK2"));
		assertEquals("CLS-7", TeacherDashboardService.extractCode("Lớp luyện viết buổi tối", 7L));
		assertEquals("Lớp luyện viết buổi tối", TeacherDashboardService.extractDisplayName("Lớp luyện viết buổi tối"));
	}

	@Test
	void buildsTeacherInitials() {
		assertEquals("DT", TeacherDashboardService.buildInitials("DinhThiMung"));
		assertEquals("DM", TeacherDashboardService.buildInitials("Dinh Mung"));
		assertEquals("GV", TeacherDashboardService.buildInitials("  "));
	}
}
