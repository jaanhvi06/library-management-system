package com.library.repository.inmemory;

import com.library.domain.Branch;
import com.library.repository.BranchRepository;

/** In-memory branch register. */
public class InMemoryBranchRepository extends InMemoryRepository<Branch, String>
        implements BranchRepository {

    @Override
    protected String idOf(Branch branch) {
        return branch.id();
    }
}
