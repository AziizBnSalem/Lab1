package edu.campus.library.repository;

import edu.campus.library.domain.Loan;
import java.util.Optional;

public interface LoanRepository {
    Optional<Loan> find(long id);
    Loan save(Loan loan);
    long countActiveByMember(long memberId);
}
