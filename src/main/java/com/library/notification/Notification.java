package com.library.notification;

import com.library.support.Validate;

/**
 * A message bound for a patron.
 *
 * @param channel   how it should be delivered
 * @param recipient the destination address — an email, a phone number, or a name
 *                  at the desk, depending on {@code channel}
 * @param subject   short headline
 * @param body      the message itself
 */
public record Notification(NotificationChannel channel, String recipient, String subject, String body) {

    public Notification {
        Validate.notNull(channel, "channel");
        recipient = Validate.notBlank(recipient, "recipient");
        subject = Validate.notBlank(subject, "subject");
        body = Validate.notBlank(body, "body");
    }
}
