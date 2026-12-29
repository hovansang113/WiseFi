package com.wisefi.api.progress.service;

import java.awt.Color;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.nio.charset.StandardCharsets;
import java.text.Normalizer;
import java.time.Instant;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Collectors;

import com.wisefi.api.attempt.entity.AttemptResultEntity;
import com.wisefi.api.dashboard.service.TeacherDashboardService;
import com.wisefi.api.grading.dto.AutomaticResult;
import com.wisefi.api.grading.service.AutomaticResultView;
import com.wisefi.api.progress.dto.response.TeacherScoreExportSummaryResponse;
import com.wisefi.api.progress.repository.TeacherProgressRepository;
import com.wisefi.api.progress.repository.TeacherProgressRepository.AssignmentScoreRow;
import com.wisefi.api.progress.repository.TeacherProgressRepository.ClassroomRow;
import com.wisefi.api.progress.repository.TeacherProgressRepository.StudentAttemptRow;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.pdmodel.PDPage;
import org.apache.pdfbox.pdmodel.PDPageContentStream;
import org.apache.pdfbox.pdmodel.common.PDRectangle;
import org.apache.pdfbox.pdmodel.font.PDFont;
import org.apache.pdfbox.pdmodel.font.PDType0Font;
import org.apache.pdfbox.pdmodel.font.PDType1Font;
import org.apache.pdfbox.pdmodel.font.Standard14Fonts;
import org.apache.poi.ss.usermodel.Cell;
import org.apache.poi.ss.usermodel.CellStyle;
import org.apache.poi.ss.usermodel.FillPatternType;
import org.apache.poi.ss.usermodel.Font;
import org.apache.poi.ss.usermodel.IndexedColors;
import org.apache.poi.ss.usermodel.Row;
import org.apache.poi.ss.usermodel.Sheet;
import org.apache.poi.ss.usermodel.Workbook;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

@Service
public class TeacherScoreExportService {
	public static final String FORMAT_XLSX = "xlsx";
	public static final String FORMAT_CSV = "csv";
	public static final String FORMAT_PDF = "pdf";

	private static final Set<String> VALID_FORMATS = Set.of(FORMAT_XLSX, FORMAT_CSV, FORMAT_PDF);
	private static final ZoneId VN_ZONE = ZoneId.of("Asia/Ho_Chi_Minh");
	private static final DateTimeFormatter TIMESTAMP_FORMAT =
			DateTimeFormatter.ofPattern("dd/MM/yyyy HH:mm").withZone(VN_ZONE);

	private static final String[] HEADERS = {
			"Họ và tên",
			"Mã học viên",
			"Tổng điểm",
			"Trạng thái duyệt",
			"Thời gian nộp"
	};

	private final TeacherProgressRepository repository;
	private final AutomaticResultView automaticResultView;

	public TeacherScoreExportService(TeacherProgressRepository repository, AutomaticResultView automaticResultView) {
		this.repository = repository;
		this.automaticResultView = automaticResultView;
	}

	@Transactional(readOnly = true)
	public Optional<TeacherScoreExportSummaryResponse> getExportSummary(
			long teacherId, long classId, Long assignmentId) {
		return loadExportData(teacherId, classId, assignmentId)
				.map(data -> new TeacherScoreExportSummaryResponse(
						data.classId(),
						data.classCode(),
						data.className(),
						data.assignmentId(),
						data.assignmentTitle(),
						data.rows().size(),
						data.totalSubmittedCount()));
	}

	@Transactional(readOnly = true)
	public Optional<ExportedFile> exportScores(
			long teacherId, long classId, Long assignmentId, String rawFormat) {
		String format = normalizeFormat(rawFormat);
		return loadExportData(teacherId, classId, assignmentId)
				.map(data -> renderFile(data, format));
	}

	private Optional<ExportDataset> loadExportData(long teacherId, long classId, Long assignmentId) {
		Optional<ClassroomRow> classroomOpt = repository.findClassroomForTeacher(teacherId, classId);
		if (classroomOpt.isEmpty()) {
			return Optional.empty();
		}
		ClassroomRow classroom = classroomOpt.get();
		String classCode = TeacherDashboardService.extractCode(classroom.rawName(), classroom.id());
		String className = TeacherDashboardService.extractDisplayName(classroom.rawName());

		List<AssignmentScoreRow> assignments = repository.findAssignmentsForClass(teacherId, classId);
		AssignmentScoreRow selected = selectAssignment(assignments, assignmentId);
		if (assignmentId != null && selected == null) {
			return Optional.empty();
		}

		if (selected == null) {
			return Optional.of(new ExportDataset(
					classroom.id(), classCode, className, null, "Chưa có bài thi/bài tập", 0, List.of()));
		}

		List<StudentAttemptRow> rosterRows = repository.findRosterAttemptsForAssignment(classId, selected.id());
		int totalSubmitted = 0;
		List<ExportRow> approvedRows = new ArrayList<>();
		boolean isExam = "exam".equals(selected.mode());

		for (StudentAttemptRow row : rosterRows) {
			boolean isSubmitted = "submitted".equals(row.attemptStatus()) || "timed_out".equals(row.attemptStatus());
			if (!isSubmitted) {
				continue;
			}
			totalSubmitted++;

			AttemptResultEntity result = row.result();
			if (!isApprovedAndReleased(result, isExam)) {
				continue;
			}

			BigDecimal officialScore = officialScore(result);
			if (officialScore == null) {
				continue;
			}

			String submittedAt = row.submittedAt() != null ? TIMESTAMP_FORMAT.format(row.submittedAt()) : "—";
			approvedRows.add(new ExportRow(
					row.studentName(),
					"HV-" + String.format("%03d", row.studentId()),
					officialScore.setScale(1, RoundingMode.HALF_UP),
					"Đã duyệt & công bố",
					submittedAt));
		}

		return Optional.of(new ExportDataset(
				classroom.id(),
				classCode,
				className,
				selected.id(),
				selected.title(),
				totalSubmitted,
				List.copyOf(approvedRows)));
	}

	private static AssignmentScoreRow selectAssignment(List<AssignmentScoreRow> assignments, Long assignmentId) {
		if (assignmentId != null) {
			return assignments.stream()
					.filter(item -> item.id() == assignmentId)
					.findFirst()
					.orElse(null);
		}
		return assignments.stream()
				.filter(item -> item.sentCount() > 0 || item.gradedCount() > 0)
				.findFirst()
				.orElseGet(() -> assignments.isEmpty() ? null : assignments.getFirst());
	}

	private static boolean isApprovedAndReleased(AttemptResultEntity result, boolean isExam) {
		if (result == null) {
			return false;
		}
		if ("sent".equals(result.getReviewStatus())) {
			return true;
		}
		return !isExam && "ready".equals(result.getGradingStatus())
				&& !"pending_review".equals(result.getReviewStatus())
				&& !"ai_processing".equals(result.getReviewStatus());
	}

	private static BigDecimal officialScore(AttemptResultEntity result) {
		if (result.getTeacherScore() != null) {
			return result.getTeacherScore();
		}
		return result.getScore();
	}

	private String formatComponentScores(AttemptResultEntity result) {
		if (!"ready".equals(result.getGradingStatus())) {
			return "—";
		}
		AutomaticResult automatic = automaticResultView.read(result);
		if (automatic == null || automatic.details() == null || automatic.details().sections() == null
				|| automatic.details().sections().isEmpty()) {
			return "—";
		}
		return automatic.details().sections().stream()
				.map(section -> {
					int total = section.correct() + section.incorrect() + section.blank() + section.review();
					return section.label() + ": " + section.correct() + "/" + total;
				})
				.collect(Collectors.joining("; "));
	}

	private ExportedFile renderFile(ExportDataset data, String format) {
		String safeSlug = sanitizeFilename(data.classCode());
		return switch (format) {
			case FORMAT_CSV -> new ExportedFile(
					"bang-diem-" + safeSlug + ".csv",
					"text/csv; charset=UTF-8",
					renderCsv(data));
			case FORMAT_XLSX -> new ExportedFile(
					"bang-diem-" + safeSlug + ".xlsx",
					"application/vnd.openxmlformats-officedocument.spreadsheetml.sheet",
					renderXlsx(data));
			case FORMAT_PDF -> new ExportedFile(
					"bao-cao-diem-" + safeSlug + ".pdf",
					"application/pdf",
					renderPdf(data));
			default -> throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Unsupported export format.");
		};
	}

	private byte[] renderCsv(ExportDataset data) {
		StringBuilder sb = new StringBuilder("\uFEFF");
		sb.append(String.join(",", HEADERS)).append("\r\n");
		for (ExportRow row : data.rows()) {
			sb.append(csvEscape(row.studentName())).append(',')
					.append(csvEscape(row.studentCode())).append(',')
					.append(csvEscape(row.totalScore().toPlainString())).append(',')
					.append(csvEscape(row.reviewStatus())).append(',')
					.append(csvEscape(row.submittedAt())).append("\r\n");
		}
		return sb.toString().getBytes(StandardCharsets.UTF_8);
	}

	private byte[] renderXlsx(ExportDataset data) {
		try (Workbook workbook = new XSSFWorkbook(); ByteArrayOutputStream out = new ByteArrayOutputStream()) {
			Sheet sheet = workbook.createSheet("Bảng điểm");

			Font headerFont = workbook.createFont();
			headerFont.setBold(true);
			headerFont.setColor(IndexedColors.WHITE.getIndex());
			CellStyle headerStyle = workbook.createCellStyle();
			headerStyle.setFont(headerFont);
			headerStyle.setFillForegroundColor(IndexedColors.ROYAL_BLUE.getIndex());
			headerStyle.setFillPattern(FillPatternType.SOLID_FOREGROUND);

			Row metaRow = sheet.createRow(0);
			metaRow.createCell(0).setCellValue("Lớp: " + data.classCode() + " - " + data.className());
			metaRow.createCell(2).setCellValue("Bài: " + data.assignmentTitle());

			Row headerRow = sheet.createRow(2);
			for (int i = 0; i < HEADERS.length; i++) {
				Cell cell = headerRow.createCell(i);
				cell.setCellValue(HEADERS[i]);
				cell.setCellStyle(headerStyle);
			}

			int rowIndex = 3;
			for (ExportRow row : data.rows()) {
				Row excelRow = sheet.createRow(rowIndex++);
				excelRow.createCell(0).setCellValue(row.studentName());
				excelRow.createCell(1).setCellValue(row.studentCode());
				excelRow.createCell(2).setCellValue(row.totalScore().doubleValue());
				excelRow.createCell(3).setCellValue(row.reviewStatus());
				excelRow.createCell(4).setCellValue(row.submittedAt());
			}

			SummaryStats stats = SummaryStats.from(data.rows());
			Row statsRow = sheet.createRow(rowIndex + 1);
			statsRow.createCell(0).setCellValue("Thống kê (" + data.rows().size() + " bài đã duyệt)");
			statsRow.createCell(2).setCellValue("TB: " + stats.avgDisplay()
					+ " | Thấp nhất: " + stats.minDisplay()
					+ " | Cao nhất: " + stats.maxDisplay());

			int[] colWidths = {30, 15, 14, 24, 22};
			for (int i = 0; i < colWidths.length; i++) {
				sheet.setColumnWidth(i, colWidths[i] * 256);
			}

			workbook.write(out);
			return out.toByteArray();
		} catch (IOException exception) {
			throw new IllegalStateException("Failed to generate Excel score sheet.", exception);
		}
	}

	private byte[] renderPdf(ExportDataset data) {
		try (PDDocument document = new PDDocument(); ByteArrayOutputStream out = new ByteArrayOutputStream()) {
			PdfFonts fonts = loadPdfFonts(document);
			SummaryStats stats = SummaryStats.from(data.rows());

			float margin = 40f;
			float pageWidth = PDRectangle.A4.getWidth();
			float pageHeight = PDRectangle.A4.getHeight();
			float tableWidth = pageWidth - 2 * margin;
			float[] colWidths = {165f, 80f, 65f, 115f, 90f};
			float rowHeight = 22f;

			PDPage page = new PDPage(PDRectangle.A4);
			document.addPage(page);
			PDPageContentStream cs = new PDPageContentStream(document, page);

			float y = pageHeight - margin;
			y = drawPdfHeader(cs, fonts, data, stats, margin, tableWidth, y);
			y = drawPdfTableHeader(cs, fonts, margin, tableWidth, colWidths, y, rowHeight);

			for (int i = 0; i < data.rows().size(); i++) {
				if (y - rowHeight < margin + 20f) {
					cs.close();
					page = new PDPage(PDRectangle.A4);
					document.addPage(page);
					cs = new PDPageContentStream(document, page);
					y = pageHeight - margin;
					y = drawPdfTableHeader(cs, fonts, margin, tableWidth, colWidths, y, rowHeight);
				}
				ExportRow row = data.rows().get(i);
				if (i % 2 == 1) {
					cs.setNonStrokingColor(new Color(248, 250, 252));
					cs.addRect(margin, y - rowHeight, tableWidth, rowHeight);
					cs.fill();
				}
				String[] values = {
						row.studentName(),
						row.studentCode(),
						row.totalScore().toPlainString(),
						row.reviewStatus(),
						row.submittedAt()
				};
				drawPdfRowCells(cs, fonts.regular(), fonts.unicode(), 8.5f, new Color(15, 23, 42),
						margin, colWidths, y, rowHeight, values);
				y -= rowHeight;
			}

			if (data.rows().isEmpty()) {
				drawText(cs, fonts.regular(), fonts.unicode(), 10f, new Color(100, 116, 139),
						margin + 8f, y - 16f, "Chưa có bài nộp nào được duyệt và công bố.");
			}

			cs.close();
			document.save(out);
			return out.toByteArray();
		} catch (IOException exception) {
			throw new IllegalStateException("Failed to generate PDF report.", exception);
		}
	}

	private static float drawPdfHeader(
			PDPageContentStream cs,
			PdfFonts fonts,
			ExportDataset data,
			SummaryStats stats,
			float margin,
			float tableWidth,
			float y) throws IOException {
		drawText(cs, fonts.bold(), fonts.unicode(), 15f, new Color(15, 23, 42),
				margin, y, "BÁO CÁO KẾT QUẢ & BẢNG ĐIỂM");
		y -= 18f;
		drawText(cs, fonts.regular(), fonts.unicode(), 10f, new Color(51, 65, 85),
				margin, y, "Lớp: " + data.classCode() + " - " + data.className()
						+ "  |  Bài: " + data.assignmentTitle());
		y -= 14f;
		drawText(cs, fonts.regular(), fonts.unicode(), 9f, new Color(100, 116, 139),
				margin, y, "Ngày xuất: " + TIMESTAMP_FORMAT.format(Instant.now())
						+ "  |  Phạm vi: " + data.rows().size() + "/" + data.totalSubmittedCount()
						+ " bài đã duyệt & công bố");
		y -= 14f;

		cs.setNonStrokingColor(new Color(239, 246, 255));
		cs.addRect(margin, y - 24f, tableWidth, 24f);
		cs.fill();
		drawText(cs, fonts.bold(), fonts.unicode(), 9.5f, new Color(29, 78, 216),
				margin + 10f, y - 15f,
				"Thống kê lớp:  Điểm TB: " + stats.avgDisplay()
						+ "   |   Thấp nhất (Min): " + stats.minDisplay()
						+ "   |   Cao nhất (Max): " + stats.maxDisplay());
		return y - 34f;
	}

	private static float drawPdfTableHeader(
			PDPageContentStream cs,
			PdfFonts fonts,
			float margin,
			float tableWidth,
			float[] colWidths,
			float y,
			float rowHeight) throws IOException {
		cs.setNonStrokingColor(new Color(37, 99, 235));
		cs.addRect(margin, y - rowHeight, tableWidth, rowHeight);
		cs.fill();
		drawPdfRowCells(cs, fonts.bold(), fonts.unicode(), 8.5f, Color.WHITE,
				margin, colWidths, y, rowHeight, HEADERS);
		return y - rowHeight;
	}

	private static void drawPdfRowCells(
			PDPageContentStream cs,
			PDFont font,
			boolean unicode,
			float fontSize,
			Color color,
			float margin,
			float[] colWidths,
			float y,
			float rowHeight,
			String[] values) throws IOException {
		float x = margin + 4f;
		float textY = y - rowHeight + 7f;
		for (int i = 0; i < values.length; i++) {
			String text = truncateToWidth(values[i], font, unicode, fontSize, colWidths[i] - 8f);
			drawText(cs, font, unicode, fontSize, color, x, textY, text);
			x += colWidths[i];
		}
	}

	private static void drawText(
			PDPageContentStream cs,
			PDFont font,
			boolean unicode,
			float fontSize,
			Color color,
			float x,
			float y,
			String rawText) throws IOException {
		String safe = unicode ? rawText : stripDiacritics(rawText);
		cs.beginText();
		cs.setFont(font, fontSize);
		cs.setNonStrokingColor(color);
		cs.newLineAtOffset(x, y);
		cs.showText(safe);
		cs.endText();
	}

	private static String truncateToWidth(
			String rawText, PDFont font, boolean unicode, float fontSize, float maxWidth) throws IOException {
		String text = unicode ? rawText : stripDiacritics(rawText);
		if (text == null || text.isEmpty()) {
			return "";
		}
		if (font.getStringWidth(text) / 1000f * fontSize <= maxWidth) {
			return text;
		}
		String ellipsis = "...";
		int end = text.length();
		while (end > 0 && font.getStringWidth(text.substring(0, end) + ellipsis) / 1000f * fontSize > maxWidth) {
			end--;
		}
		return text.substring(0, Math.max(0, end)) + ellipsis;
	}

	private static PdfFonts loadPdfFonts(PDDocument document) throws IOException {
		try (InputStream regularStream = TeacherScoreExportService.class.getResourceAsStream("/fonts/arial.ttf");
			 InputStream boldStream = TeacherScoreExportService.class.getResourceAsStream("/fonts/arialbd.ttf")) {
			if (regularStream != null && boldStream != null) {
				PDFont regular = PDType0Font.load(document, regularStream);
				PDFont bold = PDType0Font.load(document, boldStream);
				return new PdfFonts(regular, bold, true);
			}
		}
		return new PdfFonts(
				new PDType1Font(Standard14Fonts.FontName.HELVETICA),
				new PDType1Font(Standard14Fonts.FontName.HELVETICA_BOLD),
				false);
	}

	private static String stripDiacritics(String input) {
		if (input == null) {
			return "";
		}
		String normalized = Normalizer.normalize(input, Normalizer.Form.NFD)
				.replaceAll("\\p{InCombiningDiacriticalMarks}+", "");
		return normalized.replace('đ', 'd').replace('Đ', 'D');
	}

	private static String csvEscape(String value) {
		String text = value == null ? "" : value;
		if (text.contains(",") || text.contains("\"") || text.contains("\n") || text.contains("\r")) {
			return "\"" + text.replace("\"", "\"\"") + "\"";
		}
		return text;
	}

	private static String sanitizeFilename(String raw) {
		if (raw == null || raw.isBlank()) {
			return "lop";
		}
		return raw.trim().toLowerCase(Locale.ROOT).replaceAll("[^a-z0-9\\-_]+", "-");
	}

	private static String normalizeFormat(String rawFormat) {
		String normalized = rawFormat == null || rawFormat.isBlank()
				? FORMAT_XLSX
				: rawFormat.trim().toLowerCase(Locale.ROOT);
		if (!VALID_FORMATS.contains(normalized)) {
			throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Invalid export format.");
		}
		return normalized;
	}

	public record ExportedFile(String filename, String contentType, byte[] content) {
	}

	private record PdfFonts(PDFont regular, PDFont bold, boolean unicode) {
	}

	private record ExportDataset(
			long classId,
			String classCode,
			String className,
			Long assignmentId,
			String assignmentTitle,
			int totalSubmittedCount,
			List<ExportRow> rows) {
	}

	private record ExportRow(
			String studentName,
			String studentCode,
			BigDecimal totalScore,
			String reviewStatus,
			String submittedAt) {
	}

	private record SummaryStats(BigDecimal average, BigDecimal min, BigDecimal max) {
		static SummaryStats from(List<ExportRow> rows) {
			if (rows.isEmpty()) {
				return new SummaryStats(null, null, null);
			}
			BigDecimal sum = BigDecimal.ZERO;
			BigDecimal min = rows.getFirst().totalScore();
			BigDecimal max = rows.getFirst().totalScore();
			for (ExportRow row : rows) {
				BigDecimal score = row.totalScore();
				sum = sum.add(score);
				if (score.compareTo(min) < 0) {
					min = score;
				}
				if (score.compareTo(max) > 0) {
					max = score;
				}
			}
			BigDecimal avg = sum.divide(BigDecimal.valueOf(rows.size()), 1, RoundingMode.HALF_UP);
			return new SummaryStats(avg, min, max);
		}

		String avgDisplay() {
			return average == null ? "—" : average.toPlainString();
		}

		String minDisplay() {
			return min == null ? "—" : min.toPlainString();
		}

		String maxDisplay() {
			return max == null ? "—" : max.toPlainString();
		}
	}
}
