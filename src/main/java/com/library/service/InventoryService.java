package com.library.service;

import com.library.domain.Book;
import com.library.domain.BookCopy;
import com.library.domain.CopyStatus;
import com.library.exception.CopyNotFoundException;
import com.library.factory.BookCopyFactory;
import com.library.repository.BookCopyRepository;
import com.library.repository.BookRepository;
import com.library.support.Validate;

import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.logging.Logger;

/**
 * Tracks the physical stock: which copies exist, where they are, and what state
 * they are in.
 *
 * <p>This is the service that answers the "keep track of available and borrowed
 * books" requirement. It never changes a copy's status itself beyond acquisition
 * and withdrawal — lending, holds and transfers each own their own transitions —
 * which keeps the responsibility here purely one of stock-keeping and reporting.</p>
 */
public class InventoryService {

    private static final Logger LOGGER = Logger.getLogger(InventoryService.class.getName());

    private final BookCopyRepository bookCopyRepository;
    private final BookRepository bookRepository;
    private final BookCopyFactory bookCopyFactory;
    private final BranchService branchService;
    private final CatalogService catalogService;

    public InventoryService(BookCopyRepository bookCopyRepository,
                            BookRepository bookRepository,
                            BookCopyFactory bookCopyFactory,
                            BranchService branchService,
                            CatalogService catalogService) {
        this.bookCopyRepository = Validate.notNull(bookCopyRepository, "bookCopyRepository");
        this.bookRepository = Validate.notNull(bookRepository, "bookRepository");
        this.bookCopyFactory = Validate.notNull(bookCopyFactory, "bookCopyFactory");
        this.branchService = Validate.notNull(branchService, "branchService");
        this.catalogService = Validate.notNull(catalogService, "catalogService");
    }

    /**
     * Acquires copies of an already-catalogued title for a branch.
     *
     * @throws com.library.exception.BookNotFoundException  if the title is not catalogued
     * @throws com.library.exception.BranchNotFoundException if the branch is unknown
     */
    public List<BookCopy> addCopies(String isbn, String branchId, int quantity) {
        Book book = catalogService.requireBook(isbn);
        branchService.require(branchId);

        List<BookCopy> copies = bookCopyFactory.createBatch(book.getIsbn(), branchId, quantity);
        copies.forEach(bookCopyRepository::save);

        LOGGER.info(() -> "Acquired %d copy/copies of '%s' for branch %s"
                .formatted(quantity, book.getTitle(), branchId));
        return copies;
    }

    /** Convenience for acquiring a single copy. */
    public BookCopy addCopy(String isbn, String branchId) {
        return addCopies(isbn, branchId, 1).get(0);
    }

    /** Retires a copy — lost, damaged, or weeded. */
    public BookCopy withdrawCopy(String copyId) {
        BookCopy copy = requireCopy(copyId);
        copy.withdraw();
        bookCopyRepository.save(copy);
        LOGGER.info(() -> "Copy withdrawn from circulation: " + copyId);
        return copy;
    }

    /** @throws CopyNotFoundException if the copy id is unknown. */
    public BookCopy requireCopy(String copyId) {
        return bookCopyRepository.findById(copyId)
                .orElseThrow(() -> new CopyNotFoundException(copyId));
    }

    /**
     * Picks a copy this patron may take home from the given branch.
     *
     * <p>A copy held for <em>this</em> patron is preferred over a free one, so
     * that collecting a reservation consumes the hold rather than leaving it
     * stranded on the shelf.</p>
     */
    public Optional<BookCopy> findLendableCopy(String isbn, String branchId, String patronId) {
        String normalised = Book.normaliseIsbn(isbn);
        List<BookCopy> atBranch = bookCopyRepository.findByBranch(branchId).stream()
                .filter(copy -> copy.getIsbn().equals(normalised))
                .toList();

        return atBranch.stream()
                .filter(copy -> copy.getStatus() == CopyStatus.ON_HOLD && copy.isBorrowableBy(patronId))
                .findFirst()
                .or(() -> atBranch.stream()
                        .filter(copy -> copy.getStatus() == CopyStatus.AVAILABLE)
                        .findFirst());
    }

    public List<BookCopy> copiesOf(String isbn) {
        return bookCopyRepository.findByIsbn(isbn);
    }

    public List<BookCopy> copiesAt(String branchId) {
        return bookCopyRepository.findByBranch(branchId);
    }

    /** @return how many copies of a title could be lent right now, library-wide. */
    public int availableCount(String isbn) {
        return (int) copiesOf(isbn).stream()
                .filter(copy -> copy.getStatus() == CopyStatus.AVAILABLE)
                .count();
    }

    /** @return how many copies of a title could be lent right now at one branch. */
    public int availableCountAt(String isbn, String branchId) {
        return bookCopyRepository
                .findByIsbnAndBranchAndStatus(isbn, branchId, CopyStatus.AVAILABLE)
                .size();
    }

    /** @return how many copies of a title are currently out with patrons. */
    public int borrowedCount(String isbn) {
        return (int) copiesOf(isbn).stream()
                .filter(copy -> copy.getStatus() == CopyStatus.ON_LOAN)
                .count();
    }

    /** Builds the availability breakdown for one title. */
    public TitleAvailability availability(String isbn) {
        Book book = catalogService.requireBook(isbn);
        List<BookCopy> copies = copiesOf(book.getIsbn());

        Map<String, Integer> availableByBranch = new LinkedHashMap<>();
        int available = 0;
        int onLoan = 0;
        int onHold = 0;
        int inTransit = 0;

        for (BookCopy copy : copies) {
            switch (copy.getStatus()) {
                case AVAILABLE -> {
                    available++;
                    availableByBranch.merge(copy.getBranchId(), 1, Integer::sum);
                }
                case ON_LOAN -> onLoan++;
                case ON_HOLD -> onHold++;
                case IN_TRANSIT -> inTransit++;
                case WITHDRAWN -> { /* still recorded, never lendable */ }
            }
        }

        return new TitleAvailability(book, copies.size(), available, onLoan, onHold,
                inTransit, availableByBranch);
    }

    /** The whole-library stock report, ordered by title. */
    public List<TitleAvailability> report() {
        return bookRepository.findAll().stream()
                .map(book -> availability(book.getIsbn()))
                .sorted(Comparator.comparing(entry -> entry.book().getTitle()))
                .toList();
    }

    /** @return every title with no lendable copy anywhere — the reservation candidates. */
    public List<TitleAvailability> fullyLentOut() {
        return report().stream()
                .filter(entry -> entry.totalCopies() > 0 && !entry.isAvailableSomewhere())
                .toList();
    }
}
