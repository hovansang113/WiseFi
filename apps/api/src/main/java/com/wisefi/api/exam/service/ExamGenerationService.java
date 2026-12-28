package com.wisefi.api.exam.service;

import java.util.List;

import com.wisefi.api.exam.dto.ExamContent;
import com.wisefi.api.exam.dto.ExamLayout.Format;
import com.wisefi.api.exam.dto.request.GenerateExamRequest;
import com.wisefi.api.exam.dto.request.GenerateExamRequest.TemplateOptions;
import com.wisefi.api.exam.dto.response.GeneratedExamResponse;
import com.wisefi.api.exam.integration.document.DocumentTextExtractor;
import com.wisefi.api.exam.integration.openrouter.OpenRouterExamClient;
import jakarta.validation.Validator;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.server.ResponseStatusException;
import tools.jackson.databind.ObjectMapper;

@Service
public class ExamGenerationService {
	private record ExamPrompt(GenerateExamRequest.Level cefrLevel, GenerateExamRequest.Focus focus,
			int questionCount, String teacherRequest, String referenceText) {}
	private record TemplatePrompt(Format format, GenerateExamRequest.Level cefrLevel, GenerateExamRequest.Focus focus,
			Integer essayWordCount, List<ExamTemplate.Group> groups, String teacherRequest, String referenceText) {}

	private final OpenRouterExamClient client;
	private final DocumentTextExtractor extractor;
	private final Validator validator;
	private final ObjectMapper mapper;

	public ExamGenerationService(OpenRouterExamClient client, DocumentTextExtractor extractor,
			Validator validator, ObjectMapper mapper) {
		this.client = client;
		this.extractor = extractor;
		this.validator = validator;
		this.mapper = mapper;
	}

	public GeneratedExamResponse generate(GenerateExamRequest request, MultipartFile file) {
		String prompt = request.prompt() == null ? "" : request.prompt().strip();
		if (prompt.isEmpty() && file == null) {
			throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Hãy nhập yêu cầu hoặc tải lên một tài liệu.");
		}
		if (request.format() != Format.EXAM && request.templateOptions() != null
				&& request.templateOptions().writingCriteria() != null && !request.templateOptions().writingCriteria().isEmpty()) {
			throw invalidInput("Tiêu chí chấm bài viết chỉ áp dụng cho mẫu đề thi có câu tự luận.");
		}
		var document = file == null ? null : extractor.extract(file);
		String referenceText = document == null ? "" : document.text();
		ExamContent content = request.format() == null ? generateLegacy(request, prompt, referenceText)
				: generateTemplate(request, prompt, referenceText);
		return new GeneratedExamResponse(content, prompt, document == null ? "" : document.name());
	}

	private ExamContent generateLegacy(GenerateExamRequest request, String prompt, String referenceText) {
		if (request.focus() == null || request.questionCount() == null || request.questionCount() > ExamContent.MAX_QUESTIONS) {
			throw invalidInput("Hãy chọn kỹ năng và số câu từ 1 đến 20.");
		}
		var input = new ExamPrompt(request.level(), request.focus(), request.questionCount(), prompt, referenceText);
		ExamContent content = client.generate(mapper.writeValueAsString(input));
		if (content == null || !validator.validate(content).isEmpty()
				|| content.layout() != null || !ExamTemplate.matches(content)
				|| content.questions().size() != request.questionCount()) {
			throw invalidOutput();
		}
		return content;
	}

	private ExamContent generateTemplate(GenerateExamRequest request, String prompt, String referenceText) {
		boolean exam = request.format() == Format.EXAM;
		int count = request.questionCount() == null ? (exam ? ExamContent.EXAM_QUESTION_COUNT : 3) : request.questionCount();
		if (exam && count != ExamContent.EXAM_QUESTION_COUNT) {
			throw invalidInput("Mẫu đề thi có đúng 41 câu.");
		}
		if (!exam && (count < 3 || count > ExamContent.MAX_QUESTIONS)) {
			throw invalidInput("Mẫu ôn tập cần từ 3 đến 20 câu để có đủ ba nhóm bài tập.");
		}
		var options = request.templateOptions() == null
				? new TemplateOptions(null, null, null, null, null, null) : request.templateOptions();
		if (exam && options.durationMinutes() != null && options.durationMinutes() != 60) {
			throw invalidInput("Thời gian của mẫu đề thi là 60 phút.");
		}
		Integer wordCount = exam ? (options.essayWordCount() == null ? Integer.valueOf(100) : options.essayWordCount()) : null;
		var groups = ExamTemplate.groups(request.format(), count);
		var focus = request.focus() == null || exam ? GenerateExamRequest.Focus.MIXED : request.focus();
		var input = new TemplatePrompt(request.format(), request.level(), focus, wordCount, groups, prompt, referenceText);
		var output = client.generateTemplate(mapper.writeValueAsString(input));
		ExamContent content;
		try {
			content = ExamTemplate.assemble(request.format(), options.header(request.level(), request.format()),
					wordCount, groups, output, options.writingCriteria());
		} catch (IllegalArgumentException exception) {
			throw invalidOutput();
		}
		if (!validator.validate(content).isEmpty() || !ExamTemplate.matches(content)) {
			throw invalidOutput();
		}
		return content;
	}

	private static ResponseStatusException invalidInput(String message) {
		return new ResponseStatusException(HttpStatus.BAD_REQUEST, message);
	}

	private static ResponseStatusException invalidOutput() {
		return new ResponseStatusException(HttpStatus.BAD_GATEWAY,
				"AI trả về nội dung chưa khớp mẫu đề hoặc có đáp án chưa hợp lệ. Hãy thử tạo lại.");
	}
}
