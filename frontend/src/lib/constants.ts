export const API_BASE_URL =
  process.env.NEXT_PUBLIC_API_BASE_URL?.replace(/\/$/, "") ?? "http://localhost:8080";

export const TENANT_SUBDOMAIN =
  process.env.NEXT_PUBLIC_TENANT_SUBDOMAIN ?? "stxaviers";

export const EXAM_BASE_URL =
  process.env.NEXT_PUBLIC_EXAM_BASE_URL?.replace(/\/$/, "") ?? "http://localhost:3000";

export const TENANT_STORAGE_KEY = "cb_tenant_subdomain";
export const ADMIN_TOKEN_KEY = "cb_admin_access_token";
export const CANDIDATE_SESSION_PREFIX = "cb_candidate_session:";
export const INVITE_LAST_PREFIX = "cb_invite_last:";

export const REFRESH_COOKIE_PATH = "/api/v1/auth";
