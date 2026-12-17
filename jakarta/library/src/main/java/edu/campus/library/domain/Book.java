package edu.campus.library.domain;

import jakarta.json.bind.annotation.JsonbTransient;

/** Entity (Chapter 3, 1.3). Contract JSON: { id, title, author, isbn, available }. */
public class Book {

    private Long id;
    private String title;
    private String author;
    private String isbn;

    private boolean available = true;

    private long version;

    protected Book() { } // required: the provider creates objects with it, then fills the fields

    public Book(String title, String author, String isbn) {
        this.title = title;
        this.author = author;
        this.isbn = isbn;
    }

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public String getTitle() { return title; }
    public void setTitle(String title) { this.title = title; }
    public String getAuthor() { return author; }
    public void setAuthor(String author) { this.author = author; }
    public String getIsbn() { return isbn; }
    public void setIsbn(String isbn) { this.isbn = isbn; }
    public boolean isAvailable() { return available; }
    public void setAvailable(boolean available) { this.available = available; }

    @JsonbTransient // not part of the API contract
    public long getVersion() { return version; }
}
