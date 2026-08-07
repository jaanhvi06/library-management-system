package com.library.service;

import com.library.domain.Patron;
import com.library.event.LibraryEventPublisher;
import com.library.event.PatronRegisteredEvent;
import com.library.exception.DuplicateEntityException;
import com.library.exception.PatronNotFoundException;
import com.library.factory.PatronFactory;
import com.library.repository.PatronRepository;
import com.library.support.Validate;

import java.time.Clock;
import java.util.Collection;
import java.util.List;
import java.util.logging.Logger;

/**
 * Owns memberships: registration and keeping member details current.
 *
 * <p>Note what this service does <em>not</em> do — it has no borrowing methods.
 * "Patron admin" and "lending" are two different reasons to change, so they are
 * two different services. Borrowing history is served by
 * {@link LendingService#getBorrowingHistory}, which reads the loan ledger, the
 * single source of truth for that information.</p>
 */
public class PatronService {

    private static final Logger LOGGER = Logger.getLogger(PatronService.class.getName());

    private final PatronRepository patronRepository;
    private final PatronFactory patronFactory;
    private final LibraryEventPublisher eventPublisher;
    private final Clock clock;

    public PatronService(PatronRepository patronRepository,
                         PatronFactory patronFactory,
                         LibraryEventPublisher eventPublisher,
                         Clock clock) {
        this.patronRepository = Validate.notNull(patronRepository, "patronRepository");
        this.patronFactory = Validate.notNull(patronFactory, "patronFactory");
        this.eventPublisher = Validate.notNull(eventPublisher, "eventPublisher");
        this.clock = Validate.notNull(clock, "clock");
    }

    public Patron register(String name, String email, String phone) {
        return register(name, email, phone, List.of());
    }

    /** Registers a member, rejecting an email address that is already in use. */
    public Patron register(String name, String email, String phone, Collection<String> preferredGenres) {
        patronRepository.findByEmail(email).ifPresent(existing -> {
            throw new DuplicateEntityException(
                    "%s is already registered to patron %s".formatted(email, existing.getId()));
        });

        Patron patron = patronRepository.save(
                patronFactory.create(name, email, phone, preferredGenres));

        LOGGER.info(() -> "Patron registered: " + patron);
        eventPublisher.publish(new PatronRegisteredEvent(patron, clock.instant()));
        return patron;
    }

    /** Updates a member's contact details, guarding against stealing another member's email. */
    public Patron updateContactDetails(String patronId, String email, String phone) {
        Patron patron = require(patronId);

        patronRepository.findByEmail(email)
                .filter(other -> !other.getId().equals(patronId))
                .ifPresent(other -> {
                    throw new DuplicateEntityException(
                            "%s is already registered to patron %s".formatted(email, other.getId()));
                });

        patron.updateContactDetails(email, phone);
        Patron saved = patronRepository.save(patron);
        LOGGER.info(() -> "Contact details updated for " + saved);
        return saved;
    }

    public Patron rename(String patronId, String newName) {
        Patron patron = require(patronId);
        String previous = patron.getName();
        patron.rename(newName);
        Patron saved = patronRepository.save(patron);
        LOGGER.info(() -> "Patron %s renamed from '%s' to '%s'".formatted(patronId, previous, saved.getName()));
        return saved;
    }

    /** Records a genre the patron says they enjoy; feeds the recommendation engine. */
    public Patron addPreferredGenre(String patronId, String genre) {
        Patron patron = require(patronId);
        patron.addPreferredGenre(genre);
        return patronRepository.save(patron);
    }

    /** @throws PatronNotFoundException if the id is unknown. */
    public Patron require(String patronId) {
        return patronRepository.findById(patronId)
                .orElseThrow(() -> new PatronNotFoundException(patronId));
    }

    public List<Patron> listAll() {
        return patronRepository.findAll();
    }

    public long size() {
        return patronRepository.count();
    }
}
