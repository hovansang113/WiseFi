package com.wisefi.api.grading.pii;

import java.text.Normalizer;
import java.util.Collection;
import java.util.regex.Pattern;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

@Component
public class AiGradingAuditLogger {
	private static final Logger LOG = LoggerFactory.getLogger(AiGradingAuditLogger.class);
	private static final Pattern EMAIL_PATTERN = Pattern.compile(
			"[A-Za-z0-9._%+-]+@[A-Za-z0-9.-]+\\.[A-Za-z]{2,}"
	);

	public void logAnonymizedAndQueued(String correlationId, String studentIdToken, int answerCount) {
		LOG.info(
				"AI grading job queued: correlationId={}, studentToken={}, answerItems={}",
				sanitizeToken(correlationId),
				sanitizeToken(studentIdToken),
				answerCount
		);
	}

	public void logDraftRestoredForTeacher(String correlationId, String studentIdToken) {
		LOG.info(
				"AI draft result mapped for teacher review: correlationId={}, studentToken={}",
				sanitizeToken(correlationId),
				sanitizeToken(studentIdToken)
		);
	}

	public void logAnonymizationBlockedForRetry(
			String retryId,
			String opaqueJobRef,
			String reasonCode,
			String diagnosticMessage,
			Collection<String> knownSensitiveValues) {
		String safeMessage = sanitizeMessage(diagnosticMessage, knownSensitiveValues);
		LOG.error(
				"Blocked AI grading dispatch due to PII anonymization error (scheduled for retry): retryId={}, jobRef={}, reasonCode={}, detail={}",
				sanitizeToken(retryId),
				sanitizeToken(opaqueJobRef),
				sanitizeToken(reasonCode),
				safeMessage
		);
	}

	public static String sanitizeMessage(String message, Collection<String> knownSensitiveValues) {
		if (message == null || message.isBlank()) {
			return "redacted";
		}
		String scrubbed = EMAIL_PATTERN.matcher(message).replaceAll("[REDACTED_EMAIL]");
		if (knownSensitiveValues != null) {
			for (String sensitive : knownSensitiveValues) {
				if (sensitive == null || sensitive.isBlank()) continue;
				String trimmed = sensitive.trim();
				if (trimmed.isEmpty()) continue;
				scrubbed = replaceCaseInsensitive(scrubbed, trimmed, "[REDACTED_PII]");
				String ascii = stripDiacritics(trimmed);
				if (!ascii.equalsIgnoreCase(trimmed) && !ascii.isBlank()) {
					scrubbed = replaceCaseInsensitive(scrubbed, ascii, "[REDACTED_PII]");
				}
			}
		}
		return scrubbed;
	}

	static String stripDiacritics(String input) {
		if (input == null) return "";
		String decomposed = Normalizer.normalize(input, Normalizer.Form.NFD)
				.replaceAll("\\p{InCombiningDiacriticalMarks}+", "");
		return decomposed.replace('đ', 'd').replace('Đ', 'D');
	}

	private static String replaceCaseInsensitive(String source, String target, String replacement) {
		return Pattern.compile(Pattern.quote(target), Pattern.CASE_INSENSITIVE | Pattern.UNICODE_CASE)
				.matcher(source)
				.replaceAll(replacement);
	}

	private static String sanitizeToken(String token) {
		if (token == null || token.isBlank()) return "unknown";
		return EMAIL_PATTERN.matcher(token).replaceAll("[REDACTED_EMAIL]");
	}
}
