package ma.enset.banking.transfer.application;

import jakarta.persistence.criteria.Predicate;
import ma.enset.banking.common.error.BusinessRuleException;
import ma.enset.banking.transfer.api.dto.TransferResponse;
import ma.enset.banking.transfer.domain.TransferStatus;
import ma.enset.banking.transfer.domain.TransferType;
import ma.enset.banking.transfer.projection.TransferView;
import ma.enset.banking.transfer.projection.TransferViewRepository;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

@Service
@Transactional(readOnly = true)
public class TransferQueryService {

    private final TransferViewRepository repository;

    public TransferQueryService(TransferViewRepository repository) {
        this.repository = repository;
    }

    public List<TransferResponse> list(String customerId, TransferStatus status, TransferType type,
                                       String beneficiaryId, int limit) {
        return search(customerId, status, type, beneficiaryId, limit);
    }

    /**
     * Operator queue: no customer filter, but still bounded and read-only. Access is
     * enforced by the OPERATOR authority at the API layer.
     */
    public List<TransferResponse> listAll(TransferStatus status, TransferType type,
                                          String beneficiaryId, int limit) {
        return search(null, status, type, beneficiaryId, limit);
    }

    private List<TransferResponse> search(String customerId, TransferStatus status, TransferType type,
                                          String beneficiaryId, int limit) {
        Specification<TransferView> specification = (root, query, builder) -> {
            List<Predicate> predicates = new ArrayList<>();
            if (customerId != null) {
                predicates.add(builder.equal(root.get("customerId"), customerId));
            }
            if (status != null) {
                predicates.add(builder.equal(root.get("status"), status));
            }
            if (type != null) {
                predicates.add(builder.equal(root.get("type"), type));
            }
            if (beneficiaryId != null && !beneficiaryId.isBlank()) {
                predicates.add(builder.equal(root.get("beneficiaryId"), beneficiaryId));
            }
            query.orderBy(builder.desc(root.get("requestedAt")));
            return builder.and(predicates.toArray(Predicate[]::new));
        };
        PageRequest page = PageRequest.of(0, limit, Sort.by(Sort.Direction.DESC, "requestedAt"));
        return repository.findAll(specification, page)
                .stream()
                .map(TransferResponse::from)
                .toList();
    }

    public TransferResponse get(String customerId, String transferId) {
        return TransferResponse.from(requireView(customerId, transferId));
    }

    public TransferView requireView(String customerId, String transferId) {
        return repository.findByIdAndCustomerId(transferId, customerId)
                .orElseThrow(() -> BusinessRuleException.notFound("TRANSFER_NOT_FOUND", "Transfer not found."));
    }

    /**
     * Operator-only lookup: rejection is a privileged operation that may target any
     * customer's transfer, but the API layer has already checked the OPERATOR authority.
     */
    public TransferView requireAnyView(String transferId) {
        return findAny(transferId)
                .orElseThrow(() -> BusinessRuleException.notFound("TRANSFER_NOT_FOUND", "Transfer not found."));
    }

    public Optional<TransferView> findAny(String transferId) {
        return repository.findById(transferId);
    }
}
