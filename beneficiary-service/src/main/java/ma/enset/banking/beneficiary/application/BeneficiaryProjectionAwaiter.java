package ma.enset.banking.beneficiary.application;

import ma.enset.banking.beneficiary.domain.BeneficiaryStatus;
import ma.enset.banking.beneficiary.projection.BeneficiaryView;
import ma.enset.banking.beneficiary.projection.BeneficiaryViewRepository;
import org.springframework.stereotype.Component;

import java.time.Duration;
import java.util.Optional;

/**
 * Bounded read-after-write helper. Projection updates are asynchronous, so API responses
 * wait a short, explicit time and report when the read model is not caught up yet.
 */
@Component
public class BeneficiaryProjectionAwaiter {

    private final BeneficiaryViewRepository repository;

    public BeneficiaryProjectionAwaiter(BeneficiaryViewRepository repository) {
        this.repository = repository;
    }

    public Optional<BeneficiaryView> await(String beneficiaryId, Duration timeout) {
        return awaitMatching(beneficiaryId, timeout, view -> true);
    }

    /**
     * Waits for a specific projected state, which is required for status changes: the
     * row already exists, so waiting for existence alone would return stale data.
     */
    public Optional<BeneficiaryView> awaitStatus(String beneficiaryId, BeneficiaryStatus expected, Duration timeout) {
        return awaitMatching(beneficiaryId, timeout, view -> view.getStatus() == expected);
    }

    private Optional<BeneficiaryView> awaitMatching(String beneficiaryId, Duration timeout,
                                                    java.util.function.Predicate<BeneficiaryView> predicate) {
        long deadline = System.nanoTime() + timeout.toNanos();
        do {
            Optional<BeneficiaryView> view = repository.findById(beneficiaryId);
            if (view.isPresent() && predicate.test(view.get())) {
                return view;
            }
            try {
                Thread.sleep(50);
            } catch (InterruptedException ex) {
                Thread.currentThread().interrupt();
                return Optional.empty();
            }
        } while (System.nanoTime() < deadline);
        return repository.findById(beneficiaryId).filter(predicate);
    }
}
