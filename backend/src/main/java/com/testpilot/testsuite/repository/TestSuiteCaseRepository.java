package com.testpilot.testsuite.repository;

import com.testpilot.testsuite.entity.TestSuiteCase;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface TestSuiteCaseRepository extends JpaRepository<TestSuiteCase, UUID> {

    @EntityGraph(attributePaths = {"testCase", "testCase.module"})
    @Query("SELECT sc FROM TestSuiteCase sc WHERE sc.suite.id = :suiteId ORDER BY sc.displayOrder ASC")
    List<TestSuiteCase> findAllBySuiteIdWithTestCase(@Param("suiteId") UUID suiteId);

    Optional<TestSuiteCase> findBySuiteIdAndTestCaseId(UUID suiteId, UUID testCaseId);

    boolean existsBySuiteIdAndTestCaseId(UUID suiteId, UUID testCaseId);

    @Query("SELECT COALESCE(MAX(sc.displayOrder), -1) FROM TestSuiteCase sc WHERE sc.suite.id = :suiteId")
    int findMaxDisplayOrder(@Param("suiteId") UUID suiteId);

    long countBySuiteId(UUID suiteId);
}
