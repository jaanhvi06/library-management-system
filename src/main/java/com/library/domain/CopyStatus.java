package com.library.domain;

/**
 * Lifecycle states of a single physical {@link BookCopy}.
 *
 * <p>Modelling this as an enum rather than a pair of booleans ({@code isBorrowed},
 * {@code isReserved}) makes the illegal combinations unrepresentable — a copy
 * cannot simultaneously be on loan and in transit.</p>
 */
public enum CopyStatus {

    /** On the shelf and free to be borrowed by anyone. */
    AVAILABLE("Available"),

    /** In a patron's hands, awaiting return. */
    ON_LOAN("On loan"),

    /** Set aside behind the desk for the patron whose reservation came up. */
    ON_HOLD("On hold for a reservation"),

    /** Boxed up and travelling between two branches. */
    IN_TRANSIT("In transit between branches"),

    /** Damaged, lost, or retired — still recorded, but never lendable. */
    WITHDRAWN("Withdrawn from circulation");

    private final String label;

    CopyStatus(String label) {
        this.label = label;
    }

    public String getLabel() {
        return label;
    }

    /** @return {@code true} when a copy in this state can be handed to a patron. */
    public boolean isLendable() {
        return this == AVAILABLE;
    }
}
