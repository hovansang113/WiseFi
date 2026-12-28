package com.wisefi.api.proctor.service;

import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.time.Instant;
import java.util.Iterator;
import java.util.HexFormat;
import java.util.Locale;

import javax.imageio.ImageIO;
import javax.imageio.ImageReader;

import com.wisefi.api.attempt.repository.AttemptRepository;
import com.wisefi.api.proctor.dto.ProctorEvidenceResponse;
import com.wisefi.api.proctor.entity.ProctorEvidenceEntity;
import com.wisefi.api.proctor.repository.ProctorEvidenceRepository;
import com.wisefi.api.proctor.repository.ProctorEventRepository;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.server.ResponseStatusException;

@Service
public class ProctorEvidenceService {
	private static final int MAX_BYTES = 5 * 1024 * 1024;
	private static final int MAX_IMAGES_PER_EVENT = 3;
	private static final int MAX_DIMENSION = 4096;
	private static final long MAX_PIXELS = 12_000_000L;
	private final AttemptRepository attempts;
	private final ProctorEventRepository events;
	private final ProctorEvidenceRepository evidence;
	private final CloudinaryEvidenceStorage storage;

	public ProctorEvidenceService(AttemptRepository attempts, ProctorEventRepository events,
			ProctorEvidenceRepository evidence, CloudinaryEvidenceStorage storage) {
		this.attempts = attempts;
		this.events = events;
		this.evidence = evidence;
		this.storage = storage;
	}

	@Transactional
	public ProctorEvidenceResponse upload(long studentId, long attemptId, long eventId, MultipartFile file) {
		var attempt = attempts.findById(attemptId).orElseThrow(ProctorEvidenceService::notFound);
		if (attempt.getStudentId() != studentId || !"in_progress".equals(attempt.getStatus())) throw notFound();
		var event = events.findMultipleFacesForUpdate(eventId, attemptId).orElseThrow(ProctorEvidenceService::notFound);
		if (!storage.isConfigured()) {
			throw new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE, "Chưa cấu hình Cloudinary để lưu ảnh bằng chứng.");
		}
		ValidatedImage image = validate(file);
		var existing = evidence.findByEventIdAndSha256(eventId, image.sha256());
		if (existing.isPresent()) return toResponse(existing.get());
		if (evidence.countByEventId(eventId) >= MAX_IMAGES_PER_EVENT) {
			throw new ResponseStatusException(HttpStatus.TOO_MANY_REQUESTS, "Sự kiện đã đủ số ảnh bằng chứng cho phép.");
		}

		int evidenceNo = (int) evidence.countByEventId(eventId) + 1;
		String publicId = "attempt-" + attemptId + "/event-" + eventId + "/" + image.sha256();
		CloudinaryEvidenceStorage.UploadedAsset asset;
		try {
			asset = storage.upload(image.bytes(), publicId);
		} catch (IOException | RuntimeException exception) {
			throw new ResponseStatusException(HttpStatus.BAD_GATEWAY, "Không tải được ảnh bằng chứng lên Cloudinary.", exception);
		}
		try {
			var stored = evidence.saveAndFlush(new ProctorEvidenceEntity(eventId, attemptId, evidenceNo,
					asset.publicId(), image.format(), image.bytes().length, image.width(), image.height(), image.sha256(), Instant.now()));
			return toResponse(stored);
		} catch (DataIntegrityViolationException exception) {
			var existingAfterRace = evidence.findByEventIdAndSha256(eventId, image.sha256());
			if (existingAfterRace.isPresent()) {
				deleteUploadedAsset(asset.publicId(), exception);
				return toResponse(existingAfterRace.get());
			}
			deleteUploadedAsset(asset.publicId(), exception);
			throw exception;
		}
	}

	private void deleteUploadedAsset(String publicId, RuntimeException originalFailure) {
		try {
			storage.delete(publicId);
		} catch (IOException | RuntimeException cleanupFailure) {
			originalFailure.addSuppressed(cleanupFailure);
		}
	}

	private static ValidatedImage validate(MultipartFile file) {
		if (file == null || file.isEmpty() || file.getSize() > MAX_BYTES) {
			throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Ảnh bằng chứng phải có nội dung và tối đa 5 MB.");
		}
		String contentType = file.getContentType();
		if (!"image/jpeg".equalsIgnoreCase(contentType) && !"image/png".equalsIgnoreCase(contentType)) {
			throw new ResponseStatusException(HttpStatus.UNSUPPORTED_MEDIA_TYPE, "Chỉ chấp nhận ảnh JPEG hoặc PNG.");
		}
		try {
			byte[] bytes = file.getBytes();
			String format;
			int width;
			int height;
			try (var input = ImageIO.createImageInputStream(new ByteArrayInputStream(bytes))) {
				if (input == null) throw new ResponseStatusException(HttpStatus.UNSUPPORTED_MEDIA_TYPE, "Tệp không phải ảnh JPEG hoặc PNG hợp lệ.");
				Iterator<ImageReader> readers = ImageIO.getImageReaders(input);
				if (!readers.hasNext()) throw new ResponseStatusException(HttpStatus.UNSUPPORTED_MEDIA_TYPE, "Tệp không phải ảnh JPEG hoặc PNG hợp lệ.");
				ImageReader reader = readers.next();
				try {
					reader.setInput(input, true, true);
					format = reader.getFormatName().toLowerCase(Locale.ROOT);
					width = reader.getWidth(0);
					height = reader.getHeight(0);
				} finally {
					reader.dispose();
				}
			}
			if (!(format.equals("jpeg") || format.equals("jpg") || format.equals("png"))
					|| width < 1 || height < 1 || width > MAX_DIMENSION || height > MAX_DIMENSION
					|| (long) width * height > MAX_PIXELS) {
				throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Kích thước hoặc định dạng ảnh không được hỗ trợ.");
			}
			try (var input = ImageIO.createImageInputStream(new ByteArrayInputStream(bytes))) {
				Iterator<ImageReader> readers = ImageIO.getImageReaders(input);
				if (!readers.hasNext()) throw new ResponseStatusException(HttpStatus.UNSUPPORTED_MEDIA_TYPE, "Tệp không phải ảnh JPEG hoặc PNG hợp lệ.");
				ImageReader reader = readers.next();
				try {
					reader.setInput(input, true, true);
					reader.read(0);
				} finally {
					reader.dispose();
				}
			}
			return new ValidatedImage(bytes, format, width, height, sha256(bytes));
		} catch (IOException exception) {
			throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Không đọc được ảnh bằng chứng.", exception);
		}
	}

	private static String sha256(byte[] bytes) {
		try {
			return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(bytes));
		} catch (NoSuchAlgorithmException exception) {
			throw new IllegalStateException("SHA-256 is not available.", exception);
		}
	}

	private static ProctorEvidenceResponse toResponse(ProctorEvidenceEntity entity) {
		return new ProctorEvidenceResponse(entity.getId(), entity.getEventId(), entity.getFormat(),
				entity.getByteSize(), entity.getWidth(), entity.getHeight());
	}

	private static ResponseStatusException notFound() {
		return new ResponseStatusException(HttpStatus.NOT_FOUND, "Không tìm thấy bài thi đang làm.");
	}

	private record ValidatedImage(byte[] bytes, String format, int width, int height, String sha256) {}
}
