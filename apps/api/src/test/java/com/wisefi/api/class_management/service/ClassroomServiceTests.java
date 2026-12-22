package com.wisefi.api.class_management.service;

import com.wisefi.api.class_management.entity.ClassroomEntity;
import com.wisefi.api.class_management.repository.ClassroomRepository;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.test.util.ReflectionTestUtils;

class ClassroomServiceTests {
    @Test
    void createsClassWithEightCharacterEasyToTypeCodeAndStoresOnlyHash() {
        var repository = mock(ClassroomRepository.class);
        when(repository.saveAndFlush(any(ClassroomEntity.class))).thenAnswer(invocation -> {
            var classroom = invocation.<ClassroomEntity>getArgument(0);
            ReflectionTestUtils.setField(classroom, "id", 101L);
            return classroom;
        });
        var service = new ClassroomService(repository, new QrCodeGenerator(), "http://localhost:5174");

        var created = service.create(42, "  English  ");

        assertEquals(101, created.id());
        assertEquals("English", created.name());
        assertEquals(8, created.joinCode().length());
        assertTrue(created.joinCode().matches("[23456789ABCDEFGHJKLMNPQRSTUVWXYZ]{8}"));
        var saved = ArgumentCaptor.forClass(ClassroomEntity.class);
        verify(repository).saveAndFlush(saved.capture());
        assertEquals(ClassroomService.sha256(created.joinCode()), saved.getValue().getJoinCodeHash());
        assertTrue(!ClassroomService.sha256(created.joinCode()).equals(created.joinCode()));
    }

    @Test
    void rejectsBlankClassName() {
        var service = new ClassroomService(mock(ClassroomRepository.class), new QrCodeGenerator(), "http://localhost:5174");
        assertThrows(ClassroomService.InvalidClassNameException.class,
                () -> service.create(42, "  \t "));
    }

    @Test
    void rejectsClassNameLongerThanOneHundredCharacters() {
        var service = new ClassroomService(mock(ClassroomRepository.class), new QrCodeGenerator(), "http://localhost:5174");
        assertThrows(ClassroomService.InvalidClassNameException.class,
                () -> service.create(42, "a".repeat(101)));
    }
}
