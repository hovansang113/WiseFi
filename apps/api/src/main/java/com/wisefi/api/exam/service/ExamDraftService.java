package com.wisefi.api.exam.service;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import com.fasterxml.jackson.annotation.JsonInclude;
import com.wisefi.api.exam.dto.ExamContent;
import com.wisefi.api.exam.dto.ExamContent.QuestionType;
import com.wisefi.api.exam.dto.ExamLayout;
import com.wisefi.api.exam.dto.request.SaveExamDraftRequest;
import com.wisefi.api.exam.dto.response.ExamVersionResponse;
import com.wisefi.api.exam.dto.response.ListeningAudioInfo;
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

	@JsonInclude(JsonInclude.Include.NON_NULL)
	private record StoredQuestion(String id, String prompt, String topic, BigDecimal points, Map<String, String> options,
			QuestionType type, String hint) {}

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
		return response(createVersion(teacherId, request));
	}

	@Transactional
	public ExamVersionResponse createWithListening(long teacherId, SaveExamDraftRequest request,
			ExamListeningAudioService.Upload upload, int maxPlays) {
		var version = createVersion(teacherId, request);
		versions.updateListeningAudio(version.getId(), upload.fileName(), upload.contentType(), upload.bytes(), maxPlays);
		return response(version, new ListeningAudioInfo(upload.fileName(), maxPlays));
	}

	private ExamVersionEntity createVersion(long teacherId, SaveExamDraftRequest request) {
		var exam = exams.save(new ExamEntity(teacherId));
		var version = new ExamVersionEntity(exam.getId());
		write(version, request);
		return versions.save(version);
	}

	@Transactional
	public ExamVersionResponse update(long teacherId, long versionId, SaveExamDraftRequest request) {
		var version = versions.lockOwned(teacherId, versionId).orElseThrow(ExamDraftService::notFound);
		if (version.getApprovedAt() != null) {
			throw new ResponseStatusException(HttpStatus.CONFLICT, "Đề đã duyệt không thể chỉnh sửa.");
		}
		if (version.getListeningMaxPlays() != null && !hasListening(request.content().layout())) {
			versions.clearListeningAudio(versionId);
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
		if (!validator.validate(saved.content()).isEmpty() || !ExamTemplate.matches(saved.content())) {
			throw new ResponseStatusException(HttpStatus.UNPROCESSABLE_CONTENT,
					"Hãy lưu bản nháp có đầy đủ câu hỏi và đáp án trước khi duyệt.");
		}
		if (hasListening(saved.content().layout()) && saved.listeningAudio() == null) {
			throw new ResponseStatusException(HttpStatus.UNPROCESSABLE_CONTENT, "Hãy tải tệp nghe lên trước khi duyệt đề.");
		}
		version.approve(teacherId, Instant.now());
		return response(version);
	}

	private void write(ExamVersionEntity version, SaveExamDraftRequest request) {
		var content = request.content();
		if (!ExamTemplate.matches(content)) {
			throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Nội dung, thứ tự câu hoặc điểm không khớp mẫu đề.");
		}
		var questions = new ArrayList<StoredQuestion>();
		var answers = new LinkedHashMap<String, String>();
		var explanations = new LinkedHashMap<String, String>();
		for (var question : content.questions()) {
			String id = "q" + (questions.size() + 1);
			var options = new LinkedHashMap<String, String>();
			var labels = question.typeOrDefault().choiceLabels();
			for (int index = 0; index < labels.size(); index++) {
				options.put(labels.get(index), question.options().get(index).strip());
			}
			var points = question.points() == null ? BigDecimal.ONE : question.points();
			questions.add(new StoredQuestion(id, question.prompt().strip(), question.topic().strip(), points, options,
					question.type(), question.hint()));
			answers.put(id, labels.isEmpty() ? question.answerText().strip() : labels.get(question.correctOption()));
			if (question.explanation() != null && !question.explanation().isBlank()) {
				explanations.put(id, question.explanation().strip());
			}
		}
		String fileName = DocumentTextExtractor.safeFileName(request.sourceName());
		var sourceRefs = fileName.isEmpty() ? List.of() : List.of(Map.of("filename", fileName));
		version.edit(content.title().strip(), content.instructions().strip(),
				Optional.ofNullable(request.prompt()).orElse("").strip(), mapper.writeValueAsString(sourceRefs),
				mapper.writeValueAsString(questions), mapper.writeValueAsString(answers),
				content.layout() == null ? null : mapper.writeValueAsString(content.layout()),
				explanations.isEmpty() ? null : mapper.writeValueAsString(explanations));
	}

	private ExamVersionResponse response(ExamVersionEntity version) {
		var listeningAudio = version.getListeningMaxPlays() == null ? null
				: new ListeningAudioInfo(version.getListeningFileName(), version.getListeningMaxPlays());
		return response(version, listeningAudio);
	}

	private ExamVersionResponse response(ExamVersionEntity version, ListeningAudioInfo listeningAudio) {
		var answers = mapper.readTree(version.getAnswerKey());
		var explanations = version.getAnswerExplanations() == null ? mapper.createObjectNode()
				: mapper.readTree(version.getAnswerExplanations());
		var layout = version.getExamLayout() == null ? null : mapper.readValue(version.getExamLayout(), ExamLayout.class);
		List<StoredQuestion> stored = mapper.readValue(version.getQuestions(), STORED_QUESTIONS);
		var questions = stored.stream().map(question -> {
			var labels = question.type() == null ? question.options().keySet().stream().sorted().toList()
					: question.type().choiceLabels();
			String answer = answers.path(question.id()).asString("");
			int correct = labels.indexOf(answer);
			return new ExamContent.Question(question.prompt(), question.topic(),
					labels.stream().map(question.options()::get).toList(), correct < 0 ? null : correct,
					question.type(), question.type() == null ? null : question.points(),
					labels.isEmpty() ? answer : null, explanations.path(question.id()).asString(null), question.hint());
		}).toList();
		var source = mapper.readTree(version.getSourceRefs()).path(0);
		String sourceName = source.isString() ? source.asString() : source.path("filename").asString("");
		return new ExamVersionResponse(version.getId(),
				new ExamContent(version.getTitle(), version.getInstructions(), questions, layout),
				version.getAuthoringPrompt(), sourceName, version.getApprovedAt(),
				hasListening(layout) ? listeningAudio : null);
	}

	private static boolean hasListening(ExamLayout layout) {
		return layout != null && layout.format() == ExamLayout.Format.EXAM;
	}

	private static ResponseStatusException notFound() {
		return new ResponseStatusException(HttpStatus.NOT_FOUND, "Không tìm thấy đề thi.");
	}
}
