package com.minibanco.notifications.notification;

import org.springframework.stereotype.Service;

import java.util.List;

@Service
public class NotificationService {

    private final NotificationRepository notificationRepository;

    public NotificationService(NotificationRepository notificationRepository){
        this.notificationRepository = notificationRepository;
    }

    public NotificationResponse save(Long transferId, String message){
        Notification notification = notificationRepository.save(new Notification(transferId, message));
        return NotificationResponse.from(notification);
    }

    public List<NotificationResponse> findAll() {
        return notificationRepository.findAll().stream()
                .map(NotificationResponse::from).toList();
    }

    public void saveIfAbsent(Long transferId){

        if (!notificationRepository.existsByTransferId(transferId)){
            save(transferId, "Transfer completed");
        }
    }
}
