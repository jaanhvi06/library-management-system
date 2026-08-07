package com.library.exception;

/** Raised when a branch id does not correspond to a registered branch. */
public class BranchNotFoundException extends EntityNotFoundException {

    public BranchNotFoundException(String branchId) {
        super("No branch registered with id " + branchId);
    }
}
