package ma.enset.banking.beneficiary.projection;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;
import ma.enset.banking.beneficiary.domain.BeneficiaryCreatedEvent;
import ma.enset.banking.beneficiary.domain.BeneficiaryStatus;
import ma.enset.banking.beneficiary.domain.PersonType;

import java.time.Instant;

/**
 * Query-side projection. Never used as the authoritative write model.
 */
@Entity
@Table(name = "beneficiary_view",
        uniqueConstraints = @UniqueConstraint(
                name = "uk_beneficiary_view_customer_rib",
                columnNames = {"customer_id", "rib"}))
public class BeneficiaryView {

    @Id
    @Column(name = "id", length = 36, nullable = false)
    private String id;

    @Column(name = "customer_id", length = 80, nullable = false)
    private String customerId;

    @Column(name = "first_name", length = 60, nullable = false)
    private String firstName;

    @Column(name = "last_name", length = 60, nullable = false)
    private String lastName;

    @Column(name = "rib", length = 24, nullable = false)
    private String rib;

    @Enumerated(EnumType.STRING)
    @Column(name = "person_type", length = 20, nullable = false)
    private PersonType personType;

    @Enumerated(EnumType.STRING)
    @Column(name = "status", length = 20, nullable = false)
    private BeneficiaryStatus status;

    @Column(name = "created_at", nullable = false)
    private Instant createdAt;

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    protected BeneficiaryView() {
    }

    public BeneficiaryView(String id, String customerId, String firstName, String lastName,
                           String rib, PersonType personType, BeneficiaryStatus status,
                           Instant createdAt, Instant updatedAt) {
        this.id = id;
        this.customerId = customerId;
        this.firstName = firstName;
        this.lastName = lastName;
        this.rib = rib;
        this.personType = personType;
        this.status = status;
        this.createdAt = createdAt;
        this.updatedAt = updatedAt;
    }

    public static BeneficiaryView from(BeneficiaryCreatedEvent event) {
        return new BeneficiaryView(
                event.beneficiaryId(),
                event.customerId(),
                event.firstName(),
                event.lastName(),
                event.rib(),
                event.personType(),
                BeneficiaryStatus.ACTIVE,
                event.createdAt(),
                event.createdAt());
    }

    public void deactivate(Instant at) {
        this.status = BeneficiaryStatus.INACTIVE;
        this.updatedAt = at;
    }

    public String getId() {
        return id;
    }

    public String getCustomerId() {
        return customerId;
    }

    public String getFirstName() {
        return firstName;
    }

    public String getLastName() {
        return lastName;
    }

    public String getRib() {
        return rib;
    }

    public PersonType getPersonType() {
        return personType;
    }

    public BeneficiaryStatus getStatus() {
        return status;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }

    public Instant getUpdatedAt() {
        return updatedAt;
    }
}
