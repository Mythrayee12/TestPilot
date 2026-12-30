package com.testpilot.testcase.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import java.util.UUID;

@Entity
@Table(name = "test_steps")
public class TestStep {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "test_case_id", nullable = false)
    private TestCase testCase;

    @Column(name = "step_number", nullable = false)
    private int stepNumber;

    @Column(name = "action", nullable = false)
    private String action;

    @Column(name = "test_data")
    private String testData;

    @Column(name = "expected_result", nullable = false)
    private String expectedResult;

    protected TestStep() {
    }

    public TestStep(TestCase testCase, int stepNumber, String action, String testData, String expectedResult) {
        this.testCase = testCase;
        this.stepNumber = stepNumber;
        this.action = action;
        this.testData = testData;
        this.expectedResult = expectedResult;
    }

    public UUID getId() {
        return id;
    }

    public int getStepNumber() {
        return stepNumber;
    }

    public String getAction() {
        return action;
    }

    public String getTestData() {
        return testData;
    }

    public String getExpectedResult() {
        return expectedResult;
    }
}
