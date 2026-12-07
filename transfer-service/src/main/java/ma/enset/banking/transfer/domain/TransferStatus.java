package ma.enset.banking.transfer.domain;

public enum TransferStatus {
    PENDING,
    EXECUTED,
    REJECTED,
    CANCELED;

    public boolean isTerminal() {
        return this != PENDING;
    }
}
