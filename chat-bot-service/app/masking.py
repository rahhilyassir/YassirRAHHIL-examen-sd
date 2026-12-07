from __future__ import annotations


def mask_rib(rib: str | None) -> str | None:
    if not rib:
        return rib
    digits = "".join(character for character in rib if character.isdigit())
    if len(digits) <= 4:
        return "****"
    return "****" + digits[-4:]


def mask_beneficiary(beneficiary: dict) -> dict:
    return {
        "id": beneficiary.get("id"),
        "firstName": beneficiary.get("firstName"),
        "lastName": beneficiary.get("lastName"),
        "rib": mask_rib(beneficiary.get("rib")),
        "personType": beneficiary.get("personType"),
        "status": beneficiary.get("status"),
        "createdAt": beneficiary.get("createdAt"),
    }


def mask_transfer(transfer: dict) -> dict:
    amount = transfer.get("amount")
    return {
        "id": transfer.get("id"),
        "beneficiaryId": transfer.get("beneficiaryId"),
        "beneficiaryName": " ".join(
            part
            for part in (
                transfer.get("beneficiaryFirstName"),
                transfer.get("beneficiaryLastName"),
            )
            if part
        ),
        "sourceAccountRib": mask_rib(transfer.get("sourceAccountRib")),
        "amount": f"{float(amount):.2f}" if amount is not None else None,
        "currency": transfer.get("currency") or "MAD",
        "description": transfer.get("description"),
        "type": transfer.get("type"),
        "status": transfer.get("status"),
        "requestedAt": transfer.get("requestedAt"),
        "executedAt": transfer.get("executedAt"),
        "rejectedAt": transfer.get("rejectedAt"),
        "canceledAt": transfer.get("canceledAt"),
        "reason": transfer.get("reason"),
    }
