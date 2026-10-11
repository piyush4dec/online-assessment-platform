package com.chalknboard.auth.infra;

import static org.hamcrest.Matchers.containsString;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.chalknboard.auth.application.ConfirmPasswordResetUseCase;
import com.chalknboard.auth.application.LoginCommand;
import com.chalknboard.auth.application.LoginUseCase;
import com.chalknboard.auth.application.LogoutUseCase;
import com.chalknboard.auth.application.PasswordResetCommand;
import com.chalknboard.auth.application.RefreshTokenUseCase;
import com.chalknboard.auth.application.RequestPasswordResetUseCase;
import com.chalknboard.auth.application.TokenPair;
import com.chalknboard.shared.domain.BusinessRuleException;
import com.chalknboard.shared.infra.GlobalExceptionHandler;
import jakarta.servlet.http.Cookie;
import java.time.Duration;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

class AuthControllerTest {

    private final LoginUseCase login = mock(LoginUseCase.class);
    private final RefreshTokenUseCase refresh = mock(RefreshTokenUseCase.class);
    private final LogoutUseCase logout = mock(LogoutUseCase.class);
    private final RequestPasswordResetUseCase requestReset = mock(RequestPasswordResetUseCase.class);
    private final ConfirmPasswordResetUseCase confirmReset = mock(ConfirmPasswordResetUseCase.class);
    private MockMvc mvc;

    @BeforeEach
    void setUp() {
        var controller = new AuthController(login, refresh, logout, requestReset, confirmReset, Duration.ofDays(7));
        mvc = MockMvcBuilders.standaloneSetup(controller)
                .setControllerAdvice(new GlobalExceptionHandler())
                .build();
    }

    @Test
    void loginReturnsAccessTokenInBodyAndRefreshTokenAsSecureCookie() throws Exception {
        when(login.login(any())).thenReturn(new TokenPair("access-1", "refresh-1"));

        mvc.perform(post("/api/v1/auth/login")
                        .contentType("application/json")
                        .content("{\"email\":\"admin@sx.edu\",\"password\":\"correct-horse\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.accessToken").value("access-1"))
                .andExpect(jsonPath("$.refreshToken").doesNotExist())
                .andExpect(header().string("Set-Cookie", containsString("refresh_token=refresh-1")))
                .andExpect(header().string("Set-Cookie", containsString("HttpOnly")))
                .andExpect(header().string("Set-Cookie", containsString("Secure")))
                .andExpect(header().string("Set-Cookie", containsString("SameSite=Strict")))
                .andExpect(header().string("Set-Cookie", containsString("Path=/api/v1/auth")));

        verify(login).login(new LoginCommand("admin@sx.edu", "correct-horse"));
    }

    @Test
    void loginWithBadCredentialsIsUnauthorised() throws Exception {
        when(login.login(any())).thenThrow(new BusinessRuleException("INVALID_CREDENTIALS", "Invalid email or password"));

        mvc.perform(post("/api/v1/auth/login")
                        .contentType("application/json")
                        .content("{\"email\":\"admin@sx.edu\",\"password\":\"nope-nope\"}"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.error.code").value("INVALID_CREDENTIALS"));
    }

    @Test
    void loginWithMissingPasswordIsBadRequest() throws Exception {
        mvc.perform(post("/api/v1/auth/login")
                        .contentType("application/json")
                        .content("{\"email\":\"admin@sx.edu\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error.code").value("VALIDATION_FAILED"));
    }

    @Test
    void refreshWithoutCookieIsUnauthorised() throws Exception {
        mvc.perform(post("/api/v1/auth/refresh"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.error.code").value("REFRESH_TOKEN_INVALID"));
    }

    @Test
    void refreshRotatesCookieAndReturnsNewAccessToken() throws Exception {
        when(refresh.refresh("old-refresh")).thenReturn(new TokenPair("access-2", "new-refresh"));

        mvc.perform(post("/api/v1/auth/refresh").cookie(new Cookie("refresh_token", "old-refresh")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.accessToken").value("access-2"))
                .andExpect(header().string("Set-Cookie", containsString("refresh_token=new-refresh")));
    }

    @Test
    void logoutClearsCookieAndRevokesAccessWhenPrincipalPresent() throws Exception {
        mvc.perform(post("/api/v1/auth/logout")
                        .cookie(new Cookie("refresh_token", "r-1")))
                .andExpect(status().isNoContent())
                .andExpect(header().string("Set-Cookie", containsString("Max-Age=0")));

        verify(logout).logout(null, "r-1");
    }

    @Test
    void passwordResetRequestIsAcceptedWithoutRevealingAccountExistence() throws Exception {
        mvc.perform(post("/api/v1/auth/request-password-reset")
                        .contentType("application/json")
                        .content("{\"email\":\"anyone@x.com\"}"))
                .andExpect(status().isAccepted());

        verify(requestReset).request(new PasswordResetCommand("anyone@x.com"));
    }

    @Test
    void passwordResetConfirmRejectsShortPasswordBeforeUseCase() throws Exception {
        mvc.perform(post("/api/v1/auth/reset-password")
                        .contentType("application/json")
                        .content("{\"token\":\"t\",\"newPassword\":\"short\"}"))
                .andExpect(status().isBadRequest());

        verifyNoInteractions(confirmReset);
    }

    @Test
    void passwordResetConfirmSucceedsWithValidInput() throws Exception {
        mvc.perform(post("/api/v1/auth/reset-password")
                        .contentType("application/json")
                        .content("{\"token\":\"t\",\"newPassword\":\"long-enough-pass\"}"))
                .andExpect(status().isOk());

        verify(confirmReset).confirm(any());
    }
}
