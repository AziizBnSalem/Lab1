package edu.campus.library.domain;

import jakarta.json.bind.annotation.JsonbProperty;
import java.time.Instant;

/** Contract JSON of a loan: { id, bookId, memberId, loanedAt, returnedAt }. */
public record LoanView(Long id,
                       Long bookId,
                       Long memberId,
                       Instant loanedAt,
                       @JsonbProperty(nillable = true) Instant returnedAt) {

    public static LoanView of(Loan loan) {
        return new LoanView(loan.getId(), loan.getBook().getId(), loan.getMember().getId(),
                loan.getLoanedAt(), loan.getReturnedAt());
    }
}
