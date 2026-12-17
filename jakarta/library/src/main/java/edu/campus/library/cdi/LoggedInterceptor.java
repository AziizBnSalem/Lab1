package edu.campus.library.cdi;

import jakarta.annotation.Priority;
import jakarta.interceptor.AroundInvoke;
import jakarta.interceptor.Interceptor;
import jakarta.interceptor.InvocationContext;
import java.util.logging.Logger;

@Logged
@Interceptor
@Priority(Interceptor.Priority.APPLICATION)
public class LoggedInterceptor {

    private static final Logger LOG = Logger.getLogger(LoggedInterceptor.class.getName());

    @AroundInvoke
    Object log(InvocationContext ctx) throws Exception {
        LOG.info(() -> "calling " + ctx.getMethod().getDeclaringClass().getSimpleName()
                + "." + ctx.getMethod().getName()); // before
        return ctx.proceed();                        // the real method
    }
}
