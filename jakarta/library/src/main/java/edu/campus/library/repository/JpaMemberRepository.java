package edu.campus.library.repository;

import edu.campus.library.domain.Member;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.persistence.EntityManager;
import jakarta.persistence.PersistenceContext;
import java.util.List;
import java.util.Optional;

@ApplicationScoped
public class JpaMemberRepository implements MemberRepository {

    @PersistenceContext(unitName = "libraryPU")
    private EntityManager entityManager;

    @Override
    public List<Member> findAll() {
        return entityManager.createQuery("SELECT m FROM Member m ORDER BY m.id", Member.class)
                .getResultList();
    }

    @Override
    public Optional<Member> find(long id) {
        return Optional.ofNullable(entityManager.find(Member.class, id));
    }

    @Override
    public Member save(Member member) {
        if (member.getId() == null) {
            entityManager.persist(member);
            return member;
        }
        return entityManager.merge(member);
    }
}
