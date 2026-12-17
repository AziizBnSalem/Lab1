package edu.campus.library.api.error;

import edu.campus.library.domain.LoanConflictException;
import jakarta.ws.rs.core.Response;
import jakarta.ws.rs.ext.ExceptionMapper;
import jakarta.ws.rs.ext.Provider;

/** Business conflict -> 409. */
@Provider
public class LoanConflictMapper implements ExceptionMapper<LoanConflictException> {
    @Override
    public Response toResponse(LoanConflictException e) {
        return Problem.of(409, "Conflict", e.getMessage());
    }
}
