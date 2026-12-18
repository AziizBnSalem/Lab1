package edu.campus.library.service;

import jakarta.enterprise.concurrent.ManagedExecutorDefinition;
import jakarta.enterprise.concurrent.ManagedExecutorService;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.annotation.Resource;
import java.util.logging.Level;
import java.util.logging.Logger;

@ApplicationScoped
@ManagedExecutorDefinition(
        name = "java:app/concurrent/VirtualEmailExecutor",
        maxAsync = 10,
        virtual = true)
public class VirtualEmailService {

    private static final Logger LOG = Logger.getLogger(VirtualEmailService.class.getName());

    @Resource(lookup = "java:app/concurrent/VirtualEmailExecutor")
    private ManagedExecutorService executor;

    public void sendLoanEmail(String loanEvent) {
        executor.execute(() -> {
            try {
                Thread.sleep(500);
                LOG.info("Simulated e-mail sent for " + loanEvent
                        + "; isVirtual() = " + Thread.currentThread().isVirtual());
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
                LOG.log(Level.WARNING, "Simulated e-mail interrupted for " + loanEvent, e);
            }
        });
    }
}
