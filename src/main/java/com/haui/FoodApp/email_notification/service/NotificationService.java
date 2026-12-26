package com.haui.FoodApp.email_notification.service;

import com.haui.FoodApp.email_notification.dto.NotificationDTO;
import org.springframework.scheduling.annotation.Async;

public interface NotificationService {
    @Async
    void sendNotification(NotificationDTO notificationDTO);
}
