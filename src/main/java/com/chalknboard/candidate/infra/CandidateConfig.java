package com.chalknboard.candidate.infra;

import com.chalknboard.candidate.application.VerifyCandidateUseCase;
import com.chalknboard.candidate.domain.CandidateRepository;
import com.chalknboard.candidate.domain.ports.CandidateVerificationPort;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/** Composition root for the candidate context. */
@Configuration
class CandidateConfig {

    @Bean
    CandidateRepository candidateRepository(CandidateJpaRepository jpa) {
        return new CandidateJpaAdapter(jpa);
    }

    @Bean
    CandidateVerificationPort candidateVerificationPort(VerifyCandidateUseCase verify) {
        return new CandidateVerificationAdapter(verify);
    }
}
