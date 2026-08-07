package com.library.service;

import com.library.domain.Book;
import com.library.domain.BookCopy;
import com.library.domain.CopyStatus;
import com.library.domain.Patron;
import com.library.domain.Reservation;
import com.library.domain.ReservationStatus;
import com.library.event.LibraryEventPublisher;
import com.library.event.ReservationPlacedEvent;
import com.library.event.ReservationReadyEvent;
import com.library.exception.EntityNotFoundException;
import com.library.exception.InvalidOperationException;
import com.library.factory.IdGenerator;
import com.library.policy.LoanPolicy;
import com.library.repository.BookCopyRepository;
import com.library.repository.ReservationRepository;
import com.library.support.Validate;

import java.time.Clock;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import java.util.logging.Logger;

/**
 * Runs the waiting lists for titles whose copies are all out.
 *
 * <p>The queue is strictly first-come, first-served, ordered by when each
 * reservation was placed. When a copy becomes claimable the
 * {@code ReservationFulfilmentListener} calls {@link #fulfilNextInQueue}, which
 * puts the copy on hold and publishes a {@link ReservationReadyEvent} — and that
 * event is what triggers the patron notification.</p>
 *
 * <p>Holds do not last forever: {@link #expireStaleHolds()} sweeps up copies
 * nobody collected and pushes them back to the next person waiting.</p>
 */
public class ReservationService {

    private static final Logger LOGGER = Logger.getLogger(ReservationService.class.getName());
    private static final String RESERVATION_ID_PREFIX = "RES";

    private final ReservationRepository reservationRepository;
    private final BookCopyRepository bookCopyRepository;
    private final CatalogService catalogService;
    private final PatronService patronService;
    private final LoanPolicy loanPolicy;
    private final IdGenerator idGenerator;
    private final LibraryEventPublisher eventPublisher;
    private final Clock clock;

    public ReservationService(ReservationRepository reservationRepository,
                              BookCopyRepository bookCopyRepository,
                              CatalogService catalogService,
                              PatronService patronService,
                              LoanPolicy loanPolicy,
                              IdGenerator idGenerator,
                              LibraryEventPublisher eventPublisher,
                              Clock clock) {
        this.reservationRepository = Validate.notNull(reservationRepository, "reservationRepository");
        this.bookCopyRepository = Validate.notNull(bookCopyRepository, "bookCopyRepository");
        this.catalogService = Validate.notNull(catalogService, "catalogService");
        this.patronService = Validate.notNull(patronService, "patronService");
        this.loanPolicy = Validate.notNull(loanPolicy, "loanPolicy");
        this.idGenerator = Validate.notNull(idGenerator, "idGenerator");
        this.eventPublisher = Validate.notNull(eventPublisher, "eventPublisher");
        this.clock = Validate.notNull(clock, "clock");
    }

    /**
     * Joins the queue for a title.
     *
     * @throws InvalidOperationException if a copy is sitting on the shelf at that
     *         branch (borrow it instead), or if this patron is already queueing
     *         for the title
     */
    public Reservation reserve(String patronId, String isbn, String branchId) {
        Patron patron = patronService.require(patronId);
        Book book = catalogService.requireBook(isbn);
        Validate.notBlank(branchId, "branchId");

        if (!bookCopyRepository
                .findByIsbnAndBranchAndStatus(book.getIsbn(), branchId, CopyStatus.AVAILABLE)
                .isEmpty()) {
            throw new InvalidOperationException(
                    "'%s' is on the shelf at branch %s — it can be borrowed now, no reservation needed"
                            .formatted(book.getTitle(), branchId));
        }

        boolean alreadyQueueing = reservationRepository.findByPatron(patronId).stream()
                .anyMatch(existing -> existing.getIsbn().equals(book.getIsbn())
                        && existing.getStatus().isOpen());
        if (alreadyQueueing) {
            throw new InvalidOperationException(
                    "Patron %s already has an open reservation for '%s'"
                            .formatted(patronId, book.getTitle()));
        }

        Reservation reservation = reservationRepository.save(new Reservation(
                idGenerator.next(RESERVATION_ID_PREFIX),
                book.getIsbn(),
                patron.getId(),
                branchId,
                clock.instant()));

        int position = queueFor(book.getIsbn()).indexOf(reservation) + 1;
        LOGGER.info(() -> "%s reserved '%s' at branch %s (queue position %d)"
                .formatted(patron.getName(), book.getTitle(), branchId, position));

        eventPublisher.publish(new ReservationPlacedEvent(reservation, position, clock.instant()));
        return reservation;
    }

    /**
     * Offers a newly-claimable copy to the next patron in the queue.
     *
     * <p>Called by the fulfilment listener whenever a copy returns from loan or
     * arrives from another branch. Quietly does nothing when nobody is waiting
     * or no copy is actually free — it runs on every return, so it must be cheap
     * and side-effect-free in the common case.</p>
     *
     * @return the reservation that was made ready, if any
     */
    public Optional<Reservation> fulfilNextInQueue(String isbn, String branchId) {
        List<Reservation> queue = reservationRepository.findPendingByIsbnInQueueOrder(isbn);
        if (queue.isEmpty()) {
            return Optional.empty();
        }

        List<BookCopy> free = bookCopyRepository
                .findByIsbnAndBranchAndStatus(isbn, branchId, CopyStatus.AVAILABLE);
        if (free.isEmpty()) {
            return Optional.empty();
        }

        // FIFO *within the branch the copy is actually sitting at*. A reservation
        // names the branch the patron will collect from, and reserve() only
        // accepts one when that branch has nothing on the shelf — so honouring
        // the branch here is what makes those two ends agree. Handing a Riverside
        // copy to someone waiting at Central would send them across town for a
        // book they never asked to collect there, and would jump them ahead of
        // the person who did queue at Riverside.
        Optional<Reservation> nextInQueue = queue.stream()
                .filter(reservation -> reservation.getBranchId().equals(branchId))
                .findFirst();
        if (nextInQueue.isEmpty()) {
            return Optional.empty();
        }

        Reservation next = nextInQueue.get();
        BookCopy copy = free.get(0);

        copy.placeOnHold(next.getPatronId());
        bookCopyRepository.save(copy);

        LocalDate expiresOn = LocalDate.now(clock).plusDays(loanPolicy.holdShelfDays());
        next.markReady(copy.getCopyId(), expiresOn);
        reservationRepository.save(next);

        LOGGER.info(() -> "Reservation %s ready: copy %s held for patron %s at branch %s until %s"
                .formatted(next.getId(), copy.getCopyId(), next.getPatronId(), branchId, expiresOn));

        eventPublisher.publish(
                new ReservationReadyEvent(next, copy.getCopyId(), branchId, clock.instant()));
        return Optional.of(next);
    }

    /**
     * Closes off the reservation a patron has just collected.
     *
     * <p>Driven by {@code BookCheckedOutEvent}, so the lending service never has
     * to know this step exists.</p>
     */
    public void markCollected(String copyId, String patronId) {
        reservationRepository.findReady().stream()
                .filter(reservation -> reservation.getAssignedCopyId()
                        .map(assigned -> assigned.equals(copyId)).orElse(false))
                .filter(reservation -> reservation.getPatronId().equals(patronId))
                .findFirst()
                .ifPresent(reservation -> {
                    reservation.markFulfilled();
                    reservationRepository.save(reservation);
                    LOGGER.info(() -> "Reservation %s fulfilled — patron %s collected copy %s"
                            .formatted(reservation.getId(), patronId, copyId));
                });
    }

    /** Cancels an open reservation, releasing the held copy if one was set aside. */
    public Reservation cancel(String reservationId) {
        Reservation reservation = require(reservationId);
        Optional<String> heldCopyId = reservation.getAssignedCopyId();

        reservation.cancel();
        reservationRepository.save(reservation);

        heldCopyId.flatMap(bookCopyRepository::findById)
                .filter(copy -> copy.getStatus() == CopyStatus.ON_HOLD)
                .ifPresent(this::releaseAndOfferOn);

        LOGGER.info(() -> "Reservation " + reservationId + " cancelled");
        return reservation;
    }

    /**
     * Sweeps up holds nobody collected in time and offers those copies to the
     * next patron in the queue.
     *
     * @return the reservations that lapsed
     */
    public List<Reservation> expireStaleHolds() {
        LocalDate today = LocalDate.now(clock);

        List<Reservation> lapsed = reservationRepository.findReady().stream()
                .filter(reservation -> reservation.getHoldExpiresOn()
                        .map(today::isAfter).orElse(false))
                .toList();

        for (Reservation reservation : lapsed) {
            reservation.expire();
            reservationRepository.save(reservation);

            LOGGER.warning(() -> "Reservation %s expired uncollected by patron %s"
                    .formatted(reservation.getId(), reservation.getPatronId()));

            reservation.getAssignedCopyId()
                    .flatMap(bookCopyRepository::findById)
                    .filter(copy -> copy.getStatus() == CopyStatus.ON_HOLD)
                    .ifPresent(this::releaseAndOfferOn);
        }
        return lapsed;
    }

    /** The pending queue for a title, in the order it will be served. */
    public List<Reservation> queueFor(String isbn) {
        return reservationRepository.findPendingByIsbnInQueueOrder(Book.normaliseIsbn(isbn));
    }

    /** Every reservation a patron has ever placed, newest first. */
    public List<Reservation> reservationsOf(String patronId) {
        patronService.require(patronId);
        return reservationRepository.findByPatron(patronId);
    }

    /** Reservations currently waiting at a desk for collection. */
    public List<Reservation> readyForCollection() {
        return reservationRepository.findReady();
    }

    public Reservation require(String reservationId) {
        return reservationRepository.findById(reservationId)
                .orElseThrow(() -> new EntityNotFoundException(
                        "No reservation found with id " + reservationId));
    }

    /** Puts a released copy back on the shelf and immediately offers it onward. */
    private void releaseAndOfferOn(BookCopy copy) {
        copy.releaseHold();
        bookCopyRepository.save(copy);
        fulfilNextInQueue(copy.getIsbn(), copy.getBranchId());
    }

    /** @return {@code true} if anyone is waiting for this title. */
    public boolean hasWaitingList(String isbn) {
        return !queueFor(isbn).isEmpty();
    }

    /** @return how many reservations are in a given state, for reporting. */
    public long countByStatus(ReservationStatus status) {
        return reservationRepository.findAll().stream()
                .filter(reservation -> reservation.getStatus() == status)
                .count();
    }
}
