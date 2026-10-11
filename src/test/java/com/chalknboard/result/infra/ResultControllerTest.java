package com.chalknboard.result.infra;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.chalknboard.result.application.CandidateResultResponse;
import com.chalknboard.result.application.GetCandidateResultUseCase;
import com.chalknboard.shared.domain.AuthPrincipal;
import com.chalknboard.shared.domain.UserRole;
import com.chalknboard.shared.infra.GlobalExceptionHandler;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.core.MethodParameter;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.bind.support.WebDataBinderFactory;
import org.springframework.web.context.request.NativeWebRequest;
import org.springframework.web.method.support.HandlerMethodArgumentResolver;
import org.springframework.web.method.support.ModelAndViewContainer;

class ResultControllerTest {

    private final GetCandidateResultUseCase results = mock(GetCandidateResultUseCase.class);
    private final UUID session = UUID.randomUUID();
    private final UUID candidate = UUID.randomUUID();
    private final UUID tenant = UUID.randomUUID();

    private MockMvc mvc;

    @BeforeEach
    void setUp() {
        AuthPrincipal principal = new AuthPrincipal(candidate, UserRole.CANDIDATE, tenant, "j", UUID.randomUUID(), session);
        mvc = MockMvcBuilders.standaloneSetup(new ResultController(results))
                .setControllerAdvice(new GlobalExceptionHandler())
                .setCustomArgumentResolvers(new HandlerMethodArgumentResolver() {
                    @Override
                    public boolean supportsParameter(MethodParameter parameter) {
                        return AuthPrincipal.class.isAssignableFrom(parameter.getParameterType());
                    }

                    @Override
                    public Object resolveArgument(MethodParameter parameter, ModelAndViewContainer mavContainer,
                                                  NativeWebRequest webRequest, WebDataBinderFactory binderFactory) {
                        return principal;
                    }
                })
                .build();
    }

    @Test
    void returnsTheCandidatesResult() throws Exception {
        when(results.getForSession(eq(session), eq(candidate)))
                .thenReturn(new CandidateResultResponse(session, UUID.randomUUID(), candidate,
                        new BigDecimal("7.00"), new BigDecimal("10.00"), new BigDecimal("70.00"),
                        7, 2, 1, 300, 3, new BigDecimal("80.00"),
                        Instant.parse("2026-10-11T10:00:00Z"), true));

        mvc.perform(get("/api/v1/sessions/" + session + "/result"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.sessionId").value(session.toString()))
                .andExpect(jsonPath("$.totalScore").value(7.00))
                .andExpect(jsonPath("$.rank").value(3))
                .andExpect(jsonPath("$.showCorrectAnswers").value(true));

        verify(results).getForSession(any(), any());
    }
}
