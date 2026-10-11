package com.chalknboard.notification.infra;

import com.chalknboard.notification.domain.EmailGateway;
import com.chalknboard.notification.domain.EmailJob;
import java.util.Map;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSender;

/** SMTP implementation of the email gateway. Bodies are rendered from the job's template variables. */
class SmtpEmailAdapter implements EmailGateway {

    private final JavaMailSender mailSender;

    SmtpEmailAdapter(JavaMailSender mailSender) {
        this.mailSender = mailSender;
    }

    @Override
    public void send(EmailJob job) {
        SimpleMailMessage message = new SimpleMailMessage();
        message.setTo(job.to());
        message.setSubject(job.subject());
        message.setText(render(job));
        mailSender.send(message);
    }

    private static String render(EmailJob job) {
        StringBuilder body = new StringBuilder(job.subject()).append("\n\n");
        for (Map.Entry<String, Object> entry : job.variables().entrySet()) {
            body.append(entry.getKey()).append(": ").append(entry.getValue()).append('\n');
        }
        return body.toString();
    }
}
