package edu.campus.library.api;

import edu.campus.library.api.error.Problem;
import edu.campus.library.service.TxDemoService;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.inject.Inject;
import jakarta.ws.rs.*;
import jakarta.ws.rs.core.MediaType;
import jakarta.ws.rs.core.Response;
import java.io.IOException;

/**
 * Lab 3 B rollback demos. GUARDED by a system property so it never ships:
 * start WildFly with  -Dlibrary.test-endpoints=true  (IntelliJ: VM options of the WildFly run configuration).
 * Otherwise every call answers 404.
 *
 *  POST /api/test/rollback?mode=runtime|runtime-after-event|checked|checked-fixed&bookId=..&memberId=..
 */
@Path("/test")
@ApplicationScoped
@Produces(MediaType.APPLICATION_JSON)
public class TestSupportResource {

    @Inject TxDemoService demo;

    @POST @Path("/rollback")
    public Response rollback(@QueryParam("mode") @DefaultValue("runtime") String mode,
                             @QueryParam("bookId") long bookId,
                             @QueryParam("memberId") long memberId) {
        if (!Boolean.getBoolean("library.test-endpoints")) throw new NotFoundException();
        try {
            switch (mode) {
                case "runtime" -> demo.failRuntime(bookId);
                case "runtime-after-event" -> demo.failRuntimeAfterEvent(bookId, memberId);
                case "checked" -> demo.failChecked(bookId);
                case "checked-fixed" -> demo.failCheckedFixed(bookId);
                default -> throw new BadRequestException("unknown mode " + mode);
            }
            return Problem.of(500, "unexpected", "the demo method should have thrown");
        } catch (IOException e) {
            return Problem.of(500, "Checked exception thrown", e.getMessage());
        } catch (IllegalStateException e) {
            return Problem.of(500, "Runtime exception thrown", e.getMessage());
        }
    }
}
