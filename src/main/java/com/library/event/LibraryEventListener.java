package com.library.event;

/**
 * The "observer" half of the Observer pattern.
 *
 * <p>Implementations register with a {@link LibraryEventPublisher} and are told
 * about events they care about. Adding a new reaction to an event — an SMS
 * alert, a statistics counter, a fine calculator — means writing a new listener
 * and subscribing it. No existing service is touched, which is the Open/Closed
 * principle applied to the workflow rather than to a class hierarchy.</p>
 */
@FunctionalInterface
public interface LibraryEventListener {

    /** Reacts to a published event. */
    void onEvent(LibraryEvent event);

    /**
     * Lets a listener decline events it has no interest in, so the publisher can
     * skip it entirely. Defaults to accepting everything.
     */
    default boolean isInterestedIn(LibraryEvent event) {
        return true;
    }

    /** Name used in log output to identify the listener. */
    default String name() {
        return getClass().getSimpleName();
    }
}
