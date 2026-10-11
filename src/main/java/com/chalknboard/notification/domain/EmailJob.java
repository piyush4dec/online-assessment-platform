package com.chalknboard.notification.domain;

import java.util.Map;
import java.util.Objects;

/**
 * A single email to send. Pure data: the gateway owns transport and rendering, so this record only
 * names the recipient, the subject, the template to use, and the variables it renders with.
 */
public record EmailJob(
        String to,
        String subject,
        EmailType type,
        Map<String, Object> variables
) {

    public EmailJob {
        Objects.requireNonNull(to, "to");
        Objects.requireNonNull(subject, "subject");
        Objects.requireNonNull(type, "type");
        variables = variables == null ? Map.of() : Map.copyOf(variables);
    }
}
