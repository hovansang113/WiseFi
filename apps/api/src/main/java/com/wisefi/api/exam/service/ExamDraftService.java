package com.wisefi.api.exam.service;

import java.time.Instant;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import com.wisefi.api.exam.dto.ExamContent;
import com.wisefi.api.exam.dto.request.SaveExamDraftRequest;
import com.wisefi.api.exam.dto.response.ExamVersionResponse;
import com.wisefi.api.exam.entity.ExamEntity;
import com.wisefi.api.exam.entity.ExamVersionEntity;
import com.wisefi.api.exam.integration.document.DocumentTextExtractor;
import com.wisefi.api.exam.repository.ExamRepository;
import com.wisefi.api.exam.repository.ExamVersionRepository;
import jakarta.validation.Validator;
import org.springframework.data.domain.PageRequest;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;
import tools.jackson.core.type.TypeReference;
import tools.jackson.databind.ObjectMapper;

@Service
public class ExamDraftService {
	public static final int PAGE_SIZE = 20;
	private static final TypeReference<List<StoredQuestion>> STORED_QUESTIONS = new TypeReference<>() {};

	private record StoredQuestion(String id, String prompt, String topic, int points, Map<String, String> options) {}

	private final ExamRepository exams;
	private final ExamVersionRepository versions;
	private final ObjectMapper mapper;
	private final Validator validator;

	public ExamDraftService(ExamRepository exams, ExamVersionRepository versions, ObjectMapper mapper,
			Validator validator) {
		this.exams = exams;
		this.versions = versions;
		this.mapper = mapper;
		this.validator = validator;
	}

	@Transactional(readOnly = true)
	public List<ExamVersionResponse.Summary> list(long teacherId, int page) {
		return versions.findOwnedSummaries(teacherId, PageRequest.of(page, PAGE_SIZE)).stream()
				.map(row -> new ExamVersionResponse.Summary(row.getVersionId(), row.getTitle(), row.getApprovedAt()))
				.toList();
	}

	@Transactional(readOnly = true)
	public ExamVersionResponse get(long teacherId, long versionId) {
		return response(versions.findOwned(teacherId, versionId).orElseThrow(ExamDraftService::notFound));
	}

	@Transactional
	public ExamVersionResponse create(long teacherId, SaveExamDraftRequest request) {
		var exam = exams.save(new ExamEntity(teacherId));
		var version = new ExamVersionEntity(exam.getId());
		write(version, request);
		return response(versions.save(version));
	}

	@Transactional
	public ExamVersionResponse update(long teacherId, long versionId, SaveExamDraftRequest request) {
		var version = versions.lockOwned(teacherId, versionId).orElseThrow(ExamDraftService::notFound);
		if (version.getApprovedAt() != null) {
			throw new ResponseStatusException(HttpStatus.CONFLICT, "Đề đã duyệt không thể chỉnh sửa.");
		}
		write(version, request);
		return response(version);
	}

	@Transactional
	public ExamVersionResponse approve(long teacherId, long versionId) {
		var version = versions.lockOwned(teacherId, versionId).orElseThrow(ExamDraftService::notFound);
		var saved = response(version);
		if (version.getApprovedAt() != null) {
			return saved;
		}
		if (!validator.validate(saved.content()).isEmpty()) {
			throw new ResponseStatusException(HttpStatus.UNPROCESSABLE_CONTENT,
					"Hãy lưu bản nháp có đầy đủ câu hỏi và đáp án trước khi duyệt.");
		}
		version.approve(teacherId, Instant.now());
		return response(version);
	}

	private void write(ExamVersionEntity version, SaveExamDraftRequest request) {
		var content = request.content();
		var questions = new ArrayList<StoredQuestion>();
		var answers = new LinkedHashMap<String, String>();
		for (var question : content.questions()) {
			String id = "q" + (questions.size() + 1);
			var options = new LinkedHashMap<String, String>();
			for (int index = 0; index < ExamContent.OPTION_LABELS.size(); index++) {
				options.put(ExamContent.OPTION_LABELS.get(index), question.options().get(index).strip());
			}
			questions.add(new StoredQuestion(id, question.prompt().strip(), question.topic().strip(), 1, options));
			answers.put(id, ExamContent.OPTION_LABELS.get(question.correctOption()));
		}
		String fileName = DocumentTextExtractor.safeFileName(request.sourceName());
		var sourceRefs = fileName.isEmpty() ? List.of() : List.of(Map.of("filename", fileName));
		version.edit(content.title().strip(), content.instructions().strip(),
				Optional.ofNullable(request.prompt()).orElse("").strip(), mapper.writeValueAsString(sourceRefs),
				mapper.writeValueAsString(questions), mapper.writeValueAsString(answers));
	}

	private ExamVersionResponse response(ExamVersionEntity version) {
		var answers = mapper.readTree(version.getAnswerKey());
		List<StoredQuestion> stored = mapper.readValue(version.getQuestions(), STORED_QUESTIONS);
		var questions = stored.stream().map(question -> {
			var labels = new ArrayList<>(question.options().keySet());
			labels.sort(String::compareTo);
			int correct = labels.indexOf(answers.path(question.id()).asString(""));
			return new ExamContent.Question(question.prompt(), question.topic(),
					labels.stream().map(question.options()::get).toList(), correct < 0 ? null : correct);
		}).toList();
		var source = mapper.readTree(version.getSourceRefs()).path(0);
		String sourceName = source.isString() ? source.asString() : source.path("filename").asString("");
		return new ExamVersionResponse(version.getId(),
				new ExamContent(version.getTitle(), version.getInstructions(), questions),
				version.getAuthoringPrompt(), sourceName, version.getApprovedAt());
	}

	private static ResponseStatusException notFound() {
		return new ResponseStatusException(HttpStatus.NOT_FOUND, "Không tìm thấy đề thi.");
	}
}
