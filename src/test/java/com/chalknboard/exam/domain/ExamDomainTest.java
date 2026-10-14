package com.chalknboard.exam.domain;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.chalknboard.exam.domain.model.*;
import com.chalknboard.shared.domain.BusinessRuleException;
import java.math.BigDecimal;
import java.time.Duration;
import java.time.Instant;
import java.util.UUID;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

class ExamDomainTest {

    static final Instant NOW = Instant.parse("2026-10-11T09:00:00Z");

    static ExamConfig validConfig() {
        return new ExamConfig(3600, 60, BigDecimal.ONE, true, false, false, false,
                true, 3, 900, 60, true, false, null);
    }

    static ExamWindow windowStartingIn(Duration offset, Duration length) {
        return new ExamWindow(NOW.plus(offset), NOW.plus(offset).plus(length));
    }

    static Exam draft(ExamWindow window) {
        return Exam.create(UUID.randomUUID(), "Maths Mock", ExamType.MOCK, "<p>Read carefully</p>",
                validConfig(), window, UUID.randomUUID(), NOW);
    }

    static void assertCode(Runnable action, String code) {
        assertThatThrownBy(action::run)
                .isInstanceOf(BusinessRuleException.class)
                .satisfies(e -> assertThat(((BusinessRuleException) e).code()).isEqualTo(code));
    }

    @Nested
    class ConfigTests {

        @Test
        void acceptsValidConfig() {
            assertThat(validConfig().umbrellaDurationSecs()).isEqualTo(3600);
        }

        @Test
        void umbrellaShorterThanFiveMinutesIsRejected() {
            assertCode(() -> new ExamConfig(299, 60, BigDecimal.ONE, true, false, false, false,
                    true, 3, 900, 60, true, false, null), "UMBRELLA_TOO_SHORT");
        }

        @Test
        void recoveryAttemptsMustBeBetweenOneAndThree() {
            assertCode(() -> new ExamConfig(3600, 60, BigDecimal.ONE, true, false, false, false,
                    true, 0, 900, 60, true, false, null), "INVALID_RECOVERY_ATTEMPTS");
            assertCode(() -> new ExamConfig(3600, 60, BigDecimal.ONE, true, false, false, false,
                    true, 4, 900, 60, true, false, null), "INVALID_RECOVERY_ATTEMPTS");
        }

        @Test
        void graceWindowMustBeAtLeastSixtySeconds() {
            assertCode(() -> new ExamConfig(3600, 60, BigDecimal.ONE, true, false, false, false,
                    true, 3, 59, 60, true, false, null), "GRACE_WINDOW_TOO_SHORT");
        }

        @Test
        void questionTimerMustBePositive() {
            assertCode(() -> new ExamConfig(3600, 0, BigDecimal.ONE, true, false, false, false,
                    true, 3, 900, 60, true, false, null), "INVALID_QUESTION_TIMER");
        }

        @Test
        void marksMustBePositive() {
            assertCode(() -> new ExamConfig(3600, 60, BigDecimal.ZERO, true, false, false, false,
                    true, 3, 900, 60, true, false, null), "INVALID_MARKS");
            assertCode(() -> new ExamConfig(3600, 60, null, true, false, false, false,
                    true, 3, 900, 60, true, false, null), "INVALID_MARKS");
        }
    }

    @Nested
    class WindowTests {

        @Test
        void rejectsMissingBounds() {
            assertCode(() -> new ExamWindow(null, NOW), "EXAM_SCHEDULE_NOT_SET");
            assertCode(() -> new ExamWindow(NOW, null), "EXAM_SCHEDULE_NOT_SET");
        }

        @Test
        void rejectsEndNotAfterStart() {
            assertCode(() -> new ExamWindow(NOW, NOW), "EXAM_WINDOW_INVALID");
            assertCode(() -> new ExamWindow(NOW, NOW.minusSeconds(1)), "EXAM_WINDOW_INVALID");
        }

        @Test
        void isOpenInclusiveOfBothEnds() {
            ExamWindow window = new ExamWindow(NOW, NOW.plusSeconds(60));

            assertThat(window.isOpenAt(NOW)).isTrue();
            assertThat(window.isOpenAt(NOW.plusSeconds(60))).isTrue();
            assertThat(window.isOpenAt(NOW.minusSeconds(1))).isFalse();
            assertThat(window.isOpenAt(NOW.plusSeconds(61))).isFalse();
        }

        @Test
        void opensWithin24hBoundary() {
            ExamWindow inTwentyFourHours = new ExamWindow(NOW.plus(Duration.ofHours(24)), NOW.plus(Duration.ofHours(25)));
            ExamWindow inTwentyFiveHours = new ExamWindow(NOW.plus(Duration.ofHours(25)), NOW.plus(Duration.ofHours(26)));

            assertThat(inTwentyFourHours.opensWithin24hOf(NOW)).isTrue();
            assertThat(inTwentyFiveHours.opensWithin24hOf(NOW)).isFalse();
        }

        @Test
        void detectsEndedAndStarted() {
            ExamWindow window = new ExamWindow(NOW, NOW.plusSeconds(60));

            assertThat(window.hasEndedBy(NOW.plusSeconds(61))).isTrue();
            assertThat(window.hasEndedBy(NOW.plusSeconds(60))).isFalse();
            assertThat(window.startsBefore(NOW.plusSeconds(1))).isTrue();
            assertThat(window.startsBefore(NOW)).isFalse();
        }
    }

    @Nested
    class CreationTests {

        @Test
        void newExamIsDraftWithSanitisedInstructions() {
            Exam exam = Exam.create(UUID.randomUUID(), "  Physics  ", ExamType.FINAL,
                    "<p>Hi</p><script>alert(1)</script>", validConfig(), null, UUID.randomUUID(), NOW);

            assertThat(exam.getStatus()).isEqualTo(ExamState.DRAFT);
            assertThat(exam.getName()).isEqualTo("Physics");
            assertThat(exam.getInstructions()).contains("<p>Hi</p>").doesNotContain("script");
            assertThat(exam.isEditable()).isTrue();
            assertThat(exam.getCreatedAt()).isEqualTo(NOW);
        }

        @Test
        void blankNameIsRejected() {
            assertCode(() -> Exam.create(UUID.randomUUID(), "   ", ExamType.MOCK, null,
                    validConfig(), null, null, NOW), "EXAM_NAME_REQUIRED");
        }

        @Test
        void nullInstructionsAreAllowed() {
            assertThat(Exam.create(UUID.randomUUID(), "X", ExamType.MOCK, null,
                    validConfig(), null, null, NOW).getInstructions()).isNull();
        }
    }

    @Nested
    class PublishTests {

        @Test
        void publishMovesDraftToPublished() {
            Exam exam = draft(windowStartingIn(Duration.ofDays(2), Duration.ofHours(1)));

            exam.publish(NOW);

            assertThat(exam.getStatus()).isEqualTo(ExamState.PUBLISHED);
        }

        @Test
        void publishWithoutScheduleFails() {
            Exam exam = draft(null);

            assertCode(() -> exam.publish(NOW), "EXAM_SCHEDULE_NOT_SET");
        }

        @Test
        void publishWithStartInThePastFails() {
            Exam exam = draft(new ExamWindow(NOW.minusSeconds(10), NOW.plusSeconds(3600)));

            assertCode(() -> exam.publish(NOW), "EXAM_WINDOW_IN_PAST");
        }

        @Test
        void publishTwiceFails() {
            Exam exam = draft(windowStartingIn(Duration.ofDays(2), Duration.ofHours(1)));
            exam.publish(NOW);

            assertCode(() -> exam.publish(NOW), "EXAM_NOT_IN_STATE_DRAFT");
        }
    }

    @Nested
    class LifecycleTests {

        @Test
        void publishedExamStaysPublishedUntilWithin24Hours() {
            Exam exam = publishedWithStartIn(Duration.ofHours(30));

            exam.activateIfDue(NOW);

            assertThat(exam.getStatus()).isEqualTo(ExamState.PUBLISHED);
        }

        @Test
        void publishedExamBecomesScheduledInsideTheLeadWindow() {
            Exam exam = publishedWithStartIn(Duration.ofHours(12));

            exam.activateIfDue(NOW);

            assertThat(exam.getStatus()).isEqualTo(ExamState.SCHEDULED);
        }

        @Test
        void scheduledExamBecomesLiveWhenWindowOpens() {
            Exam exam = publishedWithStartIn(Duration.ofHours(12));
            exam.activateIfDue(NOW);

            exam.activateIfDue(NOW.plus(Duration.ofHours(12)));

            assertThat(exam.getStatus()).isEqualTo(ExamState.LIVE);
            assertThat(exam.isLive()).isTrue();
        }

        @Test
        void publishedExamWhoseWindowIsAlreadyOpenGoesStraightThroughToLive() {
            Exam exam = publishedWithStartIn(Duration.ofHours(1));

            exam.activateIfDue(NOW.plus(Duration.ofHours(1)));

            assertThat(exam.getStatus()).isEqualTo(ExamState.LIVE);
        }

        @Test
        void pauseAndResumeOnlyWorkOnLiveAndPausedExams() {
            Exam exam = liveExam();

            exam.pause(NOW);
            assertThat(exam.getStatus()).isEqualTo(ExamState.PAUSED);
            exam.resume(NOW);
            assertThat(exam.getStatus()).isEqualTo(ExamState.LIVE);
        }

        @Test
        void pausingANonLiveExamFails() {
            Exam exam = publishedWithStartIn(Duration.ofHours(12));

            assertCode(() -> exam.pause(NOW), "EXAM_NOT_IN_STATE_LIVE");
        }

        @Test
        void resumingANonPausedExamFails() {
            assertCode(() -> liveExam().resume(NOW), "EXAM_NOT_IN_STATE_PAUSED");
        }

        @Test
        void completeWorksFromLiveAndPaused() {
            Exam live = liveExam();
            live.complete(NOW);
            assertThat(live.getStatus()).isEqualTo(ExamState.COMPLETED);

            Exam paused = liveExam();
            paused.pause(NOW);
            paused.complete(NOW);
            assertThat(paused.getStatus()).isEqualTo(ExamState.COMPLETED);
        }

        @Test
        void completeFromDraftFails() {
            assertCode(() -> draft(null).complete(NOW), "EXAM_NOT_IN_STATE_LIVE");
        }

        @Test
        void archiveOnlyAfterCompletion() {
            Exam exam = liveExam();
            assertCode(() -> exam.archive(NOW), "EXAM_NOT_IN_STATE_COMPLETED");

            exam.complete(NOW);
            exam.archive(NOW);
            assertThat(exam.getStatus()).isEqualTo(ExamState.ARCHIVED);
        }

        @Test
        void archivedIsTerminal() {
            Exam exam = liveExam();
            exam.complete(NOW);
            exam.archive(NOW);

            assertCode(() -> exam.complete(NOW), "EXAM_NOT_IN_STATE_LIVE");
        }

        @Test
        void isPastWindowOnlyWhenEnded() {
            Exam exam = liveExam();

            assertThat(exam.isPastWindow(NOW)).isFalse();
            assertThat(exam.isPastWindow(NOW.plus(Duration.ofHours(2)))).isFalse();
            assertThat(exam.isPastWindow(NOW.plus(Duration.ofHours(4)))).isTrue();
        }

        @Test
        void isPastWindowIsFalseWithoutSchedule() {
            assertThat(draft(null).isPastWindow(NOW)).isFalse();
        }
    }

    @Nested
    class EditTests {

        @Test
        void draftCanBeEdited() {
            Exam exam = draft(null);

            exam.edit("Renamed", "<b>new</b>", validConfig(),
                    windowStartingIn(Duration.ofDays(3), Duration.ofHours(2)), NOW.plusSeconds(5));

            assertThat(exam.getName()).isEqualTo("Renamed");
            assertThat(exam.getWindow()).isNotNull();
            assertThat(exam.getUpdatedAt()).isEqualTo(NOW.plusSeconds(5));
        }

        @Test
        void publishedExamCannotBeEdited() {
            Exam exam = publishedWithStartIn(Duration.ofDays(2));

            assertCode(() -> exam.edit("X", null, validConfig(), null, NOW), "EXAM_NOT_IN_STATE_DRAFT");
        }
    }

    static Exam publishedWithStartIn(Duration offset) {
        Exam exam = draft(windowStartingIn(offset, Duration.ofHours(2)));
        exam.publish(NOW);
        return exam;
    }

    static Exam liveExam() {
        Exam exam = publishedWithStartIn(Duration.ofHours(1));
        exam.activateIfDue(NOW.plus(Duration.ofHours(1)));
        return exam;
    }
}
