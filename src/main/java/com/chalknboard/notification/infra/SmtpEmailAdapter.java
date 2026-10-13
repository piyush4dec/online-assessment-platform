package com.chalknboard.notification.infra;

import com.chalknboard.notification.domain.EmailGateway;
import com.chalknboard.notification.domain.EmailJob;
import com.chalknboard.shared.domain.MetricsRecorder;
import java.util.Map;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSender;

/** SMTP implementation of the email gateway. Bodies are rendered from the job's template variables. */
class SmtpEmailAdapter implements EmailGateway {

    private final JavaMailSender mailSender;
    private final MetricsRecorder metrics;

    private static final Logger log = LoggerFactory.getLogger(SmtpEmailAdapter.class);

    SmtpEmailAdapter(JavaMailSender mailSender, MetricsRecorder metrics) {
        this.mailSender = mailSender;
        this.metrics = metrics;
    }

    @Override
    public void send(EmailJob job) {
        SimpleMailMessage message = new SimpleMailMessage();
        message.setTo(job.to());
        message.setSubject(job.subject());
        message.setText(render(job));
        try {
            mailSender.send(message);
        } catch (RuntimeException ex) {
            // Address omitted: delivery failures must not spray PII into warn logs.
            log.warn("Email send failed type={}", job.type());
            metrics.emailSendFailed();
            throw ex;
        }
    }

    private static String render(EmailJob job) {
        StringBuilder body = new StringBuilder(job.subject()).append("\n\n");
        for (Map.Entry<String, Object> entry : job.variables().entrySet()) {
            body.append(entry.getKey()).append(": ").append(entry.getValue()).append('\n');
        }
        return body.toString();
    }
}
