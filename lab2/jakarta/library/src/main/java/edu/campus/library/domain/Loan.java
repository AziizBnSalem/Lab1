package edu.campus.library.domain;

import java.time.Instant;

/** Entity (Chapter 3, 1.3): foreign keys loan.book_id and loan.member_id. */
public class Loan {

    private Long id;

    private Book book;
    private Member member;

    private Instant loanedAt;
    private Instant returnedAt;

    protected Loan() { }

    public Loan(Book book, Member member, Instant loanedAt) {
        this.book = book;
        this.member = member;
        this.loanedAt = loanedAt;
    }

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public Book getBook() { return book; }
    public Member getMember() { return member; }
    public Instant getLoanedAt() { return loanedAt; }
    public Instant getReturnedAt() { return returnedAt; }
    public void setReturnedAt(Instant returnedAt) { this.returnedAt = returnedAt; }
}
