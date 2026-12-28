package com.wisefi.api.submission.service;

import java.util.List;
import java.util.Optional;

import com.wisefi.api.grading.service.AutomaticResultView;
import com.wisefi.api.submission.dto.response.TeacherSubmissionResultResponse;
import com.wisefi.api.submission.repository.TeacherSubmissionRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class TeacherSubmissionService {
	private final TeacherSubmissionRepository submissions;
	private final AutomaticResultView automaticResultView;

	public TeacherSubmissionService(TeacherSubmissionRepository submissions, AutomaticResultView automaticResultView) {
		this.submissions = submissions;
		this.automaticResultView = automaticResultView;
	}

	@Transactional(readOnly = true)
	public Optional<List<TeacherSubmissionResultResponse>> getResults(long teacherId, long classId, long assignmentId) {
		if (!submissions.ownsAssignment(teacherId, classId, assignmentId)) {
			return Optional.empty();
		}
		return Optional.of(submissions.findSubmitted(teacherId, classId, assignmentId).stream().map(row -> {
			var result = row.result();
			String status = result == null ? "queued" : result.getGradingStatus();
			boolean ready = "ready".equals(status);
			var automatic = ready ? automaticResultView.read(result) : null;
			return new TeacherSubmissionResultResponse(row.studentId(), row.studentName(), row.attemptStatus(),
					row.submittedAt(), status, ready && automatic == null ? result.getScore() : null, automatic);
		}).toList());
	}
}
