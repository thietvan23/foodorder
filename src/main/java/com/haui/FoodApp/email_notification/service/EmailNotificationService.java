package com.haui.FoodApp.email_notification.service;

import com.haui.FoodApp.email_notification.dto.NotificationDTO;
import com.haui.FoodApp.email_notification.entity.Notification;
import com.haui.FoodApp.email_notification.repository.NotificationRepository;
import com.haui.FoodApp.enums.NotificationType;
import jakarta.mail.internet.MimeMessage;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.mail.javamail.MimeMessageHelper;
import org.springframework.stereotype.Service;

import java.nio.charset.StandardCharsets;

@Service
@RequiredArgsConstructor
@Slf4j
public class EmailNotificationService implements NotificationService {

    private final JavaMailSender mailSender;
    private final NotificationRepository notificationRepository;

    @Value("${app.mail.from:}")
    private String sender;

    @Override
    public void sendNotification(NotificationDTO notificationDTO) {
        // Máy phát triển chưa cấu hình SMTP vẫn đặt hàng và thanh toán được.
        if (sender == null || sender.isBlank()) {
            log.warn("Chưa cấu hình email gửi, bỏ qua thông báo");
            return;
        }

        log.info("Bắt đầu gửi email thông báo");

        try {
            MimeMessage mimeMessage = mailSender.createMimeMessage();
            MimeMessageHelper helper = new MimeMessageHelper(
                    mimeMessage,
                    MimeMessageHelper.MULTIPART_MODE_MIXED_RELATED,
                    StandardCharsets.UTF_8.name());

            helper.setFrom(sender);
            helper.setTo(notificationDTO.getRecipient());
            helper.setSubject(notificationDTO.getSubject());
            helper.setText(notificationDTO.getBody(), notificationDTO.isHtml());

            mailSender.send(mimeMessage);
            log.info("Gửi email thông báo thành công");

            // Chỉ lưu log sau khi máy chủ SMTP đã nhận email.
            Notification notificationToSave = Notification.builder()
                    .recipient(notificationDTO.getRecipient())
                    .subject(notificationDTO.getSubject())
                    .body(notificationDTO.getBody())
                    .type(NotificationType.EMAIL)
                    .isHtml(notificationDTO.isHtml())
                    .build();

            notificationRepository.save(notificationToSave);
            log.info("Đã lưu log email vào database");
        } catch (Exception exception) {
            // Chạy ở luồng riêng nên không có nơi nhận lỗi. Không ghi địa chỉ hoặc thông tin SMTP vào log.
            log.error("Gửi hoặc lưu email thông báo thất bại: {}", exception.getClass().getName());
        }
    }
}
