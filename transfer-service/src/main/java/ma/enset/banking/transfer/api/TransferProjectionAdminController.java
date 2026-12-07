package ma.enset.banking.transfer.api;

import ma.enset.banking.transfer.projection.TransferProjectionRebuildService;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * Internal maintenance endpoints are not routed by the public gateway and require the
 * OPERATOR authority when called directly on the service network.
 */
@RestController
@RequestMapping("/internal/projections")
public class TransferProjectionAdminController {

    private final TransferProjectionRebuildService rebuildService;

    public TransferProjectionAdminController(TransferProjectionRebuildService rebuildService) {
        this.rebuildService = rebuildService;
    }

    @PostMapping("/transfers/rebuild")
    public TransferProjectionRebuildService.ProjectionRebuildResult rebuild() {
        return rebuildService.rebuild();
    }
}
