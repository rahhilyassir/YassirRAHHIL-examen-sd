package ma.enset.banking.beneficiary.application;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;

public interface BeneficiaryCreationRecordRepository extends JpaRepository<BeneficiaryCreationRecord, String> {

    Optional<BeneficiaryCreationRecord> findByCustomerIdAndRib(String customerId, String rib);
}
