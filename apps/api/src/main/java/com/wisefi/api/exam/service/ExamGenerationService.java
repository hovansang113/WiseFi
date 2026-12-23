package com.wisefi.api.exam.service;

import com.wisefi.api.exam.dto.ExamContent;
import com.wisefi.api.exam.dto.request.GenerateExamRequest;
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
		var document = file == null ? null : extractor.extract(file);
		var input = new ExamPrompt(request.level(), request.focus(), request.questionCount(), prompt,
				document == null ? "" : document.text());
		ExamContent content = client.generate(mapper.writeValueAsString(input));
		if (content == null || !validator.validate(content).isEmpty()
				|| content.questions().size() != request.questionCount()) {
			throw new ResponseStatusException(HttpStatus.BAD_GATEWAY,
					"AI trả về câu hỏi hoặc đáp án chưa hợp lệ. Hãy thử tạo đề lại.");
		}
		return new GeneratedExamResponse(content, prompt, document == null ? "" : document.name());
	}
}
