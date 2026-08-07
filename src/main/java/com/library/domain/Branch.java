package com.library.domain;

import com.library.support.Validate;

/**
 * A physical library building that holds copies and serves patrons.
 *
 * <p>A record is the right shape here: a branch is a pure value with no
 * behaviour or lifecycle of its own, and its identity never changes.</p>
 */
public record Branch(String id, String name, String address) {

    public Branch {
        id = Validate.notBlank(id, "id");
        name = Validate.notBlank(name, "name");
        address = Validate.notBlank(address, "address");
    }

    @Override
    public String toString() {
        return "%s (%s)".formatted(name, id);
    }
}
