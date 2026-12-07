package ma.enset.banking.beneficiary.application;

import ma.enset.banking.beneficiary.api.dto.BeneficiaryResponse;
import ma.enset.banking.beneficiary.domain.BeneficiaryStatus;
import ma.enset.banking.beneficiary.domain.PersonType;
import ma.enset.banking.beneficiary.projection.BeneficiaryView;
import ma.enset.banking.beneficiary.projection.BeneficiaryViewRepository;
import ma.enset.banking.common.error.BusinessRuleException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Optional;

@Service
@Transactional(readOnly = true)
public class BeneficiaryQueryService {

    private final BeneficiaryViewRepository repository;

    public BeneficiaryQueryService(BeneficiaryViewRepository repository) {
        this.repository = repository;
    }

    public List<BeneficiaryResponse> list(String customerId, String query, BeneficiaryStatus status,
                                          PersonType personType) {
        String normalizedQuery = query == null || query.isBlank() ? null : query.trim();
        return repository.search(customerId, normalizedQuery, status, personType)
                .stream()
                .map(BeneficiaryResponse::from)
                .toList();
    }

    public BeneficiaryResponse get(String customerId, String beneficiaryId) {
        return BeneficiaryResponse.from(requireView(customerId, beneficiaryId));
    }

    public BeneficiaryView requireView(String customerId, String beneficiaryId) {
        return view(customerId, beneficiaryId)
                .orElseThrow(() -> BusinessRuleException.notFound(
                        "BENEFICIARY_NOT_FOUND", "Beneficiary not found."));
    }

    public Optional<BeneficiaryView> view(String customerId, String beneficiaryId) {
        return repository.findByIdAndCustomerId(beneficiaryId, customerId);
    }

    public Optional<BeneficiaryView> viewByCustomerAndRib(String customerId, String rib) {
        return repository.findByCustomerIdAndRib(customerId, rib);
    }
}
