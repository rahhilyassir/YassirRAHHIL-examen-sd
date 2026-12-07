package ma.enset.banking.transfer.idempotency;

import ma.enset.banking.common.error.BusinessRuleException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.Optional;
import java.util.UUID;

@Service
public class TransferIdempotencyService {

    private final TransferIdempotencyRepository repository;

    public TransferIdempotencyService(TransferIdempotencyRepository repository) {
        this.repository = repository;
    }

    @Transactional(readOnly = true)
    public Optional<TransferIdempotencyRecord> find(String customerId, String key) {
        return repository.findByCustomerIdAndIdempotencyKey(customerId, key);
    }

    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public String reserve(String customerId, String key, String transferId, String requestHash,
                          String beneficiaryFirstName, String beneficiaryLastName) {
        String recordId = UUID.randomUUID().toString();
        repository.saveAndFlush(new TransferIdempotencyRecord(
                recordId, customerId, key, transferId, requestHash,
                beneficiaryFirstName, beneficiaryLastName, Instant.now()));
        return recordId;
    }

    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public void release(String recordId) {
        repository.deleteById(recordId);
        repository.flush();
    }

    public static String validateKey(String key) {
        if (key == null) {
            return null;
        }
        String normalized = key.trim();
        if (normalized.isEmpty() || normalized.length() > 100 || !normalized.matches("[A-Za-z0-9._:-]+")) {
            throw BusinessRuleException.validation("IDEMPOTENCY_KEY_INVALID",
                    "Idempotency-Key must be 1-100 characters from [A-Za-z0-9._:-].");
        }
        return normalized;
    }
}
