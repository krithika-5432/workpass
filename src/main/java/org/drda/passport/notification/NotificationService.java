package org.drda.passport.notification;

import org.drda.passport.contractor.Contractor;
import org.drda.passport.user.User;
import org.drda.passport.user.UserRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@Transactional
public class NotificationService {

    private final NotificationRepository notifications;
    private final UserRepository users;

    public NotificationService(NotificationRepository notifications, UserRepository users) {
        this.notifications = notifications;
        this.users = users;
    }

    public void tell(User user, String message, String link) {
        if (user == null || !user.isActive()) {
            return;
        }
        Notification notification = new Notification();
        notification.setUser(user);
        notification.setMessage(message.length() > 300 ? message.substring(0, 297) + "..." : message);
        notification.setLink(link);
        notifications.save(notification);
    }

    public void tellContractor(Contractor contractor, String message, String link) {
        users.findByContractorIdAndActiveTrue(contractor.getId())
                .forEach(user -> tell(user, message, link));
    }
}
