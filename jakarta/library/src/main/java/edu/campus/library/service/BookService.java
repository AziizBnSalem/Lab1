package edu.campus.library.service;

import edu.campus.library.cdi.Logged;
import edu.campus.library.domain.Book;
import edu.campus.library.domain.NewBook;
import edu.campus.library.repository.BookRepository;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.inject.Inject;
import jakarta.transaction.Transactional;
import jakarta.ws.rs.NotFoundException;
import java.util.List;
import java.util.Optional;

@ApplicationScoped
@Logged
public class BookService {

    private BookRepository repository;

    protected BookService() { } // required by the proxy (Chapter 2, part 3.2)

    @Inject
    public BookService(BookRepository repository) { this.repository = repository; }

    public List<Book> findAll() { return repository.findAll(); }

    public Optional<Book> find(long id) { return repository.find(id); }

    @Transactional
    public Book create(NewBook request) {
        return repository.save(new Book(request.title(), request.author(), request.isbn()));
    }

    @Transactional
    public Book update(long id, NewBook request) {
        Book book = repository.find(id).orElseThrow(NotFoundException::new);
        book.setTitle(request.title());
        book.setAuthor(request.author());
        book.setIsbn(request.isbn());
        return repository.save(book);
    }

    @Transactional
    public void delete(long id) {
        if (!repository.delete(id)) throw new NotFoundException();
    }
}
