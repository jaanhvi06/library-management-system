package com.library;

import com.library.config.LoggingConfig;
import com.library.domain.Book;
import com.library.domain.BookCopy;
import com.library.domain.Loan;
import com.library.domain.Patron;
import com.library.domain.Reservation;
import com.library.exception.LibraryException;
import com.library.factory.BookFactory;
import com.library.policy.LoanPolicy;
import com.library.policy.ShortLoanPolicy;
import com.library.policy.StandardLoanPolicy;
import com.library.recommendation.Recommendation;
import com.library.service.CatalogService;
import com.library.service.InventoryService;
import com.library.service.LendingService;
import com.library.service.PatronService;
import com.library.service.ReservationService;
import com.library.service.SearchService;
import com.library.service.TransferService;
import com.library.support.AdjustableClock;

import java.time.LocalDate;
import java.util.List;
import java.util.stream.Collectors;

/**
 * An end-to-end walk through the Library Management System.
 *
 * <p>Everything here is a real call against the real services — there is no
 * staged output. The interesting moments are the ones where a single action sets
 * off a chain nobody explicitly ordered: returning a book satisfies somebody's
 * reservation, which notifies them, all because three listeners are subscribed
 * to an event bus.</p>
 *
 * <p>Run it with {@code ./run.sh}, or see {@code README.md} for the raw
 * {@code javac} invocation.</p>
 */
public final class Main {

    private static final String CENTRAL = "CENTRAL";
    private static final String RIVERSIDE = "RIVERSIDE";

    private static final String DUNE = "9780441013593";
    private static final String HOBBIT = "9780547928227";
    private static final String LOTR = "9780618640157";
    private static final String MOCKINGBIRD = "9780061120084";
    private static final String NINETEEN_EIGHTY_FOUR = "9780452284234";
    private static final String ANIMAL_FARM = "9780141036144";
    private static final String BRIEF_HISTORY = "9780553380163";
    private static final String CATCHER = "9780316769488";
    private static final String SAPIENS = "9780062316097";
    private static final String HITCHHIKER = "9780345391803";

    private Main() {
        // entry point only
    }

    public static void main(String[] args) {
        LoggingConfig.initialise();

        // An adjustable clock lets the demo skip forward a month later on, to
        // watch loans fall overdue and reservation holds lapse.
        AdjustableClock clock = AdjustableClock.startingNow();
        LibraryApplication library = new LibraryApplication(clock, new StandardLoanPolicy());

        banner("LIBRARY MANAGEMENT SYSTEM");
        println("  Lending policy : " + library.lending().getLoanPolicy().name());
        println("  Recommender    : " + library.recommendations().getStrategy().name());
        println("  Event listeners: " + library.getEventPublisher().listenerCount());

        section("1. BRANCHES, CATALOGUE AND STOCK");
        seedBranchesAndCatalogue(library);

        section("2. SEARCHING THE CATALOGUE");
        demonstrateSearch(library);

        section("3. PATRON MANAGEMENT");
        List<Patron> patrons = registerPatrons(library);
        Patron alice = patrons.get(0);
        Patron bob = patrons.get(1);
        Patron chloe = patrons.get(2);

        section("4. LENDING");
        Loan aliceDune = demonstrateLending(library, alice);

        section("5. BUILDING UP BORROWING HISTORY");
        buildBorrowingHistory(library, alice, bob, chloe);

        section("6. RESERVATIONS AND NOTIFICATIONS");
        Loan bobDune = demonstrateReservations(library, alice, bob, aliceDune);

        section("7. MULTI-BRANCH SUPPORT AND TRANSFERS");
        demonstrateTransfers(library, chloe);

        section("8. RECOMMENDATIONS");
        demonstrateRecommendations(library, alice, bob, chloe);

        section("9. TIME PASSES: OVERDUE LOANS AND LAPSED HOLDS");
        demonstrateTimePassing(library, clock, bobDune);

        section("10. INVENTORY REPORT");
        demonstrateInventoryReport(library);

        section("11. UPDATING AND WITHDRAWING CATALOGUE RECORDS");
        demonstrateCatalogueMaintenance(library, alice);

        section("12. GUARD RAILS");
        demonstrateGuardRails(library, alice, bob);

        section("13. SWAPPING THE LENDING POLICY (STRATEGY PATTERN)");
        demonstratePolicySubstitution(clock);

        banner("DEMONSTRATION COMPLETE");
    }

    // ------------------------------------------------------------------
    // 1. Branches, catalogue and stock
    // ------------------------------------------------------------------

    private static void seedBranchesAndCatalogue(LibraryApplication library) {
        library.branches().register(CENTRAL, "Central Library", "1 High Street");
        library.branches().register(RIVERSIDE, "Riverside Branch", "42 Mill Lane");

        CatalogService catalog = library.catalog();
        catalog.addBook(DUNE, "Dune", "Frank Herbert", 1965, List.of("science fiction"));
        catalog.addBook(HOBBIT, "The Hobbit", "J.R.R. Tolkien", 1937, List.of("fantasy", "adventure"));
        catalog.addBook(LOTR, "The Lord of the Rings", "J.R.R. Tolkien", 1954, List.of("fantasy", "adventure"));
        catalog.addBook(MOCKINGBIRD, "To Kill a Mockingbird", "Harper Lee", 1960, List.of("classic", "fiction"));
        catalog.addBook(NINETEEN_EIGHTY_FOUR, "Nineteen Eighty-Four", "George Orwell", 1949, List.of("dystopia", "classic"));
        catalog.addBook(BRIEF_HISTORY, "A Brief History of Time", "Stephen Hawking", 1988, List.of("science", "non-fiction"));
        catalog.addBook(CATCHER, "The Catcher in the Rye", "J.D. Salinger", 1951, List.of("classic", "fiction"));
        catalog.addBook(SAPIENS, "Sapiens", "Yuval Noah Harari", 2011, List.of("history", "non-fiction", "science"));
        catalog.addBook(HITCHHIKER, "The Hitchhiker's Guide to the Galaxy", "Douglas Adams", 1979, List.of("science fiction", "comedy"));

        step("The factory can also parse a supplier's catalogue import line");
        Book animalFarm = new BookFactory().createFromCatalogueLine(
                "978-0-14-103614-4|Animal Farm|George Orwell|1945|dystopia,classic,satire");
        library.catalog().addBook(animalFarm);
        println("   Parsed and catalogued: " + animalFarm);
        println("   Note the hyphenated ISBN normalised to " + animalFarm.getIsbn());

        step("Acquiring physical copies across the two branches");
        InventoryService inventory = library.inventory();
        inventory.addCopies(DUNE, CENTRAL, 1);
        inventory.addCopies(HOBBIT, CENTRAL, 2);
        inventory.addCopies(MOCKINGBIRD, CENTRAL, 1);
        inventory.addCopies(NINETEEN_EIGHTY_FOUR, CENTRAL, 2);
        inventory.addCopies(ANIMAL_FARM, CENTRAL, 1);
        inventory.addCopies(BRIEF_HISTORY, CENTRAL, 1);
        inventory.addCopies(CATCHER, CENTRAL, 1);
        inventory.addCopies(SAPIENS, CENTRAL, 2);
        inventory.addCopies(HITCHHIKER, CENTRAL, 1);
        inventory.addCopies(LOTR, RIVERSIDE, 1);
        inventory.addCopies(HOBBIT, RIVERSIDE, 1);
        inventory.addCopies(SAPIENS, RIVERSIDE, 1);

        println("");
        println("   Catalogue holds %d titles across %d branches."
                .formatted(library.catalog().size(), library.branches().listAll().size()));
    }

    // ------------------------------------------------------------------
    // 2. Search
    // ------------------------------------------------------------------

    private static void demonstrateSearch(LibraryApplication library) {
        SearchService search = library.search();
        println("   Registered strategies: " + search.availableStrategies());

        printMatches("by title, 'the'", search.byTitle("the"));
        printMatches("by author, 'orwell'", search.byAuthor("orwell"));
        printMatches("by ISBN, '978-0-441-01359-3' (hyphens and all)", search.byIsbn("978-0-441-01359-3"));
        printMatches("by ISBN prefix, '97805'", search.byIsbn("97805"));
        printMatches("by genre, 'classic'", search.byGenre("classic"));
        printMatches("single search box, 'tolkien'", search.byAnyField("tolkien"));
    }

    private static void printMatches(String description, List<Book> matches) {
        println("");
        println("   Search %s -> %d match(es)".formatted(description, matches.size()));
        matches.forEach(book -> println("      " + book));
    }

    // ------------------------------------------------------------------
    // 3. Patrons
    // ------------------------------------------------------------------

    private static List<Patron> registerPatrons(LibraryApplication library) {
        PatronService patrons = library.patrons();

        Patron alice = patrons.register("Alice Nguyen", "alice@example.com",
                "07700 900111", List.of("science fiction", "fantasy"));
        Patron bob = patrons.register("Bob Okafor", "bob@example.com",
                "07700 900222", List.of("classic"));
        Patron chloe = patrons.register("Chloe Martin", "chloe@example.com",
                "07700 900333", List.of("non-fiction", "science"));

        step("Bob changes his email address");
        Patron updated = patrons.updateContactDetails(bob.getId(), "bob.okafor@example.com", "07700 900999");
        println("   " + updated);

        return List.of(alice, updated, chloe);
    }

    // ------------------------------------------------------------------
    // 4. Lending
    // ------------------------------------------------------------------

    private static Loan demonstrateLending(LibraryApplication library, Patron alice) {
        LendingService lending = library.lending();

        step("Alice borrows the library's only copy of Dune");
        Loan loan = lending.checkOut(alice.getId(), DUNE, CENTRAL);

        println("");
        println("   " + loan);
        println("   Dune availability now: " + library.inventory().availability(DUNE));
        println("   Alice may borrow %d more title(s)".formatted(lending.remainingAllowance(alice.getId())));
        return loan;
    }

    // ------------------------------------------------------------------
    // 5. Borrowing history
    // ------------------------------------------------------------------

    private static void buildBorrowingHistory(LibraryApplication library,
                                              Patron alice, Patron bob, Patron chloe) {
        step("A few weeks of ordinary borrowing and returning");

        borrowAndReturn(library, alice, HOBBIT);
        borrowAndReturn(library, alice, HITCHHIKER);

        borrowAndReturn(library, bob, NINETEEN_EIGHTY_FOUR);
        borrowAndReturn(library, bob, MOCKINGBIRD);
        borrowAndReturn(library, bob, HOBBIT);

        borrowAndReturn(library, chloe, SAPIENS);
        borrowAndReturn(library, chloe, BRIEF_HISTORY);
        borrowAndReturn(library, chloe, NINETEEN_EIGHTY_FOUR);

        step("Alice's borrowing history, reconstructed from the loan ledger");
        library.lending().getBorrowingHistory(alice.getId()).forEach(loan ->
                println("   %-12s %-38s %s".formatted(
                        loan.getCheckedOutOn(),
                        titleOf(library, loan.getIsbn()),
                        loan.isActive() ? "still out" : "returned " + loan.getReturnedOn().orElseThrow())));
    }

    private static void borrowAndReturn(LibraryApplication library, Patron patron, String isbn) {
        Loan loan = library.lending().checkOut(patron.getId(), isbn, CENTRAL);
        library.lending().returnCopy(loan.getCopyId());
    }

    // ------------------------------------------------------------------
    // 6. Reservations
    // ------------------------------------------------------------------

    private static Loan demonstrateReservations(LibraryApplication library,
                                                Patron alice, Patron bob, Loan aliceDune) {
        ReservationService reservations = library.reservations();

        step("Bob wants Dune, but Alice has the only copy");
        println("   Copies of Dune free at Central: "
                + library.inventory().availableCountAt(DUNE, CENTRAL));

        Reservation reservation = reservations.reserve(bob.getId(), DUNE, CENTRAL);
        println("   " + reservation);
        println("   Queue length for Dune: " + reservations.queueFor(DUNE).size());

        step("Alice returns Dune — one call, and three listeners react in turn");
        println("   (audit log -> reservation fulfilment -> patron notification)");
        println("");
        library.lending().returnCopy(aliceDune.getCopyId());

        println("");
        println("   Reservation is now: " + reservations.require(reservation.getId()).getStatus());
        println("   Dune availability : " + library.inventory().availability(DUNE));
        println("   ...the copy is on hold, not on the shelf: nobody else can take it.");

        step("Bob comes in and collects the copy held for him");
        Loan bobLoan = library.lending().checkOut(bob.getId(), DUNE, CENTRAL);
        println("");
        println("   " + bobLoan);
        println("   Reservation is now: " + reservations.require(reservation.getId()).getStatus());
        return bobLoan;
    }

    // ------------------------------------------------------------------
    // 7. Multi-branch transfers
    // ------------------------------------------------------------------

    private static void demonstrateTransfers(LibraryApplication library, Patron chloe) {
        step("Where the stock actually sits");
        println("   Central copies  : " + library.inventory().copiesAt(CENTRAL).size());
        println("   Riverside copies: " + library.inventory().copiesAt(RIVERSIDE).size());
        println("   The Lord of the Rings: " + library.inventory().availability(LOTR));
        println("   ...held only at Riverside.");

        step("Chloe reserves it for collection at Central, where there are no copies");
        Reservation reservation = library.reservations().reserve(chloe.getId(), LOTR, CENTRAL);
        println("   " + reservation);

        step("Central requests a copy from Riverside");
        TransferService transfers = library.transfers();
        println("   Copies in transit before: " + transfers.inFlightCount());
        println("");

        BookCopy moved = transfers.transferAnyAvailableCopy(LOTR, CENTRAL);

        println("");
        println("   " + moved);
        println("   Arriving stock is offered straight to the waiting list, so:");
        println("   Chloe's reservation is now: "
                + library.reservations().require(reservation.getId()).getStatus());
        println("   (she will not collect it — section 9 shows the hold lapsing)");
    }

    // ------------------------------------------------------------------
    // 8. Recommendations
    // ------------------------------------------------------------------

    private static void demonstrateRecommendations(LibraryApplication library,
                                                   Patron alice, Patron bob, Patron chloe) {
        println("   Blending author affinity, genre affinity, collaborative");
        println("   filtering and overall popularity.");

        printRecommendations(library, alice);
        printRecommendations(library, bob);
        printRecommendations(library, chloe);
    }

    private static void printRecommendations(LibraryApplication library, Patron patron) {
        String read = library.lending().getBorrowingHistory(patron.getId()).stream()
                .map(loan -> titleOf(library, loan.getIsbn()))
                .distinct()
                .collect(Collectors.joining(", "));

        println("");
        println("   " + patron.getName() + " (prefers " + patron.getPreferredGenres() + ")");
        println("      has read: " + (read.isEmpty() ? "nothing yet" : read));

        List<Recommendation> suggestions = library.recommendations().recommendFor(patron.getId(), 4);
        if (suggestions.isEmpty()) {
            println("      nothing to suggest yet");
            return;
        }
        suggestions.forEach(suggestion -> println("      -> " + suggestion));
    }

    // ------------------------------------------------------------------
    // 9. Time passing
    // ------------------------------------------------------------------

    private static void demonstrateTimePassing(LibraryApplication library,
                                               AdjustableClock clock, Loan bobDune) {
        LendingService lending = library.lending();

        println("   Today is " + LocalDate.now(clock) + "; Bob's copy of Dune is due "
                + bobDune.getDueOn());

        step("Thirty days pass");
        clock.advanceDays(30);
        println("   Today is now " + LocalDate.now(clock));

        List<Loan> overdue = lending.getOverdueLoans();
        println("");
        println("   Overdue loans: " + overdue.size());
        overdue.forEach(loan -> println("      %-34s %d day(s) late, fine %.2f".formatted(
                titleOf(library, loan.getIsbn()),
                loan.daysOverdue(LocalDate.now(clock)),
                lending.fineFor(loan))));

        step("Bob finally brings Dune back");
        println("");
        lending.returnCopy(bobDune.getCopyId());

        step("And the hold Chloe never collected has lapsed");
        println("");
        List<Reservation> lapsed = library.reservations().expireStaleHolds();
        println("");
        println("   Expired holds: " + lapsed.size());
        println("   The Lord of the Rings is back on the shelf: "
                + library.inventory().availability(LOTR));
    }

    // ------------------------------------------------------------------
    // 10. Inventory report
    // ------------------------------------------------------------------

    private static void demonstrateInventoryReport(LibraryApplication library) {
        println("");
        library.inventory().report().forEach(entry -> println("   " + entry));

        List<?> lentOut = library.inventory().fullyLentOut();
        println("");
        println("   Titles with nothing free anywhere: " + lentOut.size());
        lentOut.forEach(entry -> println("      " + entry));
    }

    // ------------------------------------------------------------------
    // 11. Catalogue maintenance
    // ------------------------------------------------------------------

    private static void demonstrateCatalogueMaintenance(LibraryApplication library, Patron alice) {
        CatalogService catalog = library.catalog();

        step("Correcting a catalogue record (the Book itself is immutable)");
        println("   Before: " + catalog.requireBook(NINETEEN_EIGHTY_FOUR));
        println("");
        Book updated = catalog.updateBook(NINETEEN_EIGHTY_FOUR,
                builder -> builder.title("Nineteen Eighty-Four (Centenary Edition)").genre("politics"));
        println("");
        println("   After : " + updated);
        println("   Genres: " + updated.getGenres());

        step("A title cannot be withdrawn while a copy is out");
        Loan loan = library.lending().checkOut(alice.getId(), CATCHER, CENTRAL);
        println("");
        attempt("removing The Catcher in the Rye while on loan",
                () -> catalog.removeBook(CATCHER));

        step("Once it is back, the record and its copies can go");
        library.lending().returnCopy(loan.getCopyId());
        println("");
        catalog.removeBook(CATCHER);
        println("");
        println("   Catalogue now holds %d titles.".formatted(catalog.size()));
    }

    // ------------------------------------------------------------------
    // 12. Guard rails
    // ------------------------------------------------------------------

    private static void demonstrateGuardRails(LibraryApplication library, Patron alice, Patron bob) {
        println("   Every failure below is a typed exception carrying an actionable message.");
        println("");

        // Take the only copy out so the next attempt genuinely has nothing to lend.
        library.lending().checkOut(alice.getId(), HITCHHIKER, CENTRAL);
        println("");

        attempt("borrowing a title with no free copy",
                () -> library.lending().checkOut(bob.getId(), HITCHHIKER, CENTRAL));

        attempt("reserving a book that is on the shelf",
                () -> library.reservations().reserve(alice.getId(), HOBBIT, CENTRAL));

        attempt("registering an email already in use",
                () -> library.patrons().register("Imposter", "alice@example.com", "07700 900444"));

        attempt("cataloguing a duplicate ISBN",
                () -> library.catalog().addBook(DUNE, "Dune", "Frank Herbert", 1965, List.of()));

        attempt("cataloguing a malformed ISBN",
                () -> library.catalog().addBook("not-an-isbn", "Nope", "Nobody", 2000, List.of()));

        attempt("a publication year in the far future",
                () -> library.catalog().addBook("9781234567897", "Nope", "Nobody", 3000, List.of()));

        attempt("registering a patron with a broken email",
                () -> library.patrons().register("Dave", "dave-at-example", "07700 900555"));

        attempt("looking up an unknown patron",
                () -> library.lending().getActiveLoans("PAT-9999"));

        attempt("returning a copy that is not on loan",
                () -> library.lending().returnCopy("COPY-0001"));

        attempt("transferring to a branch that does not exist",
                () -> library.transfers().transferAnyAvailableCopy(HOBBIT, "MOONBASE"));

        attempt("changing an ISBN through an update",
                () -> library.catalog().updateBook(DUNE, builder -> builder.isbn("9780062316097")));
    }

    // ------------------------------------------------------------------
    // 13. Policy substitution
    // ------------------------------------------------------------------

    private static void demonstratePolicySubstitution(AdjustableClock clock) {
        LoanPolicy standard = new StandardLoanPolicy();
        LoanPolicy shortLoan = new ShortLoanPolicy();
        LocalDate today = LocalDate.now(clock);

        println("   %-24s %-8s %-12s %s".formatted("Policy", "Titles", "Due date", "Fine/day"));
        for (LoanPolicy policy : List.of(standard, shortLoan)) {
            println("   %-24s %-8d %-12s %.2f".formatted(
                    policy.name(), policy.maxConcurrentLoans(),
                    policy.dueDateFor(today), policy.dailyOverdueFine()));
        }

        step("A second library, identical but for the policy handed to it");
        LibraryApplication highDemand = new LibraryApplication(clock, shortLoan);
        highDemand.branches().register("ANNEXE", "High Demand Annexe", "9 Station Road");
        highDemand.catalog().addBook(DUNE, "Dune", "Frank Herbert", 1965, List.of("science fiction"));
        highDemand.catalog().addBook(HOBBIT, "The Hobbit", "J.R.R. Tolkien", 1937, List.of("fantasy"));
        highDemand.catalog().addBook(SAPIENS, "Sapiens", "Yuval Noah Harari", 2011, List.of("history"));
        highDemand.inventory().addCopies(DUNE, "ANNEXE", 1);
        highDemand.inventory().addCopies(HOBBIT, "ANNEXE", 1);
        highDemand.inventory().addCopies(SAPIENS, "ANNEXE", 1);
        Patron dana = highDemand.patrons().register("Dana Reyes", "dana@example.com", "07700 900777");

        step("LendingService is unchanged, but now stops her at two");
        println("");
        highDemand.lending().checkOut(dana.getId(), DUNE, "ANNEXE");
        highDemand.lending().checkOut(dana.getId(), HOBBIT, "ANNEXE");
        println("");
        attempt("a third concurrent loan under the short-loan policy",
                () -> highDemand.lending().checkOut(dana.getId(), SAPIENS, "ANNEXE"));
    }

    // ------------------------------------------------------------------
    // Output helpers
    // ------------------------------------------------------------------

    /** Runs an action expected to fail, and reports the exception it raised. */
    private static void attempt(String description, Runnable action) {
        try {
            action.run();
            println("   %-48s -> unexpectedly succeeded".formatted(description));
        } catch (LibraryException expected) {
            println("   %-48s -> %s".formatted(description, expected.getClass().getSimpleName()));
            println("   %-48s    %s".formatted("", expected.getMessage()));
        }
    }

    private static String titleOf(LibraryApplication library, String isbn) {
        try {
            return library.catalog().requireBook(isbn).getTitle();
        } catch (LibraryException removed) {
            return "ISBN " + isbn;
        }
    }

    private static void banner(String title) {
        println("");
        println("#".repeat(78));
        println("#  " + title);
        println("#".repeat(78));
    }

    private static void section(String title) {
        println("");
        println("=".repeat(78));
        println("  " + title);
        println("=".repeat(78));
    }

    private static void step(String title) {
        println("");
        println("-- " + title);
    }

    private static void println(String line) {
        System.out.println(line);
    }
}
