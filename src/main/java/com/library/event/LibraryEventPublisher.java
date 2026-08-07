package com.library.event;

import com.library.support.Validate;

import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.logging.Level;
import java.util.logging.Logger;

/**
 * The "subject" half of the Observer pattern: services publish here, listeners
 * subscribe here, and neither side knows the other exists.
 *
 * <p>Two design points worth calling out:</p>
 * <ul>
 *   <li>The listener list is a {@link CopyOnWriteArrayList}. Notification
 *       iterates the list while a listener may, as a side effect, subscribe
 *       another listener — copy-on-write makes that safe without locking every
 *       publish.</li>
 *   <li>A listener that throws is logged and skipped rather than allowed to
 *       propagate. One broken notification channel must not roll back a
 *       book return that has already physically happened.</li>
 * </ul>
 */
public class LibraryEventPublisher {

    private static final Logger LOGGER = Logger.getLogger(LibraryEventPublisher.class.getName());

    private final List<LibraryEventListener> listeners = new CopyOnWriteArrayList<>();

    public void subscribe(LibraryEventListener listener) {
        listeners.add(Validate.notNull(listener, "listener"));
        LOGGER.fine(() -> "Listener subscribed: " + listener.name());
    }

    public void unsubscribe(LibraryEventListener listener) {
        if (listeners.remove(listener)) {
            LOGGER.fine(() -> "Listener unsubscribed: " + listener.name());
        }
    }

    /** @return how many listeners are currently registered. */
    public int listenerCount() {
        return listeners.size();
    }

    /** Delivers an event to every interested listener, isolating their failures. */
    public void publish(LibraryEvent event) {
        Validate.notNull(event, "event");
        LOGGER.fine(() -> "Publishing " + event.getClass().getSimpleName() + " to "
                + listeners.size() + " listener(s)");

        for (LibraryEventListener listener : listeners) {
            try {
                if (listener.isInterestedIn(event)) {
                    listener.onEvent(event);
                }
            } catch (RuntimeException failure) {
                // Isolate the fault: the event already happened, and the other
                // listeners still deserve to hear about it.
                LOGGER.log(Level.SEVERE,
                        failure,
                        () -> "Listener '%s' failed handling %s — continuing with the remaining listeners"
                                .formatted(listener.name(), event.getClass().getSimpleName()));
            }
        }
    }
}
