import { describe, expect, it, vi } from "vitest";
import { apiFetch, ApiError, readSession, writeSession } from "../api/client";

function session() {
  return {
    token: "caller-token",
    tokenType: "Bearer",
    expiresAt: new Date(Date.now() + 3600_000).toISOString(),
    customer: { id: "CUST-001", displayName: "Demo", roles: ["CUSTOMER"] },
  };
}

describe("api client", () => {
  it("attaches the bearer token from the session", async () => {
    writeSession(session());
    const fetchMock = vi.fn().mockResolvedValue(
      new Response(JSON.stringify([{ id: "b1" }]), {
        status: 200,
        headers: { "Content-Type": "application/json" },
      }),
    );
    vi.stubGlobal("fetch", fetchMock);

    const result = await apiFetch<Array<{ id: string }>>("/beneficiaries");

    expect(result).toEqual([{ id: "b1" }]);
    const [, init] = fetchMock.mock.calls[0];
    expect((init.headers as Headers).get("Authorization")).toBe("Bearer caller-token");
  });

  it("maps structured errors to ApiError", async () => {
    writeSession(session());
    vi.stubGlobal(
      "fetch",
      vi.fn().mockResolvedValue(
        new Response(
          JSON.stringify({
            status: 404,
            code: "TRANSFER_NOT_FOUND",
            message: "Transfer not found.",
            correlationId: "corr-1",
          }),
          { status: 404, headers: { "Content-Type": "application/json" } },
        ),
      ),
    );

    await expect(apiFetch("/transfers/missing")).rejects.toMatchObject({
      status: 404,
      code: "TRANSFER_NOT_FOUND",
      correlationId: "corr-1",
    });
  });

  it("clears the session and emits an event on 401", async () => {
    writeSession(session());
    const listener = vi.fn();
    window.addEventListener("auth:unauthorized", listener);
    vi.stubGlobal(
      "fetch",
      vi.fn().mockResolvedValue(new Response(JSON.stringify({ code: "UNAUTHORIZED" }), { status: 401 })),
    );

    await expect(apiFetch("/beneficiaries")).rejects.toBeInstanceOf(ApiError);

    expect(readSession()).toBeNull();
    expect(listener).toHaveBeenCalled();
    window.removeEventListener("auth:unauthorized", listener);
  });
});
