package ma.enset.banking.transfer.api.dto;

public record TransferCreateResponse(TransferResponse transfer, boolean projectionAvailable) {
}
