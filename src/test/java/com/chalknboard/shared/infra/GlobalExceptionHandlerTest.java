package com.chalknboard.shared.infra;

import static org.assertj.core.api.Assertions.assertThat;

import com.chalknboard.shared.application.ApiError;
import com.chalknboard.shared.domain.BusinessRuleException;
import com.chalknboard.shared.domain.ResourceNotFoundException;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.AccessDeniedException;

class GlobalExceptionHandlerTest {

    private final GlobalExceptionHandler handler = new GlobalExceptionHandler();

    @Test
    void mapsAuthCodesTo401() {
        assertThat(GlobalExceptionHandler.statusFor("INVALID_CREDENTIALS")).isEqualTo(HttpStatus.UNAUTHORIZED);
        assertThat(GlobalExceptionHandler.statusFor("TOKEN_EXPIRED")).isEqualTo(HttpStatus.UNAUTHORIZED);
        assertThat(GlobalExceptionHandler.statusFor("INVALID_INVITE_TOKEN")).isEqualTo(HttpStatus.UNAUTHORIZED);
    }

    @Test
    void mapsAccessAndTenantCodes() {
        assertThat(GlobalExceptionHandler.statusFor("INSUFFICIENT_ROLE")).isEqualTo(HttpStatus.FORBIDDEN);
        assertThat(GlobalExceptionHandler.statusFor("CROSS_TENANT_ACCESS")).isEqualTo(HttpStatus.FORBIDDEN);
        assertThat(GlobalExceptionHandler.statusFor("TENANT_NOT_FOUND")).isEqualTo(HttpStatus.NOT_FOUND);
        assertThat(GlobalExceptionHandler.statusFor("DUPLICATE_CANDIDATE_EMAIL")).isEqualTo(HttpStatus.CONFLICT);
        assertThat(GlobalExceptionHandler.statusFor("RATE_LIMIT_EXCEEDED")).isEqualTo(HttpStatus.TOO_MANY_REQUESTS);
    }

    @Test
    void unknownBusinessCodesAreUnprocessable() {
        assertThat(GlobalExceptionHandler.statusFor("EXAM_NOT_IN_STATE_DRAFT"))
                .isEqualTo(HttpStatus.UNPROCESSABLE_CONTENT);
    }

    @Test
    void businessRuleExceptionRendersCodeAndStatus() {
        ResponseEntity<ApiError> response =
                handler.handleBusinessRule(new BusinessRuleException("EXAM_HAS_NO_QUESTIONS", "no questions"));

        assertThat(response.getStatusCode().value()).isEqualTo(422);
        assertThat(response.getBody().error().code()).isEqualTo("EXAM_HAS_NO_QUESTIONS");
        assertThat(response.getBody().error().message()).isEqualTo("no questions");
        assertThat(response.getBody().error().timestamp()).isNotNull();
    }

    @Test
    void notFoundIsRenderedAs404() {
        ResponseEntity<ApiError> response =
                handler.handleNotFound(new ResourceNotFoundException("Exam", UUID.randomUUID()));

        assertThat(response.getStatusCode().value()).isEqualTo(404);
        assertThat(response.getBody().error().code()).isEqualTo("RESOURCE_NOT_FOUND");
    }

    @Test
    void accessDeniedIsRenderedAs403() {
        ResponseEntity<ApiError> response = handler.handleAccessDenied(new AccessDeniedException("nope"));

        assertThat(response.getStatusCode().value()).isEqualTo(403);
        assertThat(response.getBody().error().code()).isEqualTo("INSUFFICIENT_ROLE");
    }

    @Test
    void unexpectedExceptionIsHiddenAsInternalError() {
        ResponseEntity<ApiError> response = handler.handleUnexpected(new RuntimeException("secret db detail"));

        assertThat(response.getStatusCode().value()).isEqualTo(500);
        assertThat(response.getBody().error().code()).isEqualTo("INTERNAL_ERROR");
        assertThat(response.getBody().error().message()).doesNotContain("secret");
    }
}
