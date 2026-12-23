package com.wisefi.api.class_management.service;

import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.util.HexFormat;
import java.util.List;

import com.wisefi.api.class_management.dto.response.ClassroomSummary;
import com.wisefi.api.class_management.dto.response.CreatedClassroomResponse;
import com.wisefi.api.class_management.entity.ClassroomEntity;
import com.wisefi.api.class_management.repository.ClassroomRepository;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;

@Service
public class ClassroomService {
    private static final String CODE_ALPHABET = "23456789ABCDEFGHJKLMNPQRSTUVWXYZ";
    private static final SecureRandom RANDOM = new SecureRandom();
    private final ClassroomRepository repository;
    private final QrCodeGenerator qrCodeGenerator;
    private final JoinCodeCipher joinCodeCipher;
    private final String studentBaseUrl;

    public ClassroomService(ClassroomRepository repository, QrCodeGenerator qrCodeGenerator, JoinCodeCipher joinCodeCipher,
            @Value("${wisefi.student.base-url:http://localhost:5174}") String studentBaseUrl) {
        this.repository = repository;
        this.qrCodeGenerator = qrCodeGenerator;
        this.joinCodeCipher = joinCodeCipher;
        this.studentBaseUrl = studentBaseUrl.replaceAll("/+$", "");
    }

    public CreatedClassroomResponse createWithInvite(long teacherId, CreateClassroomDetails details) {
        var created = create(teacherId, details);
        String inviteUrl = inviteUrl(created.joinCode());
        return new CreatedClassroomResponse(
                created.id(), created.name(), created.joinCode(), inviteUrl, qrCodeGenerator.asDataUri(inviteUrl),
                created.subjectLevel(), created.academicYear(), created.term(), created.submissionRule(), created.defaultRubric());
    }

    public ClassroomInvite ensureInvite(long teacherId, long classroomId) {
        var classroom = repository.findByIdAndTeacherIdForUpdate(classroomId, teacherId).orElse(null);
        if (classroom == null) return null;
        boolean replacedLegacyCode = !classroom.hasEncryptedJoinCode();
        String code;
        if (replacedLegacyCode) {
            code = null;
            for (int attempt = 0; attempt < 5; attempt++) {
                String candidate = newCode();
                String hash = joinCodeCipher.lookupHash(candidate);
                if (repository.existsByJoinCodeHash(hash) || repository.existsByJoinCodeHash(sha256(candidate))) continue;
                var encrypted = joinCodeCipher.encrypt(candidate, hash);
                classroom.assignEncryptedJoinCode(encrypted.ciphertext(), encrypted.nonce(), encrypted.keyVersion(), hash);
                code = candidate;
                break;
            }
            if (code == null) throw new IllegalStateException("Could not generate a unique class code");
        } else {
            code = joinCodeCipher.decrypt(
                    classroom.getJoinCodeCiphertext(), classroom.getJoinCodeNonce(),
                    classroom.getJoinCodeKeyVersion(), classroom.getJoinCodeHash());
        }
        String url = inviteUrl(code);
        return new ClassroomInvite(classroom.getSubjectLevel(), classroom.getAcademicYear(), classroom.getTerm(),
                code, url, replacedLegacyCode);
    }

    private String inviteUrl(String code) {
        return studentBaseUrl + "/join?code=" + URLEncoder.encode(code, StandardCharsets.UTF_8);
    }

    public CreatedClassroom create(long teacherId, CreateClassroomDetails details) {
        String name = details == null ? null : details.name();
        if (name == null || name.isBlank() || name.length() > 100) {
            throw new InvalidClassNameException();
        }
        if (details.academicYear() == null || details.academicYear().isBlank() || details.academicYear().length() > 20
                || details.term() == null || details.term().isBlank() || details.term().length() > 40
                || (details.subjectLevel() != null && details.subjectLevel().length() > 100)
                || details.submissionRule() == null || !java.util.Set.of("flexible", "one_attempt").contains(details.submissionRule())
                || details.defaultRubric() == null || !java.util.Set.of("general", "knowledge", "skills").contains(details.defaultRubric())) {
            throw new InvalidClassSettingsException();
        }
        String normalizedName = name.trim();
        for (int attempt = 0; attempt < 5; attempt++) {
            String code = newCode();
            String hash = joinCodeCipher.lookupHash(code);
            try {
                if (repository.existsByJoinCodeHash(sha256(code))) continue;
                var encrypted = joinCodeCipher.encrypt(code, hash);
                var classroom = new ClassroomEntity(teacherId, normalizedName,
                        details.subjectLevel() == null ? "" : details.subjectLevel().trim(), details.academicYear().trim(),
                        details.term().trim(), details.submissionRule(), details.defaultRubric(), hash,
                        encrypted.ciphertext(), encrypted.nonce(), encrypted.keyVersion());
                long id = repository.saveAndFlush(classroom).getId();
                return new CreatedClassroom(id, normalizedName, code,
                        classroom.getSubjectLevel(), classroom.getAcademicYear(), classroom.getTerm(),
                        classroom.getSubmissionRule(), classroom.getDefaultRubric());
            } catch (DataIntegrityViolationException collision) {
                if (!repository.existsByJoinCodeHash(hash)) throw collision;
            }
        }
        throw new IllegalStateException("Could not generate a unique class code");
    }

    public CreatedClassroom create(long teacherId, String name) {
        return create(teacherId, new CreateClassroomDetails(name, "", "Unspecified", "Full year", "flexible", "general"));
    }

    public List<ClassroomSummary> listForTeacher(long teacherId) {
        return repository.findSummariesByTeacherId(teacherId);
    }

    static String sha256(String value) {
        try {
            return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256")
                    .digest(value.getBytes(StandardCharsets.UTF_8)));
        } catch (NoSuchAlgorithmException impossible) {
            throw new IllegalStateException("SHA-256 is unavailable", impossible);
        }
    }

    private String newCode() {
        StringBuilder result = new StringBuilder(8);
        for (int i = 0; i < 8; i++) result.append(CODE_ALPHABET.charAt(RANDOM.nextInt(CODE_ALPHABET.length())));
        return result.toString();
    }

    public record CreateClassroomDetails(String name, String subjectLevel, String academicYear, String term, String submissionRule, String defaultRubric) {}
    public record CreatedClassroom(long id, String name, String joinCode, String subjectLevel, String academicYear, String term, String submissionRule, String defaultRubric) {}
    public record ClassroomInvite(String subjectLevel, String academicYear, String term,
            String joinCode, String inviteUrl, boolean replacedLegacyCode) {}

    public String generateInviteQr(long teacherId, long classroomId) {
        ClassroomInvite invite = ensureInvite(teacherId, classroomId);
        return invite == null ? null : qrCodeGenerator.asDataUri(invite.inviteUrl());
    }

    public static class InvalidClassNameException extends RuntimeException {
        public InvalidClassNameException() { super("Class name must contain 1 to 100 characters"); }
    }
    public static class InvalidClassSettingsException extends RuntimeException {
        public InvalidClassSettingsException() { super("Class settings are invalid"); }
    }
}
