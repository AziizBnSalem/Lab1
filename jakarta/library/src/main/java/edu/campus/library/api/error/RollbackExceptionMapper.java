package edu.campus.library.api.error;

import jakarta.transaction.RollbackException;
import jakarta.ws.rs.core.Response;
import jakarta.ws.rs.ext.ExceptionMapper;
import jakarta.ws.rs.ext.Provider;
import java.util.logging.Level;
import java.util.logging.Logger;

/** Unwraps JTA commit failures so optimistic-lock conflicts remain HTTP 409. */
@Provider
public class RollbackExceptionMapper implements ExceptionMapper<RollbackException> {

    private static final Logger LOG = Logger.getLogger(RollbackExceptionMapper.class.getName());

    @Override
    public Response toResponse(RollbackException exception) {
        Response conflict = OptimisticLockMapper.optimisticConflict(exception);
        if (conflict != null) return conflict;
        LOG.log(Level.SEVERE, "Transaction rolled back during commit", exception);
        return Problem.of(500, "Internal Server Error", "The transaction could not be committed");
    }
}
