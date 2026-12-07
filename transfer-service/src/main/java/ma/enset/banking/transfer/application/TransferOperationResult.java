package ma.enset.banking.transfer.application;

import ma.enset.banking.transfer.api.dto.TransferCreateResponse;

public record TransferOperationResult(TransferCreateResponse response, boolean replayed) {
}
