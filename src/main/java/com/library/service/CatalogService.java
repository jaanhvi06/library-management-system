package com.library.service;

import com.library.domain.Book;
import com.library.domain.BookCopy;
import com.library.domain.CopyStatus;
import com.library.domain.Reservation;
import com.library.event.BookAddedEvent;
import com.library.event.BookRemovedEvent;
import com.library.event.BookUpdatedEvent;
import com.library.event.LibraryEventPublisher;
import com.library.exception.BookNotFoundException;
import com.library.exception.DuplicateEntityException;
import com.library.exception.InvalidOperationException;
import com.library.factory.BookFactory;
import com.library.repository.BookCopyRepository;
import com.library.repository.BookRepository;
import com.library.repository.ReservationRepository;
import com.library.support.Validate;

import java.time.Clock;
import java.util.Comparator;
import java.util.List;
import java.util.function.Consumer;
import java.util.logging.Logger;

/**
 * Owns the catalogue: adding, updating and withdrawing bibliographic records.
 *
 * <p>Its single responsibility is the <em>record</em> of a title. It knows
 * nothing about lending, waiting lists, or how many physical copies exist —
 * except for one guard on removal, which asks the copy repository whether any
 * copies are still out in the world before letting a title disappear.</p>
 */
public class CatalogService {

    private static final Logger LOGGER = Logger.getLogger(CatalogService.class.getName());

    private final BookRepository bookRepository;
    private final BookCopyRepository bookCopyRepository;
    private final ReservationRepository reservationRepository;
    private final BookFactory bookFactory;
    private final LibraryEventPublisher eventPublisher;
    private final Clock clock;

    public CatalogService(BookRepository bookRepository,
                          BookCopyRepository bookCopyRepository,
                          ReservationRepository reservationRepository,
                          BookFactory bookFactory,
                          LibraryEventPublisher eventPublisher,
                          Clock clock) {
        this.bookRepository = Validate.notNull(bookRepository, "bookRepository");
        this.bookCopyRepository = Validate.notNull(bookCopyRepository, "bookCopyRepository");
        this.reservationRepository = Validate.notNull(reservationRepository, "reservationRepository");
        this.bookFactory = Validate.notNull(bookFactory, "bookFactory");
        this.eventPublisher = Validate.notNull(eventPublisher, "eventPublisher");
        this.clock = Validate.notNull(clock, "clock");
    }

    /** Adds a title built from individual fields. */
    public Book addBook(String isbn, String title, String author, int year, List<String> genres) {
        return addBook(bookFactory.create(isbn, title, author, year, genres));
    }

    /** Adds a title supplied as a finished {@link Book}. */
    public Book addBook(Book book) {
        Validate.notNull(book, "book");
        if (bookRepository.existsById(book.getIsbn())) {
            throw new DuplicateEntityException(
                    "ISBN %s is already in the catalogue ('%s'). Add copies instead of re-adding the title."
                            .formatted(book.getIsbn(), bookRepository.findById(book.getIsbn())
                                    .map(Book::getTitle).orElse("?")));
        }
        Book saved = bookRepository.save(book);
        LOGGER.info(() -> "Catalogued: " + saved);
        eventPublisher.publish(new BookAddedEvent(saved, clock.instant()));
        return saved;
    }

    /**
     * Updates a catalogue record.
     *
     * <p>Because {@link Book} is immutable, the caller mutates a builder rather
     * than the book; the service then swaps the replacement into the repository.
     * The ISBN is the record's identity, so changing it is rejected — that would
     * be creating a different book, not editing this one.</p>
     *
     * <pre>{@code
     * catalogService.updateBook(isbn, builder -> builder.title("Corrected Title"));
     * }</pre>
     */
    public Book updateBook(String isbn, Consumer<Book.Builder> changes) {
        Validate.notNull(changes, "changes");
        Book existing = requireBook(isbn);

        Book.Builder builder = existing.toBuilder().clock(clock);
        changes.accept(builder);
        Book updated = builder.build();

        if (!updated.getIsbn().equals(existing.getIsbn())) {
            throw new InvalidOperationException(
                    "An ISBN identifies the record and cannot be changed (%s -> %s)"
                            .formatted(existing.getIsbn(), updated.getIsbn()));
        }

        Book saved = bookRepository.save(updated);
        LOGGER.info(() -> "Catalogue record updated: " + saved);
        eventPublisher.publish(new BookUpdatedEvent(existing, saved, clock.instant()));
        return saved;
    }

    /**
     * Withdraws a title and all its copies from the library.
     *
     * @throws InvalidOperationException if any copy is on loan, on hold or in
     *         transit — those have to come back before the record can go.
     */
    public void removeBook(String isbn) {
        Book existing = requireBook(isbn);
        List<BookCopy> copies = bookCopyRepository.findByIsbn(existing.getIsbn());

        List<BookCopy> unavailable = copies.stream()
                .filter(copy -> copy.getStatus() != CopyStatus.AVAILABLE
                        && copy.getStatus() != CopyStatus.WITHDRAWN)
                .toList();

        if (!unavailable.isEmpty()) {
            throw new InvalidOperationException(
                    "Cannot remove '%s': %d copy/copies are still %s"
                            .formatted(existing.getTitle(), unavailable.size(),
                                    unavailable.get(0).getStatus().getLabel().toLowerCase()));
        }

        // Copies being back on the shelf is not enough: somebody may still be
        // queueing for this title. Deleting the record underneath them would
        // leave their reservation open forever against an ISBN that no longer
        // resolves, and nothing would ever tell them it is not coming.
        List<Reservation> waiting = reservationRepository.findOpenByIsbn(existing.getIsbn());
        if (!waiting.isEmpty()) {
            throw new InvalidOperationException(
                    "Cannot remove '%s': %d patron(s) are still queueing for it — cancel their reservations first"
                            .formatted(existing.getTitle(), waiting.size()));
        }

        copies.forEach(copy -> bookCopyRepository.deleteById(copy.getCopyId()));
        bookRepository.deleteById(existing.getIsbn());

        LOGGER.info(() -> "Withdrawn from catalogue: %s (%d copies discarded)"
                .formatted(existing.getTitle(), copies.size()));
        eventPublisher.publish(
                new BookRemovedEvent(existing.getIsbn(), existing.getTitle(), clock.instant()));
    }

    /** @throws BookNotFoundException if the ISBN is not catalogued. */
    public Book requireBook(String isbn) {
        String normalised = Book.normaliseIsbn(isbn);
        return bookRepository.findById(normalised)
                .orElseThrow(() -> new BookNotFoundException(normalised));
    }

    /** @return the whole catalogue, ordered by title. */
    public List<Book> listAll() {
        return bookRepository.findAll().stream()
                .sorted(Comparator.comparing(Book::getTitle))
                .toList();
    }

    public long size() {
        return bookRepository.count();
    }
}
