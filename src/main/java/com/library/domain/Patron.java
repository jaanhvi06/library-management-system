package com.library.domain;

import com.library.exception.ValidationException;
import com.library.support.Validate;

import java.time.LocalDate;
import java.util.Collection;
import java.util.Collections;
import java.util.LinkedHashSet;
import java.util.Objects;
import java.util.Set;

/**
 * A library member.
 *
 * <p>Note what is <em>absent</em>: the patron does not hold a list of loans.
 * Borrowing history is derived from the loan records rather than duplicated
 * here, so there is exactly one source of truth and no chance of the two views
 * drifting apart. {@code LendingService#getBorrowingHistory} reconstructs it on
 * demand from the loan repository.</p>
 *
 * <p>Contact details are mutable — people move house — but the id and join date
 * are fixed for the lifetime of the membership.</p>
 */
public class Patron {

    private final String id;
    private final LocalDate memberSince;

    private String name;
    private String email;
    private String phone;

    /** Genres the patron has explicitly told the library they enjoy. */
    private final Set<String> preferredGenres = new LinkedHashSet<>();

    public Patron(String id, String name, String email, String phone, LocalDate memberSince) {
        this.id = Validate.notBlank(id, "id");
        this.memberSince = Validate.notNull(memberSince, "memberSince");
        this.name = Validate.notBlank(name, "name");
        this.email = requireValidEmail(email);
        this.phone = Validate.notBlank(phone, "phone");
    }

    public String getId() {
        return id;
    }

    public String getName() {
        return name;
    }

    public String getEmail() {
        return email;
    }

    public String getPhone() {
        return phone;
    }

    public LocalDate getMemberSince() {
        return memberSince;
    }

    /** @return an unmodifiable view of the patron's stated genre preferences. */
    public Set<String> getPreferredGenres() {
        return Collections.unmodifiableSet(preferredGenres);
    }

    public void rename(String newName) {
        this.name = Validate.notBlank(newName, "name");
    }

    /** Updates both contact fields together, since they are usually corrected together. */
    public void updateContactDetails(String newEmail, String newPhone) {
        this.email = requireValidEmail(newEmail);
        this.phone = Validate.notBlank(newPhone, "phone");
    }

    public void addPreferredGenre(String genre) {
        preferredGenres.add(Validate.notBlank(genre, "genre").toLowerCase());
    }

    public void setPreferredGenres(Collection<String> genres) {
        preferredGenres.clear();
        Validate.notNull(genres, "genres").forEach(this::addPreferredGenre);
    }

    private static String requireValidEmail(String email) {
        String trimmed = Validate.notBlank(email, "email");
        // Deliberately permissive: enough to catch typos, without pretending to
        // implement RFC 5322.
        if (!trimmed.matches("[^@\\s]+@[^@\\s]+\\.[^@\\s]+")) {
            throw new ValidationException("email is not a valid address: " + email);
        }
        return trimmed;
    }

    @Override
    public boolean equals(Object other) {
        if (this == other) {
            return true;
        }
        return other instanceof Patron patron && id.equals(patron.id);
    }

    @Override
    public int hashCode() {
        return Objects.hash(id);
    }

    @Override
    public String toString() {
        return "%s (%s) <%s>".formatted(name, id, email);
    }
}
