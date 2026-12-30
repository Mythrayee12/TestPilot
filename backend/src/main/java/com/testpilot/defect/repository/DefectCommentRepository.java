package com.testpilot.defect.repository;

import com.testpilot.defect.entity.DefectComment;
import java.util.List;
import java.util.UUID;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface DefectCommentRepository extends JpaRepository<DefectComment, UUID> {

    @EntityGraph(attributePaths = "author")
    @Query("SELECT c FROM DefectComment c WHERE c.defect.id = :defectId ORDER BY c.createdAt ASC")
    List<DefectComment> findByDefectIdWithAuthor(@Param("defectId") UUID defectId);
}
