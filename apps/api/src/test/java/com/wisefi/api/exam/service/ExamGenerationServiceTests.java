package com.wisefi.api.exam.service;

import java.io.ByteArrayOutputStream;
import java.util.List;

import com.wisefi.api.exam.dto.ExamContent;
import com.wisefi.api.exam.dto.request.GenerateExamRequest;
import com.wisefi.api.exam.integration.document.DocumentTextExtractor;
import com.wisefi.api.exam.integration.openrouter.OpenRouterExamClient;
import jakarta.validation.Validation;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.pdmodel.PDPage;
import org.apache.pdfbox.pdmodel.PDPageContentStream;
import org.apache.pdfbox.pdmodel.font.PDType1Font;
import org.apache.pdfbox.pdmodel.font.Standard14Fonts;
import org.apache.poi.xwpf.usermodel.XWPFDocument;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.web.server.ResponseStatusException;
import tools.jackson.databind.json.JsonMapper;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

class ExamGenerationServiceTests {
	private final OpenRouterExamClient client = mock(OpenRouterExamClient.class);

	@Test
	void sendsCefrSkillAndWordTextWithAnOptionalTeacherPrompt() throws Exception {
		var buffer = new ByteArrayOutputStream();
		try (var doc = new XWPFDocument()) {
			doc.createParagraph().createRun().setText("The library opens at seven.");
			doc.write(buffer);
		}
		var attachment = new MockMultipartFile("file", "lesson.docx", null, buffer.toByteArray());
		when(client.generate(anyString())).thenAnswer(call -> {
			var input = JsonMapper.builder().build().readTree(call.getArgument(0, String.class));
			assertThat(input.path("cefrLevel").asString()).isEqualTo("A2");
			assertThat(input.path("focus").asString()).isEqualTo("READING");
			assertThat(input.path("teacherRequest").asString()).isEmpty();
			assertThat(input.path("referenceText").asString()).contains("The library opens at seven.");
			return content("At seven", "At six", "At five", "At eight");
		});
		try (var factory = Validation.buildDefaultValidatorFactory()) {
			var service = new ExamGenerationService(client, new DocumentTextExtractor(), factory.getValidator(),
					JsonMapper.builder().build());
			var result = service.generate(request(null), attachment);
			assertThat(result.sourceName()).isEqualTo("lesson.docx");
			assertThat(result.content().questions()).hasSize(1);
		}
	}

	@Test
	void extractsPdfTextAndRejectsPdfWithNoText() throws Exception {
		var extractor = new DocumentTextExtractor();
		assertThat(extractor.extract(pdf("The library opens at seven.")).text())
				.isEqualTo("The library opens at seven.");
		assertThatThrownBy(() -> extractor.extract(pdf(null)))
				.isInstanceOfSatisfying(ResponseStatusException.class,
						error -> assertThat(error.getStatusCode().value()).isEqualTo(422));
	}

	@Test
	void rejectsMissingInputBeforeCallingProvider() {
		try (var factory = Validation.buildDefaultValidatorFactory()) {
			var service = new ExamGenerationService(client, new DocumentTextExtractor(), factory.getValidator(),
					JsonMapper.builder().build());
			assertThatThrownBy(() -> service.generate(request(" "), null))
					.isInstanceOfSatisfying(ResponseStatusException.class,
							error -> assertThat(error.getStatusCode().value()).isEqualTo(400));
			verifyNoInteractions(client);
		}
	}

	@Test
	void rejectsDuplicateChoicesEvenIfProviderReturnsValidJson() {
		when(client.generate(anyString())).thenReturn(content("At seven", "At seven ", "At five", "At eight"));
		try (var factory = Validation.buildDefaultValidatorFactory()) {
			var service = new ExamGenerationService(client, new DocumentTextExtractor(), factory.getValidator(),
					JsonMapper.builder().build());
			assertThatThrownBy(() -> service.generate(request("Write about library hours"), null))
					.isInstanceOfSatisfying(ResponseStatusException.class,
							error -> assertThat(error.getStatusCode().value()).isEqualTo(502));
		}
	}

	private static GenerateExamRequest request(String prompt) {
		return new GenerateExamRequest(prompt, GenerateExamRequest.Level.A2, GenerateExamRequest.Focus.READING, 1);
	}

	private static ExamContent content(String... choices) {
		return new ExamContent("Library Hours", "Choose the correct answer.",
				List.of(new ExamContent.Question("When does the library open?", "Reading", List.of(choices), 0)));
	}

	private static MockMultipartFile pdf(String text) throws Exception {
		var buffer = new ByteArrayOutputStream();
		try (var document = new PDDocument()) {
			var page = new PDPage();
			document.addPage(page);
			if (text != null) {
				try (var stream = new PDPageContentStream(document, page)) {
					stream.beginText();
					stream.setFont(new PDType1Font(Standard14Fonts.FontName.HELVETICA), 12);
					stream.newLineAtOffset(50, 700);
					stream.showText(text);
					stream.endText();
				}
			}
			document.save(buffer);
		}
		return new MockMultipartFile("file", "lesson.pdf", "application/pdf", buffer.toByteArray());
	}
}
