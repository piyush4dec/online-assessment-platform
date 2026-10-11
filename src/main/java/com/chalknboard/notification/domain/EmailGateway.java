package com.chalknboard.notification.domain;

/** Outbound port for actually delivering an email. Implemented by SMTP (or a logger in dev). */
public interface EmailGateway {

    void send(EmailJob job);
}
