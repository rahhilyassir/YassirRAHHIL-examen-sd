package ma.enset.banking.beneficiary.application;

import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.Optional;

/**
 * Short transactions around the uniqueness registry. The command itself is dispatched
 * outside this transaction, so a failed command does not leave a reserved RIB behind.
 */
@Component
public class BeneficiaryCreationRegistry {

    private final BeneficiaryCreationRecordRepository repository;

    public BeneficiaryCreationRegistry(BeneficiaryCreationRecordRepository repository) {
        this.repository = repository;
    }

    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public void reserve(String beneficiaryId, String customerId, String rib) {
        repository.saveAndFlush(new BeneficiaryCreationRecord(beneficiaryId, customerId, rib, Instant.now()));
    }

    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public void release(String beneficiaryId) {
        repository.deleteById(beneficiaryId);
        repository.flush();
    }

    @Transactional(readOnly = true)
    public Optional<BeneficiaryCreationRecord> findByCustomerAndRib(String customerId, String rib) {
        return repository.findByCustomerIdAndRib(customerId, rib);
    }
}
