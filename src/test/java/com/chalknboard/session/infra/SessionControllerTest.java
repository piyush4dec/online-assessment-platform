package com.chalknboard.session.infra;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.chalknboard.session.application.ApproveRecoveryUseCase;
import com.chalknboard.session.application.AutoSubmitUseCase;
import com.chalknboard.session.application.GetSessionStatusUseCase;
import com.chalknboard.session.application.ReconnectUseCase;
import com.chalknboard.session.application.StartExamCommand;
import com.chalknboard.session.application.StartExamUseCase;
import com.chalknboard.session.application.StartSessionResponse;
import com.chalknboard.session.application.SubmitAnswerCommand;
import com.chalknboard.session.application.SubmitAnswerResponse;
import com.chalknboard.session.application.SubmitAnswerUseCase;
import com.chalknboard.session.application.VerifySessionResponse;
import com.chalknboard.session.application.VerifySessionUseCase;
import com.chalknboard.session.domain.SessionQuestion;
import com.chalknboard.shared.domain.AuthPrincipal;
import com.chalknboard.shared.domain.QuestionType;
import com.chalknboard.shared.domain.UserRole;
import com.chalknboard.shared.infra.GlobalExceptionHandler;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.core.MethodParameter;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.bind.support.WebDataBinderFactory;
import org.springframework.web.context.request.NativeWebRequest;
import org.springframework.web.method.support.HandlerMethodArgumentResolver;
import org.springframework.web.method.support.ModelAndViewContainer;

class SessionControllerTest {

    private final VerifySessionUseCase verify = mock(VerifySessionUseCase.class);
    private final StartExamUseCase start = mock(StartExamUseCase.class);
    private final SubmitAnswerUseCase submit = mock(SubmitAnswerUseCase.class);
    private final AutoSubmitUseCase autoSubmit = mock(AutoSubmitUseCase.class);
    private final ReconnectUseCase reconnect = mock(ReconnectUseCase.class);
    private final GetSessionStatusUseCase status = mock(GetSessionStatusUseCase.class);
    private final ApproveRecoveryUseCase approveRecovery = mock(ApproveRecoveryUseCase.class);
    private final com.chalknboard.session.application.NavigateQuestionUseCase navigate = mock(com.chalknboard.session.application.NavigateQuestionUseCase.class);

    private final UUID exam = UUID.randomUUID();
    private final UUID session = UUID.randomUUID();
    private final UUID candidate = UUID.randomUUID();
    private final UUID tenant = UUID.randomUUID();

    private AuthPrincipal principal;
    private MockMvc mvc;

    @BeforeEach
    void setUp() {
        principal = new AuthPrincipal(candidate, UserRole.CANDIDATE, tenant, "j", exam, session);
        var controller = new SessionController(verify, start, submit, autoSubmit, reconnect, status, approveRecovery, navigate);
        mvc = MockMvcBuilders.standaloneSetup(controller)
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
    void verifyReturnsTheCandidateAndExam() throws Exception {
        when(verify.verify(any())).thenReturn(new VerifySessionResponse(candidate, exam));

        mvc.perform(post("/api/v1/sessions/verify")
                        .contentType("application/json")
                        .content("{\"inviteToken\":\"tok\",\"email\":\"a@b.com\",\"examId\":\"" + exam + "\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.candidateId").value(candidate.toString()))
                .andExpect(jsonPath("$.examId").value(exam.toString()));
    }

    @Test
    void startCapturesClientAddressAndUserAgent() throws Exception {
        SessionQuestion question = question();
        when(start.start(any())).thenReturn(new StartSessionResponse(session, "token", question, 600_000, 60, com.chalknboard.shared.domain.TimerMode.QUESTION, 10));

        mvc.perform(post("/api/v1/sessions/start")
                        .header("User-Agent", "JUnit")
                        .contentType("application/json")
                        .content("{\"inviteToken\":\"tok\",\"email\":\"a@b.com\",\"examId\":\"" + exam + "\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.sessionId").value(session.toString()))
                .andExpect(jsonPath("$.token").value("token"))
                .andExpect(jsonPath("$.umbrellaRemainingMs").value(600000));

        ArgumentCaptor<StartExamCommand> command = ArgumentCaptor.forClass(StartExamCommand.class);
        verify(start).start(command.capture());
        assertThat(command.getValue().ipAddress()).isEqualTo("127.0.0.1");
        assertThat(command.getValue().userAgent()).isEqualTo("JUnit");
    }

    @Test
    void simultaneousDoubleStartSurfacesConflictInsteadOfInternalError() throws Exception {
        when(start.start(any())).thenThrow(new DataIntegrityViolationException("duplicate key"));

        mvc.perform(post("/api/v1/sessions/start")
                        .contentType("application/json")
                        .content("{\"inviteToken\":\"tok\",\"email\":\"a@b.com\",\"examId\":\"" + exam + "\"}"))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.error.code").value("SESSION_ALREADY_STARTED"));
    }

    @Test
    void submitAnswerIsDelegated() throws Exception {
        when(submit.submit(eq(session), any(), eq(principal)))
                .thenReturn(new SubmitAnswerResponse(question(), 590_000, false));

        mvc.perform(post("/api/v1/sessions/" + session + "/answers")
                        .contentType("application/json")
                        .content("{\"questionId\":\"" + UUID.randomUUID() + "\",\"selectedOptions\":[\"A\"],\"timeTakenMs\":1500}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.remainingMs").value(590000))
                .andExpect(jsonPath("$.submitted").value(false));

        ArgumentCaptor<SubmitAnswerCommand> command = ArgumentCaptor.forClass(SubmitAnswerCommand.class);
        verify(submit).submit(eq(session), command.capture(), eq(principal));
        assertThat(command.getValue().selectedOptions()).containsExactly("A");
        assertThat(command.getValue().timeTakenMs()).isEqualTo(1500);
    }

    @Test
    void approveRecoveryUsesTheAdminSubject() throws Exception {
        UUID admin = UUID.randomUUID();
        principal = new AuthPrincipal(admin, UserRole.INSTITUTION_ADMIN, tenant, "j", null, null);

        mvc.perform(post("/api/v1/sessions/" + session + "/approve-recovery"))
                .andExpect(status().isOk());

        verify(approveRecovery).approve(session, admin);
    }

    @Test
    void statusIsDelegated() throws Exception {
        when(status.status(eq(session), eq(principal)))
                .thenReturn(new com.chalknboard.session.application.SessionStatusResponse(
                        session, "IN_PROGRESS", 600_000L, 0, question(), java.util.List.of(), java.util.List.of(),
                        com.chalknboard.shared.domain.TimerMode.QUESTION, 10));

        mvc.perform(get("/api/v1/sessions/" + session + "/status"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("IN_PROGRESS"));

        verify(status).status(session, principal);
    }

    @Test
    void missingEmailIsRejectedBeforeReachingTheUseCase() throws Exception {
        mvc.perform(post("/api/v1/sessions/verify")
                        .contentType("application/json")
                        .content("{\"inviteToken\":\"tok\",\"examId\":\"" + exam + "\"}"))
                .andExpect(status().isBadRequest());

        verifyNoInteractions(verify);
    }

    private static SessionQuestion question() {
        return new SessionQuestion(UUID.randomUUID(), 0, 3, "What is 2+2?",
                QuestionType.MCQ_SINGLE, 60, List.of(new SessionQuestion.Option("A", "Four")));
    }
}
