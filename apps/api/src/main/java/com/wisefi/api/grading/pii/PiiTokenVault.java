package com.wisefi.api.grading.pii;

import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.security.SecureRandom;
import java.util.Base64;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;

import javax.crypto.Cipher;
import javax.crypto.spec.GCMParameterSpec;
import javax.crypto.spec.SecretKeySpec;

import com.wisefi.api.grading.pii.PiiAnonymizationException.ReasonCode;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;
import tools.jackson.core.JacksonException;
import tools.jackson.databind.ObjectMapper;

@Component
public class PiiTokenVault {
	private static final int NONCE_BYTES = 12;
	private static final int TAG_BITS = 128;
	private static final SecureRandom RANDOM = new SecureRandom();

	private final SecretKeySpec aesKey;
	private final ObjectMapper mapper;
	private final Map<String, EncryptedEntry> entries = new ConcurrentHashMap<>();

	@Autowired
	public PiiTokenVault(
			ObjectMapper mapper,
			@Value("${wisefi.grading.pii-encryption-key:}") String encodedKey) {
		this.mapper = mapper;
		this.aesKey = initKey(encodedKey);
	}

	public void store(String correlationId, VaultIdentityRecord record) {
		if (correlationId == null || correlationId.isBlank() || record == null) {
			throw new PiiAnonymizationException(
					ReasonCode.VAULT_CRYPTO_FAILURE,
					"Cannot persist empty PII token mapping."
			);
		}
		try {
			byte[] plaintext = mapper.writeValueAsBytes(record);
			byte[] nonce = new byte[NONCE_BYTES];
			RANDOM.nextBytes(nonce);

			Cipher cipher = Cipher.getInstance("AES/GCM/NoPadding");
			cipher.init(Cipher.ENCRYPT_MODE, aesKey, new GCMParameterSpec(TAG_BITS, nonce));
			cipher.updateAAD(aad(correlationId));
			byte[] ciphertext = cipher.doFinal(plaintext);

			entries.put(correlationId, new EncryptedEntry(ciphertext, nonce));
		} catch (GeneralSecurityException | JacksonException failure) {
			throw new PiiAnonymizationException(
					ReasonCode.VAULT_CRYPTO_FAILURE,
					"Failed to encrypt PII token mapping in vault."
			);
		}
	}

	public Optional<VaultIdentityRecord> resolve(String correlationId) {
		if (correlationId == null || correlationId.isBlank()) {
			return Optional.empty();
		}
		EncryptedEntry entry = entries.get(correlationId);
		if (entry == null) {
			return Optional.empty();
		}
		try {
			Cipher cipher = Cipher.getInstance("AES/GCM/NoPadding");
			cipher.init(Cipher.DECRYPT_MODE, aesKey, new GCMParameterSpec(TAG_BITS, entry.nonce()));
			cipher.updateAAD(aad(correlationId));
			byte[] plaintext = cipher.doFinal(entry.ciphertext());
			return Optional.of(mapper.readValue(plaintext, VaultIdentityRecord.class));
		} catch (GeneralSecurityException | JacksonException failure) {
			throw new PiiAnonymizationException(
					ReasonCode.VAULT_CRYPTO_FAILURE,
					"Failed to decrypt PII token mapping from vault."
			);
		}
	}

	private static SecretKeySpec initKey(String encodedKey) {
		byte[] keyBytes;
		if (encodedKey == null || encodedKey.isBlank()) {
			keyBytes = new byte[32];
			RANDOM.nextBytes(keyBytes);
		} else {
			try {
				keyBytes = Base64.getDecoder().decode(encodedKey.trim());
			} catch (IllegalArgumentException invalidBase64) {
				throw new IllegalStateException("wisefi.grading.pii-encryption-key must be valid Base64", invalidBase64);
			}
			if (keyBytes.length != 32) {
				throw new IllegalStateException("wisefi.grading.pii-encryption-key must decode to 32 bytes");
			}
		}
		return new SecretKeySpec(keyBytes, "AES");
	}

	private static byte[] aad(String correlationId) {
		return ("wisefi:ai-grading-pii:v1:" + correlationId).getBytes(StandardCharsets.UTF_8);
	}

	private record EncryptedEntry(byte[] ciphertext, byte[] nonce) {
	}

	public record VaultIdentityRecord(
			long attemptId,
			long assignmentId,
			long studentId,
			String studentFullName,
			String studentEmail,
			String studentIdToken,
			String studentNameToken,
			String studentEmailToken,
			Map<String, String> additionalTokenValues
	) {
	}
}
