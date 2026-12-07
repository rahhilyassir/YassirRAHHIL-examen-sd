package ma.enset.banking.transfer.projection;

import ma.enset.banking.transfer.domain.TransferStatus;
import ma.enset.banking.transfer.projection.TransferView;
import ma.enset.banking.transfer.projection.TransferViewRepository;
import org.springframework.stereotype.Component;

import java.time.Duration;
import java.util.Optional;

@Component
public class TransferProjectionAwaiter {

    private final TransferViewRepository repository;

    public TransferProjectionAwaiter(TransferViewRepository repository) {
        this.repository = repository;
    }

    public Optional<TransferView> await(String transferId, Duration timeout) {
        return awaitMatching(transferId, timeout, view -> true);
    }

    public Optional<TransferView> awaitStatus(String transferId, TransferStatus expected, Duration timeout) {
        return awaitMatching(transferId, timeout, view -> view.getStatus() == expected);
    }

    private Optional<TransferView> awaitMatching(String transferId, Duration timeout,
                                                 java.util.function.Predicate<TransferView> predicate) {
        long deadline = System.nanoTime() + timeout.toNanos();
        do {
            Optional<TransferView> view = repository.findById(transferId);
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
        return repository.findById(transferId).filter(predicate);
    }
}
