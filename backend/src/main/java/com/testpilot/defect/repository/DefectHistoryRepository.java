package com.testpilot.defect.repository;

import com.testpilot.defect.entity.DefectHistory;
import java.util.List;
import java.util.UUID;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface DefectHistoryRepository extends JpaRepository<DefectHistory, UUID> {

    @EntityGraph(attributePaths = "changedBy")
    @Query("SELECT h FROM DefectHistory h WHERE h.defect.id = :defectId ORDER BY h.changedAt ASC")
    List<DefectHistory> findByDefectIdWithActor(@Param("defectId") UUID defectId);
}
