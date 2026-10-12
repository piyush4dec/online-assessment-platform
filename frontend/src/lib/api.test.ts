import { afterEach, beforeEach, describe, expect, it, vi } from "vitest";
import { ApiError, api } from "./api";

function jsonResponse(body: unknown, status = 200): Response {
  return new Response(JSON.stringify(body), {
    status,
    headers: { "content-type": "application/json" },
  });
}

describe("api client", () => {
  beforeEach(() => {
    window.localStorage.clear();
    window.localStorage.setItem("cb_tenant_subdomain", "stxaviers");
  });

  afterEach(() => {
    vi.restoreAllMocks();
  });

  it("parses a successful JSON response", async () => {
    vi.stubGlobal("fetch", vi.fn().mockResolvedValue(jsonResponse({ ok: true })));
    const result = await api.request<{ ok: boolean }>("/api/v1/ping");
    expect(result).toEqual({ ok: true });
  });

  it("sends the tenant header and bearer token", async () => {
    const fetchMock = vi.fn().mockResolvedValue(jsonResponse({ status: "IN_PROGRESS" }));
    vi.stubGlobal("fetch", fetchMock);

    await api.sessionStatus("session-1", "jwt-token");

    const [url, init] = fetchMock.mock.calls[0] as [string, RequestInit];
    expect(url).toBe("http://localhost:8080/api/v1/sessions/session-1/status");
    const headers = init.headers as Record<string, string>;
    expect(headers["X-Tenant-Subdomain"]).toBe("stxaviers");
    expect(headers.Authorization).toBe("Bearer jwt-token");
  });

  it("throws ApiError with the backend error envelope", async () => {
    vi.stubGlobal(
      "fetch",
      vi.fn().mockImplementation(() =>
        Promise.resolve(
          jsonResponse({ error: { code: "EMAIL_MISMATCH", message: "nope", traceId: "t-1" } }, 400),
        ),
      ),
    );

    await expect(api.verifySession("tok", "a@b.com", "exam-1")).rejects.toBeInstanceOf(ApiError);
    await expect(api.verifySession("tok", "a@b.com", "exam-1")).rejects.toMatchObject({
      code: "EMAIL_MISMATCH",
      message: "nope",
      traceId: "t-1",
      status: 400,
    });
  });

  it("returns undefined for 204 responses", async () => {
    vi.stubGlobal("fetch", vi.fn().mockResolvedValue(new Response(null, { status: 204 })));
    await expect(api.autoSubmit("session-1", "jwt-token")).resolves.toBeUndefined();
  });
});
