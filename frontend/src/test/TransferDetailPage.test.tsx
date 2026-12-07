import { describe, expect, it, vi } from "vitest";
import { screen } from "@testing-library/react";
import { Route, Routes } from "react-router-dom";
import { TransferDetailPage } from "../pages/TransferDetailPage";
import { jsonResponse, renderWithProviders } from "./utils";

const pendingTransfer = {
  id: "c5f0ebc3-b53e-454c-ac79-bee7c2b94740",
  beneficiaryId: "72d543fa-1100-334b-815b-cbaad0ef9cf5",
  beneficiaryFirstName: "Mouna",
  beneficiaryLastName: "Alaoui",
  sourceAccountRib: "011780000012345678901232",
  amount: 275,
  currency: "MAD",
  description: "Restart check",
  type: "INSTANT",
  status: "PENDING",
  requestedAt: "2026-12-07T10:17:29Z",
  executedAt: null,
  rejectedAt: null,
  canceledAt: null,
  reason: null,
  updatedAt: "2026-12-07T10:17:29Z",
};

function detailRoutes() {
  return (
    <Routes>
      <Route path="/transfers/:transferId" element={<TransferDetailPage />} />
      <Route path="/transfers" element={<div>Liste des virements</div>} />
    </Routes>
  );
}

describe("TransferDetailPage", () => {
  it("shows customer execution and cancellation actions for a pending transfer", async () => {
    vi.stubGlobal("fetch", vi.fn().mockResolvedValue(jsonResponse(pendingTransfer)));

    renderWithProviders(detailRoutes(), { route: `/transfers/${pendingTransfer.id}` });

    expect(await screen.findByText("275,00 MAD")).toBeInTheDocument();
    expect(screen.getByText("En attente")).toBeInTheDocument();
    expect(screen.getByRole("button", { name: /exécuter \(simulation\)/i })).toBeInTheDocument();
    expect(screen.getByRole("button", { name: /annuler le virement/i })).toBeInTheDocument();
    expect(screen.queryByRole("button", { name: /rejeter/i })).not.toBeInTheDocument();
  });

  it("explains that terminal transfers cannot be changed", async () => {
    vi.stubGlobal(
      "fetch",
      vi.fn().mockResolvedValue(
        jsonResponse({
          ...pendingTransfer,
          status: "EXECUTED",
          executedAt: "2026-12-07T10:18:04Z",
        }),
      ),
    );

    renderWithProviders(detailRoutes(), { route: `/transfers/${pendingTransfer.id}` });

    expect(
      await screen.findByText(/état terminal/i),
    ).toBeInTheDocument();
    expect(screen.queryByRole("button", { name: /exécuter \(simulation\)/i })).not.toBeInTheDocument();
  });

  it("shows a clear not-found state for an inaccessible transfer", async () => {
    vi.stubGlobal(
      "fetch",
      vi.fn().mockImplementation(() =>
        Promise.resolve(
          jsonResponse({ status: 404, code: "TRANSFER_NOT_FOUND", message: "Transfer not found." }, 404),
        ),
      ),
    );

    renderWithProviders(detailRoutes(), { route: "/transfers/unknown" });

    expect(await screen.findByText("Virement introuvable", undefined, { timeout: 10000 })).toBeInTheDocument();
  }, 15000);
});
