package com.hippocampus.progress.infrastructure.persistence;

import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verifyNoInteractions;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.jdbc.core.simple.JdbcClient;
import com.hippocampus.progress.domain.StudentAttempt;

class StudentAttemptWriteGuardTests {
    @Test
    void rejectsLegacyAndUnknownNewGradesBeforeDatabaseAccess() {
        var jdbc = mock(JdbcClient.class);
        var repository = new JdbcStudentAttemptRepository(jdbc);
        var now = Instant.parse("2026-11-03T00:00:00Z");
        for (String grade : List.of("PARTIAL", "LEGACY_PARTIAL", "UNCERTAIN", "PENDING", "UNKNOWN")) {
            var attempt = new StudentAttempt(UUID.randomUUID(), UUID.randomUUID(), UUID.randomUUID(),
                    1, "Response", null, now, grade, null, null, now);
            assertThatThrownBy(() -> repository.append(attempt)).isInstanceOf(IllegalArgumentException.class)
                    .hasMessageContaining("binary grade");
        }
        verifyNoInteractions(jdbc);
    }
}
