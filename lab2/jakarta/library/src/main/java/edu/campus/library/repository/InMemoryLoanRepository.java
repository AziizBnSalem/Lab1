package edu.campus.library.repository;

import edu.campus.library.domain.Loan;
import jakarta.enterprise.context.ApplicationScoped;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicLong;

@ApplicationScoped
public class InMemoryLoanRepository implements LoanRepository {
    private final Map<Long, Loan> store = new ConcurrentHashMap<>();
    private final AtomicLong ids = new AtomicLong();

    @Override
    public Optional<Loan> find(long id) {
        return Optional.ofNullable(store.get(id));
    }

    @Override
    public Loan save(Loan loan) {
        if (loan.getId() == null) {
            loan.setId(ids.incrementAndGet());
        }
        store.put(loan.getId(), loan);
        return loan;
    }

    @Override
    public long countActiveByMember(long memberId) {
        return store.values().stream()
                .filter(loan -> loan.getReturnedAt() == null)
                .filter(loan -> loan.getMember().getId() != null
                        && loan.getMember().getId() == memberId)
                .count();
    }
}
