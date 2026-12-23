package com.wisefi.api.class_management.service;

import java.time.Instant;
import java.util.Optional;

import com.wisefi.api.class_management.entity.ClassroomEntity;
import com.wisefi.api.class_management.entity.ClassroomMemberEntity;
import com.wisefi.api.class_management.entity.ClassroomMemberId;
import com.wisefi.api.class_management.repository.ClassroomMemberRepository;
import com.wisefi.api.class_management.repository.ClassroomRepository;
import com.wisefi.api.class_management.service.ClassroomJoinService.JoinClassException;
import com.wisefi.api.class_management.service.ClassroomJoinService.JoinErrorCode;
import com.wisefi.api.user.entity.UserEntity;
import com.wisefi.api.user.repository.UserRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.TransactionDefinition;
import org.springframework.transaction.support.SimpleTransactionStatus;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class ClassroomJoinServiceTests {
	private ClassroomRepository classrooms;
	private ClassroomMemberRepository members;
	private UserRepository users;
	private ClassroomJoinService service;
	private static final String TEST_ENCRYPTION_KEY = "MDEyMzQ1Njc4OWFiY2RlZjAxMjM0NTY3ODlhYmNkZWY=";

	@BeforeEach
	void setUp() {
		classrooms = mock(ClassroomRepository.class);
		members = mock(ClassroomMemberRepository.class);
		users = mock(UserRepository.class);
		PlatformTransactionManager txManager = mock(PlatformTransactionManager.class);
		when(txManager.getTransaction(any(TransactionDefinition.class))).thenReturn(new SimpleTransactionStatus());
		service = new ClassroomJoinService(classrooms, members, users,
				new JoinCodeCipher(TEST_ENCRYPTION_KEY), txManager);
	}

	private static UserEntity activeStudent(long id, String fullName) {
		var user = new UserEntity(fullName, "student" + id + "@wisefi.vn", "hashed", "student");
		ReflectionTestUtils.setField(user, "id", id);
		ReflectionTestUtils.setField(user, "status", "active");
		return user;
	}

	private static UserEntity teacher(long id, String fullName) {
		var user = new UserEntity(fullName, "teacher" + id + "@wisefi.vn", "hashed", "teacher");
		ReflectionTestUtils.setField(user, "id", id);
		ReflectionTestUtils.setField(user, "status", "active");
		return user;
	}

	private static ClassroomEntity classroom(long id, long teacherId, String name, String plainCode, Instant archivedAt) {
		var entity = new ClassroomEntity(
				teacherId,
				name,
				"Tiếng Anh",
				"2026-2027",
				"Học kỳ 1",
				"flexible",
				"general",
				ClassroomService.sha256(plainCode)
		);
		ReflectionTestUtils.setField(entity, "id", id);
		ReflectionTestUtils.setField(entity, "archivedAt", archivedAt);
		return entity;
	}

	@Test
	void trimsAndUppercasesCodeAndPersistsClassroomMembership() {
		var student = activeStudent(7L, "Ho Van Tiet");
		var owner = teacher(42L, "Dinh Thi Mung");
		var targetClass = classroom(105L, 42L, "ENG-10A · Tiếng Anh 10 - Lớp A", "K7M4P9Q2", null);

		when(users.findById(7L)).thenReturn(Optional.of(student));
		when(users.findById(42L)).thenReturn(Optional.of(owner));
		when(classrooms.findByJoinCodeHashForUpdate(ClassroomService.sha256("K7M4P9Q2")))
				.thenReturn(Optional.of(targetClass));
		when(members.existsById(new ClassroomMemberId(105L, 7L))).thenReturn(false);

		var joined = service.joinByCode(7L, "  k7m4p9q2  ");

		assertEquals(105L, joined.id());
		assertEquals("ENG-10A", joined.code());
		assertEquals("Tiếng Anh 10 - Lớp A", joined.name());
		assertEquals("Dinh Thi Mung", joined.teacherName());

		var savedMember = ArgumentCaptor.forClass(ClassroomMemberEntity.class);
		verify(members).saveAndFlush(savedMember.capture());
	}

	@Test
	void rejectsBlankCode() {
		var error = assertThrows(JoinClassException.class, () -> service.joinByCode(7L, "   "));
		assertEquals(JoinErrorCode.EMPTY_CODE, error.errorCode());
		verify(classrooms, never()).findByJoinCodeHashForUpdate(any());
	}

	@Test
	void rejectsInvalidFormatCode() {
		var error = assertThrows(JoinClassException.class, () -> service.joinByCode(7L, "AB@#12"));
		assertEquals(JoinErrorCode.INVALID_FORMAT, error.errorCode());
		verify(classrooms, never()).findByJoinCodeHashForUpdate(any());
	}

	@Test
	void rejectsUnknownClassCode() {
		when(users.findById(7L)).thenReturn(Optional.of(activeStudent(7L, "Ho Van Tiet")));
		when(classrooms.findByJoinCodeHashForUpdate(ClassroomService.sha256("MISSING8"))).thenReturn(Optional.empty());

		var error = assertThrows(JoinClassException.class, () -> service.joinByCode(7L, "missing8"));
		assertEquals(JoinErrorCode.CODE_NOT_FOUND, error.errorCode());
	}

	@Test
	void rejectsArchivedOrLockedClassroom() {
		var lockedClass = classroom(106L, 42L, "IELTS-F1 · IELTS Foundation", "LOCKED88", Instant.now());
		when(users.findById(7L)).thenReturn(Optional.of(activeStudent(7L, "Ho Van Tiet")));
		when(classrooms.findByJoinCodeHashForUpdate(ClassroomService.sha256("LOCKED88")))
				.thenReturn(Optional.of(lockedClass));

		var error = assertThrows(JoinClassException.class, () -> service.joinByCode(7L, "LOCKED88"));
		assertEquals(JoinErrorCode.CLASS_LOCKED, error.errorCode());
		verify(members, never()).saveAndFlush(any());
	}

	@Test
	void rejectsAlreadyJoinedClassroom() {
		var existingClass = classroom(105L, 42L, "ENG-10A · Tiếng Anh 10", "K7M4P9Q2", null);
		when(users.findById(7L)).thenReturn(Optional.of(activeStudent(7L, "Ho Van Tiet")));
		when(classrooms.findByJoinCodeHashForUpdate(ClassroomService.sha256("K7M4P9Q2")))
				.thenReturn(Optional.of(existingClass));
		when(members.existsById(new ClassroomMemberId(105L, 7L))).thenReturn(true);

		var error = assertThrows(JoinClassException.class, () -> service.joinByCode(7L, "K7M4P9Q2"));
		assertEquals(JoinErrorCode.ALREADY_JOINED, error.errorCode());
		verify(members, never()).saveAndFlush(any());
	}

	@Test
	void mapsConcurrentDuplicateInsertToAlreadyJoined() {
		var existingClass = classroom(105L, 42L, "ENG-10A · Tiếng Anh 10", "K7M4P9Q2", null);
		var memberId = new ClassroomMemberId(105L, 7L);
		when(users.findById(7L)).thenReturn(Optional.of(activeStudent(7L, "Ho Van Tiet")));
		when(classrooms.findByJoinCodeHashForUpdate(ClassroomService.sha256("K7M4P9Q2")))
				.thenReturn(Optional.of(existingClass));
		when(members.existsById(memberId)).thenReturn(false, true);
		when(members.saveAndFlush(any(ClassroomMemberEntity.class)))
				.thenThrow(new DataIntegrityViolationException("Duplicate primary key"));

		var error = assertThrows(JoinClassException.class, () -> service.joinByCode(7L, "K7M4P9Q2"));
		assertEquals(JoinErrorCode.ALREADY_JOINED, error.errorCode());
	}
}
