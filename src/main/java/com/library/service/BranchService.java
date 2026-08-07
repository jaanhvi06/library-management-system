package com.library.service;

import com.library.domain.Branch;
import com.library.exception.BranchNotFoundException;
import com.library.exception.DuplicateEntityException;
import com.library.repository.BranchRepository;
import com.library.support.Validate;

import java.util.List;
import java.util.logging.Logger;

/** Registers and looks up the library's branches. */
public class BranchService {

    private static final Logger LOGGER = Logger.getLogger(BranchService.class.getName());

    private final BranchRepository branchRepository;

    public BranchService(BranchRepository branchRepository) {
        this.branchRepository = Validate.notNull(branchRepository, "branchRepository");
    }

    public Branch register(String id, String name, String address) {
        if (branchRepository.existsById(id)) {
            throw new DuplicateEntityException("A branch is already registered with id " + id);
        }
        Branch branch = branchRepository.save(new Branch(id, name, address));
        LOGGER.info(() -> "Branch registered: " + branch);
        return branch;
    }

    /** @throws BranchNotFoundException if the id is unknown. */
    public Branch require(String branchId) {
        return branchRepository.findById(branchId)
                .orElseThrow(() -> new BranchNotFoundException(branchId));
    }

    public List<Branch> listAll() {
        return branchRepository.findAll();
    }
}
