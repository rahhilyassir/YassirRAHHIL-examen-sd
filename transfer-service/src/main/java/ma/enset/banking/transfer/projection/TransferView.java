package ma.enset.banking.transfer.projection;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.Index;
import jakarta.persistence.Table;
import ma.enset.banking.transfer.domain.TransferRequestedEvent;
import ma.enset.banking.transfer.domain.TransferStatus;
import ma.enset.banking.transfer.domain.TransferType;

import java.math.BigDecimal;
import java.time.Instant;

/**
 * Query-side transfer projection. The event stream, not this table, is authoritative.
 */
@Entity
@Table(name = "transfer_view", indexes = {
        @Index(name = "idx_transfer_view_customer_requested", columnList = "customer_id, requested_at")
})
public class TransferView {

    @Id
    @Column(name = "id", length = 36, nullable = false)
    private String id;

    @Column(name = "customer_id", length = 80, nullable = false)
    private String customerId;

    @Column(name = "beneficiary_id", length = 36, nullable = false)
    private String beneficiaryId;

    @Column(name = "beneficiary_first_name", length = 60, nullable = false)
    private String beneficiaryFirstName;

    @Column(name = "beneficiary_last_name", length = 60, nullable = false)
    private String beneficiaryLastName;

    @Column(name = "source_account_rib", length = 24, nullable = false)
    private String sourceAccountRib;

    @Column(name = "amount", precision = 19, scale = 2, nullable = false)
    private BigDecimal amount;

    @Column(name = "currency", length = 3, nullable = false)
    private String currency;

    @Column(name = "description", length = 255, nullable = false)
    private String description;

    @Enumerated(EnumType.STRING)
    @Column(name = "type", length = 20, nullable = false)
    private TransferType type;

    @Enumerated(EnumType.STRING)
    @Column(name = "status", length = 20, nullable = false)
    private TransferStatus status;

    @Column(name = "requested_at", nullable = false)
    private Instant requestedAt;

    @Column(name = "executed_at")
    private Instant executedAt;

    @Column(name = "rejected_at")
    private Instant rejectedAt;

    @Column(name = "canceled_at")
    private Instant canceledAt;

    @Column(name = "reason", length = 255)
    private String reason;

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    protected TransferView() {
    }

    public static TransferView from(TransferRequestedEvent event) {
        TransferView view = new TransferView();
        view.id = event.transferId();
        view.customerId = event.customerId();
        view.beneficiaryId = event.beneficiaryId();
        view.beneficiaryFirstName = event.beneficiaryFirstName();
        view.beneficiaryLastName = event.beneficiaryLastName();
        view.sourceAccountRib = event.sourceAccountRib();
        view.amount = event.amount();
        view.currency = event.currency();
        view.description = event.description();
        view.type = event.type();
        view.status = TransferStatus.PENDING;
        view.requestedAt = event.requestedAt();
        view.updatedAt = event.requestedAt();
        return view;
    }

    public void execute(Instant at) {
        this.status = TransferStatus.EXECUTED;
        this.executedAt = at;
        this.updatedAt = at;
    }

    public void reject(String reason, Instant at) {
        this.status = TransferStatus.REJECTED;
        this.rejectedAt = at;
        this.reason = reason;
        this.updatedAt = at;
    }

    public void cancel(String reason, Instant at) {
        this.status = TransferStatus.CANCELED;
        this.canceledAt = at;
        this.reason = reason;
        this.updatedAt = at;
    }

    public String getId() {
        return id;
    }

    public String getCustomerId() {
        return customerId;
    }

    public String getBeneficiaryId() {
        return beneficiaryId;
    }

    public String getBeneficiaryFirstName() {
        return beneficiaryFirstName;
    }

    public String getBeneficiaryLastName() {
        return beneficiaryLastName;
    }

    public String getSourceAccountRib() {
        return sourceAccountRib;
    }

    public BigDecimal getAmount() {
        return amount;
    }

    public String getCurrency() {
        return currency;
    }

    public String getDescription() {
        return description;
    }

    public TransferType getType() {
        return type;
    }

    public TransferStatus getStatus() {
        return status;
    }

    public Instant getRequestedAt() {
        return requestedAt;
    }

    public Instant getExecutedAt() {
        return executedAt;
    }

    public Instant getRejectedAt() {
        return rejectedAt;
    }

    public Instant getCanceledAt() {
        return canceledAt;
    }

    public String getReason() {
        return reason;
    }

    public Instant getUpdatedAt() {
        return updatedAt;
    }
}
