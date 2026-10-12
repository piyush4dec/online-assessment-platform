package com.chalknboard.candidate.infra;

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

import com.chalknboard.candidate.application.CandidateResponse;
import com.chalknboard.candidate.application.CsvUploadResult;
import com.chalknboard.candidate.application.ListCandidatesUseCase;
import com.chalknboard.candidate.application.RegisterCandidateUseCase;
import com.chalknboard.candidate.application.RemoveCandidateUseCase;
import com.chalknboard.candidate.application.UploadCandidatesUseCase;
import com.chalknboard.shared.infra.GlobalExceptionHandler;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

class CandidateControllerTest {

    private final UUID exam = UUID.randomUUID();
    private final ListCandidatesUseCase list = mock(ListCandidatesUseCase.class);
    private final RegisterCandidateUseCase register = mock(RegisterCandidateUseCase.class);
    private final RemoveCandidateUseCase remove = mock(RemoveCandidateUseCase.class);
    private final UploadCandidatesUseCase upload = mock(UploadCandidatesUseCase.class);
    private MockMvc mvc;

    @BeforeEach
    void setUp() {
        mvc = MockMvcBuilders.standaloneSetup(new CandidateController(list, register, remove, upload))
                .setControllerAdvice(new GlobalExceptionHandler())
                .build();
    }

    @Test
    void listReturnsCandidates() throws Exception {
        when(list.list(exam)).thenReturn(List.of());

        mvc.perform(get("/api/v1/exams/" + exam + "/candidates"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$").isArray());
    }

    @Test
    void registerReturns201() throws Exception {
        when(register.register(eq(exam), any())).thenReturn(
                new CandidateResponse(UUID.randomUUID(), "Asha", "Rao", "asha@example.com", "CS-01", "A", "REGISTERED", null, null));

        mvc.perform(post("/api/v1/exams/" + exam + "/candidates")
                        .contentType("application/json")
                        .content("""
                                {"firstName":"Asha","lastName":"Rao","email":"asha@example.com",
                                 "rollNumber":"CS-01","section":"A"}
                                """))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.id").exists())
                .andExpect(jsonPath("$.firstName").value("Asha"))
                .andExpect(jsonPath("$.status").value("REGISTERED"));
    }

    @Test
    void registerRejectsInvalidBody() throws Exception {
        mvc.perform(post("/api/v1/exams/" + exam + "/candidates")
                        .contentType("application/json")
                        .content("{\"firstName\":\"\",\"lastName\":\"Rao\",\"email\":\"nope\"}"))
                .andExpect(status().isBadRequest());

        verifyNoInteractions(register);
    }

    @Test
    void removeReturns204() throws Exception {
        UUID candidateId = UUID.randomUUID();

        mvc.perform(delete("/api/v1/exams/" + exam + "/candidates/" + candidateId))
                .andExpect(status().isNoContent());

        verify(remove).remove(exam, candidateId);
    }

    @Test
    void uploadParsesCsvAndDelegates() throws Exception {
        when(upload.upload(eq(exam), anyList())).thenReturn(CsvUploadResult.of(1, 0, List.of()));
        MockMultipartFile file = new MockMultipartFile("file", "candidates.csv", "text/csv",
                "first_name,last_name,email\nAsha,Rao,asha@example.com\n".getBytes());

        mvc.perform(multipart("/api/v1/exams/" + exam + "/candidates/upload").file(file))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.registered").value(1))
                .andExpect(jsonPath("$.skipped").value(0));

        verify(upload).upload(eq(exam), anyList());
    }

    @Test
    void uploadWithMalformedRowsReportsErrorsAndSkipsDelegation() throws Exception {
        MockMultipartFile file = new MockMultipartFile("file", "candidates.csv", "text/csv",
                "first_name,last_name,email\nAsha,,asha@example.com\n".getBytes());

        mvc.perform(multipart("/api/v1/exams/" + exam + "/candidates/upload").file(file))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.registered").value(0))
                .andExpect(jsonPath("$.errors[0]").value("Row 2: CSV_MISSING_FIELD"));

        verifyNoInteractions(upload);
    }

    @Test
    void uploadRejectsEmptyFile() throws Exception {
        MockMultipartFile file = new MockMultipartFile("file", "candidates.csv", "text/csv", new byte[0]);

        mvc.perform(multipart("/api/v1/exams/" + exam + "/candidates/upload").file(file))
                .andExpect(status().isUnprocessableEntity())
                .andExpect(jsonPath("$.error.code").value("CSV_PARSE_ERROR"));
    }

    @Test
    void templateIsDownloadableCsv() throws Exception {
        mvc.perform(get("/api/v1/exams/" + exam + "/candidates/template"))
                .andExpect(status().isOk())
                .andExpect(header().string("Content-Disposition", "attachment; filename=\"candidate-template.csv\""))
                .andExpect(content().string(org.hamcrest.Matchers.containsString("first_name,last_name,email")));
    }

    @Test
    void templateDoesNotTouchUseCases() throws Exception {
        mvc.perform(get("/api/v1/exams/" + exam + "/candidates/template"));

        verifyNoInteractions(list, register, remove, upload);
    }
}
