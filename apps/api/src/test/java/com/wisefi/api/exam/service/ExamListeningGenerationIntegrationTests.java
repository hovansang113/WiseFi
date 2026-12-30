package com.wisefi.api.exam.service;

import java.io.ByteArrayOutputStream;
import java.nio.charset.StandardCharsets;
import java.util.Map;

import com.jayway.jsonpath.JsonPath;
import com.wisefi.api.auth.dto.request.RegisterRequest;
import com.wisefi.api.auth.service.RegistrationService;
import com.wisefi.api.exam.dto.ExamContent;
import com.wisefi.api.exam.dto.ExamLayout.Format;
import com.wisefi.api.exam.integration.openrouter.OpenRouterExamClient;
import org.apache.poi.xwpf.usermodel.XWPFDocument;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import tools.jackson.databind.ObjectMapper;
import tools.jackson.databind.node.ObjectNode;

import static org.mockito.ArgumentMatchers.contains;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.options;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest(properties = {
		"spring.flyway.enabled=false",
		"spring.datasource.url=jdbc:h2:mem:wisefi-exam-listening-test",
		"spring.datasource.username=sa",
		"spring.datasource.password=",
		"spring.sql.init.mode=always",
		"spring.sql.init.schema-locations=classpath:writing-draft-test-schema.sql",
		"wisefi.web.allowed-origin=https://wisefi.example.test",
		"wisefi.jwt.secret=MDEyMzQ1Njc4OWFiY2RlZjAxMjM0NTY3ODlhYmNkZWY=",
		"wisefi.classroom.join-code-encryption-key=MDEyMzQ1Njc4OWFiY2RlZjAxMjM0NTY3ODlhYmNkZWY=",
		"wisefi.attempt-expiration-poll-ms=3600000"
})
@AutoConfigureMockMvc
class ExamListeningGenerationIntegrationTests {
	private static final String EXAMS_PATH = "/api/teacher/exams";
	private static final String CRITERIA_PATH = "/api/teacher/writing-criteria";
	private static final MockMultipartFile REQUEST = new MockMultipartFile("request", "", "application/json",
			"""
			{"format":"EXAM","level":"A2"}
			""".getBytes(StandardCharsets.UTF_8));

	@Autowired
	private MockMvc mvc;

	@Autowired
	private RegistrationService registration;

	@MockitoBean
	private OpenRouterExamClient client;

	@MockitoBean
	private JwtDecoder jwtDecoder;

	@Test
	void generatesAndSavesDraftWithSourceDocumentAndListeningAudioInOneRequest() throws Exception {
		var account = registration.register(new RegisterRequest("Test Teacher", "generate-exam@example.test",
				"example test passphrase"));
		String teacher = teacherAuthorization(account.id());
		var mapper = new ObjectMapper();
		String originalCriterion = "Use correct verb tenses.";
		int criterionId = createCriterion(teacher, originalCriterion);
		var library = mvc.perform(get(CRITERIA_PATH).header(HttpHeaders.AUTHORIZATION, teacher))
				.andExpect(status().isOk()).andReturn().getResponse().getContentAsString();
		var selected = mapper.readTree(library).path(0).path("description").asString();
		var examRequest = new MockMultipartFile("request", "", "application/json", mapper.writeValueAsBytes(
				Map.of("format", "EXAM", "level", "A2", "templateOptions",
						Map.of("writingCriteria", java.util.List.of(selected)))));
		var wav = "RIFF0000WAVE".getBytes(StandardCharsets.US_ASCII);
		var audio = new MockMultipartFile("listeningAudio", "lesson.wav", "audio/wav", wav);
		when(client.generateTemplate(contains("The school opens at seven.")))
				.thenReturn(ExamTemplateTests.templateOutput(Format.EXAM, ExamContent.EXAM_QUESTION_COUNT));

		var response = mvc.perform(multipart(EXAMS_PATH + "/generate-with-listening")
						.file(examRequest).file(sourceDocument()).file(audio)
						.param("maxPlays", "4").param("title", "Listening Test").header(HttpHeaders.AUTHORIZATION, teacher))
				.andExpect(status().isCreated())
				.andExpect(jsonPath("$.content.title").value("Listening Test"))
				.andExpect(jsonPath("$.content.layout.writingCriteria[0]").value("Use correct verb tenses."))
				.andExpect(jsonPath("$.sourceName").value("lesson.docx"))
				.andExpect(jsonPath("$.listeningAudio.fileName").value("lesson.wav"))
				.andExpect(jsonPath("$.listeningAudio.maxPlays").value(4))
				.andExpect(jsonPath("$.approvedAt").doesNotExist())
				.andReturn().getResponse();
		Number versionId = JsonPath.read(response.getContentAsString(), "$.versionId");
		String versionPath = EXAMS_PATH + "/versions/" + versionId;
		mvc.perform(put(CRITERIA_PATH + "/" + criterionId).header(HttpHeaders.AUTHORIZATION, teacher)
				.contentType(MediaType.APPLICATION_JSON).content("{\"description\":\"Use consistent verb tenses.\"}"))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.description").value("Use consistent verb tenses."));
		mvc.perform(delete(CRITERIA_PATH + "/" + criterionId).header(HttpHeaders.AUTHORIZATION, teacher))
				.andExpect(status().isNoContent());
		mvc.perform(get(CRITERIA_PATH).header(HttpHeaders.AUTHORIZATION, teacher))
				.andExpect(status().isOk()).andExpect(jsonPath("$.length()").value(0));
		mvc.perform(get(versionPath).header(HttpHeaders.AUTHORIZATION, teacher))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.content.layout.writingCriteria[0]").value(originalCriterion));
		mvc.perform(get(versionPath + "/listening/audio").header(HttpHeaders.AUTHORIZATION, teacher))
				.andExpect(status().isOk()).andExpect(content().bytes(wav));
		var draft = mapper.readTree(response.getContentAsString());
		var examContent = draft.path("content");
		((ObjectNode) examContent.path("layout")).putArray("writingCriteria").add("Use correct subject–verb agreement.");
		String editedDraft = mapper.createObjectNode().set("content", examContent).toString();
		mvc.perform(put(versionPath).header(HttpHeaders.AUTHORIZATION, teacher)
				.contentType(MediaType.APPLICATION_JSON).content(editedDraft))
				.andExpect(status().isOk());
		mvc.perform(post(versionPath + "/approve").header(HttpHeaders.AUTHORIZATION, teacher))
				.andExpect(status().isOk()).andExpect(jsonPath("$.approvedAt").isNotEmpty())
				.andExpect(jsonPath("$.content.layout.writingCriteria[0]").value("Use correct subject–verb agreement."));
	}

	@Test
	void libraryScopesCriteriaToTheOwningTeacherAndRejectsDuplicatesAndBlankEntries() throws Exception {
		var owner = registration.register(new RegisterRequest("Test Owner", "criteria-owner@example.test", "example test passphrase"));
		var other = registration.register(new RegisterRequest("Other Teacher", "criteria-other@example.test", "example test passphrase"));
		String teacher = teacherAuthorization(owner.id());
		String otherTeacher = teacherAuthorization(other.id());
		int criterionId = createCriterion(teacher, "Use correct punctuation.");
		mvc.perform(post(CRITERIA_PATH).header(HttpHeaders.AUTHORIZATION, teacher).contentType(MediaType.APPLICATION_JSON)
				.content("{\"description\":\"  Use correct punctuation.  \"}"))
				.andExpect(status().isConflict());
		mvc.perform(post(CRITERIA_PATH).header(HttpHeaders.AUTHORIZATION, teacher).contentType(MediaType.APPLICATION_JSON)
				.content("{\"description\":\"  \"}"))
				.andExpect(status().isBadRequest());
		mvc.perform(get(CRITERIA_PATH).header(HttpHeaders.AUTHORIZATION, otherTeacher))
				.andExpect(status().isOk()).andExpect(jsonPath("$.length()").value(0));
		mvc.perform(put(CRITERIA_PATH + "/" + criterionId).header(HttpHeaders.AUTHORIZATION, otherTeacher)
				.contentType(MediaType.APPLICATION_JSON).content("{\"description\":\"New description.\"}"))
				.andExpect(status().isNotFound());
		mvc.perform(delete(CRITERIA_PATH + "/" + criterionId).header(HttpHeaders.AUTHORIZATION, otherTeacher))
				.andExpect(status().isNotFound());
		mvc.perform(get(CRITERIA_PATH).header(HttpHeaders.AUTHORIZATION, teacher))
				.andExpect(status().isOk()).andExpect(jsonPath("$[0].description").value("Use correct punctuation."));
		String studentToken = "test-library-student-token";
		when(jwtDecoder.decode(studentToken)).thenReturn(Jwt.withTokenValue(studentToken).header("alg", "HS256")
				.subject(String.valueOf(other.id())).claim("role", "student").build());
		mvc.perform(get(CRITERIA_PATH).header(HttpHeaders.AUTHORIZATION, "Bearer " + studentToken))
				.andExpect(status().isForbidden());
		mvc.perform(delete(CRITERIA_PATH + "/" + criterionId).header(HttpHeaders.AUTHORIZATION, "Bearer " + studentToken))
				.andExpect(status().isForbidden());
	}

	@Test
	void previewsDocxAndImportsReviewedCriteriaOnlyIntoTheTeachersLibrary() throws Exception {
		var owner = registration.register(new RegisterRequest("Import Teacher", "criteria-import@example.test",
				"example test passphrase"));
		var other = registration.register(new RegisterRequest("Other Teacher", "criteria-import-other@example.test",
				"example test passphrase"));
		String teacher = teacherAuthorization(owner.id());
		String otherTeacher = teacherAuthorization(other.id());
		createCriterion(teacher, "Use correct verb tenses.");
		createCriterion(otherTeacher, "Use clear topic sentences.");

		var file = wordDocument("criteria.docx", "1. Use correct verb tenses.", "", "• Write clear topic sentences.");
		mvc.perform(multipart(CRITERIA_PATH + "/import/preview").file(file).header(HttpHeaders.AUTHORIZATION, teacher))
				.andExpect(status().isOk()).andExpect(jsonPath("$.length()").value(2))
				.andExpect(jsonPath("$[0]").value("Use correct verb tenses."))
				.andExpect(jsonPath("$[1]").value("Write clear topic sentences."));
		mvc.perform(get(CRITERIA_PATH).header(HttpHeaders.AUTHORIZATION, teacher))
				.andExpect(status().isOk()).andExpect(jsonPath("$.length()").value(1));

		String edited = """
				{"criteria":[{"description":"Use correct verb tenses."},
				             {"description":"  Use clear topic sentences.  "},
				             {"description":"Use clear topic sentences."}]}
				""";
		mvc.perform(post(CRITERIA_PATH + "/import").header(HttpHeaders.AUTHORIZATION, teacher)
				.contentType(MediaType.APPLICATION_JSON).content(edited))
				.andExpect(status().isOk()).andExpect(jsonPath("$.added").value(1)).andExpect(jsonPath("$.skipped").value(2));
		mvc.perform(post(CRITERIA_PATH + "/import").header(HttpHeaders.AUTHORIZATION, teacher)
				.contentType(MediaType.APPLICATION_JSON).content(edited))
				.andExpect(status().isOk()).andExpect(jsonPath("$.added").value(0)).andExpect(jsonPath("$.skipped").value(3));
		mvc.perform(get(CRITERIA_PATH).header(HttpHeaders.AUTHORIZATION, teacher))
				.andExpect(status().isOk()).andExpect(jsonPath("$.length()").value(2))
				.andExpect(jsonPath("$[0].description").value("Use clear topic sentences."));
		mvc.perform(get(CRITERIA_PATH).header(HttpHeaders.AUTHORIZATION, otherTeacher))
				.andExpect(status().isOk()).andExpect(jsonPath("$.length()").value(1));
		verifyNoInteractions(client);
	}

	@Test
	void acceptsUtf8TextAndRejectsInvalidImportsBeforeSaving() throws Exception {
		var owner = registration.register(new RegisterRequest("Import Teacher", "criteria-import-invalid@example.test",
				"example test passphrase"));
		String teacher = teacherAuthorization(owner.id());
		var text = new MockMultipartFile("file", "criteria.txt", "text/plain",
				"\uFEFF- Dùng đúng thì.\r\n2) Viết đúng chính tả.".getBytes(StandardCharsets.UTF_8));
		mvc.perform(multipart(CRITERIA_PATH + "/import/preview").file(text).header(HttpHeaders.AUTHORIZATION, teacher))
				.andExpect(status().isOk()).andExpect(jsonPath("$[0]").value("Dùng đúng thì."))
				.andExpect(jsonPath("$[1]").value("Viết đúng chính tả."));
		mvc.perform(multipart(CRITERIA_PATH + "/import/preview").file(text)).andExpect(status().isUnauthorized());

		var unsupported = new MockMultipartFile("file", "criteria.csv", "text/csv", new byte[] {'a'});
		mvc.perform(multipart(CRITERIA_PATH + "/import/preview").file(unsupported).header(HttpHeaders.AUTHORIZATION, teacher))
				.andExpect(status().isUnsupportedMediaType());
		String badBatch = new ObjectMapper().writeValueAsString(Map.of("criteria", java.util.List.of(
				Map.of("description", "Valid criterion."), Map.of("description", "x".repeat(241)))));
		mvc.perform(post(CRITERIA_PATH + "/import").header(HttpHeaders.AUTHORIZATION, teacher)
				.contentType(MediaType.APPLICATION_JSON).content(badBatch)).andExpect(status().isBadRequest());
		mvc.perform(get(CRITERIA_PATH).header(HttpHeaders.AUTHORIZATION, teacher))
				.andExpect(status().isOk()).andExpect(jsonPath("$.length()").value(0));
	}

	@Test
	void allowsTheConfiguredWebOriginToDeleteCriteria() throws Exception {
		mvc.perform(options(CRITERIA_PATH + "/1")
				.header(HttpHeaders.ORIGIN, "https://wisefi.example.test")
				.header(HttpHeaders.ACCESS_CONTROL_REQUEST_METHOD, "DELETE")
				.header(HttpHeaders.ACCESS_CONTROL_REQUEST_HEADERS, "authorization"))
				.andExpect(status().isOk())
				.andExpect(header().string(HttpHeaders.ACCESS_CONTROL_ALLOW_ORIGIN, "https://wisefi.example.test"));
	}

	@Test
	void rejectsInvalidAudioBeforeCallingAi() throws Exception {
		var audio = new MockMultipartFile("listeningAudio", "lesson.wav", "audio/wav", new byte[] {1, 2, 3});
		mvc.perform(multipart(EXAMS_PATH + "/generate-with-listening").file(REQUEST).file(audio)
						.param("maxPlays", "2").header(HttpHeaders.AUTHORIZATION, teacherAuthorization(1)))
				.andExpect(status().isUnsupportedMediaType());
		verifyNoInteractions(client);
	}

	private String teacherAuthorization(long id) {
		String token = "test-teacher-token-" + id;
		when(jwtDecoder.decode(token)).thenReturn(Jwt.withTokenValue(token).header("alg", "HS256")
				.subject(String.valueOf(id)).claim("role", "teacher").build());
		return "Bearer " + token;
	}

	private int createCriterion(String teacher, String description) throws Exception {
		String result = mvc.perform(post(CRITERIA_PATH).header(HttpHeaders.AUTHORIZATION, teacher)
				.contentType(MediaType.APPLICATION_JSON).content(new ObjectMapper().writeValueAsString(Map.of("description", description))))
				.andExpect(status().isCreated()).andReturn().getResponse().getContentAsString();
		return JsonPath.read(result, "$.id");
	}

	private static MockMultipartFile sourceDocument() throws Exception {
		return wordDocument("lesson.docx", "The school opens at seven.");
	}

	private static MockMultipartFile wordDocument(String fileName, String... lines) throws Exception {
		var bytes = new ByteArrayOutputStream();
		try (var document = new XWPFDocument()) {
			for (String line : lines) {
				document.createParagraph().createRun().setText(line);
			}
			document.write(bytes);
		}
		return new MockMultipartFile("file", fileName,
				"application/vnd.openxmlformats-officedocument.wordprocessingml.document", bytes.toByteArray());
	}
}
