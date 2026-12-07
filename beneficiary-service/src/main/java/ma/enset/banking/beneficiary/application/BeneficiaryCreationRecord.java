package ma.enset.banking.beneficiary.application;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;

import java.time.Instant;

/**
 * Write-side uniqueness/idempotency registry for beneficiary creation. It is not a read
 * projection: its only job is to reserve a (customer, RIB) natural key before a command
 * is dispatched, so concurrent duplicates fail deterministically before two events exist.
 */
@Entity
@Table(name = "beneficiary_creation",
        uniqueConstraints = @UniqueConstraint(
                name = "uk_beneficiary_creation_customer_rib",
                columnNames = {"customer_id", "rib"}))
public class BeneficiaryCreationRecord {

    @Id
    @Column(name = "beneficiary_id", length = 36, nullable = false)
    private String beneficiaryId;

    @Column(name = "customer_id", length = 80, nullable = false)
    private String customerId;

    @Column(name = "rib", length = 24, nullable = false)
    private String rib;

    @Column(name = "created_at", nullable = false)
    private Instant createdAt;

    protected BeneficiaryCreationRecord() {
    }

    public BeneficiaryCreationRecord(String beneficiaryId, String customerId, String rib, Instant createdAt) {
        this.beneficiaryId = beneficiaryId;
        this.customerId = customerId;
        this.rib = rib;
        this.createdAt = createdAt;
    }

    public String getBeneficiaryId() {
        return beneficiaryId;
    }

    public String getCustomerId() {
        return customerId;
    }

    public String getRib() {
        return rib;
    }
}
