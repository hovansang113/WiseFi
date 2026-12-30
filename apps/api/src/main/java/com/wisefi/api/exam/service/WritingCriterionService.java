package com.wisefi.api.exam.service;

import java.util.List;
import java.util.Set;
import java.util.regex.Pattern;

import com.wisefi.api.exam.dto.request.ImportWritingCriteriaRequest;
import com.wisefi.api.exam.dto.request.SaveWritingCriterionRequest;
import com.wisefi.api.exam.dto.response.ImportWritingCriteriaResponse;
import com.wisefi.api.exam.dto.response.WritingCriterionResponse;
import com.wisefi.api.exam.entity.WritingCriterionEntity;
import com.wisefi.api.exam.integration.document.DocumentTextExtractor;
import com.wisefi.api.exam.repository.WritingCriterionRepository;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.server.ResponseStatusException;

@Service
public class WritingCriterionService {
	private static final Pattern LIST_MARKER = Pattern.compile("^(?:[-*•●▪◦–—]|\\d+[.)]|\\(\\d+\\))(?:\\h+|$)");

	private final WritingCriterionRepository criteria;
	private final DocumentTextExtractor documents;

	public WritingCriterionService(WritingCriterionRepository criteria, DocumentTextExtractor documents) {
		this.criteria = criteria;
		this.documents = documents;
	}

	@Transactional(readOnly = true)
	public List<WritingCriterionResponse> list(long teacherId) {
		return criteria.findAllByTeacherIdOrderByIdDesc(teacherId).stream()
				.map(WritingCriterionService::view).toList();
	}

	@Transactional
	public WritingCriterionResponse create(long teacherId, String description) {
		return save(new WritingCriterionEntity(teacherId, description));
	}

	public List<String> previewImport(MultipartFile file) {
		var descriptions = documents.extract(file, true).text().lines()
				.map(line -> LIST_MARKER.matcher(line.strip()).replaceFirst("").strip())
				.filter(line -> !line.isBlank())
				.limit(ImportWritingCriteriaRequest.MAX_CRITERIA + 1)
				.toList();
		if (descriptions.isEmpty()) {
			throw new ResponseStatusException(HttpStatus.UNPROCESSABLE_CONTENT, "Không tìm thấy dòng tiêu chí trong tệp.");
		}
		if (descriptions.size() > ImportWritingCriteriaRequest.MAX_CRITERIA) {
			throw new ResponseStatusException(HttpStatus.UNPROCESSABLE_CONTENT,
					"Mỗi lần chỉ nhập được tối đa 100 tiêu chí. Hãy chia tài liệu thành các tệp nhỏ hơn.");
		}
		return descriptions;
	}

	@Transactional
	public ImportWritingCriteriaResponse importCriteria(long teacherId, ImportWritingCriteriaRequest request) {
		var unique = request.criteria().stream().map(SaveWritingCriterionRequest::description).distinct().toList();
		var existing = Set.copyOf(criteria.findExistingDescriptions(teacherId, unique));
		var newCriteria = unique.stream().filter(description -> !existing.contains(description))
				.map(description -> new WritingCriterionEntity(teacherId, description)).toList();
		try {
			criteria.saveAllAndFlush(newCriteria);
		} catch (DataIntegrityViolationException exception) {
			throw new ResponseStatusException(HttpStatus.CONFLICT,
					"Thư viện tiêu chí vừa thay đổi. Hãy bấm lưu lại để bỏ qua những mục đã có.", exception);
		}
		return new ImportWritingCriteriaResponse(newCriteria.size(), request.criteria().size() - newCriteria.size());
	}

	@Transactional
	public WritingCriterionResponse update(long teacherId, long id, String description) {
		var criterion = criteria.findByIdAndTeacherId(id, teacherId)
				.orElseThrow(WritingCriterionService::notFound);
		criterion.changeDescription(description);
		return save(criterion);
	}

	@Transactional
	public void delete(long teacherId, long id) {
		if (criteria.deleteOwned(id, teacherId) == 0) {
			throw notFound();
		}
	}

	private static ResponseStatusException notFound() {
		return new ResponseStatusException(HttpStatus.NOT_FOUND, "Không tìm thấy tiêu chí.");
	}

	private WritingCriterionResponse save(WritingCriterionEntity criterion) {
		try {
			return view(criteria.saveAndFlush(criterion));
		} catch (DataIntegrityViolationException exception) {
			throw new ResponseStatusException(HttpStatus.CONFLICT, "Tiêu chí này đã có trong thư viện.", exception);
		}
	}

	private static WritingCriterionResponse view(WritingCriterionEntity criterion) {
		return new WritingCriterionResponse(criterion.getId(), criterion.getDescription());
	}
}
