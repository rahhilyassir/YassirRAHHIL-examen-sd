package ma.enset.banking.beneficiary.projection;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;

import java.util.Optional;

public interface BeneficiaryViewRepository
        extends JpaRepository<BeneficiaryView, String>, JpaSpecificationExecutor<BeneficiaryView> {

    Optional<BeneficiaryView> findByIdAndCustomerId(String id, String customerId);

    Optional<BeneficiaryView> findByCustomerIdAndRib(String customerId, String rib);
}
