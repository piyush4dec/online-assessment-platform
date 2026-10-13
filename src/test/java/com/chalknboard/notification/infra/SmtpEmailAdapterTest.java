package com.chalknboard.notification.infra;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;

import com.chalknboard.notification.domain.EmailJob;
import com.chalknboard.notification.domain.EmailType;
import com.chalknboard.shared.domain.MetricsRecorder;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.beans.factory.support.DefaultListableBeanFactory;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSender;

class SmtpEmailAdapterTest {

    private final JavaMailSender mailSender = mock(JavaMailSender.class);
    private final SmtpEmailAdapter adapter = new SmtpEmailAdapter(mailSender, new MetricsRecorder() { });

    @Test
    void sendsTheRenderedEmailThroughJavaMail() {
        adapter.send(new EmailJob("asha@example.com", "You're invited: Midterm", EmailType.INVITATION,
                Map.of("inviteToken", "tok-1")));

        ArgumentCaptor<SimpleMailMessage> message = ArgumentCaptor.forClass(SimpleMailMessage.class);
        verify(mailSender).send(message.capture());
        assertThat(message.getValue().getTo()).containsExactly("asha@example.com");
        assertThat(message.getValue().getSubject()).isEqualTo("You're invited: Midterm");
        assertThat(message.getValue().getText()).contains("You're invited: Midterm").contains("inviteToken: tok-1");
    }

    @Test
    void gatewayUsesSmtpWhenAMailSenderBeanExists() {
        DefaultListableBeanFactory beans = new DefaultListableBeanFactory();
        beans.registerSingleton("mailSender", mailSender);
        ObjectProvider<JavaMailSender> provider = beans.getBeanProvider(JavaMailSender.class);

        assertThat(new NotificationConfig().emailGateway(provider, new MetricsRecorder() { }))
                .isInstanceOf(SmtpEmailAdapter.class);
    }

    @Test
    void gatewayFallsBackToLoggingWithoutSmtp() {
        DefaultListableBeanFactory beans = new DefaultListableBeanFactory();
        ObjectProvider<JavaMailSender> provider = beans.getBeanProvider(JavaMailSender.class);

        assertThat(new NotificationConfig().emailGateway(provider, new MetricsRecorder() { }))
                .isInstanceOf(LoggingEmailGateway.class);
    }
}
