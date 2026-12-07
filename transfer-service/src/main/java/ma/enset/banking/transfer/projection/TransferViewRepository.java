package ma.enset.banking.transfer.projection;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;

import java.util.Optional;

public interface TransferViewRepository
        extends JpaRepository<TransferView, String>, JpaSpecificationExecutor<TransferView> {

    Optional<TransferView> findByIdAndCustomerId(String id, String customerId);
}
