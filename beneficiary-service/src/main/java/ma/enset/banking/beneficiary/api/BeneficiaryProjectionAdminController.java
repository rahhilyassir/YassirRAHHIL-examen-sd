package ma.enset.banking.beneficiary.api;

import ma.enset.banking.beneficiary.projection.BeneficiaryProjectionRebuildService;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * Maintenance endpoints are not routed by the public gateway. Access requires the
 * OPERATOR role and a valid JWT when called directly on the service network.
 */
@RestController
@RequestMapping("/internal/projections")
public class BeneficiaryProjectionAdminController {

    private final BeneficiaryProjectionRebuildService rebuildService;

    public BeneficiaryProjectionAdminController(BeneficiaryProjectionRebuildService rebuildService) {
        this.rebuildService = rebuildService;
    }

    @PostMapping("/beneficiaries/rebuild")
    public BeneficiaryProjectionRebuildService.ProjectionRebuildResult rebuild() {
        return rebuildService.rebuild();
    }
}
