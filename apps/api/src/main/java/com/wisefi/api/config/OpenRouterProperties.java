package com.wisefi.api.config;

import java.net.URI;
import java.time.Duration;

import org.springframework.boot.context.properties.ConfigurationProperties;

@ConfigurationProperties("openrouter")
public record OpenRouterProperties(Api api, Model model) {
	public record Api(URI url, Duration connectTimeout, Duration readTimeout) {
	}

	public record Model(String gemma, String nemotron) {
	}
}
