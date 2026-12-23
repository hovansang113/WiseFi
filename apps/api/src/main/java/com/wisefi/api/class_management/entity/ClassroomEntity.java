package com.wisefi.api.class_management.entity;

import java.time.Instant;
import java.util.HashSet;
import java.util.Set;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.OneToMany;
import jakarta.persistence.Table;

@Entity
@Table(name = "classrooms")
public class ClassroomEntity {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "teacher_id", nullable = false)
    private Long teacherId;

    @Column(nullable = false, columnDefinition = "TEXT")
    private String name;

    @Column(name = "subject_level", nullable = false, length = 100)
    private String subjectLevel;

    @Column(name = "academic_year", nullable = false, length = 20)
    private String academicYear;

    @Column(nullable = false, length = 40)
    private String term;

    @Column(name = "submission_rule", nullable = false, length = 32)
    private String submissionRule;

    @Column(name = "default_rubric", nullable = false, length = 32)
    private String defaultRubric;

    @Column(name = "join_code_hash", nullable = false, unique = true, length = 255)
    private String joinCodeHash;

    @Column(name = "join_code_ciphertext", length = 255)
    private String joinCodeCiphertext;

    @Column(name = "join_code_nonce", length = 24)
    private String joinCodeNonce;

    @Column(name = "join_code_key_version")
    private Integer joinCodeKeyVersion;

    @Column(name = "created_at", nullable = false, insertable = false, updatable = false)
    private Instant createdAt;

    @Column(name = "archived_at")
    private Instant archivedAt;

    @OneToMany(mappedBy = "classroom", fetch = FetchType.LAZY)
    private Set<ClassroomMemberEntity> members = new HashSet<>();

    protected ClassroomEntity() {}

    public ClassroomEntity(long teacherId, String name, String subjectLevel, String academicYear,
            String term, String submissionRule, String defaultRubric, String joinCodeHash) {
        this(teacherId, name, subjectLevel, academicYear, term, submissionRule, defaultRubric, joinCodeHash, null, null, null);
    }

    public ClassroomEntity(long teacherId, String name, String subjectLevel, String academicYear,
            String term, String submissionRule, String defaultRubric, String joinCodeHash,
            String joinCodeCiphertext, String joinCodeNonce, Integer joinCodeKeyVersion) {
        this.teacherId = teacherId;
        this.name = name;
        this.subjectLevel = subjectLevel;
        this.academicYear = academicYear;
        this.term = term;
        this.submissionRule = submissionRule;
        this.defaultRubric = defaultRubric;
        this.joinCodeHash = joinCodeHash;
        this.joinCodeCiphertext = joinCodeCiphertext;
        this.joinCodeNonce = joinCodeNonce;
        this.joinCodeKeyVersion = joinCodeKeyVersion;
    }

    public Long getId() { return id; }
    public Long getTeacherId() { return teacherId; }
    public String getName() { return name; }
    public String getSubjectLevel() { return subjectLevel; }
    public String getAcademicYear() { return academicYear; }
    public String getTerm() { return term; }
    public String getSubmissionRule() { return submissionRule; }
    public String getDefaultRubric() { return defaultRubric; }
    public String getJoinCodeHash() { return joinCodeHash; }
    public String getJoinCodeCiphertext() { return joinCodeCiphertext; }
    public String getJoinCodeNonce() { return joinCodeNonce; }
    public Integer getJoinCodeKeyVersion() { return joinCodeKeyVersion; }
    public boolean hasEncryptedJoinCode() {
        return joinCodeCiphertext != null && joinCodeNonce != null && joinCodeKeyVersion != null;
    }
    public void assignEncryptedJoinCode(String ciphertext, String nonce, int keyVersion, String joinCodeHash) {
        this.joinCodeCiphertext = ciphertext;
        this.joinCodeNonce = nonce;
        this.joinCodeKeyVersion = keyVersion;
        this.joinCodeHash = joinCodeHash;
    }
    public Instant getCreatedAt() { return createdAt; }
    public Instant getArchivedAt() { return archivedAt; }
}
