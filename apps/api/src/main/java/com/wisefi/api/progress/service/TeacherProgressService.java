package com.wisefi.api.progress.service;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;

import com.wisefi.api.attempt.entity.AttemptResultEntity;
import com.wisefi.api.dashboard.service.TeacherDashboardService;
import com.wisefi.api.grading.dto.AutomaticResult;
import com.wisefi.api.grading.service.AutomaticResultView;
import com.wisefi.api.progress.dto.response.TeacherClassProgressResponse;
import com.wisefi.api.progress.dto.response.TeacherClassProgressResponse.AssignmentTrendItem;
import com.wisefi.api.progress.dto.response.TeacherClassProgressResponse.ClassroomInfo;
import com.wisefi.api.progress.dto.response.TeacherClassProgressResponse.ComponentScore;
import com.wisefi.api.progress.dto.response.TeacherClassProgressResponse.Kpis;
import com.wisefi.api.progress.dto.response.TeacherClassProgressResponse.SelectedAssignment;
import com.wisefi.api.progress.dto.response.TeacherClassProgressResponse.StudentProgressItem;
import com.wisefi.api.progress.repository.TeacherProgressRepository;
import com.wisefi.api.progress.repository.TeacherProgressRepository.AssignmentScoreRow;
import com.wisefi.api.progress.repository.TeacherProgressRepository.ClassroomRow;
import com.wisefi.api.progress.repository.TeacherProgressRepository.StudentAttemptRow;
import com.wisefi.api.progress.repository.TeacherProgressRepository.TopicPracticeRow;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

@Service
public class TeacherProgressService {
	public static final String FILTER_ALL = "all";
	public static final String FILTER_STRUGGLING = "struggling";
	public static final String SORT_DEFAULT = "default";
	public static final String SORT_SCORE_ASC = "score_asc";
	public static final String SORT_WEAK_TOPICS_DESC = "weak_topics_desc";

	private static final Set<String> VALID_FILTERS = Set.of(FILTER_ALL, FILTER_STRUGGLING);
	private static final Set<String> VALID_SORTS = Set.of(SORT_DEFAULT, SORT_SCORE_ASC, SORT_WEAK_TOPICS_DESC);
	private static final BigDecimal SUPPORT_SCORE_THRESHOLD = new BigDecimal("6.5");

	private static final Comparator<StudentProgressItem> SCORE_ASC = Comparator
			.comparing(StudentProgressItem::totalScore, Comparator.nullsLast(Comparator.naturalOrder()))
			.thenComparing(Comparator.comparingInt(StudentProgressItem::weakTopicCount).reversed());

	private static final Comparator<StudentProgressItem> WEAK_TOPICS_DESC = Comparator
			.comparingInt((StudentProgressItem item) -> item.weakTopicCount() - item.completedWeakTopicCount())
			.reversed()
			.thenComparing(Comparator.comparingInt(StudentProgressItem::weakTopicCount).reversed())
			.thenComparing(StudentProgressItem::totalScore, Comparator.nullsLast(Comparator.naturalOrder()));

	private final TeacherProgressRepository repository;
	private final AutomaticResultView automaticResultView;

	public TeacherProgressService(TeacherProgressRepository repository, AutomaticResultView automaticResultView) {
		this.repository = repository;
		this.automaticResultView = automaticResultView;
	}

	@Transactional(readOnly = true)
	public Optional<TeacherClassProgressResponse> getClassProgress(
			long teacherId, long classId, Long assignmentId, String rawFilter, String rawSort) {
		String filter = normalizeFilter(rawFilter);
		String sort = normalizeSort(rawSort);

		Optional<ClassroomRow> classroomOpt = repository.findClassroomForTeacher(teacherId, classId);
		if (classroomOpt.isEmpty()) {
			return Optional.empty();
		}
		ClassroomRow classroom = classroomOpt.get();
		List<AssignmentScoreRow> rawAssignments = repository.findAssignmentsForClass(teacherId, classId);

		Map<Long, Long> previousSameModeIdByAssignment = new HashMap<>();
		AssignmentTrendItem[] trendArray = new AssignmentTrendItem[rawAssignments.size()];
		Map<String, AssignmentScoreRow> lastScoredAssignmentByMode = new HashMap<>();
		for (int index = rawAssignments.size() - 1; index >= 0; index--) {
			AssignmentScoreRow row = rawAssignments.get(index);
			BigDecimal averageScore = scaleScore(row.averageScore());
			AssignmentScoreRow previousRow = lastScoredAssignmentByMode.get(row.mode());
			BigDecimal previousAverage = previousRow == null ? null : scaleScore(previousRow.averageScore());
			if (previousRow != null) {
				previousSameModeIdByAssignment.put(row.id(), previousRow.id());
			}
			BigDecimal scoreDelta = averageScore == null || previousAverage == null
					? null
					: averageScore.subtract(previousAverage).setScale(1, RoundingMode.HALF_UP);
			boolean aiDraftAverage = row.gradedCount() > 0 && row.approvedOrSentCount() < row.gradedCount();
			trendArray[index] = new AssignmentTrendItem(
					row.id(),
					row.title(),
					row.mode(),
					row.assignedAt(),
					Math.toIntExact(row.gradedCount()),
					averageScore,
					aiDraftAverage,
					scoreDelta);
			if (averageScore != null) {
				lastScoredAssignmentByMode.put(row.mode(), row);
			}
		}
		List<AssignmentTrendItem> assignments = List.of(trendArray);

		List<BigDecimal> scoredAverages = assignments.stream()
				.map(AssignmentTrendItem::averageScore)
				.filter(Objects::nonNull)
				.toList();
		BigDecimal classAverageScore = scoredAverages.isEmpty()
				? null
				: scoredAverages.stream()
						.reduce(BigDecimal.ZERO, BigDecimal::add)
						.divide(BigDecimal.valueOf(scoredAverages.size()), 1, RoundingMode.HALF_UP);
		int publishedAssignmentCount = (int) rawAssignments.stream()
				.filter(row -> row.sentCount() > 0)
				.count();

		ClassroomInfo classroomInfo = new ClassroomInfo(
				classroom.id(),
				TeacherDashboardService.extractCode(classroom.rawName(), classroom.id()),
				TeacherDashboardService.extractDisplayName(classroom.rawName()),
				Math.toIntExact(classroom.studentCount()));

		AssignmentScoreRow selectedRow;
		if (assignmentId != null) {
			selectedRow = rawAssignments.stream()
					.filter(row -> row.id() == assignmentId)
					.findFirst()
					.orElse(null);
			if (selectedRow == null) {
				return Optional.empty();
			}
		} else {
			selectedRow = rawAssignments.stream()
					.filter(row -> row.gradedCount() > 0)
					.findFirst()
					.orElseGet(() -> rawAssignments.isEmpty() ? null : rawAssignments.getFirst());
		}

		if (selectedRow == null) {
			return Optional.of(new TeacherClassProgressResponse(
					classroomInfo,
					new Kpis(classAverageScore, 0, publishedAssignmentCount),
					assignments,
					null,
					List.of()));
		}

		List<StudentAttemptRow> rosterRows = repository.findRosterAttemptsForAssignment(classId, selectedRow.id());
		List<TopicPracticeRow> practiceRows = repository.findSelfPracticeStatsByAssignment(selectedRow.id());
		Map<Long, PracticeSummary> practiceByStudent = new HashMap<>();
		for (TopicPracticeRow row : practiceRows) {
			PracticeSummary summary = practiceByStudent.computeIfAbsent(row.studentId(), id -> new PracticeSummary());
			summary.totalAttempts += row.totalAttempts();
			summary.correctAttempts += row.correctAttempts();
			summary.correctByTopic.merge(normalizeTopic(row.topicLabel()), row.correctAttempts(), Long::sum);
		}

		Map<Long, BigDecimal> previousEffectiveScores = new HashMap<>();
		Long previousAssignmentId = previousSameModeIdByAssignment.get(selectedRow.id());
		if (previousAssignmentId != null) {
			for (var row : repository.findEffectiveScoresForAssignment(previousAssignmentId)) {
				if (row.effectiveScore() != null) {
					previousEffectiveScores.put(row.studentId(), row.effectiveScore());
				}
			}
		}

		List<StudentProgressItem> allStudents = new ArrayList<>();
		for (StudentAttemptRow row : rosterRows) {
			allStudents.add(toStudentProgressItem(
					row, selectedRow.mode(), previousEffectiveScores, practiceByStudent.get(row.studentId())));
		}

		int strugglingCount = (int) allStudents.stream()
				.filter(StudentProgressItem::needsSupport)
				.count();
		List<StudentProgressItem> filteredStudents = FILTER_STRUGGLING.equals(filter)
				? allStudents.stream().filter(StudentProgressItem::needsSupport).toList()
				: allStudents;
		List<StudentProgressItem> sortedStudents = new ArrayList<>(filteredStudents);
		if (SORT_SCORE_ASC.equals(sort)) {
			sortedStudents.sort(SCORE_ASC);
		} else if (SORT_WEAK_TOPICS_DESC.equals(sort)) {
			sortedStudents.sort(WEAK_TOPICS_DESC);
		}

		SelectedAssignment selectedAssignment = new SelectedAssignment(
				selectedRow.id(),
				selectedRow.title(),
				selectedRow.mode(),
				Math.toIntExact(classroom.studentCount()),
				strugglingCount);

		return Optional.of(new TeacherClassProgressResponse(
				classroomInfo,
				new Kpis(classAverageScore, strugglingCount, publishedAssignmentCount),
				assignments,
				selectedAssignment,
				sortedStudents));
	}

	private StudentProgressItem toStudentProgressItem(
			StudentAttemptRow row,
			String assignmentMode,
			Map<Long, BigDecimal> previousEffectiveScores,
			PracticeSummary practice) {
		AttemptResultEntity result = row.result();
		BigDecimal totalScore = result == null ? null : scaleScore(effectiveScore(result));
		BigDecimal scoreDelta = null;
		if (totalScore != null) {
			BigDecimal previousScore = previousEffectiveScores.get(row.studentId());
			if (previousScore != null) {
				scoreDelta = totalScore.subtract(scaleScore(previousScore)).setScale(1, RoundingMode.HALF_UP);
			}
		}

		AutomaticResult automatic = result != null && "ready".equals(result.getGradingStatus())
				? automaticResultView.read(result)
				: null;
		List<ComponentScore> componentScores = new ArrayList<>();
		List<String> weakTopics = new ArrayList<>();
		if (automatic != null && automatic.details() != null) {
			var details = automatic.details();
			if (details.sections() != null) {
				for (var section : details.sections()) {
					int total = section.correct() + section.incorrect() + section.blank() + section.review();
					componentScores.add(new ComponentScore(section.label(), section.correct(), total));
				}
			}
			if (details.topics() != null) {
				for (var topic : details.topics()) {
					if (topic.incorrect() + topic.blank() > 0) {
						weakTopics.add(topic.label());
					}
				}
			}
		}

		PracticeSummary practiceSummary = practice == null ? new PracticeSummary() : practice;
		int weakTopicCount = weakTopics.size();
		int completedWeakTopicCount = 0;
		for (String weakTopic : weakTopics) {
			if (practiceSummary.correctByTopic.getOrDefault(normalizeTopic(weakTopic), 0L) > 0) {
				completedWeakTopicCount++;
			}
		}

		boolean isSubmitted = "submitted".equals(row.attemptStatus()) || "timed_out".equals(row.attemptStatus());
		boolean isExam = "exam".equals(assignmentMode);
		boolean resultAvailable = isSubmitted && result != null && (isExam
				? "sent".equals(result.getReviewStatus())
				: "ready".equals(result.getGradingStatus()) || "sent".equals(result.getReviewStatus()));
		String viewedStatus = !resultAvailable
				? "not_available"
				: result.getResultsViewedAt() != null ? "viewed" : "not_yet";
		Instant resultsViewedAt = result == null ? null : result.getResultsViewedAt();

		boolean needsSupport = (totalScore != null && totalScore.compareTo(SUPPORT_SCORE_THRESHOLD) < 0)
				|| (weakTopicCount - completedWeakTopicCount >= 2);

		return new StudentProgressItem(
				row.studentId(),
				row.studentName(),
				formatStudentCode(row.studentId()),
				row.attemptId() == null ? "not_submitted" : row.attemptStatus(),
				totalScore,
				scoreDelta,
				List.copyOf(componentScores),
				viewedStatus,
				resultsViewedAt,
				List.copyOf(weakTopics),
				weakTopicCount,
				completedWeakTopicCount,
				Math.toIntExact(practiceSummary.correctAttempts),
				Math.toIntExact(practiceSummary.totalAttempts),
				needsSupport);
	}

	private static String normalizeFilter(String rawFilter) {
		String normalized = rawFilter == null || rawFilter.isBlank() ? FILTER_ALL : rawFilter.trim();
		if (!VALID_FILTERS.contains(normalized)) {
			throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Invalid progress filter.");
		}
		return normalized;
	}

	private static String normalizeSort(String rawSort) {
		String normalized = rawSort == null || rawSort.isBlank() ? SORT_DEFAULT : rawSort.trim();
		if (!VALID_SORTS.contains(normalized)) {
			throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Invalid progress sort.");
		}
		return normalized;
	}

	private static String normalizeTopic(String topicLabel) {
		if (topicLabel == null) {
			return "";
		}
		return topicLabel.trim().replaceAll("\\s+", " ").toLowerCase(Locale.ROOT);
	}

	private static BigDecimal effectiveScore(AttemptResultEntity result) {
		if (result.getTeacherScore() != null) {
			return result.getTeacherScore();
		}
		if (result.getScore() != null) {
			return result.getScore();
		}
		return result.getAiDraftScore();
	}

	private static BigDecimal scaleScore(BigDecimal score) {
		return score == null ? null : score.setScale(1, RoundingMode.HALF_UP);
	}

	private static BigDecimal scaleScore(Double score) {
		return score == null ? null : BigDecimal.valueOf(score).setScale(1, RoundingMode.HALF_UP);
	}

	private static String formatStudentCode(long studentId) {
		return "HV-" + String.format("%03d", studentId);
	}

	private static final class PracticeSummary {
		private long totalAttempts;
		private long correctAttempts;
		private final Map<String, Long> correctByTopic = new HashMap<>();
	}
}
