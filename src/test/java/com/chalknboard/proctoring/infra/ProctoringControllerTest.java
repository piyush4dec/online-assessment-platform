package com.chalknboard.proctoring.infra;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.chalknboard.proctoring.application.LogEventCommand;
import com.chalknboard.proctoring.application.LogProctoringEventUseCase;
import com.chalknboard.proctoring.domain.EventType;
import com.chalknboard.shared.domain.AuthPrincipal;
import com.chalknboard.shared.domain.UserRole;
import com.chalknboard.shared.infra.GlobalExceptionHandler;
import java.nio.charset.StandardCharsets;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.core.MethodParameter;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.bind.support.WebDataBinderFactory;
import org.springframework.web.context.request.NativeWebRequest;
import org.springframework.web.method.support.HandlerMethodArgumentResolver;
import org.springframework.web.method.support.ModelAndViewContainer;

class ProctoringControllerTest {

    private final LogProctoringEventUseCase logEvent = mock(LogProctoringEventUseCase.class);
    private final UUID session = UUID.randomUUID();
    private final UUID exam = UUID.randomUUID();
    private final AuthPrincipal principal =
            new AuthPrincipal(UUID.randomUUID(), UserRole.CANDIDATE, UUID.randomUUID(), "j", exam, session);
    private MockMvc mvc;

    @BeforeEach
    void setUp() {
        mvc = MockMvcBuilders.standaloneSetup(new ProctoringController(logEvent))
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
    void logEventIsAcceptedAndDelegated() throws Exception {
        String body = "{\"eventType\":\"FULLSCREEN_EXITED\",\"eventData\":{\"reason\":\"blur\"}}";

        mvc.perform(post("/api/v1/sessions/" + session + "/events")
                        .contentType("application/json")
                        .content(body.getBytes(StandardCharsets.UTF_8)))
                .andExpect(status().isAccepted());

        ArgumentCaptor<LogEventCommand> command = ArgumentCaptor.forClass(LogEventCommand.class);
        verify(logEvent).log(eq(session), command.capture(), eq(principal));
        assertThat(command.getValue().eventType()).isEqualTo(EventType.FULLSCREEN_EXITED);
        assertThat(command.getValue().eventData()).containsEntry("reason", "blur");
    }

    @Test
    void missingEventTypeIsRejectedBeforeReachingTheUseCase() throws Exception {
        mvc.perform(post("/api/v1/sessions/" + session + "/events")
                        .contentType("application/json")
                        .content("{\"eventData\":{}}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error.code").value("VALIDATION_FAILED"));

        verifyNoInteractions(logEvent);
    }

    @Test
    void unknownEventTypeIsRejected() throws Exception {
        mvc.perform(post("/api/v1/sessions/" + session + "/events")
                        .contentType("application/json")
                        .content("{\"eventType\":\"NOT_A_REAL_EVENT\"}"))
                .andExpect(status().isBadRequest());

        verifyNoInteractions(logEvent);
    }
}
