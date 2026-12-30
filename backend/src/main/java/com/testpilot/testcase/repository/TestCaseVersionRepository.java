package com.testpilot.testcase.repository;

import com.testpilot.testcase.entity.TestCaseVersion;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface TestCaseVersionRepository extends JpaRepository<TestCaseVersion, UUID> {

    List<TestCaseVersion> findByTestCaseIdOrderByVersionNumberDesc(UUID testCaseId);

    Optional<TestCaseVersion> findByTestCaseIdAndVersionNumber(UUID testCaseId, int versionNumber);
}
