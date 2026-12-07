import dayjs from "dayjs";

export function formatMoney(amount: number | null | undefined, currency = "MAD"): string {
  if (amount === null || amount === undefined || Number.isNaN(amount)) {
    return "—";
  }
  return `${new Intl.NumberFormat("fr-FR", {
    minimumFractionDigits: 2,
    maximumFractionDigits: 2,
  }).format(amount)} ${currency}`;
}

export function formatDateTime(value: string | null | undefined): string {
  if (!value) {
    return "—";
  }
  return dayjs(value).format("DD/MM/YYYY HH:mm");
}

export function formatDate(value: string | null | undefined): string {
  if (!value) {
    return "—";
  }
  return dayjs(value).format("DD/MM/YYYY");
}

export function maskRib(rib: string | null | undefined): string {
  if (!rib) {
    return "—";
  }
  const digits = rib.replace(/\D/g, "");
  if (digits.length <= 4) {
    return "••••";
  }
  return `•••• ${digits.slice(-4)}`;
}

export function beneficiaryName(firstName: string, lastName: string): string {
  return `${firstName} ${lastName}`.trim();
}
