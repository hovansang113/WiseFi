package com.wisefi.api.grading.pii;

import java.security.SecureRandom;
import java.time.Instant;
import java.util.HexFormat;
import java.util.LinkedHashMap;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import com.wisefi.api.grading.pii.PiiAnonymizationException.ReasonCode;
import com.wisefi.api.grading.pii.PiiTokenVault.VaultIdentityRecord;
import org.springframework.stereotype.Service;

@Service
public class PiiAnonymizerService {
	private static final SecureRandom RANDOM = new SecureRandom();
	private static final Pattern INLINE_EMAIL_PATTERN = Pattern.compile(
			"[A-Za-z0-9._%+-]+@[A-Za-z0-9.-]+\\.[A-Za-z]{2,}"
	);
	private static final Pattern INLINE_PHONE_PATTERN = Pattern.compile(
			"(?<![\\p{L}\\d])\\+?(?:\\d[ .()-]?){8,14}\\d(?![\\p{L}\\d])"
	);

	private final PiiTokenVault tokenVault;

	public PiiAnonymizerService(PiiTokenVault tokenVault) {
		this.tokenVault = tokenVault;
	}

	public AnonymizedGradingJob anonymize(GradingSubmissionInput input) {
		return anonymize(input, true);
	}

	public Map<String, String> sanitizeForFeedback(GradingSubmissionInput input) {
		return anonymize(input, false).sanitizedAnswers();
	}

	private AnonymizedGradingJob anonymize(GradingSubmissionInput input, boolean keepIdentity) {
		validateInput(input);

		String fullName = input.studentFullName().trim();
		String asciiFullName = AiGradingAuditLogger.stripDiacritics(fullName).trim();
		String email = input.studentEmail().trim();
		String rawStudentId = String.valueOf(input.studentId());

		String suffix = randomHexToken(6);
		String correlationId = "grd_" + UUID.randomUUID().toString().replace("-", "");
		String studentIdToken = "[ANON_STUDENT_ID_" + suffix + "]";
		String studentNameToken = "[ANON_STUDENT_NAME_" + suffix + "]";
		String studentEmailToken = "[ANON_STUDENT_EMAIL_" + suffix + "]";

		Map<String, String> additionalTokens = new LinkedHashMap<>();
		Map<String, String> sanitizedAnswers = new LinkedHashMap<>();

		for (Map.Entry<String, String> entry : input.answers().entrySet()) {
			String questionKey = entry.getKey();
			if (questionKey == null || questionKey.isBlank()) {
				throw new PiiAnonymizationException(
						ReasonCode.INVALID_SUBMISSION_PAYLOAD,
						"Answer map contains blank question key."
				);
			}
			String rawAnswer = entry.getValue() == null ? "" : entry.getValue();
			String scrubbed = scrubAnswerText(
					rawAnswer,
					email,
					fullName,
					asciiFullName,
					rawStudentId,
					studentEmailToken,
					studentNameToken,
					studentIdToken,
					suffix,
					additionalTokens
			);
			verifyNoResidualPii(scrubbed, email, fullName, asciiFullName);
			if (!keepIdentity) {
				scrubbed = INLINE_PHONE_PATTERN.matcher(scrubbed.replaceAll("\\[ANON_[A-Z0-9_]+]", "[ẩn]"))
						.replaceAll("[ẩn]");
			}
			sanitizedAnswers.put(questionKey, scrubbed);
		}

		if (keepIdentity) {
			tokenVault.store(
					correlationId,
					new VaultIdentityRecord(
							input.attemptId(),
							input.assignmentId(),
							input.studentId(),
							fullName,
							email,
							studentIdToken,
							studentNameToken,
							studentEmailToken,
							Map.copyOf(additionalTokens)
					)
			);
		}

		return new AnonymizedGradingJob(
				correlationId,
				input.assignmentId(),
				input.rubricCode() == null || input.rubricCode().isBlank() ? "general" : input.rubricCode(),
				studentIdToken,
				studentNameToken,
				studentEmailToken,
				Map.copyOf(sanitizedAnswers),
				Instant.now()
		);
	}

	public TeacherGradingDraftView restoreForTeacher(AiDraftGradingResult draft) {
		if (draft == null || draft.correlationId() == null || draft.correlationId().isBlank()) {
			throw new PiiAnonymizationException(
					ReasonCode.TOKEN_MAPPING_NOT_FOUND,
					"Missing correlationId on AI draft grading result."
			);
		}

		VaultIdentityRecord identity = tokenVault.resolve(draft.correlationId())
				.orElseThrow(() -> new PiiAnonymizationException(
						ReasonCode.TOKEN_MAPPING_NOT_FOUND,
						"No PII token mapping found for correlationId."
				));

		if (draft.studentIdToken() != null
				&& !draft.studentIdToken().isBlank()
				&& !identity.studentIdToken().equals(draft.studentIdToken())) {
			throw new PiiAnonymizationException(
					ReasonCode.TOKEN_MAPPING_NOT_FOUND,
					"Mismatched anonymous student token on AI draft result."
			);
		}

		String restoredOverall = restoreTextTokens(draft.overallFeedback(), identity);
		Map<String, String> restoredItems = new LinkedHashMap<>();
		if (draft.itemFeedbacks() != null) {
			for (Map.Entry<String, String> item : draft.itemFeedbacks().entrySet()) {
				restoredItems.put(item.getKey(), restoreTextTokens(item.getValue(), identity));
			}
		}

		return new TeacherGradingDraftView(
				identity.attemptId(),
				identity.assignmentId(),
				identity.studentId(),
				identity.studentFullName(),
				identity.studentEmail(),
				draft.draftScore(),
				restoredOverall,
				Map.copyOf(restoredItems),
				draft.generatedAt()
		);
	}

	private static void validateInput(GradingSubmissionInput input) {
		if (input == null || input.answers() == null || input.attemptId() <= 0 || input.assignmentId() <= 0) {
			throw new PiiAnonymizationException(
					ReasonCode.INVALID_SUBMISSION_PAYLOAD,
					"Grading submission payload is missing required attempt or answer fields."
			);
		}
		if (input.studentId() == null || input.studentId() <= 0
				|| input.studentFullName() == null || input.studentFullName().isBlank()
				|| input.studentEmail() == null || input.studentEmail().isBlank()) {
			throw new PiiAnonymizationException(
					ReasonCode.MISSING_STUDENT_IDENTITY,
					"Student PII context is incomplete and cannot be safely tokenized."
			);
		}
	}

	private static String scrubAnswerText(
			String text,
			String email,
			String fullName,
			String asciiFullName,
			String rawStudentId,
			String studentEmailToken,
			String studentNameToken,
			String studentIdToken,
			String suffix,
			Map<String, String> additionalTokens) {
		if (text.isEmpty()) return text;

		// 1. Replace student's primary email (case-insensitive)
		String current = replaceLiteralCaseInsensitive(text, email, studentEmailToken);

		// 2. Replace any other inline email addresses with indexed anonymous tokens
		Matcher emailMatcher = INLINE_EMAIL_PATTERN.matcher(current);
		StringBuilder emailBuffer = new StringBuilder();
		while (emailMatcher.find()) {
			String foundEmail = emailMatcher.group();
			String inlineToken = findOrCreateAdditionalToken(additionalTokens, foundEmail, "EMAIL", suffix);
			emailMatcher.appendReplacement(emailBuffer, Matcher.quoteReplacement(inlineToken));
		}
		emailMatcher.appendTail(emailBuffer);
		current = emailBuffer.toString();

		// 3. Replace student's full name (both original Unicode and ASCII/diacritic-free form)
		current = replaceLiteralCaseInsensitive(current, fullName, studentNameToken);
		if (!asciiFullName.isEmpty() && !asciiFullName.equalsIgnoreCase(fullName)) {
			current = replaceLiteralCaseInsensitive(current, asciiFullName, studentNameToken);
		}

		// 4. Replace labeled student ID occurrences (e.g. "student ID: 7", "MSSV 1042", "ID #7")
		Pattern labeledIdPattern = Pattern.compile(
				"(?i)(\\b(?:student\\s*id|mssv|mã\\s*học\\s*sinh|mã\\s*sv|id)\\s*[:#-]?\\s*)"
						+ Pattern.quote(rawStudentId) + "\\b",
				Pattern.UNICODE_CASE
		);
		current = labeledIdPattern.matcher(current)
				.replaceAll("$1" + Matcher.quoteReplacement(studentIdToken));

		// Also replace standalone multi-digit student IDs (>= 4 digits) if written bare in text
		if (rawStudentId.length() >= 4) {
			current = Pattern.compile("\\b" + Pattern.quote(rawStudentId) + "\\b")
					.matcher(current)
					.replaceAll(Matcher.quoteReplacement(studentIdToken));
		}

		return current;
	}

	private static String findOrCreateAdditionalToken(
			Map<String, String> additionalTokens,
			String originalValue,
			String kind,
			String suffix) {
		for (Map.Entry<String, String> existing : additionalTokens.entrySet()) {
			if (existing.getValue().equalsIgnoreCase(originalValue)) {
				return existing.getKey();
			}
		}
		String token = "[ANON_INLINE_" + kind + "_" + (additionalTokens.size() + 1) + "_" + suffix + "]";
		additionalTokens.put(token, originalValue);
		return token;
	}

	private static void verifyNoResidualPii(
			String scrubbed,
			String email,
			String fullName,
			String asciiFullName) {
		String lower = scrubbed.toLowerCase(Locale.ROOT);
		if (lower.contains(email.toLowerCase(Locale.ROOT))
				|| lower.contains(fullName.toLowerCase(Locale.ROOT))
				|| (!asciiFullName.isEmpty() && lower.contains(asciiFullName.toLowerCase(Locale.ROOT)))
				|| INLINE_EMAIL_PATTERN.matcher(scrubbed).find()) {
			throw new PiiAnonymizationException(
					ReasonCode.RESIDUAL_PII_DETECTED,
					"Residual PII detected after anonymization pass."
			);
		}
	}

	private static String restoreTextTokens(String text, VaultIdentityRecord identity) {
		if (text == null || text.isEmpty()) return text;
		String restored = text
				.replace(identity.studentNameToken(), identity.studentFullName())
				.replace(identity.studentEmailToken(), identity.studentEmail())
				.replace(identity.studentIdToken(), String.valueOf(identity.studentId()));
		if (identity.additionalTokenValues() != null) {
			for (Map.Entry<String, String> entry : identity.additionalTokenValues().entrySet()) {
				restored = restored.replace(entry.getKey(), entry.getValue());
			}
		}
		return restored;
	}

	private static String replaceLiteralCaseInsensitive(String text, String target, String replacement) {
		if (target == null || target.isEmpty()) return text;
		return Pattern.compile(Pattern.quote(target), Pattern.CASE_INSENSITIVE | Pattern.UNICODE_CASE)
				.matcher(text)
				.replaceAll(Matcher.quoteReplacement(replacement));
	}

	private static String randomHexToken(int byteCount) {
		byte[] bytes = new byte[byteCount];
		RANDOM.nextBytes(bytes);
		return HexFormat.of().withUpperCase().formatHex(bytes);
	}
}
