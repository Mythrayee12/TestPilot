package com.testpilot.defect.entity;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;

class DefectStatusTest {

    @Test
    void allowsExpectedLifecycleAndReopenTransitions() {
        assertThat(DefectStatus.OPEN.canTransitionTo(DefectStatus.IN_PROGRESS)).isTrue();
        assertThat(DefectStatus.IN_PROGRESS.canTransitionTo(DefectStatus.RESOLVED)).isTrue();
        assertThat(DefectStatus.RESOLVED.canTransitionTo(DefectStatus.VERIFIED)).isTrue();
        assertThat(DefectStatus.VERIFIED.canTransitionTo(DefectStatus.CLOSED)).isTrue();
        assertThat(DefectStatus.CLOSED.canTransitionTo(DefectStatus.REOPENED)).isTrue();
        assertThat(DefectStatus.REOPENED.canTransitionTo(DefectStatus.IN_PROGRESS)).isTrue();
    }

    @Test
    void rejectsInvalidTransitions() {
        assertThat(DefectStatus.OPEN.canTransitionTo(DefectStatus.CLOSED)).isFalse();
        assertThat(DefectStatus.OPEN.canTransitionTo(DefectStatus.RESOLVED)).isFalse();
        assertThat(DefectStatus.CLOSED.canTransitionTo(DefectStatus.IN_PROGRESS)).isFalse();
        assertThat(DefectStatus.RESOLVED.canTransitionTo(DefectStatus.CLOSED)).isFalse();
    }
}
