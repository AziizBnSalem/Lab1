package edu.campus.library.repository;

import edu.campus.library.domain.Loan;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.persistence.EntityManager;
import jakarta.persistence.PersistenceContext;
import java.util.Optional;

@ApplicationScoped
public class JpaLoanRepository implements LoanRepository {

    @PersistenceContext(unitName = "libraryPU")
    private EntityManager entityManager;

    @Override
    public Optional<Loan> find(long id) {
        return Optional.ofNullable(entityManager.find(Loan.class, id));
    }

    @Override
    public Loan save(Loan loan) {
        if (loan.getId() == null) {
            entityManager.persist(loan);
            return loan;
        }
        return entityManager.merge(loan);
    }

    @Override
    public long countActiveByMember(long memberId) {
        return entityManager.createQuery(
                        "SELECT COUNT(l) FROM Loan l WHERE l.member.id = :memberId AND l.returnedAt IS NULL",
                        Long.class)
                .setParameter("memberId", memberId)
                .getSingleResult();
    }
}
