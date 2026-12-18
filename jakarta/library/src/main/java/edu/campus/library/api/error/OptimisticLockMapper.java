package edu.campus.library.api.error;

import edu.campus.library.domain.LoanConflictException;
import jakarta.persistence.OptimisticLockException;
import jakarta.ws.rs.WebApplicationException;
import jakarta.ws.rs.core.Response;
import jakarta.ws.rs.ext.ExceptionMapper;
import jakarta.ws.rs.ext.Provider;
import java.util.Collections;
import java.util.IdentityHashMap;
import java.util.Set;
import java.util.logging.Level;
import java.util.logging.Logger;

/** Maps optimistic-lock failures, including transaction wrappers, to a business conflict. */
@Provider
public class OptimisticLockMapper implements ExceptionMapper<RuntimeException> {

    private static final Logger LOG = Logger.getLogger(OptimisticLockMapper.class.getName());

    @Override
    public Response toResponse(RuntimeException exception) {
        if (exception instanceof LoanConflictException conflict) {
            return Problem.of(409, "Conflict", conflict.getMessage());
        }
        if (exception instanceof WebApplicationException web) {
            return web.getResponse();
        }
        Response conflict = optimisticConflict(exception);
        if (conflict != null) return conflict;
        LOG.log(Level.SEVERE, "Unhandled runtime exception", exception);
        return Problem.of(500, "Internal Server Error", "An unexpected error occurred");
    }

    static Response optimisticConflict(Throwable exception) {
        Set<Throwable> seen = Collections.newSetFromMap(new IdentityHashMap<>());
        for (Throwable cause = exception; cause != null && seen.add(cause); cause = cause.getCause()) {
            if (cause instanceof OptimisticLockException) {
                return Problem.of(409, "Conflict", "The book was changed by another transaction");
            }
        }
        return null;
    }
}
