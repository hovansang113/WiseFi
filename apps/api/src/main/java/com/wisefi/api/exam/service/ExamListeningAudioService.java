package com.wisefi.api.exam.service;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.Locale;

import com.wisefi.api.exam.dto.ExamContent;
import com.wisefi.api.exam.dto.ExamLayout.Format;
import com.wisefi.api.exam.dto.request.GenerateExamRequest;
import com.wisefi.api.exam.dto.request.SaveExamDraftRequest;
import com.wisefi.api.exam.dto.response.ExamVersionResponse;
import com.wisefi.api.exam.dto.response.ListeningAudioInfo;
import com.wisefi.api.exam.integration.document.DocumentTextExtractor;
import com.wisefi.api.exam.repository.ExamVersionRepository;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.server.ResponseStatusException;
import tools.jackson.databind.ObjectMapper;

@Service
public class ExamListeningAudioService {
	private static final int MAX_AUDIO_BYTES = 5 * 1024 * 1024;
	private final ExamVersionRepository versions;
	private final ObjectMapper mapper;
	private final ExamGenerationService generation;
	private final ExamDraftService drafts;

	public ExamListeningAudioService(ExamVersionRepository versions, ObjectMapper mapper,
			ExamGenerationService generation, ExamDraftService drafts) {
		this.versions = versions;
		this.mapper = mapper;
		this.generation = generation;
		this.drafts = drafts;
	}

	public ExamVersionResponse generateDraft(long teacherId, GenerateExamRequest request, MultipartFile sourceFile,
			MultipartFile audio, int maxPlays, String title) {
		if (request.format() != Format.EXAM) {
			throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Chỉ bài thi có phần nghe.");
		}
		validateMaxPlays(maxPlays);
		var upload = readUpload(audio);
		var generated = generation.generate(request, sourceFile);
		var content = generated.content();
		if (!title.isBlank()) {
			content = new ExamContent(title.strip(), content.instructions(), content.questions(), content.layout());
		}
		var draft = new SaveExamDraftRequest(content, generated.prompt(), generated.sourceName());
		return drafts.createWithListening(teacherId, draft, upload, maxPlays);
	}

	@Transactional
	public ListeningAudioInfo save(long teacherId, long versionId, MultipartFile file, int maxPlays) {
		var version = versions.lockOwned(teacherId, versionId).orElseThrow(ExamListeningAudioService::notFound);
		if (version.getApprovedAt() != null) {
			throw new ResponseStatusException(HttpStatus.CONFLICT, "Đề đã duyệt nên phần nghe đã được khóa.");
		}
		boolean listeningSection = version.getExamLayout() != null
				&& mapper.readTree(version.getExamLayout()).path("sections").valueStream()
						.anyMatch(section -> section.hasNonNull("listeningScript"));
		if (!listeningSection) {
			throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Đề này không có phần nghe.");
		}
		validateMaxPlays(maxPlays);
		if (file != null) {
			var upload = readUpload(file);
			versions.updateListeningAudio(versionId, upload.fileName(), upload.contentType(), upload.bytes(), maxPlays);
			return new ListeningAudioInfo(upload.fileName(), maxPlays);
		}
		if (version.getListeningMaxPlays() == null) {
			throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Hãy tải lên tệp nghe MP3 hoặc WAV.");
		}
		versions.updateListeningLimit(versionId, maxPlays);
		return new ListeningAudioInfo(version.getListeningFileName(), maxPlays);
	}

	@Transactional(readOnly = true)
	public Audio preview(long teacherId, long versionId) {
		var version = versions.findOwned(teacherId, versionId)
				.filter(exam -> exam.getListeningMaxPlays() != null)
				.orElseThrow(ExamListeningAudioService::notFound);
		return new Audio(version.getListeningContentType(), versions.findListeningBytes(versionId));
	}

	private static void validateMaxPlays(int maxPlays) {
		if (maxPlays < 1 || maxPlays > 10) {
			throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Số lượt nghe phải từ 1 đến 10.");
		}
	}

	private static Upload readUpload(MultipartFile file) {
		if (file.isEmpty() || file.getSize() > MAX_AUDIO_BYTES) {
			throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Tệp nghe phải có nội dung và tối đa 5 MB.");
		}
		String name = DocumentTextExtractor.safeFileName(file.getOriginalFilename());
		String extension = name.toLowerCase(Locale.ROOT);
		try {
			byte[] bytes = file.getBytes();
			if (extension.endsWith(".wav") && tagAt(bytes, 0, "RIFF") && tagAt(bytes, 8, "WAVE")) {
				return new Upload(name, "audio/wav", bytes);
			} else if (extension.endsWith(".mp3") && (tagAt(bytes, 0, "ID3")
					|| (bytes.length >= 4 && bytes[0] == (byte) 0xff && (bytes[1] & 0xe0) == 0xe0))) {
				return new Upload(name, "audio/mpeg", bytes);
			} else {
				throw new ResponseStatusException(HttpStatus.UNSUPPORTED_MEDIA_TYPE, "Tệp nghe phải là MP3 hoặc WAV hợp lệ.");
			}
		} catch (IOException exception) {
			throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Không đọc được tệp nghe.", exception);
		}
	}

	private static boolean tagAt(byte[] bytes, int offset, String tag) {
		return bytes.length >= offset + tag.length()
				&& new String(bytes, offset, tag.length(), StandardCharsets.US_ASCII).equals(tag);
	}

	private static ResponseStatusException notFound() {
		return new ResponseStatusException(HttpStatus.NOT_FOUND, "Không tìm thấy đề hoặc tệp nghe.");
	}

	public record Audio(String contentType, byte[] bytes) {}

	record Upload(String fileName, String contentType, byte[] bytes) {}
}
