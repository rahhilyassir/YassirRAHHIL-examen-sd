import { Tag } from "antd";
import type { BeneficiaryStatus, PersonType, TransferStatus, TransferType } from "../api/types";

const transferLabels: Record<TransferStatus, { label: string; color: string }> = {
  PENDING: { label: "En attente", color: "gold" },
  EXECUTED: { label: "Exécuté", color: "green" },
  REJECTED: { label: "Rejeté", color: "red" },
  CANCELED: { label: "Annulé", color: "default" },
};

const beneficiaryLabels: Record<BeneficiaryStatus, { label: string; color: string }> = {
  ACTIVE: { label: "Actif", color: "green" },
  INACTIVE: { label: "Inactif", color: "default" },
};

export function TransferStatusTag({ status }: { status: TransferStatus }) {
  const meta = transferLabels[status] ?? { label: status, color: "default" };
  return (
    <Tag color={meta.color} title={status}>
      {meta.label}
    </Tag>
  );
}

export function BeneficiaryStatusTag({ status }: { status: BeneficiaryStatus }) {
  const meta = beneficiaryLabels[status] ?? { label: status, color: "default" };
  return (
    <Tag color={meta.color} title={status}>
      {meta.label}
    </Tag>
  );
}

export function PersonTypeTag({ personType }: { personType: PersonType }) {
  return <Tag>{personType === "CORPORATE" ? "Entreprise" : "Particulier"}</Tag>;
}

export function TransferTypeTag({ type }: { type: TransferType }) {
  return <Tag color={type === "INSTANT" ? "blue" : "default"}>{type === "INSTANT" ? "Instantané" : "Normal"}</Tag>;
}
