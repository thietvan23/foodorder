package com.haui.FoodApp.email_notification;

import com.haui.FoodApp.FoodAppApplication;
import com.haui.FoodApp.email_notification.dto.NotificationDTO;
import com.haui.FoodApp.email_notification.entity.Notification;
import com.haui.FoodApp.email_notification.repository.NotificationRepository;
import com.haui.FoodApp.email_notification.service.EmailNotificationService;
import com.haui.FoodApp.email_notification.service.NotificationService;
import com.haui.FoodApp.enums.NotificationType;
import jakarta.mail.Message;
import jakarta.mail.Session;
import jakarta.mail.internet.MimeMessage;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.core.annotation.AnnotatedElementUtils;
import org.springframework.mail.MailSendException;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.scheduling.annotation.Async;
import org.springframework.scheduling.annotation.EnableAsync;
import org.springframework.test.util.ReflectionTestUtils;

import java.io.ByteArrayOutputStream;
import java.util.Properties;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

class EmailNotificationServiceTest {

    private final JavaMailSender mailSender = mock(JavaMailSender.class);
    private final NotificationRepository notifications = mock(NotificationRepository.class);
    private final EmailNotificationService service = new EmailNotificationService(mailSender, notifications);
    private final NotificationDTO notification = NotificationDTO.builder()
            .recipient("linh@example.org").subject("Xác nhận").body("<b>Chào bạn</b>").isHtml(true).build();

    @BeforeEach
    void setUp() {
        ReflectionTestUtils.setField(service, "sender", "shop@example.org");
        when(mailSender.createMimeMessage()).thenReturn(new MimeMessage(Session.getInstance(new Properties())));
    }

    @Test
    void sendsHtmlAndStoresLog() throws Exception {
        service.sendNotification(notification);

        ArgumentCaptor<MimeMessage> sent = ArgumentCaptor.forClass(MimeMessage.class);
        verify(mailSender).send(sent.capture());
        MimeMessage message = sent.getValue();
        message.saveChanges();
        ByteArrayOutputStream raw = new ByteArrayOutputStream();
        message.writeTo(raw);
        assertThat(message.getSubject()).isEqualTo("Xác nhận");
        assertThat(message.getRecipients(Message.RecipientType.TO)[0]).hasToString("linh@example.org");
        assertThat(raw.toString()).contains("text/html;charset=UTF-8");

        ArgumentCaptor<Notification> saved = ArgumentCaptor.forClass(Notification.class);
        verify(notifications).save(saved.capture());
        assertThat(saved.getValue().getRecipient()).isEqualTo("linh@example.org");
        assertThat(saved.getValue().getBody()).isEqualTo("<b>Chào bạn</b>");
        assertThat(saved.getValue().getType()).isEqualTo(NotificationType.EMAIL);
        assertThat(saved.getValue().isHtml()).isTrue();
    }

    @Test
    void failedSendDoesNotStoreLogOrThrow() {
        doThrow(new MailSendException("SMTP lỗi")).when(mailSender).send(any(MimeMessage.class));
        assertThatCode(() -> service.sendNotification(notification)).doesNotThrowAnyException();
        verifyNoInteractions(notifications);
    }

    @Test
    void skipsWhenSenderIsNotConfigured() {
        ReflectionTestUtils.setField(service, "sender", "");
        service.sendNotification(notification);
        verifyNoInteractions(mailSender, notifications);
    }

    @Test
    void isDeclaredAsynchronous() throws Exception {
        assertThat(AnnotatedElementUtils.hasAnnotation(FoodAppApplication.class, EnableAsync.class)).isTrue();
        assertThat(NotificationService.class.getMethod("sendNotification", NotificationDTO.class)
                .isAnnotationPresent(Async.class)).isTrue();
    }
}
