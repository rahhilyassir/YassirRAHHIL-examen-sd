import { apiFetch, newIdempotencyKey, writeSession } from "./client";
import type {
  Beneficiary,
  BeneficiaryCreateResponse,
  BeneficiaryStatus,
  ChatHistoryItem,
  ChatResponse,
  DemoAccount,
  LoginResponse,
  PersonType,
  Transfer,
  TransferCreateResponse,
  TransferStatus,
  TransferType,
} from "./types";

export async function login(username: string, password: string): Promise<LoginResponse> {
  const response = await apiFetch<LoginResponse>(
    "/auth/login",
    { method: "POST", body: JSON.stringify({ username, password }) },
    { auth: false },
  );
  writeSession({
    token: response.accessToken,
    tokenType: response.tokenType,
    expiresAt: response.expiresAt,
    customer: response.customer,
  });
  return response;
}

export async function me(): Promise<LoginResponse["customer"]> {
  return apiFetch("/auth/me");
}

export interface BeneficiaryFilters {
  query?: string;
  status?: BeneficiaryStatus;
  personType?: PersonType;
}

export async function listBeneficiaries(filters: BeneficiaryFilters = {}): Promise<Beneficiary[]> {
  const params = new URLSearchParams();
  if (filters.query) params.set("query", filters.query);
  if (filters.status) params.set("status", filters.status);
  if (filters.personType) params.set("personType", filters.personType);
  const suffix = params.toString() ? `?${params}` : "";
  return apiFetch(`/beneficiaries${suffix}`);
}

export async function getBeneficiary(id: string): Promise<Beneficiary> {
  return apiFetch(`/beneficiaries/${encodeURIComponent(id)}`);
}

export interface CreateBeneficiaryInput {
  firstName: string;
  lastName: string;
  rib: string;
  personType: PersonType;
}

export async function createBeneficiary(input: CreateBeneficiaryInput): Promise<BeneficiaryCreateResponse> {
  return apiFetch("/beneficiaries", { method: "POST", body: JSON.stringify(input) });
}

export async function deactivateBeneficiary(id: string): Promise<Beneficiary> {
  return apiFetch(`/beneficiaries/${encodeURIComponent(id)}/deactivate`, { method: "POST" });
}

export interface TransferFilters {
  status?: TransferStatus;
  type?: TransferType;
  beneficiaryId?: string;
  limit?: number;
}

export async function listTransfers(filters: TransferFilters = {}): Promise<Transfer[]> {
  const params = new URLSearchParams();
  if (filters.status) params.set("status", filters.status);
  if (filters.type) params.set("type", filters.type);
  if (filters.beneficiaryId) params.set("beneficiaryId", filters.beneficiaryId);
  params.set("limit", String(filters.limit ?? 50));
  return apiFetch(`/transfers?${params}`);
}

export async function getTransfer(id: string): Promise<Transfer> {
  return apiFetch(`/transfers/${encodeURIComponent(id)}`);
}

export interface CreateTransferInput {
  beneficiaryId: string;
  sourceAccountRib: string;
  amount: number;
  description: string;
  type: TransferType;
}

export async function createTransfer(
  input: CreateTransferInput,
  idempotencyKey: string = newIdempotencyKey(),
): Promise<TransferCreateResponse> {
  return apiFetch("/transfers", {
    method: "POST",
    body: JSON.stringify(input),
    headers: { "Idempotency-Key": idempotencyKey },
  });
}

export async function executeTransfer(id: string): Promise<Transfer> {
  return apiFetch(`/transfers/${encodeURIComponent(id)}/execute`, { method: "POST" });
}

export async function cancelTransfer(id: string, reason?: string): Promise<Transfer> {
  return apiFetch(`/transfers/${encodeURIComponent(id)}/cancel`, {
    method: "POST",
    body: JSON.stringify({ reason: reason || null }),
  });
}

export async function rejectTransfer(id: string, reason: string): Promise<Transfer> {
  return apiFetch(`/transfers/${encodeURIComponent(id)}/reject`, {
    method: "POST",
    body: JSON.stringify({ reason }),
  });
}

export async function listSourceAccounts(): Promise<DemoAccount[]> {
  return apiFetch("/transfers/source-accounts");
}

export async function chat(message: string, history: ChatHistoryItem[]): Promise<ChatResponse> {
  return apiFetch("/chat", { method: "POST", body: JSON.stringify({ message, history }) });
}
