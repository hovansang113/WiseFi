package com.wisefi.api.grading.pii;

public class PiiAnonymizationException extends RuntimeException {
	public enum ReasonCode {
		MISSING_STUDENT_IDENTITY,
		INVALID_SUBMISSION_PAYLOAD,
		VAULT_CRYPTO_FAILURE,
		RESIDUAL_PII_DETECTED,
		TOKEN_MAPPING_NOT_FOUND
	}

	private final ReasonCode reasonCode;

	public PiiAnonymizationException(ReasonCode reasonCode, String safeTechnicalMessage) {
		super(safeTechnicalMessage);
		this.reasonCode = reasonCode;
	}

	public PiiAnonymizationException(ReasonCode reasonCode, String safeTechnicalMessage, Throwable cause) {
		super(safeTechnicalMessage, cause);
		this.reasonCode = reasonCode;
	}

	public ReasonCode reasonCode() {
		return reasonCode;
	}
}
