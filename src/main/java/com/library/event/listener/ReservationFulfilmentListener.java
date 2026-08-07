package com.library.event.listener;

import com.library.event.BookCheckedOutEvent;
import com.library.event.BookReturnedEvent;
import com.library.event.BookTransferredEvent;
import com.library.event.LibraryEvent;
import com.library.event.LibraryEventListener;
import com.library.service.ReservationService;
import com.library.support.Validate;

import java.util.logging.Logger;

/**
 * Keeps the waiting lists moving in response to what happens on the shelves.
 *
 * <p>This listener is the hinge between lending and reservations:</p>
 * <ul>
 *   <li>a copy comes back from loan, or arrives from another branch, so the next
 *       patron in the queue gets it placed on hold — which publishes a
 *       {@code ReservationReadyEvent} and wakes the
 *       {@link PatronNotificationListener};</li>
 *   <li>a held copy is collected, so the reservation that was waiting on it is
 *       closed off as fulfilled.</li>
 * </ul>
 *
 * <p>Because all of this coupling runs through events, {@code LendingService}
 * contains not one line about reservations, and {@code TransferService} contains
 * not one line about waiting lists.</p>
 */
public class ReservationFulfilmentListener implements LibraryEventListener {

    private static final Logger LOGGER = Logger.getLogger(ReservationFulfilmentListener.class.getName());

    private final ReservationService reservationService;

    public ReservationFulfilmentListener(ReservationService reservationService) {
        this.reservationService = Validate.notNull(reservationService, "reservationService");
    }

    @Override
    public boolean isInterestedIn(LibraryEvent event) {
        return event instanceof BookReturnedEvent
                || event instanceof BookTransferredEvent
                || event instanceof BookCheckedOutEvent;
    }

    @Override
    public void onEvent(LibraryEvent event) {
        switch (event) {
            case BookReturnedEvent returned -> tryFulfil(
                    returned.loan().getIsbn(), returned.loan().getBranchId());

            case BookTransferredEvent transferred -> tryFulfil(
                    transferred.copy().getIsbn(), transferred.toBranchId());

            // The patron turned up and collected the copy we were holding.
            case BookCheckedOutEvent checkedOut -> reservationService.markCollected(
                    checkedOut.loan().getCopyId(), checkedOut.loan().getPatronId());

            default -> { /* not interested */ }
        }
    }

    private void tryFulfil(String isbn, String branchId) {
        LOGGER.fine(() -> "Checking waiting list for ISBN %s at branch %s".formatted(isbn, branchId));
        reservationService.fulfilNextInQueue(isbn, branchId);
    }

    @Override
    public String name() {
        return "ReservationFulfilment";
    }
}
