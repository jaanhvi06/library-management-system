package com.library.repository;

import com.library.domain.Reservation;

import java.util.List;

/** Waiting-list storage, keyed by reservation id. */
public interface ReservationRepository extends Repository<Reservation, String> {

    /**
     * @return the pending queue for a title, ordered by when each reservation was
     *         placed — this ordering is what makes the waiting list fair.
     */
    List<Reservation> findPendingByIsbnInQueueOrder(String isbn);

    /** @return every reservation belonging to a patron, newest first. */
    List<Reservation> findByPatron(String patronId);

    /** @return reservations currently held at the desk awaiting collection. */
    List<Reservation> findReady();

    /**
     * @return every reservation for a title that is still going somewhere
     *         (pending or ready) — the ones that would be orphaned if the
     *         catalogue record were withdrawn
     */
    List<Reservation> findOpenByIsbn(String isbn);
}
