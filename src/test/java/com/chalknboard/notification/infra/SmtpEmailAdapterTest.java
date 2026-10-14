package com.chalknboard.notification.infra;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.chalknboard.notification.domain.EmailJob;
import com.chalknboard.notification.domain.EmailType;
import jakarta.mail.Session;
import jakarta.mail.internet.MimeMessage;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.beans.factory.support.DefaultListableBeanFactory;
import org.springframework.mail.javamail.JavaMailSender;

class SmtpEmailAdapterTest {

    private static final String EXAM_URL  = "http://localhost:3001";
    private static final String ADMIN_URL = "http://localhost:3001";

    private final JavaMailSender mailSender = mock(JavaMailSender.class);
    private final SmtpEmailAdapter adapter = new SmtpEmailAdapter(mailSender, EXAM_URL, ADMIN_URL);

    @Test
    void sendsHtmlEmailThroughJavaMail() throws Exception {
        MimeMessage mimeMessage = new MimeMessage((Session) null);
        when(mailSender.createMimeMessage()).thenReturn(mimeMessage);

        adapter.send(new EmailJob("asha@example.com", "You're invited: Midterm", EmailType.INVITATION,
                Map.of("candidateName", "Asha", "examName", "Midterm",
                       "inviteToken", "tok-1", "examId", "exam-uuid-1",
                       "windowStartAt", "", "windowEndAt", "")));

        verify(mailSender).send(any(MimeMessage.class));
        assertThat(mimeMessage.getSubject()).isEqualTo("You're invited: Midterm");
        // Content is HTML — verify recipient was set
        assertThat(mimeMessage.getAllRecipients()).isNotEmpty();
    }

    @Test
    void gatewayUsesSmtpWhenAMailSenderBeanExists() {
        DefaultListableBeanFactory beans = new DefaultListableBeanFactory();
        beans.registerSingleton("mailSender", mailSender);
        ObjectProvider<JavaMailSender> provider = beans.getBeanProvider(JavaMailSender.class);

        assertThat(new NotificationConfig().emailGateway(provider, EXAM_URL, ADMIN_URL))
                .isInstanceOf(SmtpEmailAdapter.class);
    }

    @Test
    void gatewayFallsBackToLoggingWithoutSmtp() {
        DefaultListableBeanFactory beans = new DefaultListableBeanFactory();
        ObjectProvider<JavaMailSender> provider = beans.getBeanProvider(JavaMailSender.class);

        assertThat(new NotificationConfig().emailGateway(provider, EXAM_URL, ADMIN_URL))
                .isInstanceOf(LoggingEmailGateway.class);
    }
}
