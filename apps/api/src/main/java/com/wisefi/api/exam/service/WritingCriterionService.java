package com.wisefi.api.exam.service;

import java.util.List;

import com.wisefi.api.exam.dto.response.WritingCriterionResponse;
import com.wisefi.api.exam.entity.WritingCriterionEntity;
import com.wisefi.api.exam.repository.WritingCriterionRepository;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

@Service
public class WritingCriterionService {
	private final WritingCriterionRepository criteria;

	public WritingCriterionService(WritingCriterionRepository criteria) {
		this.criteria = criteria;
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
