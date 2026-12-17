package edu.campus.library.api.error;

import jakarta.persistence.PersistenceException;
import jakarta.ws.rs.core.Response;
import jakarta.ws.rs.ext.ExceptionMapper;
import jakarta.ws.rs.ext.Provider;

/** Other data conflicts (duplicate ISBN, book still referenced by a loan...) -> 409. The closest mapper wins, so
 *  OptimisticLockException still goes to OptimisticLockMapper. */
@Provider
public class PersistenceMapper implements ExceptionMapper<PersistenceException> {
    @Override
    public Response toResponse(PersistenceException e) {
        return Problem.of(409, "Conflict", "The data conflicts with what is already stored");
    }
}
