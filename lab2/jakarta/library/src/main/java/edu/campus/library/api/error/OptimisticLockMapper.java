package edu.campus.library.api.error;

import jakarta.persistence.OptimisticLockException;
import jakarta.ws.rs.core.Response;
import jakarta.ws.rs.ext.ExceptionMapper;
import jakarta.ws.rs.ext.Provider;

/** The loser of a concurrent update (UPDATE ... WHERE version = ? matched 0 rows) -> 409 (Chapter 3, 3.5). */
@Provider
public class OptimisticLockMapper implements ExceptionMapper<OptimisticLockException> {
    @Override
    public Response toResponse(OptimisticLockException e) {
        return Problem.of(409, "Conflict", "The resource was modified by another request; retry");
    }
}
