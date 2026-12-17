package edu.campus.library.service;

import edu.campus.library.cdi.Logged;
import edu.campus.library.domain.*;
import edu.campus.library.repository.BookRepository;
import edu.campus.library.repository.LoanRepository;
import edu.campus.library.repository.MemberRepository;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.inject.Inject;
import jakarta.transaction.Transactional;
import jakarta.ws.rs.NotFoundException;
import java.time.Clock;
import java.time.Instant;

/**
 * Business rules of the loans.
 *  - a book can have at most one active loan (409)
 *  - a member may have at most 3 active loans (409)
 * Transactional + optimistic locking (Book.@Version) protect "the last copy" (Chapter 3, parts 3.3-3.5).
 *
 * WARNING (Chapter 3, rules): never catch-and-continue inside these methods, never call a
 * @Transactional method of this same class through "this" (the proxy would be bypassed).
 */
@ApplicationScoped
@Logged
public class LoanService {

    public static final int MAX_ACTIVE_LOANS = 3;

    private BookRepository books;
    private MemberRepository members;
    private LoanRepository loans;
    private Clock clock;

    protected LoanService() { } // proxy

    @Inject
    public LoanService(BookRepository books, MemberRepository members, LoanRepository loans, Clock clock) {
        this.books = books;
        this.members = members;
        this.loans = loans;
        this.clock = clock;
    }

    @Transactional
    public LoanView borrow(long bookId, long memberId) {
        Book book = books.find(bookId).orElseThrow(NotFoundException::new);
        Member member = members.find(memberId).orElseThrow(NotFoundException::new);

        if (!book.isAvailable()) throw new LoanConflictException("Book already on loan");
        if (loans.countActiveByMember(memberId) >= MAX_ACTIVE_LOANS)
            throw new LoanConflictException("Member already has " + MAX_ACTIVE_LOANS + " active loans");

        book.setAvailable(false);
        books.save(book); // flush: version check happens here -> OptimisticLockException for the losers
        Loan loan = loans.save(new Loan(book, member, Instant.now(clock)));

        // JMS message: inside the same JTA transaction -> visible only if the loan commits (Chapter 3, 4.4)
        // CDI event: observers run AFTER_SUCCESS (Chapter 2, 3.6)
        return LoanView.of(loan);
    }

    @Transactional
    public LoanView giveBack(long loanId) {
        Loan loan = loans.find(loanId).orElseThrow(NotFoundException::new);
        if (loan.getReturnedAt() != null) throw new LoanConflictException("Loan already returned");

        loan.setReturnedAt(Instant.now(clock));
        Book book = loan.getBook();
        book.setAvailable(true);
        books.save(book);
        return LoanView.of(loan);
    }

}
