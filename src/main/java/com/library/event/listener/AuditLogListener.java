package com.library.event.listener;

import com.library.event.LibraryEvent;
import com.library.event.LibraryEventListener;

import java.util.logging.Logger;

/**
 * Writes every published event to the audit log.
 *
 * <p>A textbook illustration of why the Observer pattern earns its keep: the
 * library gains a complete audit trail without a single {@code LOGGER.info}
 * call being added to the lending, catalogue, or reservation services.</p>
 */
public class AuditLogListener implements LibraryEventListener {

    private static final Logger LOGGER = Logger.getLogger("com.library.audit");

    @Override
    public void onEvent(LibraryEvent event) {
        LOGGER.info(() -> "[AUDIT %s] %s".formatted(event.occurredAt(), event.description()));
    }

    @Override
    public String name() {
        return "AuditLog";
    }
}
