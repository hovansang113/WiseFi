package com.wisefi.api.class_management.service;

import java.util.Locale;
import java.util.regex.Pattern;

import com.wisefi.api.class_management.dto.response.JoinedClassroomResponse;
import com.wisefi.api.class_management.entity.ClassroomEntity;
import com.wisefi.api.class_management.entity.ClassroomMemberEntity;
import com.wisefi.api.class_management.entity.ClassroomMemberId;
import com.wisefi.api.class_management.repository.ClassroomMemberRepository;
import com.wisefi.api.class_management.repository.ClassroomRepository;
import com.wisefi.api.notification.service.NotificationService;
import com.wisefi.api.user.entity.UserEntity;
import com.wisefi.api.user.repository.UserRepository;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.TransactionDefinition;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionTemplate;

@Service
public class ClassroomJoinService {
	private static final Pattern VALID_JOIN_CODE = Pattern.compile("^[A-Z0-9-]{4,20}$");

	private final ClassroomRepository classrooms;
	private final ClassroomMemberRepository members;
	private final UserRepository users;
	private final JoinCodeCipher joinCodeCipher;
	private final TransactionTemplate requiresNewReadOnly;
	private final NotificationService notifications;

	public ClassroomJoinService(
			ClassroomRepository classrooms,
			ClassroomMemberRepository members,
			UserRepository users,
			JoinCodeCipher joinCodeCipher,
			PlatformTransactionManager transactionManager) {
		this(classrooms, members, users, joinCodeCipher, transactionManager, null);
	}

	@Autowired
	public ClassroomJoinService(
			ClassroomRepository classrooms,
			ClassroomMemberRepository members,
			UserRepository users,
			JoinCodeCipher joinCodeCipher,
			PlatformTransactionManager transactionManager,
			NotificationService notifications) {
		this.classrooms = classrooms;
		this.members = members;
		this.users = users;
		this.joinCodeCipher = joinCodeCipher;
		this.requiresNewReadOnly = new TransactionTemplate(transactionManager);
		this.requiresNewReadOnly.setPropagationBehavior(TransactionDefinition.PROPAGATION_REQUIRES_NEW);
		this.requiresNewReadOnly.setReadOnly(true);
		this.notifications = notifications;
	}

	@Transactional
	public JoinedClassroomResponse joinByCode(long studentId, String rawCode) {
		if (rawCode == null || rawCode.isBlank()) {
			throw new JoinClassException(JoinErrorCode.EMPTY_CODE, "Class join code is required.");
		}
		String normalizedCode = rawCode.trim().toUpperCase(Locale.ROOT);
		if (!VALID_JOIN_CODE.matcher(normalizedCode).matches()) {
			throw new JoinClassException(
					JoinErrorCode.INVALID_FORMAT,
					"Class join code must contain 4 to 20 letters, digits, or hyphens."
			);
		}

		UserEntity student = users.findById(studentId)
				.filter(user -> "student".equals(user.getRole()) && "active".equals(user.getStatus()))
				.orElseThrow(() -> new JoinClassException(
						JoinErrorCode.STUDENT_NOT_ACTIVE,
						"Active student account is required."
				));

		String codeHash = joinCodeCipher.lookupHash(normalizedCode);
		var matchingClass = classrooms.findByJoinCodeHashForUpdate(codeHash);
		if (matchingClass.isEmpty()) {
			matchingClass = classrooms.findByJoinCodeHashForUpdate(ClassroomService.sha256(normalizedCode));
		}
		ClassroomEntity classroom = matchingClass
				.orElseThrow(() -> new JoinClassException(
						JoinErrorCode.CODE_NOT_FOUND,
						"Class join code was not found."
				));

		if (classroom.getArchivedAt() != null) {
			throw new JoinClassException(
					JoinErrorCode.CLASS_LOCKED,
					"This classroom is locked or no longer accepting new members."
			);
		}

		ClassroomMemberId memberId = new ClassroomMemberId(classroom.getId(), student.getId());
		if (members.existsById(memberId)) {
			throw new JoinClassException(
					JoinErrorCode.ALREADY_JOINED,
					"Student has already joined this classroom."
			);
		}

		try {
			members.saveAndFlush(new ClassroomMemberEntity(memberId, classroom, student));
		} catch (DataIntegrityViolationException duplicate) {
			boolean alreadyMember = Boolean.TRUE.equals(
					requiresNewReadOnly.execute(status -> members.existsById(memberId))
			);
			if (alreadyMember) {
				throw new JoinClassException(
						JoinErrorCode.ALREADY_JOINED,
						"Student has already joined this classroom."
				);
			}
			throw duplicate;
		}

		String teacherName = users.findById(classroom.getTeacherId())
				.map(UserEntity::getFullName)
				.orElse("Giáo viên");
		String displayCode = extractDisplayCode(classroom.getName(), classroom.getId());
		String displayName = extractDisplayName(classroom.getName());

		if (notifications != null) {
			notifications.notifyClassJoined(
					student.getId(),
					student.getFullName(),
					classroom.getTeacherId(),
					teacherName,
					classroom.getId(),
					displayCode,
					displayName
			);
		}

		return new JoinedClassroomResponse(
				classroom.getId(),
				displayCode,
				displayName,
				teacherName
		);
	}

	static String extractDisplayCode(String rawName, long id) {
		if (rawName != null) {
			int sep = rawName.indexOf("·");
			if (sep > 0) {
				String prefix = rawName.substring(0, sep).trim();
				if (!prefix.isEmpty() && prefix.length() <= 16) {
					return prefix;
				}
			}
			String trimmed = rawName.trim();
			if (!trimmed.isEmpty() && trimmed.length() <= 12 && !trimmed.contains(" ")) {
				return trimmed.toUpperCase(Locale.ROOT);
			}
		}
		return "CLS-" + id;
	}

	static String extractDisplayName(String rawName) {
		if (rawName == null || rawName.isBlank()) {
			return "Untitled Class";
		}
		int sep = rawName.indexOf("·");
		if (sep > 0 && sep + 1 < rawName.length()) {
			String rest = rawName.substring(sep + 1).trim();
			if (!rest.isEmpty()) {
				return rest;
			}
		}
		return rawName.trim();
	}

	public enum JoinErrorCode {
		EMPTY_CODE,
		INVALID_FORMAT,
		STUDENT_NOT_ACTIVE,
		CODE_NOT_FOUND,
		CLASS_LOCKED,
		ALREADY_JOINED
	}

	public static class JoinClassException extends RuntimeException {
		private final JoinErrorCode errorCode;

		public JoinClassException(JoinErrorCode errorCode, String message) {
			super(message);
			this.errorCode = errorCode;
		}

		public JoinErrorCode errorCode() {
			return errorCode;
		}
	}
}
