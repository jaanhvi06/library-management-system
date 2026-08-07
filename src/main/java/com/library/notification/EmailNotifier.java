package com.library.notification;

import java.util.logging.Level;
import java.util.logging.Logger;

/**
 * Simulated email delivery.
 *
 * <p>The assignment explicitly rules out external APIs, so this stands in for a
 * real SMTP client. The important part is the shape: everything the rest of the
 * system needs is behind {@link Notifier}, so replacing this class with a
 * genuine mail sender changes nothing else.</p>
 */
public class EmailNotifier implements Notifier {

    private static final Logger LOGGER = Logger.getLogger(EmailNotifier.class.getName());

    private final String fromAddress;

    public EmailNotifier(String fromAddress) {
        this.fromAddress = fromAddress;
    }

    @Override
    public boolean supports(NotificationChannel channel) {
        return channel == NotificationChannel.EMAIL;
    }

    @Override
    public void send(Notification notification) {
        try {
            LOGGER.info(() -> "[EMAIL %s -> %s] %s%n            %s"
                    .formatted(fromAddress, notification.recipient(),
                            notification.subject(), notification.body()));
        } catch (RuntimeException failure) {
            // A dead mail server must never break the circulation desk.
            LOGGER.log(Level.WARNING, failure,
                    () -> "Failed to email " + notification.recipient());
        }
    }
}
