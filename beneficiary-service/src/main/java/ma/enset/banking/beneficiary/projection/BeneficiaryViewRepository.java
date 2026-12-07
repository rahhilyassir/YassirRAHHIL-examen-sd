package ma.enset.banking.beneficiary.projection;

import ma.enset.banking.beneficiary.domain.BeneficiaryStatus;
import ma.enset.banking.beneficiary.domain.PersonType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;

public interface BeneficiaryViewRepository extends JpaRepository<BeneficiaryView, String> {

    Optional<BeneficiaryView> findByIdAndCustomerId(String id, String customerId);

    Optional<BeneficiaryView> findByCustomerIdAndRib(String customerId, String rib);

    @Query("""
            select b from BeneficiaryView b
            where b.customerId = :customerId
              and (:status is null or b.status = :status)
              and (:personType is null or b.personType = :personType)
              and (:query is null
                   or lower(b.firstName) like lower(concat('%', :query, '%'))
                   or lower(b.lastName) like lower(concat('%', :query, '%'))
                   or b.rib like concat('%', :query, '%'))
            order by b.createdAt desc
            """)
    List<BeneficiaryView> search(@Param("customerId") String customerId,
                                 @Param("query") String query,
                                 @Param("status") BeneficiaryStatus status,
                                 @Param("personType") PersonType personType);
}
