package edu.campus.library.api;

import edu.campus.library.domain.LoanView;
import edu.campus.library.domain.NewLoan;
import edu.campus.library.service.LoanService;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.inject.Inject;
import jakarta.validation.Valid;
import jakarta.ws.rs.*;
import jakarta.ws.rs.core.Context;
import jakarta.ws.rs.core.MediaType;
import jakarta.ws.rs.core.Response;
import jakarta.ws.rs.core.SecurityContext;
import java.io.IOException;
import java.security.Principal;

@Path("/loans")
@ApplicationScoped
@Produces(MediaType.APPLICATION_JSON)
@Consumes(MediaType.APPLICATION_JSON)
public class LoanResource {

    @Inject LoanService service;

    /** POST /api/loans -> 201 | 400 | 404 | 409 */
    @POST
    public Response borrow(@Valid NewLoan request) throws IOException {
        LoanView loan = service.borrow(request.bookId(), request.memberId());
        return Response.status(Response.Status.CREATED).entity(loan).build();
    }

    /** POST /api/loans/{id}/return -> 200 | 404 | 409 (403 if a MEMBER returns someone else's loan) */
    @POST @Path("{id}/return")
    public LoanView giveBack(@PathParam("id") long id, @Context SecurityContext securityContext) {
        Principal principal = securityContext.getUserPrincipal();
        String callerName = principal == null ? null : principal.getName();
        return service.giveBack(id, callerName, securityContext.isUserInRole("STAFF"));
    }
}
