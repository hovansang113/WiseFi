package com.wisefi.api.submission.service;

import java.io.ByteArrayInputStream;
import java.time.Instant;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

import com.wisefi.api.assignment.repository.AssignmentRepository;
import com.wisefi.api.attempt.entity.AttemptEntity;
import com.wisefi.api.attempt.repository.AttemptRepository;
import com.wisefi.api.exam.repository.ExamVersionRepository;
import com.wisefi.api.grading.service.AutomaticGradingService;
import com.wisefi.api.pre_exam.service.StudentPreExamService;
import com.wisefi.api.pre_exam.service.StudentPreExamService.WordRange;
import com.wisefi.api.submission.dto.response.AdditionalTextSubmissionResponse;
import com.wisefi.api.submission.dto.response.AdditionalTextSubmissionResponse.Item;
import com.wisefi.api.submission.dto.response.AdditionalTextSubmissionResponse.Student;
import com.wisefi.api.submission.repository.TeacherSubmissionRepository;
import org.apache.poi.xwpf.extractor.XWPFWordExtractor;
import org.apache.poi.xwpf.usermodel.XWPFDocument;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

@Service
public class AdditionalTextSubmissionService {
	private final TeacherSubmissionRepository ownership;
	private final AssignmentRepository assignments;
	private final ExamVersionRepository versions;
	private final AttemptRepository attempts;
	private final AutomaticGradingService grading;
	private final JdbcTemplate jdbc;
	private final ObjectMapper mapper;

	public AdditionalTextSubmissionService(TeacherSubmissionRepository ownership, AssignmentRepository assignments,
			ExamVersionRepository versions, AttemptRepository attempts, AutomaticGradingService grading,
			JdbcTemplate jdbc, ObjectMapper mapper) {
		this.ownership = ownership;
		this.assignments = assignments;
		this.versions = versions;
		this.attempts = attempts;
		this.grading = grading;
		this.jdbc = jdbc;
		this.mapper = mapper;
	}

	@Transactional(readOnly = true)
	public List<Student> roster(long teacherId, long classId, long assignmentId) {
		if (!ownership.ownsAssignment(teacherId, classId, assignmentId)) throw new org.springframework.web.server.ResponseStatusException(org.springframework.http.HttpStatus.NOT_FOUND);
		return jdbc.query("select u.id, u.full_name from classroom_members m join users u on u.id=m.student_id left join attempts a on a.assignment_id=? and a.student_id=u.id where m.classroom_id=? and u.role='student' and u.status='active' and a.id is null order by u.full_name",
			(rs, n) -> new Student(rs.getLong(1), rs.getString(2)), assignmentId, classId);
	}

	@Transactional(readOnly = true)
	public AdditionalTextSubmissionResponse validate(long teacherId, long classId, long assignmentId,
			List<MultipartFile> files, List<Long> studentIds) {
		return inspect(teacherId, classId, assignmentId, files, studentIds, false);
	}

	@Transactional
	public AdditionalTextSubmissionResponse save(long teacherId, long classId, long assignmentId,
			List<MultipartFile> files, List<Long> studentIds) {
		return inspect(teacherId, classId, assignmentId, files, studentIds, true);
	}

	private AdditionalTextSubmissionResponse inspect(long teacherId, long classId, long assignmentId,
			List<MultipartFile> files, List<Long> studentIds, boolean persist) {
		if (!ownership.ownsAssignment(teacherId, classId, assignmentId)) throw new org.springframework.web.server.ResponseStatusException(org.springframework.http.HttpStatus.NOT_FOUND);
		if (files == null || files.isEmpty() || files.size() > 100 || files.stream().mapToLong(MultipartFile::getSize).sum() > 50_000_000L)
			throw new org.springframework.web.server.ResponseStatusException(org.springframework.http.HttpStatus.BAD_REQUEST, "Select up to 100 files with a combined size no greater than 50 MB.");
		var assignment = assignments.findById(assignmentId).orElseThrow();
		if (!"exam".equals(assignment.getMode())) throw new org.springframework.web.server.ResponseStatusException(org.springframework.http.HttpStatus.BAD_REQUEST, "Additional text submissions require an exam assignment.");
		var version = versions.findById(assignment.getExamVersionId()).orElseThrow();
		JsonNode questions = mapper.readTree(version.getQuestions());
		List<JsonNode> essays = new ArrayList<>();
		if (questions.isArray()) {
			for (JsonNode question : questions) {
				if ("ESSAY".equalsIgnoreCase(question.path("type").asString())) essays.add(question);
			}
		}
		JsonNode essay = essays.size() == 1 ? essays.get(0) : null;
		String answerId = essay == null ? "__writing" : essay.path("id").asString();
		WordRange wordLimits = resolveWordLimits(essays, version.getInstructions());
		Integer min = wordLimits.min();
		Integer max = wordLimits.max();
		Map<Long, String> students = jdbc.query("select u.id, u.full_name from classroom_members m join users u on u.id=m.student_id where m.classroom_id=? and u.role='student' and u.status='active'",
			(rs, n) -> Map.entry(rs.getLong(1), rs.getString(2)), classId).stream()
				.collect(java.util.stream.Collectors.toMap(Map.Entry::getKey, Map.Entry::getValue));
		List<Candidate> candidates = new ArrayList<>();
		int fileStudentIndex = 0;
		for (MultipartFile file : files == null ? List.<MultipartFile>of() : files) {
			String name = file.getOriginalFilename() == null ? "upload" : file.getOriginalFilename();
			String extension = name.contains(".") ? name.substring(name.lastIndexOf('.') + 1).toLowerCase(Locale.ROOT) : "";
			try {
				if (file.isEmpty() || file.getSize() > 5_000_000) throw new IllegalArgumentException("File is empty or larger than 5 MB.");
				if ("csv".equals(extension)) {
					List<List<String>> rows = parseCsv(new String(file.getBytes(), java.nio.charset.StandardCharsets.UTF_8));
					if (rows.size() < 2) throw new IllegalArgumentException("CSV needs a header and at least one submission row.");
					List<String> headers = rows.get(0).stream().map(s -> s.trim().toLowerCase(Locale.ROOT)).toList();
					int studentCol = headers.indexOf("studentid"), textCol = headers.indexOf("text");
					if (studentCol < 0 || textCol < 0) throw new IllegalArgumentException("CSV must include studentId and text columns.");
					for (int row = 1; row < rows.size(); row++) {
						List<String> cells = rows.get(row);
						try {
							long studentId = Long.parseLong(cell(cells, studentCol).trim());
							String content = cell(cells, textCol);
							candidates.add(new Candidate(validateItem(name + " row " + (row + 1), studentId, content, students, min, max, assignmentId), content));
						} catch (RuntimeException invalid) { candidates.add(new Candidate(invalidItem(name + " row " + (row + 1), "CSV row must contain a numeric studentId and text."), null)); }
					}
				} else {
					if (!Set.of("txt", "docx").contains(extension)) throw new IllegalArgumentException("Only .txt, .docx, and .csv files are supported.");
					if (studentIds == null || fileStudentIndex >= studentIds.size()) throw new IllegalArgumentException("Choose a student for every text file.");
					String text = "txt".equals(extension) ? new String(file.getBytes(), java.nio.charset.StandardCharsets.UTF_8) : extractDocx(file.getBytes());
					candidates.add(new Candidate(validateItem(name, studentIds.get(fileStudentIndex++), text, students, min, max, assignmentId), text));
				}
			} catch (Exception failure) {
				candidates.add(new Candidate(invalidItem(name, failure.getMessage() == null ? "Could not read this file." : failure.getMessage()), null));
			}
		}
		Set<Long> mapped = new HashSet<>();
		for (int i = 0; i < candidates.size(); i++) {
			Item item = candidates.get(i).item();
			if (item.valid() && !mapped.add(item.studentId())) candidates.set(i, new Candidate(invalidItem(item.source(), "A student can only appear once in this batch."), candidates.get(i).text()));
		}
		int accepted = 0;
		if (persist) {
			for (int i = 0; i < candidates.size(); i++) {
				Item item = candidates.get(i).item();
				if (!item.valid()) continue;
				String content = candidates.get(i).text();
				if (attempts.findByAssignmentIdAndStudentId(assignmentId, item.studentId()).isPresent()) {
					candidates.set(i, new Candidate(invalidItem(item.source(), "This student already has a submission for this task."), content)); continue;
				}
				var answers = mapper.createObjectNode();
				answers.put(answerId, content);
				Instant now = Instant.now();
				var attempt = attempts.saveAndFlush(AttemptEntity.importedSubmission(assignmentId, classId, item.studentId(), mapper.writeValueAsString(answers), now));
				grading.gradeFinalizedAttempt(attempt);
				candidates.set(i, new Candidate(new Item(item.source(), item.studentId(), item.studentName(), item.wordCount(), item.minWords(), item.maxWords(), true, null, attempt.getId()), content));
				accepted++;
			}
		}
		return new AdditionalTextSubmissionResponse(candidates.stream().map(Candidate::item).toList(), accepted);
	}

	private Item validateItem(String source, long studentId, String rawText, Map<Long, String> students,
			Integer min, Integer max, long assignmentId) {
		String text = rawText == null ? "" : rawText.trim();
		String studentName = students.get(studentId);
		int count = text.isEmpty() ? 0 : text.split("\\s+").length;
		String error = studentName == null ? "Student is not an active member of this class."
				: attempts.findByAssignmentIdAndStudentId(assignmentId, studentId).isPresent() ? "This student already has a submission for this task."
				: text.isEmpty() ? "Submission text is empty."
				: min != null && max != null && min > max ? "The configured writing word-count limits conflict. Update the exam instructions or Essay limits."
				: min != null && count < min ? "Submission is below the minimum word count (" + min + ")."
				: max != null && count > max ? "Submission exceeds the maximum word count (" + max + ")." : null;
		return new Item(source, studentId, studentName, count, min, max, error == null, error, null);
	}

	private static WordRange resolveWordLimits(List<JsonNode> essays, String instructions) {
		Integer min = null;
		Integer max = null;
		for (JsonNode essay : essays) {
			Integer essayMin = positiveInt(essay.path("minWords"));
			Integer essayMax = positiveInt(essay.path("maxWords"));
			WordRange promptLimits = StudentPreExamService.parseEssayWordLimitsFromPrompt(essay.path("prompt").asString(""));
			if (essayMin == null && promptLimits != null) essayMin = promptLimits.min();
			if (essayMax == null && promptLimits != null) essayMax = promptLimits.max();
			min = stricterMinimum(min, essayMin);
			max = stricterMaximum(max, essayMax);
		}
		WordRange instructionLimits = StudentPreExamService.parseEssayWordLimitsFromPrompt(instructions);
		if (instructionLimits != null) {
			min = stricterMinimum(min, instructionLimits.min());
			max = stricterMaximum(max, instructionLimits.max());
		}
		return new WordRange(min, max);
	}

	private static Integer stricterMinimum(Integer current, Integer candidate) {
		if (candidate == null) return current;
		return current == null ? candidate : Math.max(current, candidate);
	}

	private static Integer stricterMaximum(Integer current, Integer candidate) {
		if (candidate == null) return current;
		return current == null ? candidate : Math.min(current, candidate);
	}

	private static Item invalidItem(String source, String error) { return new Item(source, null, null, null, null, null, false, error, null); }
	private static Integer positiveInt(JsonNode value) { return value.isIntegralNumber() && value.intValue() > 0 ? value.intValue() : null; }
	private record Candidate(Item item, String text) {}
	private static String cell(List<String> cells, int index) { return index < cells.size() ? cells.get(index) : ""; }
	private static String extractDocx(byte[] bytes) throws Exception {
		try (var document = new XWPFDocument(new ByteArrayInputStream(bytes)); var extractor = new XWPFWordExtractor(document)) { return extractor.getText(); }
	}
	private static List<List<String>> parseCsv(String csv) {
		List<List<String>> rows = new ArrayList<>();
		List<String> row = new ArrayList<>();
		StringBuilder value = new StringBuilder();
		boolean quoted = false;
		boolean closedQuote = false;
		for (int i = 0; i < csv.length(); i++) {
			char ch = csv.charAt(i);
			if (quoted) {
				if (ch == '"' && i + 1 < csv.length() && csv.charAt(i + 1) == '"') { value.append('"'); i++; }
				else if (ch == '"') { quoted = false; closedQuote = true; }
				else value.append(ch);
				continue;
			}
			if (ch == '"') {
				if (value.length() != 0 || closedQuote) throw new IllegalArgumentException("CSV contains a malformed quoted field.");
				quoted = true;
			} else if (ch == ',') {
				row.add(value.toString()); value.setLength(0); closedQuote = false;
			} else if (ch == '\n' || ch == '\r') {
				if (ch == '\r' && i + 1 < csv.length() && csv.charAt(i + 1) == '\n') i++;
				row.add(value.toString()); value.setLength(0); closedQuote = false;
				if (row.stream().anyMatch(s -> !s.isBlank())) rows.add(row);
				row = new ArrayList<>();
			} else {
				if (closedQuote && !Character.isWhitespace(ch)) throw new IllegalArgumentException("CSV contains text after a closing quote.");
				value.append(ch);
			}
		}
		if (quoted) throw new IllegalArgumentException("CSV has an unclosed quoted field.");
		row.add(value.toString());
		if (row.stream().anyMatch(s -> !s.isBlank())) rows.add(row);
		return rows;
	}
}
