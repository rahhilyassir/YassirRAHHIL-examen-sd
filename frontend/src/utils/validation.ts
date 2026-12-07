export const MINIMUM_AMOUNT_EXCLUSIVE = 100;

export function isValidMoroccanRib(rib: string): boolean {
  if (!/^\d{24}$/.test(rib)) {
    return false;
  }
  const body = BigInt(rib.slice(0, 22));
  const expectedKey = 97 - Number(body % 97n);
  return Number(rib.slice(22)) === expectedKey;
}

export function ribValidationMessage(rib: string): string | null {
  if (!rib) {
    return "Le RIB est obligatoire.";
  }
  if (!/^\d{24}$/.test(rib)) {
    return "Le RIB doit contenir exactement 24 chiffres.";
  }
  if (!isValidMoroccanRib(rib)) {
    return "La clé de contrôle du RIB est invalide.";
  }
  return null;
}

export function transferAmountMessage(amount: number | null | undefined): string | null {
  if (amount === null || amount === undefined || Number.isNaN(amount)) {
    return "Le montant est obligatoire.";
  }
  if (amount <= MINIMUM_AMOUNT_EXCLUSIVE) {
    return "Le montant doit être strictement supérieur à 100,00 MAD.";
  }
  if (Math.round(amount * 100) !== amount * 100) {
    return "Le montant doit comporter au maximum 2 décimales.";
  }
  return null;
}

export function nameMessage(value: string, label: string): string | null {
  if (!value?.trim()) {
    return `${label} est obligatoire.`;
  }
  if (value.trim().length > 60) {
    return `${label} ne doit pas dépasser 60 caractères.`;
  }
  return null;
}

export function descriptionMessage(value: string): string | null {
  if (!value?.trim()) {
    return "La description est obligatoire.";
  }
  if (value.trim().length > 255) {
    return "La description ne doit pas dépasser 255 caractères.";
  }
  return null;
}
