package com.wisefi.api.proctor.service;

import java.io.IOException;
import java.util.Map;
import java.time.Instant;

import com.cloudinary.Cloudinary;
import com.cloudinary.utils.ObjectUtils;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

@Component
public class CloudinaryEvidenceStorage {
	private final Cloudinary client;

	public CloudinaryEvidenceStorage(
			@Value("${cloudinary.url:}") String cloudinaryUrl,
			@Value("${cloudinary.cloud-name:}") String cloudName,
			@Value("${cloudinary.api-key:}") String apiKey,
			@Value("${cloudinary.api-secret:}") String apiSecret) {
		if (!cloudinaryUrl.isBlank()) {
			client = new Cloudinary(cloudinaryUrl);
		} else if (cloudName.isBlank() || apiKey.isBlank() || apiSecret.isBlank()) {
			client = null;
		} else {
			client = new Cloudinary(ObjectUtils.asMap(
					"cloud_name", cloudName,
					"api_key", apiKey,
					"api_secret", apiSecret,
					"secure", true));
		}
	}

	public boolean isConfigured() {
		return client != null;
	}

	public UploadedAsset upload(byte[] bytes, String publicId) throws IOException {
		if (client == null) throw new IllegalStateException("Cloudinary is not configured.");
		Map<?, ?> result = client.uploader().upload(bytes, ObjectUtils.asMap(
				"resource_type", "image",
				"type", "authenticated",
				"folder", "wisefi/proctoring-evidence",
				"public_id", publicId,
				"overwrite", false,
				"unique_filename", false));
		return new UploadedAsset(
				(String) result.get("public_id"),
				(String) result.get("format"),
				((Number) result.get("bytes")).intValue(),
				((Number) result.get("width")).intValue(),
				((Number) result.get("height")).intValue());
	}

	public void delete(String publicId) throws IOException {
		if (client == null) return;
		client.uploader().destroy(publicId, ObjectUtils.asMap("resource_type", "image", "type", "authenticated"));
	}

	public String privateDownloadUrl(String publicId, String format, Instant expiresAt) throws Exception {
		if (client == null) throw new IllegalStateException("Cloudinary is not configured.");
		return client.privateDownload(publicId, format, ObjectUtils.asMap(
				"resource_type", "image",
				"type", "authenticated",
				"expires_at", expiresAt.getEpochSecond()));
	}

	public record UploadedAsset(String publicId, String format, int bytes, int width, int height) {}
}
