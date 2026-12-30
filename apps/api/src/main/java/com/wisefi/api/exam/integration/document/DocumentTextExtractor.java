package com.wisefi.api.exam.integration.document;

import java.io.IOException;
import java.io.Writer;
import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;
import java.util.Locale;

import org.apache.pdfbox.Loader;
import org.apache.pdfbox.text.PDFTextStripper;
import org.apache.poi.hwpf.HWPFDocument;
import org.apache.poi.hwpf.extractor.WordExtractor;
import org.apache.poi.xwpf.extractor.XWPFWordExtractor;
import org.apache.poi.xwpf.usermodel.XWPFDocument;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.server.ResponseStatusException;

@Component
public class DocumentTextExtractor {
	private static final int MAX_TEXT_LENGTH = 30_000;
	private static final int MAX_PDF_PAGES = 100;

	public Document extract(MultipartFile file) {
		return extract(file, false);
	}

	public Document extract(MultipartFile file, boolean allowPlainText) {
		if (file.isEmpty()) {
			throw unreadable("Tệp tải lên đang trống.");
		}

		String name = safeFileName(file.getOriginalFilename());
		String extension = name.substring(name.lastIndexOf('.') + 1).toLowerCase(Locale.ROOT);
		String text;
		try {
			text = allowPlainText && extension.equals("txt")
					? StandardCharsets.UTF_8.newDecoder().decode(ByteBuffer.wrap(file.getBytes())).toString().replaceFirst("^\uFEFF", "")
					: switch (extension) {
				case "pdf" -> pdfText(file);
				case "docx" -> docxText(file);
				case "doc" -> docText(file);
				default -> throw new ResponseStatusException(HttpStatus.UNSUPPORTED_MEDIA_TYPE, allowPlainText
						? "Chỉ hỗ trợ tệp PDF, DOCX, DOC và TXT." : "Chỉ hỗ trợ tệp PDF, DOCX và DOC.");
			};
		} catch (DocumentTooLong exception) {
			throw tooLong();
		} catch (ResponseStatusException exception) {
			throw exception;
		} catch (IOException | RuntimeException exception) {
			throw unreadable("Không thể đọc tài liệu. Hãy kiểm tra định dạng, mật khẩu hoặc thử tệp khác.");
		}

		String content = text.strip();
		if (content.isEmpty()) {
			throw unreadable("Tài liệu không có văn bản đọc được. Với PDF scan, hãy dùng OCR hoặc dán nội dung vào ô yêu cầu.");
		}
		if (content.length() > MAX_TEXT_LENGTH) {
			throw tooLong();
		}
		return new Document(name, content);
	}

	public static String safeFileName(String name) {
		if (name == null) {
			return "";
		}
		String sanitized = name.replace('\\', '/');
		sanitized = sanitized.substring(sanitized.lastIndexOf('/') + 1).replaceAll("\\p{Cntrl}", "").strip();
		if (sanitized.length() > 255) {
			throw unreadable("Tên tệp vượt quá 255 ký tự.");
		}
		return sanitized;
	}

	private static String pdfText(MultipartFile file) throws IOException {
		try (var document = Loader.loadPDF(file.getBytes())) {
			if (!document.getCurrentAccessPermission().canExtractContent()) {
				throw unreadable("Tài liệu PDF không cho phép trích xuất văn bản.");
			}
			if (document.getNumberOfPages() > MAX_PDF_PAGES) {
				throw unreadable("Tệp PDF vượt quá 100 trang. Hãy tải phần tài liệu cần dùng.");
			}
			var output = new StringBuilder();
			try (var writer = new Writer() {
				@Override
				public void write(char[] chars, int offset, int length) throws IOException {
					if (output.length() + length > MAX_TEXT_LENGTH) {
						throw new DocumentTooLong();
					}
					output.append(chars, offset, length);
				}

				@Override
				public void flush() {}

				@Override
				public void close() {}
			}) {
				new PDFTextStripper().writeText(document, writer);
			}
			return output.toString();
		}
	}

	private static String docxText(MultipartFile file) throws IOException {
		try (var input = file.getInputStream(); var document = new XWPFDocument(input);
				var extractor = new XWPFWordExtractor(document)) {
			return extractor.getText();
		}
	}

	private static String docText(MultipartFile file) throws IOException {
		try (var input = file.getInputStream(); var document = new HWPFDocument(input);
				var extractor = new WordExtractor(document)) {
			return extractor.getText();
		}
	}

	private static ResponseStatusException unreadable(String message) {
		return new ResponseStatusException(HttpStatus.UNPROCESSABLE_CONTENT, message);
	}

	private static ResponseStatusException tooLong() {
		return unreadable("Tài liệu vượt quá 30.000 ký tự. Hãy tải phần tài liệu cần dùng.");
	}

	private static class DocumentTooLong extends IOException {}

	public record Document(String name, String text) {}
}
