package ma.enset.banking.transfer.idempotency;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;

public interface TransferIdempotencyRepository extends JpaRepository<TransferIdempotencyRecord, String> {

    Optional<TransferIdempotencyRecord> findByCustomerIdAndIdempotencyKey(String customerId, String idempotencyKey);
}
