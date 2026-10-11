package com.chalknboard.exam.infra;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.chalknboard.exam.application.ArchiveExamUseCase;
import com.chalknboard.exam.application.CreateExamUseCase;
import com.chalknboard.exam.application.ExamResponse;
import com.chalknboard.exam.application.ForceCloseExamUseCase;
import com.chalknboard.exam.application.GetExamUseCase;
import com.chalknboard.exam.application.PauseExamUseCase;
import com.chalknboard.exam.application.PublishExamUseCase;
import com.chalknboard.exam.application.ResumeExamUseCase;
import com.chalknboard.exam.application.UpdateExamUseCase;
import com.chalknboard.exam.domain.ExamState;
import com.chalknboard.shared.domain.AuthPrincipal;
import com.chalknboard.shared.domain.ResourceNotFoundException;
import com.chalknboard.shared.domain.UserRole;
import com.chalknboard.shared.infra.GlobalExceptionHandler;
import java.util.List;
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

class ExamControllerTest {

    private final UUID admin = UUID.randomUUID();
    private final CreateExamUseCase create = mock(CreateExamUseCase.class);
    private final UpdateExamUseCase update = mock(UpdateExamUseCase.class);
    private final GetExamUseCase get = mock(GetExamUseCase.class);
    private final PublishExamUseCase publish = mock(PublishExamUseCase.class);
    private final PauseExamUseCase pause = mock(PauseExamUseCase.class);
    private final ResumeExamUseCase resume = mock(ResumeExamUseCase.class);
    private final ForceCloseExamUseCase forceClose = mock(ForceCloseExamUseCase.class);
    private final ArchiveExamUseCase archive = mock(ArchiveExamUseCase.class);
    private MockMvc mvc;

    private static final String CONFIG = """
            {"umbrellaDurationSecs":3600,"defaultQuestionSecs":60,"marksPerCorrect":1,
             "showScoreToCandidate":true,"showCorrectAnswers":false,"randomizeQuestions":false,
             "randomizeOptions":false,"allowRecovery":true,"maxRecoveryAttempts":3,
             "graceWindowSecs":900,"disconnectTimeoutSecs":60,"sendReminder":true}
            """;

    @BeforeEach
    void setUp() {
        var controller = new ExamController(create, update, get, publish, pause, resume, forceClose, archive);
        AuthPrincipal principal = new AuthPrincipal(admin, UserRole.INSTITUTION_ADMIN, UUID.randomUUID(), "j", null, null);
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
    void createReturns201WithDraftExam() throws Exception {
        UUID id = UUID.randomUUID();
        when(create.create(any(), eq(admin))).thenReturn(response(id, "DRAFT"));

        mvc.perform(post("/api/v1/exams")
                        .contentType("application/json")
                        .content("{\"name\":\"Maths\",\"examType\":\"MOCK\",\"instructions\":\"<p>Hi</p>\","
                                + "\"config\":" + CONFIG + ","
                                + "\"window\":{\"startAt\":\"2026-10-20T09:00:00Z\",\"endAt\":\"2026-10-20T11:00:00Z\"}}"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.id").value(id.toString()))
                .andExpect(jsonPath("$.status").value("DRAFT"));
    }

    @Test
    void blankNameIsRejectedBeforeReachingUseCase() throws Exception {
        mvc.perform(post("/api/v1/exams")
                        .contentType("application/json")
                        .content("{\"name\":\" \",\"examType\":\"MOCK\",\"config\":" + CONFIG + "}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error.code").value("VALIDATION_FAILED"));

        verifyNoInteractions(create);
    }

    @Test
    void invalidConfigSurfacesDomainCode() throws Exception {
        String shortUmbrella = CONFIG.replace("3600", "120");

        mvc.perform(post("/api/v1/exams")
                        .contentType("application/json")
                        .content("{\"name\":\"Maths\",\"examType\":\"MOCK\",\"config\":" + shortUmbrella + "}"))
                .andExpect(status().isUnprocessableEntity())
                .andExpect(jsonPath("$.error.code").value("UMBRELLA_TOO_SHORT"));
    }

    @Test
    void listPassesStatusFilterThrough() throws Exception {
        when(get.list(ExamState.PUBLISHED)).thenReturn(List.of(response(UUID.randomUUID(), "PUBLISHED")));

        mvc.perform(get("/api/v1/exams").param("status", "PUBLISHED"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].status").value("PUBLISHED"));
    }

    @Test
    void publishReturnsUpdatedExam() throws Exception {
        UUID id = UUID.randomUUID();
        when(publish.publish(id)).thenReturn(response(id, "PUBLISHED"));

        mvc.perform(post("/api/v1/exams/" + id + "/publish"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("PUBLISHED"));
    }

    @Test
    void pauseResumeAndForceCloseAttributeActionToAuthenticatedAdmin() throws Exception {
        UUID id = UUID.randomUUID();

        mvc.perform(post("/api/v1/exams/" + id + "/pause")).andExpect(status().isOk());
        mvc.perform(post("/api/v1/exams/" + id + "/resume")).andExpect(status().isOk());
        mvc.perform(post("/api/v1/exams/" + id + "/force-close")).andExpect(status().isOk());

        verify(pause).pause(id, admin);
        verify(resume).resume(id, admin);
        verify(forceClose).forceClose(id, admin);
    }

    @Test
    void archiveDelegatesToUseCase() throws Exception {
        UUID id = UUID.randomUUID();

        mvc.perform(post("/api/v1/exams/" + id + "/archive")).andExpect(status().isOk());

        verify(archive).archive(id);
    }

    @Test
    void updateDelegatesWithParsedConfig() throws Exception {
        UUID id = UUID.randomUUID();
        when(update.update(eq(id), any())).thenReturn(response(id, "DRAFT"));

        mvc.perform(put("/api/v1/exams/" + id)
                        .contentType("application/json")
                        .content("{\"name\":\"Renamed\",\"config\":" + CONFIG + "}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(id.toString()));
    }

    @Test
    void notFoundIsRenderedAsApiError() throws Exception {
        UUID id = UUID.randomUUID();
        when(get.get(id)).thenThrow(new ResourceNotFoundException("Exam", id));

        mvc.perform(get("/api/v1/exams/" + id))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.error.code").value("RESOURCE_NOT_FOUND"));
    }

    private static ExamResponse response(UUID id, String status) {
        return new ExamResponse(id, "Maths", "MOCK", status, null, null, null, null, null, null);
    }
}
