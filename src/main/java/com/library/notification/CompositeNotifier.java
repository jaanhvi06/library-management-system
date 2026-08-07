package com.library.notification;

import com.library.support.Validate;

import java.util.List;
import java.util.logging.Logger;

/**
 * Composite pattern: a {@link Notifier} made of other notifiers.
 *
 * <p>Callers hold a single {@code Notifier} reference and remain oblivious to
 * how many channels sit behind it. This one routes each message to whichever
 * delegates declare support for its channel, so a notice can fan out to email
 * and the desk at once.</p>
 */
public class CompositeNotifier implements Notifier {

    private static final Logger LOGGER = Logger.getLogger(CompositeNotifier.class.getName());

    private final List<Notifier> delegates;

    public CompositeNotifier(List<Notifier> delegates) {
        this.delegates = List.copyOf(Validate.notEmpty(delegates, "delegates"));
    }

    @Override
    public boolean supports(NotificationChannel channel) {
        return delegates.stream().anyMatch(delegate -> delegate.supports(channel));
    }

    @Override
    public void send(Notification notification) {
        List<Notifier> capable = delegates.stream()
                .filter(delegate -> delegate.supports(notification.channel()))
                .toList();

        if (capable.isEmpty()) {
            LOGGER.warning(() -> "No notifier configured for channel " + notification.channel()
                    + "; dropping notice '" + notification.subject() + "'");
            return;
        }
        capable.forEach(delegate -> delegate.send(notification));
    }
}
