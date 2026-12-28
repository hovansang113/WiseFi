package com.wisefi.api.config;

import java.net.http.HttpClient;
import java.time.Duration;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.client.JdkClientHttpRequestFactory;
import org.springframework.util.Assert;
import org.springframework.web.client.RestClient;

@Configuration(proxyBeanMethods = false)
public class GroqConfig {
	@Bean
	RestClient groqRestClient(RestClient.Builder builder, @Value("${groq.api.url}") String url,
			@Value("${groq.api.key}") String apiKey, @Value("${groq.api.connect-timeout}") Duration connectTimeout,
			@Value("${groq.api.read-timeout}") Duration readTimeout) {
		var httpClient = HttpClient.newBuilder().connectTimeout(connectTimeout).build();
		var requestFactory = new JdkClientHttpRequestFactory(httpClient);
		requestFactory.setReadTimeout(readTimeout);
		return builder
				.baseUrl(url)
				.requestFactory(requestFactory)
				.defaultHeader(HttpHeaders.ACCEPT, MediaType.APPLICATION_JSON_VALUE)
				.defaultRequest(request -> {
					Assert.state(!apiKey.isBlank(), "Set GROQ_API_KEY before calling GroqCloud");
					request.headers(headers -> headers.setBearerAuth(apiKey.strip()));
				})
				.build();
	}
}
