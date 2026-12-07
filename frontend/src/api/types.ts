export type PersonType = "INDIVIDUAL" | "CORPORATE";
export type BeneficiaryStatus = "ACTIVE" | "INACTIVE";
export type TransferType = "NORMAL" | "INSTANT";
export type TransferStatus = "PENDING" | "EXECUTED" | "REJECTED" | "CANCELED";

export interface AuthCustomer {
  id: string;
  displayName: string;
  roles: string[];
}

export interface LoginResponse {
  accessToken: string;
  tokenType: string;
  expiresInSeconds: number;
  expiresAt: string;
  customer: AuthCustomer;
}

export interface Beneficiary {
  id: string;
  customerId: string;
  firstName: string;
  lastName: string;
  rib: string;
  personType: PersonType;
  status: BeneficiaryStatus;
  createdAt: string;
  updatedAt: string;
}

export interface BeneficiaryCreateResponse {
  beneficiary: Beneficiary;
  projectionAvailable: boolean;
}

export interface Transfer {
  id: string;
  customerId: string;
  beneficiaryId: string;
  beneficiaryFirstName: string;
  beneficiaryLastName: string;
  sourceAccountRib: string;
  amount: number;
  currency: string;
  description: string;
  type: TransferType;
  status: TransferStatus;
  requestedAt: string;
  executedAt: string | null;
  rejectedAt: string | null;
  canceledAt: string | null;
  reason: string | null;
  updatedAt: string;
}

export interface TransferCreateResponse {
  transfer: Transfer;
  projectionAvailable: boolean;
}

export interface DemoAccount {
  rib: string;
  label: string;
  simulatedBalance: number;
  currency: string;
  simulated: boolean;
}

export interface ApiErrorPayload {
  status: number;
  error?: string;
  code: string;
  message: string;
  path?: string;
  correlationId?: string;
  details?: {
    fields?: Record<string, string>;
    [key: string]: unknown;
  };
}

export interface ToolCallTrace {
  name: string;
  arguments: Record<string, unknown>;
  ok: boolean;
}

export interface ChatResponse {
  answer: string;
  mode: "deterministic" | "llm";
  ok: boolean;
  errorCode: string | null;
  toolCalls: ToolCallTrace[];
  toolsAvailable: string[];
  disclaimer: string;
}

export interface ChatHistoryItem {
  role: "user" | "assistant";
  content: string;
}
