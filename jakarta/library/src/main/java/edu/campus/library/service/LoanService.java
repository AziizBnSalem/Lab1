package edu.campus.library.service;

import edu.campus.library.cdi.Logged;
import edu.campus.library.domain.*;
import edu.campus.library.messaging.LoanEvents;
import edu.campus.library.repository.BookRepository;
import edu.campus.library.repository.LoanRepository;
import edu.campus.library.repository.MemberRepository;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.inject.Inject;
import jakarta.transaction.Transactional;
import jakarta.ws.rs.ForbiddenException;
import jakarta.ws.rs.NotAuthorizedException;
import jakarta.ws.rs.NotFoundException;
import java.io.IOException;
import java.time.Clock;
import java.time.Instant;

/**
 * Business rules of the loans.
 *  - a book can have at most one active loan (409)
 *  - a member may have at most 3 active loans (409)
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
    private LoanEvents loanEvents;

    protected LoanService() { } // proxy

    @Inject
    public LoanService(BookRepository books, MemberRepository members, LoanRepository loans, Clock clock,
                       LoanEvents loanEvents) {
        this.books = books;
        this.members = members;
        this.loans = loans;
        this.clock = clock;
        this.loanEvents = loanEvents;
    }

    @Transactional(rollbackOn = IOException.class)
    public LoanView borrow(long bookId, long memberId) throws IOException {
        Book book = books.find(bookId).orElseThrow(NotFoundException::new);
        Member member = members.find(memberId).orElseThrow(NotFoundException::new);

        if (!book.isAvailable()) throw new LoanConflictException("Book already on loan");
        if (loans.countActiveByMember(memberId) >= MAX_ACTIVE_LOANS)
            throw new LoanConflictException("Member already has " + MAX_ACTIVE_LOANS + " active loans");

        book.setAvailable(false);
        String faultMode = System.getProperty("library.test-fault-mode");
        if ("runtime".equals(faultMode)) {
            throw new IllegalStateException("guarded runtime rollback demo");
        }
        if ("checked".equals(faultMode)) {
            throw new IOException("guarded checked-exception demo");
        }
        books.save(book);
        Loan loan = loans.save(new Loan(book, member, Instant.now(clock)));
        loanEvents.loanCreated(loan);
        if ("runtime-after-event".equals(faultMode)) {
            throw new IllegalStateException("guarded rollback after event demo");
        }

        return LoanView.of(loan);
    }

    @Transactional
    public LoanView giveBack(long loanId, String callerName, boolean staff) {
        if (callerName == null) throw new NotAuthorizedException("Basic");

        Loan loan = loans.find(loanId).orElseThrow(NotFoundException::new);
        String memberEmail = loan.getMember().getEmail();
        if (!staff && (memberEmail == null || !memberEmail.equalsIgnoreCase(callerName))) {
            throw new ForbiddenException();
        }
        if (loan.getReturnedAt() != null) throw new LoanConflictException("Loan already returned");

        loan.setReturnedAt(Instant.now(clock));
        Book book = loan.getBook();
        book.setAvailable(true);
        books.save(book);
        return LoanView.of(loan);
    }

}
