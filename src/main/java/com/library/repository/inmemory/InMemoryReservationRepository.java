package com.library.repository.inmemory;

import com.library.domain.Book;
import com.library.domain.Reservation;
import com.library.domain.ReservationStatus;
import com.library.repository.ReservationRepository;

import java.util.Comparator;
import java.util.List;
import java.util.Objects;

/** In-memory waiting lists. */
public class InMemoryReservationRepository extends InMemoryRepository<Reservation, String>
        implements ReservationRepository {

    @Override
    protected String idOf(Reservation reservation) {
        return reservation.getId();
    }

    @Override
    public List<Reservation> findPendingByIsbnInQueueOrder(String isbn) {
        String normalised = Book.normaliseIsbn(isbn);
        return filter(reservation -> reservation.getIsbn().equals(normalised)
                && reservation.getStatus() == ReservationStatus.PENDING).stream()
                .sorted(Comparator.comparing(Reservation::getPlacedAt))
                .toList();
    }

    @Override
    public List<Reservation> findByPatron(String patronId) {
        return filter(reservation -> Objects.equals(reservation.getPatronId(), patronId)).stream()
                .sorted(Comparator.comparing(Reservation::getPlacedAt).reversed())
                .toList();
    }

    @Override
    public List<Reservation> findReady() {
        return filter(reservation -> reservation.getStatus() == ReservationStatus.READY);
    }

    @Override
    public List<Reservation> findOpenByIsbn(String isbn) {
        String normalised = Book.normaliseIsbn(isbn);
        return filter(reservation -> reservation.getIsbn().equals(normalised)
                && reservation.getStatus().isOpen());
    }
}
