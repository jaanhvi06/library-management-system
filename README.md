# Library Management System

An in-memory library management system in plain Java 21 — no Spring, no frameworks,
no external dependencies.

```bash
./run.sh
```

That compiles the project and runs a narrated end-to-end demonstration of every
feature. Nothing in the output is staged — it is all real calls against the real
services.

---

## Contents

- [Quick start](#quick-start)
- [Class diagrams](#class-diagrams)
- [Key design decisions](#key-design-decisions)
- [Design patterns](#design-patterns)
- [SOLID](#solid)
- [Requirement coverage](#requirement-coverage)
- [Project layout](#project-layout)
- [Notes and limitations](#notes-and-limitations)

---

## Quick start

Requires **JDK 21+** (uses records, sealed interfaces, pattern matching for `switch`).

```bash
./run.sh                                    # compile + run

# or by hand
find src/main/java -name '*.java' > sources.txt
javac -d out @sources.txt
java -cp out com.library.Main
```

Maven is optional — a `pom.xml` is included, but with zero dependencies there is
nothing to download. For verbose internals (event dispatch, queue checks), change
one line in `Main`:

```java
LoggingConfig.initialise(Level.FINE);
```

---

## Class diagrams

### 1. Domain model

```mermaid
classDiagram
    direction LR

    class Book {
        <<immutable>>
        -String isbn
        -String title
        -String author
        -int publicationYear
        -Set~String~ genres
        +toBuilder() Builder
        +normaliseIsbn(String) String
    }

    class BookCopy {
        -String copyId
        -String isbn
        -String branchId
        -CopyStatus status
        -String heldForPatronId
        +checkOut(patronId)
        +returnToShelf()
        +placeOnHold(patronId)
        +releaseHold()
        +beginTransfer()
        +completeTransfer(branchId)
        +isBorrowableBy(patronId) boolean
    }

    class CopyStatus {
        <<enumeration>>
        AVAILABLE
        ON_LOAN
        ON_HOLD
        IN_TRANSIT
        WITHDRAWN
    }

    class Branch {
        <<record>>
        +String id
        +String name
        +String address
    }

    class Patron {
        -String id
        -String name
        -String email
        -String phone
        -LocalDate memberSince
        -Set~String~ preferredGenres
        +updateContactDetails(email, phone)
        +addPreferredGenre(genre)
    }

    class Loan {
        -String id
        -String copyId
        -String isbn
        -String patronId
        -String branchId
        -LocalDate checkedOutOn
        -LocalDate dueOn
        -LocalDate returnedOn
        +isActive() boolean
        +isOverdue(today) boolean
        +daysOverdue(today) long
        +markReturned(date)
    }

    class Reservation {
        -String id
        -String isbn
        -String patronId
        -String branchId
        -Instant placedAt
        -ReservationStatus status
        -String assignedCopyId
        -LocalDate holdExpiresOn
        +markReady(copyId, expiry)
        +markFulfilled()
        +cancel()
        +expire()
    }

    class ReservationStatus {
        <<enumeration>>
        PENDING
        READY
        FULFILLED
        CANCELLED
        EXPIRED
    }

    Book "1" o-- "0..*" BookCopy : has copies
    Branch "1" o-- "0..*" BookCopy : shelved at
    BookCopy --> CopyStatus : state machine

    Patron "1" --> "0..*" Loan : borrows
    BookCopy "1" --> "0..*" Loan : lent as
    Book "1" --> "0..*" Loan : title lent

    Patron "1" --> "0..*" Reservation : places
    Book "1" --> "0..*" Reservation : queued for
    Reservation --> ReservationStatus
    Reservation ..> BookCopy : assigned when READY
```

> Associations are held **by identifier**, not by object reference — a `Loan`
> stores a `patronId`, not a `Patron`. This keeps aggregates independently
> storable and means no object graph has to be loaded to answer a question.

### 2. Layers and dependency inversion

```mermaid
classDiagram
    direction TB

    class LibraryApplication {
        <<composition root>>
        +catalog() CatalogService
        +lending() LendingService
        +reservations() ReservationService
        +inventory() InventoryService
    }

    class CatalogService {
        +addBook(...) Book
        +updateBook(isbn, changes) Book
        +removeBook(isbn)
        +requireBook(isbn) Book
    }
    class InventoryService {
        +addCopies(isbn, branch, qty)
        +availableCount(isbn) int
        +findLendableCopy(isbn, branch, patron) Optional
        +report() List~TitleAvailability~
    }
    class LendingService {
        +checkOut(patron, isbn, branch) Loan
        +returnCopy(copyId) Loan
        +getBorrowingHistory(patron) List~Loan~
        +getOverdueLoans() List~Loan~
    }
    class ReservationService {
        +reserve(patron, isbn, branch)
        +fulfilNextInQueue(isbn, branch)
        +markCollected(copyId, patron)
        +expireStaleHolds()
    }
    class TransferService {
        +dispatch(copyId, toBranch)
        +receive(copyId)
        +transferAnyAvailableCopy(isbn, toBranch)
    }
    class SearchService
    class PatronService
    class BranchService
    class RecommendationService

    class Repository {
        <<interface>>
        +save(T) T
        +findById(ID) Optional~T~
        +findAll() List~T~
        +deleteById(ID) boolean
    }
    class BookRepository {
        <<interface>>
        +findMatching(Predicate) List~Book~
    }
    class LoanRepository {
        <<interface>>
        +findByPatron(id) List~Loan~
        +findActiveByCopyId(id) Optional~Loan~
    }
    class BookCopyRepository {
        <<interface>>
        +findByIsbn(isbn) List~BookCopy~
        +findByBranch(id) List~BookCopy~
    }
    class InMemoryRepository {
        <<abstract>>
        -Map store
        #idOf(T) ID
    }

    LibraryApplication ..> CatalogService : wires
    LibraryApplication ..> LendingService : wires
    LibraryApplication ..> ReservationService : wires

    Repository <|-- BookRepository
    Repository <|-- LoanRepository
    Repository <|-- BookCopyRepository
    Repository <|-- PatronRepository
    Repository <|-- ReservationRepository
    Repository <|-- BranchRepository
    Repository <|.. InMemoryRepository
    InMemoryRepository <|-- InMemoryBookRepository
    BookRepository <|.. InMemoryBookRepository

    CatalogService ..> BookRepository
    SearchService ..> BookRepository
    InventoryService ..> BookCopyRepository
    LendingService ..> LoanRepository
    LendingService ..> InventoryService
    ReservationService ..> ReservationRepository
    ReservationService ..> BookCopyRepository
    TransferService ..> BookCopyRepository
    PatronService ..> PatronRepository
    BranchService ..> BranchRepository
    RecommendationService ..> LoanRepository
    RecommendationService ..> BookRepository
```

> `Repository<T, ID>` is generic; type parameters are omitted above for
> legibility. **No service names a concrete repository** — that knowledge exists
> only in `LibraryApplication`.

### 3. Observer — the event system

```mermaid
classDiagram
    direction LR

    class LibraryEvent {
        <<sealed interface>>
        +occurredAt() Instant
        +description() String
    }
    class LibraryEventListener {
        <<interface>>
        +onEvent(LibraryEvent)
        +isInterestedIn(LibraryEvent) boolean
    }
    class LibraryEventPublisher {
        -CopyOnWriteArrayList~LibraryEventListener~ listeners
        +subscribe(listener)
        +unsubscribe(listener)
        +publish(event)
    }

    class BookReturnedEvent {
        <<record>>
        +Loan loan
        +boolean wasOverdue
    }
    class ReservationReadyEvent {
        <<record>>
        +Reservation reservation
        +String copyId
        +String collectionBranchId
    }
    class BookTransferredEvent {
        <<record>>
        +BookCopy copy
        +String fromBranchId
        +String toBranchId
    }

    class AuditLogListener
    class ReservationFulfilmentListener
    class PatronNotificationListener

    class Notifier {
        <<interface>>
        +supports(channel) boolean
        +send(notification)
    }
    class CompositeNotifier

    LibraryEventPublisher o-- "0..*" LibraryEventListener
    LibraryEventPublisher ..> LibraryEvent : publishes

    LibraryEvent <|.. BookReturnedEvent
    LibraryEvent <|.. ReservationReadyEvent
    LibraryEvent <|.. BookTransferredEvent

    LibraryEventListener <|.. AuditLogListener
    LibraryEventListener <|.. ReservationFulfilmentListener
    LibraryEventListener <|.. PatronNotificationListener

    ReservationFulfilmentListener ..> ReservationService
    PatronNotificationListener ..> Notifier
    Notifier <|.. ConsoleNotifier
    Notifier <|.. EmailNotifier
    Notifier <|.. CompositeNotifier
    CompositeNotifier o-- "1..*" Notifier
```

**Why it matters** — one call sets off a chain nobody explicitly ordered:

```
LendingService.returnCopy()
   └─► BookReturnedEvent ──► LibraryEventPublisher
                                ├─► AuditLogListener           writes the audit trail
                                └─► ReservationFulfilmentListener
                                       └─► ReservationService places copy on hold
                                              └─► ReservationReadyEvent
                                                     └─► PatronNotificationListener
                                                            └─► emails the patron
```

`LendingService` contains **not one line about reservations**. (Demo §6.)

### 4. Strategy families

```mermaid
classDiagram
    direction LR

    class SearchStrategy {
        <<interface>>
        +name() String
        +matches(Book, query) boolean
    }
    SearchStrategy <|.. TitleSearchStrategy
    SearchStrategy <|.. AuthorSearchStrategy
    SearchStrategy <|.. IsbnSearchStrategy
    SearchStrategy <|.. GenreSearchStrategy
    SearchStrategy <|.. AnyFieldSearchStrategy
    AnyFieldSearchStrategy o-- "1..*" SearchStrategy : composite
    SearchService o-- "1..*" SearchStrategy

    class LoanPolicy {
        <<interface>>
        +maxConcurrentLoans() int
        +loanPeriodDays() int
        +holdShelfDays() int
        +dailyOverdueFine() double
        +dueDateFor(date) LocalDate
        +fineFor(daysLate) double
    }
    LoanPolicy <|.. StandardLoanPolicy
    LoanPolicy <|.. ShortLoanPolicy
    LendingService ..> LoanPolicy

    class RecommendationStrategy {
        <<interface>>
        +name() String
        +rationale() String
        +scoreCandidates(Patron, ctx) Map
        +scoreWithBreakdown(Patron, ctx) ScoreBreakdown
    }
    RecommendationStrategy <|.. AuthorAffinityRecommendationStrategy
    RecommendationStrategy <|.. GenreAffinityRecommendationStrategy
    RecommendationStrategy <|.. CollaborativeFilteringRecommendationStrategy
    RecommendationStrategy <|.. PopularityRecommendationStrategy
    RecommendationStrategy <|.. WeightedCompositeRecommendationStrategy
    WeightedCompositeRecommendationStrategy o-- "1..*" RecommendationStrategy : composite
    RecommendationService ..> RecommendationStrategy
    RecommendationStrategy ..> RecommendationContext : reads indexes
```

---

## Key design decisions

**A title is not a book on a shelf.** `Book` is an immutable bibliographic record
(identified by ISBN); `BookCopy` is a physical item at a branch with its own state
machine. Collapsing them into one class with an `isAvailable` flag is the usual
shortcut, and it quietly makes three requirements impossible: you cannot hold six
copies of a title, cannot say *where* a copy is (so no multi-branch, no transfers),
and cannot reserve "the next available copy" because there is no such thing as
*a* copy.

**A patron does not own a list of loans.** Borrowing history is derived from the
loan ledger on demand. Storing it on `Patron` too would create two sources of
truth that drift apart the first time someone forgets to update one.

**`BookCopy` owns its transitions.** Services cannot assign `status`; they call
`checkOut()`, `placeOnHold()`, `beginTransfer()`, and each refuses an illegal move.
A copy cannot end up "on loan at a branch it was never sent to".

**Time is injected**, never read from `LocalDate.now()`. Every service takes a
`java.time.Clock`, so demo §9 skips thirty days forward to watch loans fall overdue
and holds lapse — no waiting, no back-dated fixtures. `Book.Builder` takes one too:
whether a publication year counts as "in the future" is judged against the library's
own today, not the wall clock, so the check cannot disagree with the rest of the
system.

**Nothing leaves circulation while somebody is counting on it.** Three guards, all
enforced at the layer that owns the rule:

| Action | Refused when | Enforced by |
|---|---|---|
| Withdraw a copy | it is on loan, on hold, or in transit | `BookCopy.withdraw()` |
| Remove a title | any copy is not back on the shelf | `CatalogService.removeBook` |
| Remove a title | any patron is still queueing for it | `CatalogService.removeBook` |

The reservation guard matters because copies being back on the shelf is *not*
sufficient: a patron can be queueing at a branch that has never held a copy.
Deleting the record underneath them would leave the reservation open forever
against an ISBN that no longer resolves, with nothing to tell them it is not coming.

**Reservations are served FIFO within a branch**, not globally. A `Reservation`
names the branch the patron will collect from, and `reserve()` only accepts one when
that branch has nothing on the shelf — so `fulfilNextInQueue` honours it on the way
out too. Handing a Riverside copy to the longest-waiting patron when they queued at
Central would send them across town for a book they never asked to collect there,
and jump them ahead of whoever did queue at Riverside.

---

## Design patterns

The brief asks for two; six are used, each solving a real problem here.

| Pattern | Where | Why |
|---|---|---|
| **Observer** | `LibraryEventPublisher`, 9 event records, 3 listeners | Returning a book must trigger audit logging, reservation fulfilment *and* notification. Without it `LendingService` depends on all three. |
| **Strategy** | `SearchStrategy` (5) | New search dimensions = a new class, not an edit to an `if/else` chain. |
| **Strategy** | `LoanPolicy` (2) | Loan length, allowance and fines are exactly what libraries change. §13 runs the same `LendingService` under both. |
| **Strategy** | `RecommendationStrategy` (4) | The most likely thing to be swapped or A/B tested. |
| **Composite** | `WeightedCompositeRecommendationStrategy`, `AnyFieldSearchStrategy`, `CompositeNotifier` | Each implements the interface it aggregates, so a blend of four algorithms is used exactly like one. |
| **Factory** | `BookFactory`, `BookCopyFactory`, `PatronFactory` | Concentrates construction, id generation and catalogue-import parsing. |
| **Builder** | `Book.Builder`, composite builder | Five fields make a positional constructor unreadable; one place enforces invariants. |
| **Repository** | `Repository<T, ID>` + 6 interfaces | The seam that keeps services independent of storage. |

### Recommendation engine

| Strategy | Signal | Weight |
|---|---|---|
| Author affinity | authors already borrowed | 3.0 |
| Genre affinity | genres borrowed + genres declared at signup | 2.5 |
| Collaborative filtering | similar readers (Jaccard similarity) | 2.0 |
| Popularity | overall borrow counts | 0.5 |

Popularity is weighted low so it breaks ties rather than flooding everyone with the
same bestsellers. Genre affinity weights *declared* preferences above *revealed*
ones, so a brand-new member with no history still gets sensible suggestions — the
cold-start case the other strategies cannot cover.

**Efficiency.** Each strategy would independently walk the whole loan ledger.
`RecommendationContext` builds the indexes once (borrow counts, inverted
`ISBN → patrons`, forward `patron → ISBNs`), turning **O(S × L)** into
**O(L + B + S × C)**. Collaborative filtering then walks the inverted index to visit
*only* patrons who share a title with the target, instead of the whole membership.

Every suggestion carries the reason that produced it:

```
Alice Nguyen (prefers [science fiction, fantasy])
   has read: Dune, The Hobbit, The Hitchhiker's Guide to the Galaxy
   -> The Lord of the Rings    score 0.69 — by an author you have borrowed before
   -> Nineteen Eighty-Four     score 0.31 — readers with similar taste borrowed it
```

---

## SOLID

| Principle | How |
|---|---|
| **Single responsibility** | Nine services, one reason to change each. `PatronService` has no borrowing methods — patron admin and lending are different concerns. |
| **Open/closed** | A search dimension, loan policy, recommendation algorithm, notification channel or event reaction is added by *writing a class*. `SearchService.register()` and `EventPublisher.subscribe()` are the extension points. |
| **Liskov substitution** | `ShortLoanPolicy` drops in for `StandardLoanPolicy` and `LendingService` behaves correctly with either (§13). |
| **Interface segregation** | `BookRepository` adds one method (`findMatching(Predicate)`), not a bespoke finder per field. `LibraryEventListener` is single-method, not a nine-method visitor. |
| **Dependency inversion** | No service names a concrete repository. Everything arrives by constructor — no singletons, no static lookups, no service locator. |

**OOP concepts:** encapsulation (`BookCopy`'s guarded state machine) · abstraction
(`Repository`, `Notifier`, `LoanPolicy`, `SearchStrategy`) · inheritance
(`InMemoryRepository<T, ID>` + 6 subclasses; typed exception hierarchy) ·
polymorphism (`CompositeNotifier` routing, pattern-matching `switch` over sealed
events) · immutability (`Book`, `Branch`, all events, `Recommendation`).

---

## Requirement coverage

### Core

| Requirement | Where | Demo |
|---|---|---|
| `Book` with title, author, ISBN, year | `domain/Book` (plus genres, for recommendations) | §1 |
| Add / remove / update inventory | `CatalogService`, `InventoryService` | §1, §11 |
| Search by title, author, ISBN | `search/` — 5 strategies (also genre, any-field) | §2 |
| `Patron` class | `domain/Patron` | §3 |
| Add patrons, update information | `PatronService` | §3 |
| Track borrowing history | `LendingService.getBorrowingHistory` (derived from ledger) | §5 |
| Checkout and return | `LendingService.checkOut` / `returnCopy` | §4, §6 |
| Track available and borrowed | `InventoryService`, `TitleAvailability` | §10 |

### Optional extensions — all three implemented

| Requirement | Where | Demo |
|---|---|---|
| Multi-branch support | `Branch`; copies belong to branches; per-branch availability | §7 |
| Transfer between branches | `TransferService` — two-phase dispatch/receive, so a copy in a van cannot be lent | §7 |
| Reserve checked-out books | `ReservationService` — FIFO queue, hold shelf, expiry sweep | §6 |
| Notify when reserved books available | `PatronNotificationListener` observing `ReservationReadyEvent` | §6, §7 |
| Recommendations from history + preferences | `recommendation/` — 4 strategies, weighted blend | §8 |
| Efficient data structures | `RecommendationContext` — pre-built inverted and forward indexes | — |

### Technical

| Requirement | Notes |
|---|---|
| OOP concepts | See [SOLID](#solid) |
| SOLID principles | See [SOLID](#solid) |
| ≥ 2 design patterns | Six: Observer, Strategy, Composite, Factory, Builder, Repository |
| Java collections | `Map`/`LinkedHashMap` (ordered stores, indexes) · `Set`/`LinkedHashSet` (genres, preferences) · `List` (queues, results) · `ConcurrentHashMap` (id counters, in-flight transfers) · `CopyOnWriteArrayList` (listeners) |
| Logging framework | `java.util.logging`, configured in `config/LoggingConfig` |

**Emergent behaviour worth noting:** a transfer arriving at a branch publishes an
event the fulfilment listener treats exactly like a return — so shipping a copy to
a branch with a waiting list automatically satisfies the person at the front of
that queue. Nobody wrote that interaction; it falls out of both features sharing
the bus. (Demo §7.)

---

## Project layout

```
src/main/java/com/library/
├── LibraryApplication.java     composition root — wires everything
├── Main.java                   narrated end-to-end demonstration
├── domain/                     Book, BookCopy, Patron, Loan, Reservation, Branch
├── repository/                 storage interfaces (+ inmemory/ implementations)
├── service/                    the nine services
├── event/                      sealed event hierarchy, publisher (+ listener/)
├── search/                     search strategies
├── recommendation/             recommendation strategies + indexed context
├── policy/                     loan policies
├── notification/               notification channels
├── factory/                    factories and id generation
├── exception/                  typed exception hierarchy
├── config/                     logging setup
└── support/                    Validate, AdjustableClock
```

92 source files. Logging uses `java.util.logging` because it ships with the JDK —
the project builds anywhere with nothing but `javac`. Every call goes through
`java.util.logging.Logger`, so migrating to SLF4J or Log4j2 would change
`LoggingConfig` and nothing else.

---

## Notes and limitations

**Persistence is deliberately absent**, per the brief — everything lives in
`LinkedHashMap`-backed repositories, whose insertion-order iteration keeps reports
deterministic. Adding a JDBC store means six new classes and six changed lines in
`LibraryApplication`; no service would be touched.

**Concurrency** is handled where it is cheap and correct: the id generator, in-flight
transfer register, listener list and repository maps are thread-safe. Multi-step
service operations (check availability, then lend) are *not* transactional; a real
deployment would need locking around them.

**Fines are calculated but not collected.** `LoanPolicy.fineFor` computes what is
owed and overdue returns are logged with the amount, but there is no balance ledger —
out of scope.

**Automated tests are not included**, as the brief did not ask for them. `Main` is
an executable end-to-end check, and the architecture was built for testability: all
dependencies constructor-injected, time an injected `Clock`, and the search and
recommendation strategies pure functions over plain data. Unit tests would need no
mocking framework — stub repositories and an `AdjustableClock` are enough.
