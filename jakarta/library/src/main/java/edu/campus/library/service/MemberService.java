package edu.campus.library.service;

import edu.campus.library.cdi.Logged;
import edu.campus.library.domain.Member;
import edu.campus.library.domain.NewMember;
import edu.campus.library.repository.MemberRepository;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.inject.Inject;
import jakarta.transaction.Transactional;
import java.util.List;
import java.util.Optional;

@ApplicationScoped
@Logged
public class MemberService {

    private MemberRepository repository;

    protected MemberService() { }

    @Inject
    public MemberService(MemberRepository repository) { this.repository = repository; }

    public List<Member> findAll() { return repository.findAll(); }

    public Optional<Member> find(long id) { return repository.find(id); }

    @Transactional
    public Member create(NewMember request) {
        return repository.save(new Member(request.name(), request.email()));
    }
}
