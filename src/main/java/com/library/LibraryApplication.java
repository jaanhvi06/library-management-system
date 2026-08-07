package com.library;

import com.library.event.LibraryEventPublisher;
import com.library.event.listener.AuditLogListener;
import com.library.event.listener.PatronNotificationListener;
import com.library.event.listener.ReservationFulfilmentListener;
import com.library.factory.BookCopyFactory;
import com.library.factory.BookFactory;
import com.library.factory.IdGenerator;
import com.library.factory.PatronFactory;
import com.library.factory.SequentialIdGenerator;
import com.library.notification.CompositeNotifier;
import com.library.notification.ConsoleNotifier;
import com.library.notification.EmailNotifier;
import com.library.notification.Notifier;
import com.library.policy.LoanPolicy;
import com.library.policy.StandardLoanPolicy;
import com.library.recommendation.RecommendationStrategy;
import com.library.recommendation.WeightedCompositeRecommendationStrategy;
import com.library.repository.BookCopyRepository;
import com.library.repository.BookRepository;
import com.library.repository.BranchRepository;
import com.library.repository.LoanRepository;
import com.library.repository.PatronRepository;
import com.library.repository.ReservationRepository;
import com.library.repository.inmemory.InMemoryBookCopyRepository;
import com.library.repository.inmemory.InMemoryBookRepository;
import com.library.repository.inmemory.InMemoryBranchRepository;
import com.library.repository.inmemory.InMemoryLoanRepository;
import com.library.repository.inmemory.InMemoryPatronRepository;
import com.library.repository.inmemory.InMemoryReservationRepository;
import com.library.service.BranchService;
import com.library.service.CatalogService;
import com.library.service.InventoryService;
import com.library.service.LendingService;
import com.library.service.PatronService;
import com.library.service.RecommendationService;
import com.library.service.ReservationService;
import com.library.service.SearchService;
import com.library.service.TransferService;
import com.library.support.Validate;

import java.time.Clock;
import java.util.List;

/**
 * The composition root: the one place that knows which concrete class satisfies
 * each abstraction, and wires the whole object graph together.
 *
 * <p>Doing this by hand, in one class, is the point. Every other class in the
 * system receives its collaborators through its constructor and never reaches
 * out for one — no singletons, no static lookups, no service locator. That is
 * what makes each of them independently testable: hand a service a stub
 * repository and a frozen clock and it will behave.</p>
 *
 * <p>The three swappable decisions all surface here as constructor arguments or
 * one-line choices: which {@link Clock} time comes from, which
 * {@link LoanPolicy} governs lending, which {@link RecommendationStrategy}
 * generates suggestions, and which repository implementations back the data.
 * Changing any of them touches this file only.</p>
 */
public class LibraryApplication {

    private final LibraryEventPublisher eventPublisher;

    private final BranchService branchService;
    private final CatalogService catalogService;
    private final SearchService searchService;
    private final PatronService patronService;
    private final InventoryService inventoryService;
    private final LendingService lendingService;
    private final ReservationService reservationService;
    private final TransferService transferService;
    private final RecommendationService recommendationService;

    /** Builds a library on the system clock with the standard lending rules. */
    public LibraryApplication() {
        this(Clock.systemDefaultZone(), new StandardLoanPolicy(),
                WeightedCompositeRecommendationStrategy.standard());
    }

    public LibraryApplication(Clock clock, LoanPolicy loanPolicy) {
        this(clock, loanPolicy, WeightedCompositeRecommendationStrategy.standard());
    }

    public LibraryApplication(Clock clock,
                              LoanPolicy loanPolicy,
                              RecommendationStrategy recommendationStrategy) {
        Validate.notNull(clock, "clock");
        Validate.notNull(loanPolicy, "loanPolicy");
        Validate.notNull(recommendationStrategy, "recommendationStrategy");

        // --- Storage. Swap these six lines for JDBC-backed versions and nothing
        // --- else in the system needs to change.
        BookRepository bookRepository = new InMemoryBookRepository();
        BookCopyRepository bookCopyRepository = new InMemoryBookCopyRepository();
        PatronRepository patronRepository = new InMemoryPatronRepository();
        LoanRepository loanRepository = new InMemoryLoanRepository();
        ReservationRepository reservationRepository = new InMemoryReservationRepository();
        BranchRepository branchRepository = new InMemoryBranchRepository();

        // --- Factories and id generation.
        IdGenerator idGenerator = new SequentialIdGenerator();
        BookFactory bookFactory = new BookFactory(clock);
        BookCopyFactory bookCopyFactory = new BookCopyFactory(idGenerator);
        PatronFactory patronFactory = new PatronFactory(idGenerator, clock);

        // --- The event bus that keeps the services from having to know about
        // --- each other.
        this.eventPublisher = new LibraryEventPublisher();

        // --- Services, in dependency order.
        this.branchService = new BranchService(branchRepository);
        this.catalogService = new CatalogService(
                bookRepository, bookCopyRepository, reservationRepository,
                bookFactory, eventPublisher, clock);
        this.searchService = new SearchService(bookRepository);
        this.patronService = new PatronService(
                patronRepository, patronFactory, eventPublisher, clock);
        this.inventoryService = new InventoryService(
                bookCopyRepository, bookRepository, bookCopyFactory, branchService, catalogService);
        this.lendingService = new LendingService(
                loanRepository, bookCopyRepository, inventoryService, patronService,
                catalogService, loanPolicy, idGenerator, eventPublisher, clock);
        this.reservationService = new ReservationService(
                reservationRepository, bookCopyRepository, catalogService, patronService,
                loanPolicy, idGenerator, eventPublisher, clock);
        this.transferService = new TransferService(
                bookCopyRepository, inventoryService, branchService, eventPublisher, clock);
        this.recommendationService = new RecommendationService(
                bookRepository, loanRepository, patronService, inventoryService, recommendationStrategy);

        // --- Notification channels, presented to the listener as a single Notifier.
        Notifier notifier = new CompositeNotifier(List.of(
                new ConsoleNotifier(),
                new EmailNotifier("noreply@library.example")));

        // --- Observers. Subscribing happens last, once every service exists.
        // --- Note that ReservationFulfilmentListener holds the reservation
        // --- service while the reservation service publishes to the bus the
        // --- listener is attached to; routing through the publisher is what
        // --- keeps that from becoming a compile-time circular dependency.
        eventPublisher.subscribe(new AuditLogListener());
        eventPublisher.subscribe(new ReservationFulfilmentListener(reservationService));
        eventPublisher.subscribe(new PatronNotificationListener(
                notifier, patronRepository, bookRepository));
    }

    public LibraryEventPublisher getEventPublisher() {
        return eventPublisher;
    }

    public BranchService branches() {
        return branchService;
    }

    public CatalogService catalog() {
        return catalogService;
    }

    public SearchService search() {
        return searchService;
    }

    public PatronService patrons() {
        return patronService;
    }

    public InventoryService inventory() {
        return inventoryService;
    }

    public LendingService lending() {
        return lendingService;
    }

    public ReservationService reservations() {
        return reservationService;
    }

    public TransferService transfers() {
        return transferService;
    }

    public RecommendationService recommendations() {
        return recommendationService;
    }
}
