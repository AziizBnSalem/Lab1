package edu.campus.library.api.error;

import jakarta.ws.rs.core.Response;
import java.util.LinkedHashMap;
import java.util.Map;

/** Builds RFC 9457 application/problem+json answers: type, title, status (+ detail / errors). */
public final class Problem {

    public static final String MEDIA_TYPE = "application/problem+json";

    private Problem() { }

    public static Response of(int status, String title, String detail) {
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("type", "about:blank");
        body.put("title", title);
        body.put("status", status);
        if (detail != null) body.put("detail", detail);
        return Response.status(status).type(MEDIA_TYPE).entity(body).build();
    }

    /** true if the exception or one of its causes is of the given type. */
    public static boolean hasCause(Throwable t, Class<? extends Throwable> type) {
        for (Throwable c = t; c != null; c = (c.getCause() == c ? null : c.getCause())) {
            if (type.isInstance(c)) return true;
        }
        return false;
    }
}
