import type { ReactElement } from "react";
import { render } from "@testing-library/react";
import { QueryClient, QueryClientProvider } from "@tanstack/react-query";
import { MemoryRouter } from "react-router-dom";
import { App as AntApp, ConfigProvider } from "antd";
import frFR from "antd/locale/fr_FR";
import { AuthProvider } from "../auth/AuthContext";

export const TEST_SESSION = {
  token: "test-token",
  tokenType: "Bearer",
  expiresAt: new Date(Date.now() + 60 * 60 * 1000).toISOString(),
  customer: {
    id: "CUST-001",
    displayName: "Yassir Demo",
    roles: ["CUSTOMER"],
  },
};

export function installSession(roles: string[] = ["CUSTOMER"]): void {
  window.sessionStorage.setItem(
    "banking-poc-session",
    JSON.stringify({
      ...TEST_SESSION,
      customer: { ...TEST_SESSION.customer, roles },
    }),
  );
}

export function renderWithProviders(
  ui: ReactElement,
  { route = "/", authenticated = true, roles = ["CUSTOMER"] }: {
    route?: string;
    authenticated?: boolean;
    roles?: string[];
  } = {},
) {
  if (authenticated) {
    installSession(roles);
  }
  const queryClient = new QueryClient({
    defaultOptions: {
      queries: { retry: false, staleTime: 0 },
      mutations: { retry: false },
    },
  });

  return render(
    <ConfigProvider locale={frFR}>
      <AntApp>
        <QueryClientProvider client={queryClient}>
          <MemoryRouter initialEntries={[route]}>
            <AuthProvider>{ui}</AuthProvider>
          </MemoryRouter>
        </QueryClientProvider>
      </AntApp>
    </ConfigProvider>,
  );
}

export function jsonResponse(body: unknown, status = 200): Response {
  return new Response(JSON.stringify(body), {
    status,
    headers: { "Content-Type": "application/json" },
  });
}

export function errorResponse(status: number, code: string, message: string): Response {
  return jsonResponse({ status, code, message, details: {} }, status);
}
