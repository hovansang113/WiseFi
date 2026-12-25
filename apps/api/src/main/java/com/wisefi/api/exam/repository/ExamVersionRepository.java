package com.wisefi.api.exam.repository;

import java.util.List;
import java.util.Optional;

import com.wisefi.api.exam.entity.ExamVersionEntity;
import jakarta.persistence.LockModeType;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface ExamVersionRepository extends JpaRepository<ExamVersionEntity, Long> {
	String OWNED_VERSION = """
			from ExamVersionEntity version
			join ExamEntity exam on exam.id = version.examId
			where exam.ownerTeacherId = :teacherId
			""";

	interface Summary {
		Long getVersionId();
		String getTitle();
		java.time.Instant getApprovedAt();
	}

	@Query("select version.id as versionId, version.title as title, version.approvedAt as approvedAt "
			+ OWNED_VERSION + " order by version.id desc")
	List<Summary> findOwnedSummaries(@Param("teacherId") long teacherId, Pageable pageable);

	@Query("select version " + OWNED_VERSION + " and version.id = :versionId")
	Optional<ExamVersionEntity> findOwned(@Param("teacherId") long teacherId, @Param("versionId") long versionId);

	@Lock(LockModeType.PESSIMISTIC_WRITE)
	@Query("select version " + OWNED_VERSION + " and version.id = :versionId")
	Optional<ExamVersionEntity> lockOwned(@Param("teacherId") long teacherId, @Param("versionId") long versionId);

	// The audio bytes are only selected in the listening endpoints, not when loading an exam version.
	@Query(value = "select listening_audio from exam_versions where id = :versionId", nativeQuery = true)
	byte[] findListeningBytes(@Param("versionId") long versionId);

	@Modifying
	@Query(value = """
			update exam_versions set listening_file_name = :fileName, listening_content_type = :contentType,
				listening_audio = :bytes, listening_max_plays = :maxPlays where id = :versionId
			""", nativeQuery = true)
	void updateListeningAudio(@Param("versionId") long versionId, @Param("fileName") String fileName,
			@Param("contentType") String contentType, @Param("bytes") byte[] bytes, @Param("maxPlays") int maxPlays);

	@Modifying
	@Query(value = "update exam_versions set listening_max_plays = :maxPlays where id = :versionId", nativeQuery = true)
	void updateListeningLimit(@Param("versionId") long versionId, @Param("maxPlays") int maxPlays);

	@Modifying
	@Query(value = """
			update exam_versions set listening_file_name = null, listening_content_type = null,
				listening_audio = null, listening_max_plays = null where id = :versionId
			""", nativeQuery = true)
	void clearListeningAudio(@Param("versionId") long versionId);
}
