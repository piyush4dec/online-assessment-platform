package com.chalknboard.question.infra;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.chalknboard.question.application.AddQuestionUseCase;
import com.chalknboard.question.application.CsvImportResult;
import com.chalknboard.question.application.ImportQuestionsUseCase;
import com.chalknboard.question.application.ListQuestionsUseCase;
import com.chalknboard.question.application.QuestionResponse;
import com.chalknboard.question.application.RemoveQuestionUseCase;
import com.chalknboard.question.application.UpdateQuestionUseCase;
import com.chalknboard.shared.infra.GlobalExceptionHandler;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

class QuestionControllerTest {

    private final UUID exam = UUID.randomUUID();
    private final ListQuestionsUseCase list = mock(ListQuestionsUseCase.class);
    private final AddQuestionUseCase add = mock(AddQuestionUseCase.class);
    private final UpdateQuestionUseCase update = mock(UpdateQuestionUseCase.class);
    private final RemoveQuestionUseCase remove = mock(RemoveQuestionUseCase.class);
    private final ImportQuestionsUseCase importQuestions = mock(ImportQuestionsUseCase.class);
    private MockMvc mvc;

    private static final String VALID_QUESTION = """
            {"text":"Capital of France?","type":"MCQ_SINGLE",
             "options":[{"label":"A","text":"Paris","correct":true},{"label":"B","text":"Rome","correct":false}],
             "timeLimitSecs":30,"marksOverride":2}
            """;

    @BeforeEach
    void setUp() {
        mvc = MockMvcBuilders.standaloneSetup(new QuestionController(list, add, update, remove, importQuestions))
                .setControllerAdvice(new GlobalExceptionHandler())
                .build();
    }

    @Test
    void listReturnsQuestions() throws Exception {
        when(list.list(exam)).thenReturn(List.of());

        mvc.perform(get("/api/v1/exams/" + exam + "/questions"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$").isArray());
    }

    @Test
    void addReturns201() throws Exception {
        when(add.add(eq(exam), any())).thenReturn(new QuestionResponse(UUID.randomUUID(), "Capital of France?",
                com.chalknboard.shared.domain.QuestionType.MCQ_SINGLE, 1, 30, null, List.of()));

        mvc.perform(post("/api/v1/exams/" + exam + "/questions")
                        .contentType("application/json").content(VALID_QUESTION))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.text").value("Capital of France?"));
    }

    @Test
    void optionCountOutsideRangeIsRejectedBeforeUseCase() throws Exception {
        mvc.perform(post("/api/v1/exams/" + exam + "/questions")
                        .contentType("application/json")
                        .content("{\"text\":\"Q\",\"type\":\"MCQ_SINGLE\",\"options\":[{\"label\":\"A\",\"text\":\"x\",\"correct\":true}]}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error.code").value("VALIDATION_FAILED"));

        verifyNoInteractions(add);
    }

    @Test
    void domainRuleViolationSurfacesItsCode() throws Exception {
        when(add.add(eq(exam), any())).thenThrow(
                new com.chalknboard.shared.domain.BusinessRuleException("TRUE_FALSE_INVALID"));

        mvc.perform(post("/api/v1/exams/" + exam + "/questions")
                        .contentType("application/json").content(VALID_QUESTION))
                .andExpect(status().isUnprocessableEntity())
                .andExpect(jsonPath("$.error.code").value("TRUE_FALSE_INVALID"));
    }

    @Test
    void updateDelegates() throws Exception {
        UUID question = UUID.randomUUID();
        when(update.update(eq(exam), eq(question), any())).thenReturn(new QuestionResponse(question, "Q",
                com.chalknboard.shared.domain.QuestionType.MCQ_SINGLE, 1, null, null, List.of()));

        mvc.perform(org.springframework.test.web.servlet.request.MockMvcRequestBuilders
                        .put("/api/v1/exams/" + exam + "/questions/" + question)
                        .contentType("application/json").content(VALID_QUESTION))
                .andExpect(status().isOk());
    }

    @Test
    void deleteReturns204() throws Exception {
        UUID question = UUID.randomUUID();

        mvc.perform(delete("/api/v1/exams/" + exam + "/questions/" + question))
                .andExpect(status().isNoContent());

        verify(remove).remove(exam, question);
    }

    @Test
    void importWithValidCsvDelegatesAllRows() throws Exception {
        when(importQuestions.importAll(eq(exam), anyList())).thenReturn(CsvImportResult.success(1));
        MockMultipartFile file = new MockMultipartFile("file", "q.csv", "text/csv",
                CsvQuestionParser.TEMPLATE.getBytes());

        mvc.perform(multipart("/api/v1/exams/" + exam + "/questions/import").file(file))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.imported").value(1));
    }

    @Test
    void importWithRowErrorsReturnsRejectionWithoutSaving() throws Exception {
        String csv = "question_text,question_type,option_a,option_b,correct_answers\n"
                + "Q,BOGUS,a,b,A\n";
        MockMultipartFile file = new MockMultipartFile("file", "q.csv", "text/csv", csv.getBytes());

        mvc.perform(multipart("/api/v1/exams/" + exam + "/questions/import").file(file))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.imported").value(0))
                .andExpect(jsonPath("$.errors[0]").value("Line 2: CSV_INVALID_QUESTION_TYPE"));

        verifyNoInteractions(importQuestions);
    }

    @Test
    void malformedCsvIsBadRequest() throws Exception {
        MockMultipartFile file = new MockMultipartFile("file", "q.csv", "text/csv", "nonsense".getBytes());

        mvc.perform(multipart("/api/v1/exams/" + exam + "/questions/import").file(file))
                .andExpect(status().isUnprocessableEntity())
                .andExpect(jsonPath("$.error.code").value("CSV_PARSE_ERROR"));
    }

    @Test
    void emptyUploadIsRejected() throws Exception {
        MockMultipartFile file = new MockMultipartFile("file", "q.csv", "text/csv", new byte[0]);

        mvc.perform(multipart("/api/v1/exams/" + exam + "/questions/import").file(file))
                .andExpect(status().isUnprocessableEntity())
                .andExpect(jsonPath("$.error.code").value("CSV_PARSE_ERROR"));
    }

    @Test
    void templateDownloadIsCsvAttachment() throws Exception {
        mvc.perform(get("/api/v1/exams/" + exam + "/questions/template"))
                .andExpect(status().isOk())
                .andExpect(header().string("Content-Disposition", "attachment; filename=\"question-template.csv\""))
                .andExpect(content().string(org.hamcrest.Matchers.startsWith("question_text,question_type")));
    }
}
