import { describe, expect, it, vi } from "vitest";
import { screen } from "@testing-library/react";
import userEvent from "@testing-library/user-event";
import { ChatPage } from "../pages/ChatPage";
import { jsonResponse, renderWithProviders } from "./utils";

const chatResponse = {
  answer: "Vos bénéficiaires (1) :\n- Mouna Alaoui — RIB •••• 1218 — ACTIVE",
  mode: "deterministic",
  ok: true,
  errorCode: null,
  toolCalls: [{ name: "list_beneficiaries", arguments: { limit: 20 }, ok: true }],
  toolsAvailable: ["list_beneficiaries", "get_beneficiary", "list_transfers", "get_transfer"],
  disclaimer: "Lecture seule via MCP ; les RIB sont masqués.",
};

describe("ChatPage", () => {
  it("sends a message through the API and renders the MCP answer", async () => {
    const fetchMock = vi.fn().mockResolvedValue(jsonResponse(chatResponse));
    vi.stubGlobal("fetch", fetchMock);
    const user = userEvent.setup();

    renderWithProviders(<ChatPage />, { route: "/chat" });

    await user.type(
      screen.getByLabelText("Message pour l'assistant"),
      "Liste mes bénéficiaires",
    );
    await user.click(screen.getByRole("button", { name: /envoyer/i }));

    expect(await screen.findByText(/Vos bénéficiaires \(1\)/)).toBeInTheDocument();
    expect(screen.getByText("list_beneficiaries")).toBeInTheDocument();
    expect(screen.getByText(chatResponse.disclaimer)).toBeInTheDocument();
    const [url, init] = fetchMock.mock.calls[0];
    expect(String(url)).toContain("/api/chat");
    expect(init.method).toBe("POST");
  });

  it("displays read-only refusal from the assistant", async () => {
    vi.stubGlobal(
      "fetch",
      vi.fn().mockResolvedValue(
        jsonResponse({
          ...chatResponse,
          answer: "Je suis strictement en lecture seule.",
          toolCalls: [],
        }),
      ),
    );
    const user = userEvent.setup();
    renderWithProviders(<ChatPage />, { route: "/chat" });

    await user.type(screen.getByLabelText("Message pour l'assistant"), "Annule mon virement");
    await user.click(screen.getByRole("button", { name: /envoyer/i }));
    expect(await screen.findByText("Je suis strictement en lecture seule.")).toBeInTheDocument();
  });
});
