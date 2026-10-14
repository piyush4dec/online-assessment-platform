package com.chalknboard.notification.infra;

import com.chalknboard.notification.domain.EmailGateway;
import com.chalknboard.notification.domain.EmailJob;
import com.chalknboard.notification.domain.EmailType;
import jakarta.mail.MessagingException;
import jakarta.mail.internet.MimeMessage;
import java.util.Map;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.mail.javamail.MimeMessageHelper;
import org.thymeleaf.TemplateEngine;
import org.thymeleaf.context.Context;
import org.thymeleaf.templatemode.TemplateMode;
import org.thymeleaf.templateresolver.ClassLoaderTemplateResolver;

/**
 * SMTP implementation of the email gateway.
 * Email bodies are rendered from Thymeleaf HTML templates in {@code templates/email/}.
 * Uses MimeMessage so the email client renders HTML rather than plain text.
 */
class SmtpEmailAdapter implements EmailGateway {

    private final JavaMailSender mailSender;
    private final TemplateEngine templateEngine;
    private final String examBaseUrl;
    private final String adminBaseUrl;

    SmtpEmailAdapter(JavaMailSender mailSender, String examBaseUrl, String adminBaseUrl) {
        this.mailSender = mailSender;
        this.examBaseUrl = examBaseUrl;
        this.adminBaseUrl = adminBaseUrl;
        this.templateEngine = buildEngine();
    }

    @Override
    public void send(EmailJob job) {
        try {
            MimeMessage message = mailSender.createMimeMessage();
            MimeMessageHelper helper = new MimeMessageHelper(message, true, "UTF-8");
            helper.setTo(job.to());
            helper.setSubject(job.subject());
            helper.setText(renderHtml(job), true);
            mailSender.send(message);
        } catch (MessagingException e) {
            throw new IllegalStateException("Failed to build email for " + job.to(), e);
        }
    }

    private String renderHtml(EmailJob job) {
        Context ctx = new Context();
        ctx.setVariables(job.variables());
        // Inject platform URLs so templates can build links without hardcoding them
        ctx.setVariable("examUrl", examBaseUrl);
        ctx.setVariable("adminUrl", adminBaseUrl);
        return templateEngine.process(templateName(job.type()), ctx);
    }

    private static String templateName(EmailType type) {
        return switch (type) {
            case INVITATION    -> "email/invitation";
            case REMINDER      -> "email/reminder";
            case RECOVERY      -> "email/recovery";
            case PASSWORD_RESET -> "email/password_reset";
            case FORCE_CLOSE   -> "email/force_close";
        };
    }

    private static TemplateEngine buildEngine() {
        ClassLoaderTemplateResolver resolver = new ClassLoaderTemplateResolver();
        resolver.setPrefix("templates/");
        resolver.setSuffix(".html");
        resolver.setTemplateMode(TemplateMode.HTML);
        resolver.setCharacterEncoding("UTF-8");
        resolver.setCacheable(true);

        TemplateEngine engine = new TemplateEngine();
        engine.setTemplateResolver(resolver);
        return engine;
    }
}
