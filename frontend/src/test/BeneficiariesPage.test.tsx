import { describe, expect, it, vi } from "vitest";
import { screen } from "@testing-library/react";
import { BeneficiariesPage } from "../pages/BeneficiariesPage";
import { jsonResponse, renderWithProviders } from "./utils";

const beneficiary = {
  id: "72d543fa-1100-334b-815b-cbaad0ef9cf5",
  customerId: "CUST-001",
  firstName: "Mouna",
  lastName: "Alaoui",
  rib: "022780000098765432101218",
  personType: "INDIVIDUAL",
  status: "ACTIVE",
  createdAt: "2026-01-01T10:00:00Z",
  updatedAt: "2026-01-01T10:00:00Z",
};

describe("BeneficiariesPage", () => {
  it("renders the customer's beneficiaries with masked RIB and status", async () => {
    vi.stubGlobal("fetch", vi.fn().mockResolvedValue(jsonResponse([beneficiary])));

    renderWithProviders(<BeneficiariesPage />, { route: "/beneficiaries" });

    expect(await screen.findByText("Mouna Alaoui")).toBeInTheDocument();
    expect(screen.getByText("•••• 1218")).toBeInTheDocument();
    expect(screen.getByText("Actif")).toBeInTheDocument();
    expect(screen.getByRole("button", { name: /nouveau bénéficiaire/i })).toBeInTheDocument();
    expect(screen.getAllByPlaceholderText("Rechercher par nom ou RIB").length).toBeGreaterThan(0);
  });

  it("shows an error state when the API fails", async () => {
    vi.stubGlobal(
      "fetch",
      vi.fn().mockResolvedValue(
        jsonResponse({ status: 500, code: "INTERNAL_ERROR", message: "Erreur de test." }, 500),
      ),
    );

    renderWithProviders(<BeneficiariesPage />, { route: "/beneficiaries" });

    expect(await screen.findByText("Erreur de test.")).toBeInTheDocument();
  });
});
