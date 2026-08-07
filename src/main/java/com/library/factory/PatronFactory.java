package com.library.factory;

import com.library.domain.Patron;
import com.library.support.Validate;

import java.time.Clock;
import java.time.LocalDate;
import java.util.Collection;

/**
 * Factory for memberships.
 *
 * <p>Takes both the id generator and the {@link Clock}, so the "member since"
 * date is stamped consistently and a test can freeze time to assert on it.</p>
 */
public class PatronFactory {

    private static final String PATRON_ID_PREFIX = "PAT";

    private final IdGenerator idGenerator;
    private final Clock clock;

    public PatronFactory(IdGenerator idGenerator, Clock clock) {
        this.idGenerator = Validate.notNull(idGenerator, "idGenerator");
        this.clock = Validate.notNull(clock, "clock");
    }

    public Patron create(String name, String email, String phone) {
        return new Patron(idGenerator.next(PATRON_ID_PREFIX), name, email, phone, LocalDate.now(clock));
    }

    /** Creates a membership and records the genres the patron says they enjoy. */
    public Patron create(String name, String email, String phone, Collection<String> preferredGenres) {
        Patron patron = create(name, email, phone);
        if (preferredGenres != null) {
            patron.setPreferredGenres(preferredGenres);
        }
        return patron;
    }
}
