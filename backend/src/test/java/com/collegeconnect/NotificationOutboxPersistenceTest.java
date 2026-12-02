package com.collegeconnect;

import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.collegeconnect.entity.NotificationOutbox;
import com.collegeconnect.entity.StudentProfile;
import java.time.Instant;
import org.junit.jupiter.api.Test;

class NotificationOutboxPersistenceTest {

    @Test
    void pendingEventRequiresParentRecipient() {
        assertThatThrownBy(() -> new NotificationOutbox(
                org.mockito.Mockito.mock(StudentProfile.class),
                null,
                "ATTENDANCE",
                1L,
                "TPL-ATT-ABSENT",
                "{}",
                "attendance:1",
                "PENDING",
                Instant.now()))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("requires a parent recipient");
    }

    @Test
    void skippedNoOptinEventMayBeAdminVisibleWithoutParent() {
        NotificationOutbox event = new NotificationOutbox(
                org.mockito.Mockito.mock(StudentProfile.class),
                null,
                "ATTENDANCE",
                1L,
                "TPL-ATT-ABSENT",
                "{}",
                "attendance:1:none",
                "SKIPPED_NO_OPTIN",
                Instant.now());
        org.assertj.core.api.Assertions.assertThat(event.getParent()).isNull();
    }
}
