package com.chalknboard.session.application;

/** Inbound port: begin an attempt and hand back the candidate token and first question. */
public interface StartExamUseCase {

    StartSessionResponse start(StartExamCommand command);
}
