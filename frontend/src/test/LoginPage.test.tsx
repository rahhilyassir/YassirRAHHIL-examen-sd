import { describe, expect, it, vi } from "vitest";
import { screen, waitFor } from "@testing-library/react";
import userEvent from "@testing-library/user-event";
import { Route, Routes } from "react-router-dom";
import { LoginPage } from "../pages/LoginPage";
import { jsonResponse, renderWithProviders } from "./utils";
import { readSession } from "../api/client";

function loginRoutes() {
  return (
    <Routes>
      <Route path="/login" element={<LoginPage />} />
      <Route path="/" element={<div>Tableau de bord test</div>} />
    </Routes>
  );
}

describe("LoginPage", () => {
  it("shows required-field validation", async () => {
    const user = userEvent.setup();
    renderWithProviders(loginRoutes(), { route: "/login", authenticated: false });

    await user.click(screen.getByRole("button", { name: /se connecter/i }));

    expect(await screen.findByText("L'identifiant est obligatoire.")).toBeInTheDocument();
    expect(await screen.findByText("Le mot de passe est obligatoire.")).toBeInTheDocument();
  });

  it("logs in, stores the session and redirects", async () => {
    const fetchMock = vi.fn().mockResolvedValue(
      jsonResponse({
        accessToken: "issued-token",
        tokenType: "Bearer",
        expiresInSeconds: 3600,
        expiresAt: new Date(Date.now() + 3600_000).toISOString(),
        customer: { id: "CUST-001", displayName: "Yassir Demo", roles: ["CUSTOMER"] },
      }),
    );
    vi.stubGlobal("fetch", fetchMock);
    const user = userEvent.setup();

    renderWithProviders(loginRoutes(), { route: "/login", authenticated: false });

    await user.type(screen.getByPlaceholderText("customer"), "customer");
    await user.type(screen.getByPlaceholderText("Votre mot de passe"), "secret-password");
    await user.click(screen.getByRole("button", { name: /se connecter/i }));

    expect(await screen.findByText("Tableau de bord test")).toBeInTheDocument();
    await waitFor(() => expect(readSession()?.token).toBe("issued-token"));
    expect(fetchMock).toHaveBeenCalledTimes(1);
    const [url, init] = fetchMock.mock.calls[0];
    expect(String(url)).toContain("/api/auth/login");
    expect(init.method).toBe("POST");
  });

  it("shows a clear error for invalid credentials", async () => {
    vi.stubGlobal(
      "fetch",
      vi.fn().mockResolvedValue(
        jsonResponse(
          { status: 401, code: "UNAUTHORIZED", message: "Invalid username or password." },
          401,
        ),
      ),
    );
    const user = userEvent.setup();
    renderWithProviders(loginRoutes(), { route: "/login", authenticated: false });

    await user.type(screen.getByPlaceholderText("customer"), "customer");
    await user.type(screen.getByPlaceholderText("Votre mot de passe"), "bad");
    await user.click(screen.getByRole("button", { name: /se connecter/i }));

    expect(await screen.findByText("Invalid username or password.")).toBeInTheDocument();
  });
});
