package ma.enset.banking.transfer.idempotency;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Index;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;

import java.time.Instant;

@Entity
@Table(name = "transfer_idempotency",
        uniqueConstraints = @UniqueConstraint(
                name = "uk_transfer_idempotency_customer_key",
                columnNames = {"customer_id", "idempotency_key"}),
        indexes = @Index(name = "idx_transfer_idempotency_transfer", columnList = "transfer_id"))
public class TransferIdempotencyRecord {

    @Id
    @Column(name = "id", length = 36, nullable = false)
    private String id;

    @Column(name = "customer_id", length = 80, nullable = false)
    private String customerId;

    @Column(name = "idempotency_key", length = 100, nullable = false)
    private String idempotencyKey;

    @Column(name = "transfer_id", length = 36, nullable = false)
    private String transferId;

    @Column(name = "request_hash", length = 64, nullable = false)
    private String requestHash;

    @Column(name = "beneficiary_first_name", length = 60, nullable = false)
    private String beneficiaryFirstName;

    @Column(name = "beneficiary_last_name", length = 60, nullable = false)
    private String beneficiaryLastName;

    @Column(name = "created_at", nullable = false)
    private Instant createdAt;

    protected TransferIdempotencyRecord() {
    }

    public TransferIdempotencyRecord(String id, String customerId, String idempotencyKey,
                                     String transferId, String requestHash,
                                     String beneficiaryFirstName, String beneficiaryLastName,
                                     Instant createdAt) {
        this.id = id;
        this.customerId = customerId;
        this.idempotencyKey = idempotencyKey;
        this.transferId = transferId;
        this.requestHash = requestHash;
        this.beneficiaryFirstName = beneficiaryFirstName;
        this.beneficiaryLastName = beneficiaryLastName;
        this.createdAt = createdAt;
    }

    public String getId() {
        return id;
    }

    public String getCustomerId() {
        return customerId;
    }

    public String getTransferId() {
        return transferId;
    }

    public String getRequestHash() {
        return requestHash;
    }

    public String getBeneficiaryFirstName() {
        return beneficiaryFirstName;
    }

    public String getBeneficiaryLastName() {
        return beneficiaryLastName;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }
}
