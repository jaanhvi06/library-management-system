package com.library.notification;

import java.util.logging.Logger;

/** Prints the message where a librarian at the desk would see it. */
public class ConsoleNotifier implements Notifier {

    private static final Logger LOGGER = Logger.getLogger(ConsoleNotifier.class.getName());

    @Override
    public boolean supports(NotificationChannel channel) {
        return channel == NotificationChannel.CONSOLE;
    }

    @Override
    public void send(Notification notification) {
        LOGGER.info(() -> "[DESK NOTICE for %s] %s — %s"
                .formatted(notification.recipient(), notification.subject(), notification.body()));
    }
}
