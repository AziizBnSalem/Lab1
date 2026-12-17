package edu.campus.library.api.error;

import jakarta.persistence.OptimisticLockException;
import jakarta.persistence.PersistenceException;
import jakarta.transaction.RollbackException;
import jakarta.transaction.TransactionalException;
import jakarta.ws.rs.core.Response;
import jakarta.ws.rs.ext.ExceptionMapper;
import jakarta.ws.rs.ext.Provider;

/** Safety net: a failure that only shows up at COMMIT is wrapped by the container; unwrap it. */
@Provider
public class TransactionalMapper implements ExceptionMapper<TransactionalException> {
    @Override
    public Response toResponse(TransactionalException e) {
        if (Problem.hasCause(e, OptimisticLockException.class)) {
            return Problem.of(409, "Conflict", "The resource was modified by another request; retry");
        }
        if (Problem.hasCause(e, PersistenceException.class) || Problem.hasCause(e, RollbackException.class)) {
            return Problem.of(409, "Conflict", "The data conflicts with what is already stored");
        }
        return Problem.of(500, "Transaction failed", null);
    }
}
