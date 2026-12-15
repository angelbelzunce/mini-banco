package com.minibanco.notifications.notification;

import org.springframework.stereotype.Service;

import java.util.List;

@Service
public class NotificationService {

    private final NotificationRepository notificationRepository;

    public NotificationService(NotificationRepository notificationRepository){
        this.notificationRepository = notificationRepository;
    }

    public List<NotificationResponse> findAll(String username) {
        return notificationRepository.findByUsername(username).stream()
                .map(NotificationResponse::from).toList();
    }

    public void saveIfAbsent(Long transferId, String username, String message){

        if (!notificationRepository.existsByTransferIdAndUsername(transferId, username)){
            notificationRepository.save(new Notification(transferId, username, message));
        }
    }
}
