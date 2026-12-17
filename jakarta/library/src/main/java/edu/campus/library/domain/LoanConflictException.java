package edu.campus.library.domain;

/** Business conflict (book already on loan, member limit...) -> mapped to 409. Unchecked => rollback. */
public class LoanConflictException extends RuntimeException {
    public LoanConflictException(String message) { super(message); }
}
