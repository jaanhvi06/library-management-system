package com.library.event.listener;

import com.library.domain.Book;
import com.library.domain.Patron;
import com.library.domain.Reservation;
import com.library.event.BookCheckedOutEvent;
import com.library.event.LibraryEvent;
import com.library.event.LibraryEventListener;
import com.library.event.ReservationPlacedEvent;
import com.library.event.ReservationReadyEvent;
import com.library.notification.Notification;
import com.library.notification.NotificationChannel;
import com.library.notification.Notifier;
import com.library.repository.BookRepository;
import com.library.repository.PatronRepository;
import com.library.support.Validate;

import java.util.Optional;
import java.util.logging.Logger;

/**
 * Keeps patrons informed — most importantly, tells them when a title they
 * reserved is waiting for them at the desk.
 *
 * <p>This satisfies the "notification system for when reserved books become
 * available" requirement. It listens rather than being called, so no service
 * needs to know that notifications exist.</p>
 */
public class PatronNotificationListener implements LibraryEventListener {

    private static final Logger LOGGER = Logger.getLogger(PatronNotificationListener.class.getName());

    private final Notifier notifier;
    private final PatronRepository patronRepository;
    private final BookRepository bookRepository;

    public PatronNotificationListener(Notifier notifier,
                                      PatronRepository patronRepository,
                                      BookRepository bookRepository) {
        this.notifier = Validate.notNull(notifier, "notifier");
        this.patronRepository = Validate.notNull(patronRepository, "patronRepository");
        this.bookRepository = Validate.notNull(bookRepository, "bookRepository");
    }

    @Override
    public boolean isInterestedIn(LibraryEvent event) {
        return event instanceof ReservationReadyEvent
                || event instanceof ReservationPlacedEvent
                || event instanceof BookCheckedOutEvent;
    }

    @Override
    public void onEvent(LibraryEvent event) {
        switch (event) {
            case ReservationReadyEvent ready -> notifyReservationReady(ready);
            case ReservationPlacedEvent placed -> notifyReservationPlaced(placed);
            case BookCheckedOutEvent checkedOut -> notifyDueDate(checkedOut);
            default -> { /* not interested */ }
        }
    }

    private void notifyReservationReady(ReservationReadyEvent event) {
        Reservation reservation = event.reservation();
        Optional<Patron> patron = patronRepository.findById(reservation.getPatronId());
        if (patron.isEmpty()) {
            LOGGER.warning(() -> "Cannot notify unknown patron " + reservation.getPatronId());
            return;
        }

        String title = titleOf(reservation.getIsbn());
        String collectBy = reservation.getHoldExpiresOn()
                .map(date -> " Please collect it by " + date + ".")
                .orElse("");

        notifier.send(new Notification(
                NotificationChannel.EMAIL,
                patron.get().getEmail(),
                "Your reserved book is ready: " + title,
                "Hello %s, the copy of '%s' you reserved is now being held for you at branch %s.%s"
                        .formatted(patron.get().getName(), title, event.collectionBranchId(), collectBy)));
    }

    private void notifyReservationPlaced(ReservationPlacedEvent event) {
        Reservation reservation = event.reservation();
        patronRepository.findById(reservation.getPatronId()).ifPresent(patron ->
                notifier.send(new Notification(
                        NotificationChannel.EMAIL,
                        patron.getEmail(),
                        "Reservation confirmed: " + titleOf(reservation.getIsbn()),
                        "Hello %s, you are number %d in the queue for '%s'. We will let you know when it is ready."
                                .formatted(patron.getName(), event.queuePosition(),
                                        titleOf(reservation.getIsbn())))));
    }

    private void notifyDueDate(BookCheckedOutEvent event) {
        patronRepository.findById(event.loan().getPatronId()).ifPresent(patron ->
                notifier.send(new Notification(
                        NotificationChannel.CONSOLE,
                        patron.getName(),
                        "Checked out: " + titleOf(event.loan().getIsbn()),
                        "Due back on " + event.loan().getDueOn())));
    }

    private String titleOf(String isbn) {
        return bookRepository.findById(isbn).map(Book::getTitle).orElse("ISBN " + isbn);
    }

    @Override
    public String name() {
        return "PatronNotification";
    }
}
