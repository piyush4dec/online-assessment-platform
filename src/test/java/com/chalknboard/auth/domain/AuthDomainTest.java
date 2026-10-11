package com.chalknboard.auth.domain;

import com.chalknboard.shared.domain.Email;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.chalknboard.shared.domain.BusinessRuleException;
import com.chalknboard.shared.domain.UserRole;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.time.Instant;
import java.util.HexFormat;
import java.util.UUID;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

class AuthDomainTest {

    private static final Instant NOW = Instant.parse("2026-10-11T09:00:00Z");

    @Nested
    class EmailTests {

        @Test
        void normalisesToTrimmedLowercase() {
            assertThat(Email.of("  Admin@SXavier.EDU ").value()).isEqualTo("admin@sxavier.edu");
        }

        @ParameterizedTest
        @ValueSource(strings = {"plain", "no-at-sign.com", "a@b", "two@@signs.com", "space in@x.com", ""})
        void rejectsMalformedAddresses(String raw) {
            assertThatThrownBy(() -> Email.of(raw))
                    .isInstanceOf(BusinessRuleException.class)
                    .satisfies(e -> assertThat(((BusinessRuleException) e).code()).isEqualTo("INVALID_EMAIL_FORMAT"));
        }

        @Test
        void rejectsNull() {
            assertThatThrownBy(() -> Email.of(null)).isInstanceOf(BusinessRuleException.class);
        }
    }

    @Nested
    class HashedPasswordTests {

        @Test
        void hashesAndMatchesOriginalPassword() {
            HashedPassword hashed = HashedPassword.hash("correct-horse");

            assertThat(hashed.hash()).isNotEqualTo("correct-horse").startsWith("$2");
            assertThat(hashed.matches("correct-horse")).isTrue();
            assertThat(hashed.matches("wrong-horse!")).isFalse();
        }

        @Test
        void sameInputProducesDifferentHashesBecauseOfSalt() {
            assertThat(HashedPassword.hash("same-password").hash())
                    .isNotEqualTo(HashedPassword.hash("same-password").hash());
        }

        @Test
        void rejectsPasswordShorterThanEightCharacters() {
            assertThatThrownBy(() -> HashedPassword.hash("short7!"))
                    .isInstanceOf(BusinessRuleException.class)
                    .satisfies(e -> assertThat(((BusinessRuleException) e).code()).isEqualTo("PASSWORD_TOO_SHORT"));
        }

        @Test
        void rejectsNullPassword() {
            assertThatThrownBy(() -> HashedPassword.hash(null))
                    .isInstanceOf(BusinessRuleException.class);
        }

        @Test
        void matchesReturnsFalseForNullInput() {
            assertThat(HashedPassword.hash("long-enough").matches(null)).isFalse();
        }
    }

    @Nested
    class UserTests {

        private final UUID institution = UUID.randomUUID();

        @Test
        void registerCreatesActiveAdminWithHashedPassword() {
            User user = User.register(institution, "Admin@sx.edu", "password123", UserRole.INSTITUTION_ADMIN, NOW);

            assertThat(user.getId()).isNotNull();
            assertThat(user.getEmail().value()).isEqualTo("admin@sx.edu");
            assertThat(user.getRole()).isEqualTo(UserRole.INSTITUTION_ADMIN);
            assertThat(user.getInstitutionId()).isEqualTo(institution);
            assertThat(user.isActive()).isTrue();
            assertThat(user.getCreatedAt()).isEqualTo(NOW);
            assertThat(user.verifyPassword("password123")).isTrue();
        }

        @Test
        void registerRejectsCandidateRole() {
            assertThatThrownBy(() -> User.register(institution, "c@x.com", "password123", UserRole.CANDIDATE, NOW))
                    .isInstanceOf(BusinessRuleException.class)
                    .satisfies(e -> assertThat(((BusinessRuleException) e).code()).isEqualTo("INVALID_USER_ROLE"));
        }

        @Test
        void registerRejectsWeakPassword() {
            assertThatThrownBy(() -> User.register(institution, "a@x.com", "123", UserRole.INSTITUTION_ADMIN, NOW))
                    .isInstanceOf(BusinessRuleException.class)
                    .satisfies(e -> assertThat(((BusinessRuleException) e).code()).isEqualTo("PASSWORD_TOO_SHORT"));
        }

        @Test
        void resetPasswordReplacesCredential() {
            User user = User.register(institution, "a@x.com", "old-password", UserRole.INSTITUTION_ADMIN, NOW);

            user.resetPasswordWith(HashedPassword.hash("new-password"));

            assertThat(user.verifyPassword("old-password")).isFalse();
            assertThat(user.verifyPassword("new-password")).isTrue();
        }

        @Test
        void deactivatedUserIsNotActive() {
            User user = User.register(institution, "a@x.com", "password123", UserRole.INSTITUTION_ADMIN, NOW);

            user.deactivate();

            assertThat(user.isActive()).isFalse();
        }
    }

    @Nested
    class PasswordResetTokenTests {

        private final UUID userId = UUID.randomUUID();

        @Test
        void issueStoresOnlyTheSha256HashOfTheRawToken() throws Exception {
            PasswordResetToken.Issued issued = PasswordResetToken.issue(userId, NOW);

            String expectedHash = HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256")
                    .digest(issued.rawToken().getBytes(StandardCharsets.UTF_8)));
            assertThat(issued.token().tokenHash()).isEqualTo(expectedHash).isNotEqualTo(issued.rawToken());
            assertThat(issued.token().userId()).isEqualTo(userId);
        }

        @Test
        void rawTokensAreUnique() {
            assertThat(PasswordResetToken.issue(userId, NOW).rawToken())
                    .isNotEqualTo(PasswordResetToken.issue(userId, NOW).rawToken());
        }

        @Test
        void expiresOneHourAfterIssue() {
            PasswordResetToken token = PasswordResetToken.issue(userId, NOW).token();

            assertThat(token.expiresAt()).isEqualTo(NOW.plusSeconds(3600));
            assertThat(token.isValid(NOW.plusSeconds(3599))).isTrue();
            assertThat(token.isValid(NOW.plusSeconds(3600))).isFalse();
        }

        @Test
        void markUsedInvalidatesToken() {
            PasswordResetToken token = PasswordResetToken.issue(userId, NOW).token();

            PasswordResetToken used = token.markUsed(NOW.plusSeconds(60));

            assertThat(used.usedAt()).isEqualTo(NOW.plusSeconds(60));
            assertThat(used.isValid(NOW.plusSeconds(61))).isFalse();
        }
    }
}
