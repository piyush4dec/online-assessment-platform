package com.chalknboard.session.application;

/** Inbound port: candidate proves ownership of an invite token and email. */
public interface VerifySessionUseCase {

    VerifySessionResponse verify(VerifySessionCommand command);
}
