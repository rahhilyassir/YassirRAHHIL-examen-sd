import { describe, expect, it } from "vitest";
import { screen } from "@testing-library/react";
import { TransferActions } from "../components/transfers/TransferActions";
import type { Transfer } from "../api/types";
import { renderWithProviders } from "./utils";

const pending: Transfer = {
  id: "t1",
  customerId: "CUST-001",
  beneficiaryId: "b1",
  beneficiaryFirstName: "Mouna",
  beneficiaryLastName: "Alaoui",
  sourceAccountRib: "011780000012345678901232",
  amount: 150,
  currency: "MAD",
  description: "Rent",
  type: "NORMAL",
  status: "PENDING",
  requestedAt: "2026-01-01T00:00:00Z",
  executedAt: null,
  rejectedAt: null,
  canceledAt: null,
  reason: null,
  updatedAt: "2026-01-01T00:00:00Z",
};

describe("TransferActions role visibility", () => {
  it("shows customer actions to a customer but no operator rejection", () => {
    renderWithProviders(<TransferActions transfer={pending} onUpdated={() => undefined} />, {
      roles: ["CUSTOMER"],
    });

    expect(screen.getByRole("button", { name: /exécuter/i })).toBeInTheDocument();
    expect(screen.getByRole("button", { name: /annuler le virement/i })).toBeInTheDocument();
    expect(screen.queryByRole("button", { name: /rejeter/i })).not.toBeInTheDocument();
  });

  it("shows only the operator rejection action to an operator", () => {
    renderWithProviders(<TransferActions transfer={pending} onUpdated={() => undefined} />, {
      roles: ["OPERATOR"],
    });

    expect(screen.getByRole("button", { name: /rejeter/i })).toBeInTheDocument();
    expect(screen.queryByRole("button", { name: /exécuter/i })).not.toBeInTheDocument();
    expect(screen.queryByRole("button", { name: /annuler le virement/i })).not.toBeInTheDocument();
  });
});
