package com.wisefi.api.config;

import java.net.http.HttpClient;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.client.JdkClientHttpRequestFactory;
import org.springframework.util.Assert;
import org.springframework.web.client.RestClient;

@Configuration(proxyBeanMethods = false)
@EnableConfigurationProperties(OpenRouterProperties.class)
public class OpenRouterConfig {
	@Bean
	RestClient openRouterRestClient(RestClient.Builder builder, OpenRouterProperties properties,
			@Value("${openrouter.api.key}") String apiKey) {
		var api = properties.api();
		var httpClient = HttpClient.newBuilder().connectTimeout(api.connectTimeout()).build();
		var requestFactory = new JdkClientHttpRequestFactory(httpClient);
		requestFactory.setReadTimeout(api.readTimeout());

		return builder
				.baseUrl(api.url().toString())
				.requestFactory(requestFactory)
				.defaultHeader(HttpHeaders.ACCEPT, MediaType.APPLICATION_JSON_VALUE)
				.defaultRequest(request -> {
					Assert.state(!apiKey.isBlank(), "Set OPENROUTER_API_KEY before calling OpenRouter");
					request.headers(headers -> headers.setBearerAuth(apiKey));
				})
				.build();
	}
}
