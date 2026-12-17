package edu.campus.library.service;

import jakarta.enterprise.context.ApplicationScoped;
import jakarta.transaction.Transactional;
import java.io.IOException;

@ApplicationScoped
public class TxDemoService {

    @Transactional
    public void failRuntime(long bookId) {
        throw new IllegalStateException("runtime rollback demo");
    }

    @Transactional
    public void failRuntimeAfterEvent(long bookId, long memberId) {
        throw new IllegalStateException("runtime rollback after event demo");
    }

    @Transactional
    public void failChecked(long bookId) throws IOException {
        throw new IOException("checked exception demo");
    }

    @Transactional
    public void failCheckedFixed(long bookId) throws IOException {
        try {
            throw new IOException("checked exception handled demo");
        } catch (IOException e) {
            throw new IllegalStateException("checked exception converted to runtime", e);
        }
    }
}
