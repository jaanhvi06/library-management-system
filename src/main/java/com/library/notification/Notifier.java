package com.library.notification;

/**
 * Delivers a {@link Notification} over one particular channel.
 *
 * <p>The abstraction exists so that the reservation workflow can say "tell this
 * patron their book is ready" without knowing, or caring, whether that turns
 * into an email, a text message, or a line printed at the desk. Adding a push
 * notification channel means adding an implementation, not editing the
 * reservation code.</p>
 */
public interface Notifier {

    /** @return {@code true} if this notifier handles the given channel. */
    boolean supports(NotificationChannel channel);

    /** Delivers the message. Implementations should not throw on delivery failure. */
    void send(Notification notification);
}
