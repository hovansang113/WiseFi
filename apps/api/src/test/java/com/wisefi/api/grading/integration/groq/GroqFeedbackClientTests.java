package com.wisefi.api.grading.integration.groq;

import java.util.List;

import com.wisefi.api.grading.dto.AutomaticResult.Breakdown;
import com.wisefi.api.grading.dto.AutomaticResult.FeedbackNote;
import com.wisefi.api.grading.integration.groq.GroqFeedbackClient.AnswerSample;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.test.web.client.MockRestServiceServer;
import org.springframework.web.client.HttpClientErrorException;
import org.springframework.web.client.RestClient;
import tools.jackson.databind.ObjectMapper;

import static org.hamcrest.Matchers.containsString;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.header;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.jsonPath;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.method;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.requestTo;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withSuccess;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withTooManyRequests;

class GroqFeedbackClientTests {
	private static final String URL = "https://groq.example.test/openai/v1";
	private static final String TEST_KEY = "synthetic-groq-test-key";
	private static final String MODEL = "openai/gpt-oss-20b";
	private static final List<Breakdown> TOPICS = List.of(
			new Breakdown("Listening", 0, 0, 2, 0), new Breakdown("Grammar", 1, 1, 0, 0));

	private final RestClient.Builder builder = RestClient.builder().baseUrl(URL)
			.defaultHeader(HttpHeaders.AUTHORIZATION, "Bearer " + TEST_KEY);
	private final MockRestServiceServer server = MockRestServiceServer.bindTo(builder).build();
	private final ObjectMapper mapper = new ObjectMapper();
	private final GroqFeedbackClient client = new GroqFeedbackClient(builder.build(), mapper, MODEL, TEST_KEY);

	@Test
	void requestsStructuredFeedbackAndReadsContentFromTheCompletion() {
		String feedbackJson = """
				{"notes":[{"topicIndex":1,"observation":"Nhầm thì quá khứ.",
					"recommendation":"Luyện động từ bất quy tắc."}]}
				""";
		server.expect(requestTo(URL + "/chat/completions"))
				.andExpect(method(HttpMethod.POST))
				.andExpect(header(HttpHeaders.AUTHORIZATION, "Bearer " + TEST_KEY))
				.andExpect(jsonPath("$.model").value(MODEL))
				.andExpect(jsonPath("$.max_completion_tokens").value(2400))
				.andExpect(jsonPath("$.reasoning_effort").value("low"))
				.andExpect(jsonPath("$.response_format.type").value("json_schema"))
				.andExpect(jsonPath("$.response_format.json_schema.name").value("student_feedback"))
				.andExpect(jsonPath("$.response_format.json_schema.strict").value(true))
				.andExpect(jsonPath("$.messages[1].role").value("user"))
				.andExpect(jsonPath("$.messages[1].content").value(containsString(
						"\"samples\":[{\"topic\":\"Grammar\"")))
				.andExpect(jsonPath("$.provider").doesNotExist())
				.andRespond(withSuccess("""
						{"choices":[{"finish_reason":"stop","message":{"role":"assistant","content":%s}}]}
						""".formatted(mapper.writeValueAsString(feedbackJson)), MediaType.APPLICATION_JSON));

		assertEquals(List.of(new FeedbackNote("Grammar", "Nhầm thì quá khứ.", "Luyện động từ bất quy tắc.")),
				client.analyze(TOPICS, List.of(new AnswerSample("Grammar", "Yesterday I ___ home.", "go", "went"))));
		server.verify();
	}

	@Test
	void rejectsIncompleteFeedbackAndPreservesRateLimitStatusForTheWorker() {
		server.expect(requestTo(URL + "/chat/completions"))
				.andRespond(withSuccess("""
						{"choices":[{"finish_reason":"length","message":{"content":"partial"}}]}
						""", MediaType.APPLICATION_JSON));
		server.expect(requestTo(URL + "/chat/completions")).andRespond(withTooManyRequests());

		assertThrows(IllegalStateException.class, () -> client.analyze(TOPICS, List.of()));
		assertThrows(HttpClientErrorException.TooManyRequests.class, () -> client.analyze(TOPICS, List.of()));
		server.verify();
	}
}
