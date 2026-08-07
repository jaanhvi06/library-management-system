package com.library.repository;

import com.library.domain.Branch;

/** Storage for the library's branches, keyed by branch id. */
public interface BranchRepository extends Repository<Branch, String> {
}
