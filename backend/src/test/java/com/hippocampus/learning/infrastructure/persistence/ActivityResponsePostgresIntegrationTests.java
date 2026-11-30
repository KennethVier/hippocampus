package com.hippocampus.learning.infrastructure.persistence;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.sql.SQLException;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.CyclicBarrier;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.aop.support.AopUtils;
import org.springframework.context.ConfigurableApplicationContext;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.transaction.support.TransactionSynchronizationManager;

import com.hippocampus.identity.domain.AuthenticatedUser;
import com.hippocampus.identity.infrastructure.persistence.UserRepository;
import com.hippocampus.learning.application.*;
import com.hippocampus.learning.domain.*;
import com.hippocampus.learning.port.ActivityResponseContractRepository;
import com.hippocampus.learning.port.ResponseEvaluationPort;
import com.hippocampus.learning.port.StudyMissionRepository;
import com.hippocampus.progress.domain.StudentAttempt;
import com.hippocampus.progress.port.StudentAttemptRepository;
import com.hippocampus.shared.application.error.ApplicationNotFoundException;
import com.hippocampus.testing.PostgresIntegrationTestSupport;
import com.hippocampus.testing.security.OwnershipTestUsers;

class ActivityResponsePostgresIntegrationTests extends PostgresIntegrationTestSupport {
    private static final Instant BEFORE = Instant.parse("2026-11-04T00:00:00Z");
    private static final Instant NOW = BEFORE.plusSeconds(60);

    @BeforeEach
    void resetDatabase() throws SQLException {
        resetPostgresSchema();
    }

    @Test
    void concurrentEvaluatedSubmissionsPersistExactlyOneAttemptAndRejectReplay() throws Exception {
        try (var context = startApplicationWithFlyway()) {
            var f = fixture(context);
            var barrier = new CyclicBarrier(2);
            var calls = new AtomicInteger();
            ResponseEvaluationPort evaluator = request -> {
                assertThat(TransactionSynchronizationManager.isActualTransactionActive()).isFalse();
                calls.incrementAndGet();
                try {
                    // Both submissions have read the same snapshot before either can persist.
                    barrier.await(15, TimeUnit.SECONDS);
                } catch (Exception failure) {
                    throw new IllegalStateException(failure);
                }
                return evaluated();
            };
            var useCase = useCase(context, f.owner(), evaluator);
            try (var workers = Executors.newFixedThreadPool(2)) {
                var first = workers.submit(() -> submit(useCase, f));
                var second = workers.submit(() -> submit(useCase, f));
                var outcomes = List.of(first.get(30, TimeUnit.SECONDS), second.get(30, TimeUnit.SECONDS));
                assertThat(outcomes.stream().filter(SubmitActivityResponseUseCase.Result.class::isInstance))
                        .as("one successful commit from %s", outcomes).hasSize(1);
                assertThat(outcomes.stream().filter(ActivityResponseException.class::isInstance)
                        .map(ActivityResponseException.class::cast).map(ActivityResponseException::reason).toList())
                        .containsExactly(ActivityResponseException.Reason.STALE_SUBMISSION);
                var winner = outcomes.stream().filter(SubmitActivityResponseUseCase.Result.class::isInstance)
                        .map(SubmitActivityResponseUseCase.Result.class::cast).findFirst().orElseThrow();
                assertThat(winner.attempt().attemptNumber()).isOne();
                assertThat(winner.outcome()).isEqualTo("CORRECT");
            }
            assertThat(calls).hasValue(2);
            assertThatThrownBy(() -> useCase.execute(command(f)))
                    .isInstanceOf(ActivityResponseException.class)
                    .extracting(e -> ((ActivityResponseException) e).reason())
                    .isEqualTo(ActivityResponseException.Reason.ACTIVITY_ALREADY_COMPLETED);
            assertThat(calls).hasValue(2);
            assertThat(count(context)).isOne();
            var attempts = context.getBean(StudentAttemptRepository.class).findOwnedByActivity(f.activity(), f.owner());
            assertThat(attempts).singleElement().satisfies(a -> {
                assertThat(a.attemptNumber()).isOne();
                assertThat(a.userId()).isEqualTo(f.owner());
                assertThat(a.responseText()).isEqualTo("The delay allows ventricular filling.");
                assertThat(a.evaluationStatus()).isEqualTo("CORRECT");
            });
            assertThat(reload(context, f).activities().getFirst().status()).isEqualTo("COMPLETED");
            assertThat(reload(context, f).updatedAt()).isEqualTo(NOW);
        }
    }

    @Test
    void foreignSubmissionAndDirectAttemptAppendCannotReadOrChangeOwnedState() throws Exception {
        try (var context = startApplicationWithFlyway()) {
            var f = fixture(context);
            var calls = new AtomicInteger();
            var foreign = useCase(context, f.foreignOwner(), request -> { calls.incrementAndGet(); return evaluated(); });
            assertThatThrownBy(() -> foreign.execute(command(f)))
                    .isInstanceOf(ApplicationNotFoundException.class)
                    .hasMessage("Study mission was not found.");
            var missions = context.getBean(StudyMissionRepository.class);
            var attempts = context.getBean(StudentAttemptRepository.class);
            assertThat(missions.findOwnedById(f.mission(), f.foreignOwner())).isEmpty();
            assertThat(missions.findOwnedByIdForUpdate(f.mission(), f.foreignOwner())).isEmpty();
            assertThatThrownBy(() -> attempts.append(new StudentAttempt(UUID.randomUUID(), f.foreignOwner(),
                    f.activity(), 1, "Foreign response", null, NOW, "CORRECT", null, null, NOW)))
                    .isInstanceOf(org.springframework.dao.InvalidDataAccessApiUsageException.class)
                    .hasCauseInstanceOf(IllegalArgumentException.class);
            assertThat(calls).hasValue(0);
            assertThat(count(context)).isZero();
            assertThat(reload(context, f)).isEqualTo(f.original());
            useCase(context, f.owner(), request -> evaluated()).execute(command(f));
            assertThat(attempts.findOwnedByActivity(f.activity(), f.foreignOwner())).isEmpty();
            assertThat(attempts.findOwnedByActivity(f.activity(), f.owner())).hasSize(1);
            assertThat(count(context)).isOne();
        }
    }

    @Test
    void deferredDatabaseFailureRollsBackAttemptActivityAndMissionThenRetrySucceeds() throws Exception {
        try (var context = startApplicationWithFlyway()) {
            var f = fixture(context);
            var persistence = context.getBean(PersistActivityResponse.class);
            assertThat(AopUtils.isAopProxy(persistence)).isTrue();
            var jdbc = context.getBean(JdbcTemplate.class);
            // A commit-time failure occurs after the JDBC insert AND JPA mission/activity flushes.
            // Seeing both writes in the trigger proves the test reached the intended failure point.
            jdbc.execute("""
                    CREATE FUNCTION reject_submission_commit() RETURNS trigger LANGUAGE plpgsql AS $$
                    BEGIN
                      IF EXISTS (SELECT 1 FROM student_attempts a JOIN learning_activities l
                          ON l.id = a.learning_activity_id WHERE l.study_mission_id = NEW.id
                          AND l.status = 'COMPLETED') THEN
                        RAISE EXCEPTION 'forced rollback after attempt and activity writes';
                      END IF;
                      RETURN NEW;
                    END $$
                    """);
            jdbc.execute("""
                    CREATE CONSTRAINT TRIGGER reject_submission_commit AFTER UPDATE ON study_missions
                    DEFERRABLE INITIALLY DEFERRED FOR EACH ROW EXECUTE FUNCTION reject_submission_commit()
                    """);
            var useCase = useCase(context, f.owner(), request -> evaluated());
            assertThatThrownBy(() -> useCase.execute(command(f)))
                    .hasStackTraceContaining("forced rollback after attempt and activity writes");
            assertThat(count(context)).isZero();
            assertThat(context.getBean(StudentAttemptRepository.class).findOwnedByActivity(f.activity(), f.owner())).isEmpty();
            assertThat(reload(context, f)).isEqualTo(f.original());
            jdbc.execute("DROP TRIGGER reject_submission_commit ON study_missions");
            var retry = useCase.execute(command(f));
            assertThat(retry.attempt().attemptNumber()).isOne();
            assertThat(count(context)).isOne();
            assertThat(reload(context, f).activities().getFirst().status()).isEqualTo("COMPLETED");
        }
    }

    private static Object submit(SubmitActivityResponseUseCase useCase, Fixture f) {
        try { return useCase.execute(command(f)); }
        catch (ActivityResponseException failure) { return failure; }
    }

    private static SubmitActivityResponseUseCase.Command command(Fixture f) {
        return new SubmitActivityResponseUseCase.Command(f.mission(), f.activity(),
                "The delay allows ventricular filling.", null, null);
    }

    private static ResponseEvaluationPort.Result evaluated() {
        return new ResponseEvaluationPort.Result(ResponseEvaluationPort.Outcome.CORRECT,
                List.of("Ventricular filling"), List.of(), List.of(), "The delay allows filling.",
                ResponseEvaluationPort.Certainty.SUFFICIENT, ResponseEvaluationPort.RecommendedAction.CONTINUE, true);
    }

    private static SubmitActivityResponseUseCase useCase(ConfigurableApplicationContext context, UUID user,
            ResponseEvaluationPort evaluator) {
        ActivityResponseContractRepository contracts = (activity, artifact, owner) -> Optional.of(
                new ActivityResponseContractRepository.ResponseContract("Why AV delay?",
                        List.of("Ventricular filling"), "The delay allows filling.", null, "Reference answer"));
        return new SubmitActivityResponseUseCase(() -> new AuthenticatedUser(user),
                context.getBean(StudyMissionRepository.class), context.getBean(StudentAttemptRepository.class),
                contracts, evaluator, context.getBean(LearningEngine.class), new StudyMissionLearningStateAssembler(),
                context.getBean(PersistActivityResponse.class), Clock.fixed(NOW, ZoneOffset.UTC));
    }

    private static Fixture fixture(ConfigurableApplicationContext context) {
        var users = OwnershipTestUsers.persistWith(context.getBean(UserRepository.class), "response-postgres");
        var jdbc = context.getBean(JdbcTemplate.class);
        var subject = UUID.randomUUID();
        var topic = UUID.randomUUID();
        jdbc.update("INSERT INTO subjects (id, user_id, name, status, created_at, updated_at) VALUES (?, ?, 'Physiology', 'ACTIVE', ?, ?)",
                subject, users.userA().userId(), java.sql.Timestamp.from(BEFORE), java.sql.Timestamp.from(BEFORE));
        jdbc.update("INSERT INTO topics (id, subject_id, name, status, created_at, updated_at) VALUES (?, ?, 'Cardiac', 'ACTIVE', ?, ?)",
                topic, subject, java.sql.Timestamp.from(BEFORE), java.sql.Timestamp.from(BEFORE));
        var objective = new LearningObjective(UUID.randomUUID(), "Explain AV delay", "av-delay",
                "AV delay", 1, LearningObjectiveStatus.ACTIVE, BEFORE);
        var activity = new LearningActivity(UUID.randomUUID(), objective.id(), LearningActivityType.RETRIEVE,
                LearningActionType.RETRIEVE, null, null, "ACTIVE", LearningDifficulty.FOUNDATIONAL, 1, null,
                false, BEFORE, null, BEFORE, Set.of());
        var mission = new StudyMission(UUID.randomUUID(), users.userA().userId(), topic, null, StudyMissionStatus.ACTIVE,
                LearningStage.RETRIEVAL, StudyMissionGroundingMode.GENERAL_KNOWLEDGE, 30, BEFORE, null, null,
                activity.id(), List.of(), List.of(objective), List.of(activity), BEFORE, BEFORE);
        var saved = context.getBean(StudyMissionRepository.class).save(mission);
        return new Fixture(users.userA().userId(), users.userB().userId(), saved.id(), activity.id(), saved);
    }

    private static int count(ConfigurableApplicationContext context) {
        return context.getBean(JdbcTemplate.class).queryForObject("SELECT count(*) FROM student_attempts", Integer.class);
    }

    private static StudyMission reload(ConfigurableApplicationContext context, Fixture f) {
        return context.getBean(StudyMissionRepository.class).findOwnedById(f.mission(), f.owner()).orElseThrow();
    }

    private record Fixture(UUID owner, UUID foreignOwner, UUID mission, UUID activity, StudyMission original) {}
}
