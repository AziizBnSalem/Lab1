package edu.campus.library.repository;

import edu.campus.library.domain.Book;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.persistence.EntityManager;
import jakarta.persistence.PersistenceContext;
import java.util.List;
import java.util.Optional;

@ApplicationScoped
public class JpaBookRepository implements BookRepository {

    @PersistenceContext(unitName = "libraryPU")
    private EntityManager entityManager;

    @Override
    public List<Book> findAll() {
        return entityManager.createQuery("SELECT b FROM Book b ORDER BY b.id", Book.class)
                .getResultList();
    }

    @Override
    public Optional<Book> find(long id) {
        return Optional.ofNullable(entityManager.find(Book.class, id));
    }

    @Override
    public Book save(Book book) {
        if (book.getId() == null) {
            entityManager.persist(book);
            return book;
        }
        return entityManager.merge(book);
    }

    @Override
    public boolean delete(long id) {
        Book book = entityManager.find(Book.class, id);
        if (book == null) return false;
        entityManager.remove(book);
        return true;
    }
}
