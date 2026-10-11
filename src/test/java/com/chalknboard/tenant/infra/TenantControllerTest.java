package com.chalknboard.tenant.infra;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.chalknboard.shared.infra.GlobalExceptionHandler;
import com.chalknboard.tenant.application.CreateInstitutionCommand;
import com.chalknboard.tenant.application.CreateInstitutionUseCase;
import com.chalknboard.tenant.application.InstitutionResponse;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

class TenantControllerTest {

    private static final String TOKEN = "seed-secret";
    private static final String BODY = """
            {"name":"St Xavier's","subdomain":"stxaviers","contactEmail":"admin@sx.edu"}
            """;

    private final CreateInstitutionUseCase useCase = mock(CreateInstitutionUseCase.class);

    private MockMvc mvcWithToken(String configuredToken) {
        return MockMvcBuilders.standaloneSetup(new TenantController(useCase, configuredToken))
                .setControllerAdvice(new GlobalExceptionHandler())
                .build();
    }

    @Test
    void validSeedTokenCreatesInstitutionAndReturns201() throws Exception {
        when(useCase.create(any())).thenReturn(new InstitutionResponse(
                UUID.randomUUID(), "St Xavier's", "stxaviers", "admin@sx.edu", "ACTIVE"));

        mvcWithToken(TOKEN).perform(post("/api/v1/internal/institutions")
                        .header("X-Seed-Token", TOKEN)
                        .contentType("application/json")
                        .content(BODY))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.subdomain").value("stxaviers"));

        verify(useCase).create(new CreateInstitutionCommand("St Xavier's", "stxaviers", "admin@sx.edu"));
    }

    @Test
    void wrongSeedTokenIsRejectedWith401() throws Exception {
        mvcWithToken(TOKEN).perform(post("/api/v1/internal/institutions")
                        .header("X-Seed-Token", "nope")
                        .contentType("application/json")
                        .content(BODY))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.error.code").value("UNAUTHENTICATED"));

        verify(useCase, never()).create(any());
    }

    @Test
    void unconfiguredTokenDisablesEndpointEntirely() throws Exception {
        mvcWithToken("").perform(post("/api/v1/internal/institutions")
                        .header("X-Seed-Token", "")
                        .contentType("application/json")
                        .content(BODY))
                .andExpect(status().isUnauthorized());

        verify(useCase, never()).create(any());
    }

    @Test
    void invalidBodyIsRejectedWith400BeforeReachingUseCase() throws Exception {
        mvcWithToken(TOKEN).perform(post("/api/v1/internal/institutions")
                        .header("X-Seed-Token", TOKEN)
                        .contentType("application/json")
                        .content("{\"name\":\"\",\"subdomain\":\"x\",\"contactEmail\":\"not-an-email\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error.code").value("VALIDATION_FAILED"));

        verify(useCase, never()).create(any());
    }
}
