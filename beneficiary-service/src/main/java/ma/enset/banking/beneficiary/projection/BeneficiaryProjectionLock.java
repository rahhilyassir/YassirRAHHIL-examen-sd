package ma.enset.banking.beneficiary.projection;

import org.springframework.stereotype.Component;

import java.util.concurrent.locks.ReentrantReadWriteLock;
import java.util.function.Supplier;

/**
 * Coordinates live projection updates with an explicit full rebuild. Handlers take the
 * read lock; a rebuild takes the write lock so it cannot interleave with live events.
 */
@Component
public class BeneficiaryProjectionLock {

    private final ReentrantReadWriteLock lock = new ReentrantReadWriteLock();

    public void read(Runnable action) {
        lock.readLock().lock();
        try {
            action.run();
        } finally {
            lock.readLock().unlock();
        }
    }

    public <T> T write(Supplier<T> action) {
        lock.writeLock().lock();
        try {
            return action.get();
        } finally {
            lock.writeLock().unlock();
        }
    }
}
