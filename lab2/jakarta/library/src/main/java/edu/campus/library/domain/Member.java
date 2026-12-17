package edu.campus.library.domain;

/** Entity. Contract JSON: { id, name, email }. */
public class Member {

    private Long id;
    private String name;
    private String email;

    protected Member() { }

    public Member(String name, String email) {
        this.name = name;
        this.email = email;
    }

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public String getName() { return name; }
    public void setName(String name) { this.name = name; }
    public String getEmail() { return email; }
    public void setEmail(String email) { this.email = email; }
}
