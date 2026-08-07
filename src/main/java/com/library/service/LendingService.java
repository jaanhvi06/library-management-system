package com.library.service;

import com.library.domain.Book;
import com.library.domain.BookCopy;
import com.library.domain.Loan;
import com.library.domain.Patron;
import com.library.event.BookCheckedOutEvent;
import com.library.event.BookReturnedEvent;
import com.library.event.LibraryEventPublisher;
import com.library.exception.InvalidOperationException;
import com.library.exception.LoanLimitExceededException;
import com.library.exception.NoCopyAvailableException;
import com.library.factory.IdGenerator;
import com.library.policy.LoanPolicy;
import com.library.repository.BookCopyRepository;
import com.library.repository.LoanRepository;
import com.library.support.Validate;

import java.time.Clock;
import java.time.LocalDate;
import java.util.Comparator;
import java.util.List;
import java.util.logging.Logger;

/**
 * The circulation desk: checking books out, taking them back, and answering
 * questions about who has what.
 *
 * <p>Two things are worth noticing about the dependencies.</p>
 *
 * <p>First, the lending <em>rules</em> are not here. Loan length, borrowing
 * allowance and fines all come from the injected {@link LoanPolicy}, so a branch
 * can run short-loan rules without this class knowing.</p>
 *
 * <p>Second, there is not one mention of reservations, despite reservations
 * being deeply entangled with lending in practice. Returning a copy publishes a
 * {@code BookReturnedEvent}; whether anybody is waiting for it is somebody
 * else's problem. That is the Observer pattern buying genuine decoupling rather
 * than decoration.</p>
 */
public class LendingService {

    private static final Logger LOGGER = Logger.getLogger(LendingService.class.getName());
    private static final String LOAN_ID_PREFIX = "LOAN";

    private final LoanRepository loanRepository;
    private final BookCopyRepository bookCopyRepository;
    private final InventoryService inventoryService;
    private final PatronService patronService;
    private final CatalogService catalogService;
    private final LoanPolicy loanPolicy;
    private final IdGenerator idGenerator;
    private final LibraryEventPublisher eventPublisher;
    private final Clock clock;

    public LendingService(LoanRepository loanRepository,
                          BookCopyRepository bookCopyRepository,
                          InventoryService inventoryService,
                          PatronService patronService,
                          CatalogService catalogService,
                          LoanPolicy loanPolicy,
                          IdGenerator idGenerator,
                          LibraryEventPublisher eventPublisher,
                          Clock clock) {
        this.loanRepository = Validate.notNull(loanRepository, "loanRepository");
        this.bookCopyRepository = Validate.notNull(bookCopyRepository, "bookCopyRepository");
        this.inventoryService = Validate.notNull(inventoryService, "inventoryService");
        this.patronService = Validate.notNull(patronService, "patronService");
        this.catalogService = Validate.notNull(catalogService, "catalogService");
        this.loanPolicy = Validate.notNull(loanPolicy, "loanPolicy");
        this.idGenerator = Validate.notNull(idGenerator, "idGenerator");
        this.eventPublisher = Validate.notNull(eventPublisher, "eventPublisher");
        this.clock = Validate.notNull(clock, "clock");
    }

    /**
     * Lends any suitable copy of a title from a branch.
     *
     * @throws NoCopyAvailableException   if nothing lendable is on the shelf there
     * @throws LoanLimitExceededException if the patron is at their allowance
     */
    public Loan checkOut(String patronId, String isbn, String branchId) {
        Patron patron = patronService.require(patronId);
        Book book = catalogService.requireBook(isbn);
        Validate.notBlank(branchId, "branchId");

        enforceLoanLimit(patron);

        BookCopy copy = inventoryService.findLendableCopy(book.getIsbn(), branchId, patron.getId())
                .orElseThrow(() -> new NoCopyAvailableException(book.getIsbn(), branchId));

        return lend(patron, copy);
    }

    /** Lends one specific copy — the barcode-scanner path at the desk. */
    public Loan checkOutCopy(String patronId, String copyId) {
        Patron patron = patronService.require(patronId);
        BookCopy copy = inventoryService.requireCopy(copyId);

        enforceLoanLimit(patron);

        if (!copy.isBorrowableBy(patron.getId())) {
            throw new InvalidOperationException(
                    "Copy %s is not available to patron %s — it is %s"
                            .formatted(copyId, patronId, copy.getStatus().getLabel().toLowerCase()));
        }
        return lend(patron, copy);
    }

    /**
     * Takes a copy back.
     *
     * <p>The copy is returned to the shelf <em>before</em> the event is
     * published, so that a listener reacting to the return finds a copy it can
     * legitimately place on hold.</p>
     */
    public Loan returnCopy(String copyId) {
        BookCopy copy = inventoryService.requireCopy(copyId);

        Loan loan = loanRepository.findActiveByCopyId(copyId)
                .orElseThrow(() -> new InvalidOperationException(
                        "Copy %s is not currently on loan".formatted(copyId)));

        LocalDate today = LocalDate.now(clock);
        boolean wasOverdue = loan.isOverdue(today);
        long daysLate = loan.daysOverdue(today);

        loan.markReturned(today);
        loanRepository.save(loan);

        copy.returnToShelf();
        bookCopyRepository.save(copy);

        if (wasOverdue) {
            LOGGER.warning(() -> "Copy %s returned %d day(s) late by patron %s — fine due: %.2f"
                    .formatted(copyId, daysLate, loan.getPatronId(), loanPolicy.fineFor(daysLate)));
        } else {
            LOGGER.info(() -> "Copy %s returned by patron %s".formatted(copyId, loan.getPatronId()));
        }

        eventPublisher.publish(new BookReturnedEvent(loan, wasOverdue, clock.instant()));
        return loan;
    }

    /** The patron's complete borrowing history, oldest first. */
    public List<Loan> getBorrowingHistory(String patronId) {
        patronService.require(patronId);
        return loanRepository.findByPatron(patronId);
    }

    /** The titles the patron currently has out. */
    public List<Loan> getActiveLoans(String patronId) {
        patronService.require(patronId);
        return loanRepository.findActiveByPatron(patronId);
    }

    /** Every loan across the library that is past its due date, most overdue first. */
    public List<Loan> getOverdueLoans() {
        LocalDate today = LocalDate.now(clock);
        return loanRepository.findAllActive().stream()
                .filter(loan -> loan.isOverdue(today))
                .sorted(Comparator.comparing(Loan::getDueOn))
                .toList();
    }

    /** @return the fine currently owed on a loan, per the active policy. */
    public double fineFor(Loan loan) {
        Validate.notNull(loan, "loan");
        return loanPolicy.fineFor(loan.daysOverdue(LocalDate.now(clock)));
    }

    /** @return how many more titles this patron may borrow. */
    public int remainingAllowance(String patronId) {
        patronService.require(patronId);
        return Math.max(0, loanPolicy.maxConcurrentLoans()
                - loanRepository.findActiveByPatron(patronId).size());
    }

    public LoanPolicy getLoanPolicy() {
        return loanPolicy;
    }

    private void enforceLoanLimit(Patron patron) {
        int active = loanRepository.findActiveByPatron(patron.getId()).size();
        if (active >= loanPolicy.maxConcurrentLoans()) {
            throw new LoanLimitExceededException(patron.getId(), loanPolicy.maxConcurrentLoans());
        }
    }

    /** The shared tail of both checkout paths. */
    private Loan lend(Patron patron, BookCopy copy) {
        LocalDate today = LocalDate.now(clock);

        // The copy validates the transition itself and refuses an illegal one.
        copy.checkOut(patron.getId());
        bookCopyRepository.save(copy);

        Loan loan = new Loan(
                idGenerator.next(LOAN_ID_PREFIX),
                copy.getCopyId(),
                copy.getIsbn(),
                patron.getId(),
                copy.getBranchId(),
                today,
                loanPolicy.dueDateFor(today));
        loanRepository.save(loan);

        LOGGER.info(() -> "Copy %s lent to %s until %s"
                .formatted(copy.getCopyId(), patron.getName(), loan.getDueOn()));

        eventPublisher.publish(new BookCheckedOutEvent(loan, clock.instant()));
        return loan;
    }
}
