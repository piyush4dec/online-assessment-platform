package com.chalknboard.notification.infra;

import com.chalknboard.notification.domain.EmailGateway;
import com.chalknboard.notification.domain.EmailJob;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Development fallback used when no SMTP host is configured: logs the email instead of sending it,
 * so the app still starts and the full notification flow remains observable.
 */
class LoggingEmailGateway implements EmailGateway {

    private static final Logger log = LoggerFactory.getLogger(LoggingEmailGateway.class);

    @Override
    public void send(EmailJob job) {
        log.info("Email suppressed (no SMTP configured) type={} to={} subject='{}'",
                job.type(), job.to(), job.subject());
    }
}
