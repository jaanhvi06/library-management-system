package com.library.service;

import com.library.domain.BookCopy;
import com.library.event.BookTransferredEvent;
import com.library.event.LibraryEventPublisher;
import com.library.exception.InvalidOperationException;
import com.library.repository.BookCopyRepository;
import com.library.support.Validate;

import java.time.Clock;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.logging.Logger;

/**
 * Moves copies between branches.
 *
 * <p>A transfer is modelled as two steps rather than one, because that is what
 * actually happens: the copy is {@link #dispatch dispatched}, spends time in a
 * crate marked {@code IN_TRANSIT} where nobody can borrow it, and is then
 * {@link #receive received} at the far end. Collapsing it into a single
 * instantaneous move would let the system lend out a book that is physically in
 * the back of a van.</p>
 *
 * <p>Arrival publishes a {@code BookTransferredEvent}, which the reservation
 * listener picks up — so shipping a copy to a branch with a waiting list
 * automatically satisfies the person at the front of that queue.</p>
 */
public class TransferService {

    private static final Logger LOGGER = Logger.getLogger(TransferService.class.getName());

    private final BookCopyRepository bookCopyRepository;
    private final InventoryService inventoryService;
    private final BranchService branchService;
    private final LibraryEventPublisher eventPublisher;
    private final Clock clock;

    /** Copy id to the branch it is currently travelling towards. */
    private final Map<String, String> inFlightDestinations = new ConcurrentHashMap<>();

    /** Copy id to the branch it departed from, so the arrival event can report both ends. */
    private final Map<String, String> inFlightOrigins = new ConcurrentHashMap<>();

    public TransferService(BookCopyRepository bookCopyRepository,
                           InventoryService inventoryService,
                           BranchService branchService,
                           LibraryEventPublisher eventPublisher,
                           Clock clock) {
        this.bookCopyRepository = Validate.notNull(bookCopyRepository, "bookCopyRepository");
        this.inventoryService = Validate.notNull(inventoryService, "inventoryService");
        this.branchService = Validate.notNull(branchService, "branchService");
        this.eventPublisher = Validate.notNull(eventPublisher, "eventPublisher");
        this.clock = Validate.notNull(clock, "clock");
    }

    /**
     * Sends a copy on its way. It leaves the lending pool immediately.
     *
     * @throws InvalidOperationException if the copy is on loan, on hold, already
     *         travelling, or already at the destination
     */
    public BookCopy dispatch(String copyId, String destinationBranchId) {
        BookCopy copy = inventoryService.requireCopy(copyId);
        branchService.require(destinationBranchId);

        if (copy.getBranchId().equals(destinationBranchId)) {
            throw new InvalidOperationException(
                    "Copy %s is already held at branch %s".formatted(copyId, destinationBranchId));
        }

        String origin = copy.getBranchId();
        copy.beginTransfer();
        bookCopyRepository.save(copy);

        inFlightOrigins.put(copyId, origin);
        inFlightDestinations.put(copyId, destinationBranchId);

        LOGGER.info(() -> "Copy %s dispatched from branch %s to branch %s"
                .formatted(copyId, origin, destinationBranchId));
        return copy;
    }

    /** Books a travelling copy in at its destination and returns it to the shelf. */
    public BookCopy receive(String copyId) {
        BookCopy copy = inventoryService.requireCopy(copyId);

        String destination = inFlightDestinations.remove(copyId);
        String origin = inFlightOrigins.remove(copyId);
        if (destination == null) {
            throw new InvalidOperationException(
                    "Copy %s is not recorded as being in transit".formatted(copyId));
        }

        copy.completeTransfer(destination);
        bookCopyRepository.save(copy);

        LOGGER.info(() -> "Copy %s received at branch %s".formatted(copyId, destination));

        // Announcing the arrival lets any waiting list at the destination claim it.
        eventPublisher.publish(new BookTransferredEvent(copy, origin, destination, clock.instant()));
        return copy;
    }

    /** Dispatch and receive in one call, for when the van has already arrived. */
    public BookCopy transfer(String copyId, String destinationBranchId) {
        dispatch(copyId, destinationBranchId);
        return receive(copyId);
    }

    /**
     * Moves a copy of a title from wherever one is spare to a branch that needs it.
     *
     * <p>This is the branch-to-branch equivalent of a stock rebalance: useful
     * when a queue has built up at one branch while another has the title sitting
     * unread on the shelf.</p>
     *
     * @return the copy that was moved
     * @throws InvalidOperationException if no spare copy exists elsewhere
     */
    public BookCopy transferAnyAvailableCopy(String isbn, String destinationBranchId) {
        branchService.require(destinationBranchId);

        List<BookCopy> spare = inventoryService.copiesOf(isbn).stream()
                .filter(copy -> copy.getStatus().isLendable())
                .filter(copy -> !copy.getBranchId().equals(destinationBranchId))
                .toList();

        if (spare.isEmpty()) {
            throw new InvalidOperationException(
                    "No spare copy of ISBN %s is available at another branch to send to %s"
                            .formatted(isbn, destinationBranchId));
        }
        return transfer(spare.get(0).getCopyId(), destinationBranchId);
    }

    /** @return how many copies are currently between branches. */
    public int inFlightCount() {
        return inFlightDestinations.size();
    }
}
