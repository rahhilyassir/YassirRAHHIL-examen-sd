package ma.enset.banking.transfer.projection;

import ma.enset.banking.transfer.domain.TransferStatus;
import ma.enset.banking.transfer.domain.TransferType;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;

public interface TransferViewRepository extends JpaRepository<TransferView, String> {

    Optional<TransferView> findByIdAndCustomerId(String id, String customerId);

    @Query("""
            select t from TransferView t
            where t.customerId = :customerId
              and (:status is null or t.status = :status)
              and (:type is null or t.type = :type)
              and (:beneficiaryId is null or t.beneficiaryId = :beneficiaryId)
            order by t.requestedAt desc
            """)
    List<TransferView> search(@Param("customerId") String customerId,
                              @Param("status") TransferStatus status,
                              @Param("type") TransferType type,
                              @Param("beneficiaryId") String beneficiaryId,
                              Pageable pageable);
}
