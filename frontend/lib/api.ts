import { getAccessToken, getSession, setSession, updateSessionUser, type User } from "@/lib/auth/session";

const BASE = "/api/v1";
const LOCK = "tradelume-auth";

export type ErrorCode =
  | "VALIDATION_ERROR"
  | "MALFORMED_REQUEST"
  | "UNAUTHORIZED"
  | "PLAN_LIMIT_REACHED"
  | "REGISTRATION_CLOSED"
  | "NOT_FOUND"
  | "CONFLICT"
  | "RATE_LIMITED"
  | "INTERNAL_ERROR"
  /** Not from the API: the server could not be reached, or something other than the API answered. */
  | "UNREACHABLE";

export type FieldError = { field: string; message: string };

export class ApiError extends Error {
  constructor(
    readonly status: number,
    readonly code: ErrorCode,
    message: string,
    readonly fieldErrors: FieldError[] = [],
    /** Seconds to wait, for RATE_LIMITED. */
    readonly retryAfter: number | null = null,
  ) {
    super(message);
    this.name = "ApiError";
  }
}

type AuthResponse = { accessToken: string; expiresIn: number; user: User };
type Method = "GET" | "POST" | "PUT" | "DELETE";

export type RegisterInput = { email: string; password: string; displayName: string };
export type LoginInput = { email: string; password: string };

/** Every decimal is a string. Do not do accounting with it in the browser. */
export type Settings = {
  displayName: string;
  timezone: string;
  /** HH:mm */
  dayCutoff: string;
  dailyLossLimit: string | null;
  maxTradesPerDay: number | null;
};
export type Me = Settings & { id: string; email: string; plan: "FREE" | "PRO" };

export type AccountType = "PERSONAL" | "DEMO";
/** USC is US cents. Amounts of an account are in its own currency. */
export type Currency = "USD" | "USC";
export type CreateAccountInput = {
  type: AccountType;
  currency: Currency;
  name: string;
  broker: string | null;
  startBalance: string;
  leverage: number | null;
};
/** For a demo account, broker and startBalance must be null. */
export type UpdateAccountInput = { name: string; broker: string | null; startBalance: string | null };
export type Account = CreateAccountInput & { id: string; createdAt: string };

export type TradeSide = "BUY" | "SELL";
export type TradeStatus = "OPEN" | "CLOSED";
export type TradeFields = {
  side: TradeSide;
  lot: string;
  entryPrice: string;
  exitPrice: string | null;
  stopLoss: string | null;
  takeProfit: string | null;
  fees: string;
  openedAt: string;
  closedAt: string | null;
  notes: string | null;
  emotion: string | null;
  rating: number | null;
  tagIds: string[];
};
export type TagType = "SETUP" | "MISTAKE";
export type TagRef = { id: string; type: TagType; name: string };
export type Tag = TagRef & { tradeCount: number };
export type Trade = Omit<TradeFields, "tagIds"> & {
  tags: TagRef[];
  id: string;
  accountId: string;
  symbol: string;
  status: TradeStatus;
  /** In the currency of the account. */
  pnl: string | null;
  tradingDate: string | null;
  hasScreenshot: boolean;
  version: number;
  createdAt: string;
};
export type TradeFilter = { accountId?: string; status?: TradeStatus; side?: TradeSide; from?: string; to?: string; tagId?: string; page?: number; size?: number };
export type DaySummary = { date: string; pnl: string; tradeCount: number; wins: number; losses: number };
/** Amounts are in the currency of the account. */
export type MonthSummary = {
  accountId: string;
  currency: Currency;
  /** yyyy-MM */
  month: string;
  /** The current trading date of the user. */
  today: string;
  total: string;
  tradeCount: number;
  wins: number;
  losses: number;
  winningDays: number;
  losingDays: number;
  days: DaySummary[];
};
export type DayPnl = { date: string; pnl: string };
/** Amounts are in the currency of the account. What cannot be calculated is null. */
export type Overview = {
  accountId: string;
  currency: Currency;
  startBalance: string;
  endBalance: string;
  totalPnl: string;
  tradeCount: number;
  wins: number;
  losses: number;
  breakEven: number;
  winRate: string | null;
  profitFactor: string | null;
  avgWin: string | null;
  avgLoss: string | null;
  maxDrawdown: { amount: string; percent: string | null };
  bestDay: DayPnl | null;
  worstDay: DayPnl | null;
};
export type BreakdownBy = "session" | "weekday" | "hour" | "setup" | "mistake";
export type BreakdownGroup = {
  /** For tags the id of the tag, or null for trades without one. */
  key: string | null;
  name: string | null;
  tradeCount: number;
  wins: number;
  losses: number;
  breakEven: number;
  pnl: string;
  winRate: string | null;
  avgPnl: string;
};
export type Breakdown = { accountId: string; currency: Currency; by: BreakdownBy; groups: BreakdownGroup[] };
export type EquityPoint = { time: string; equity: string };
export type EquityCurve = { accountId: string; currency: Currency; startBalance: string; points: EquityPoint[] };
/** All in the unit of the balance: a balance in cents gives cent lots and amounts in cents. */
export type LotSizeInput = { accountBalance: string; riskPercent: string; entryPrice: string; stopLoss: string };
export type LotSizeWarning = "BELOW_MIN_LOT" | "ABOVE_MAX_LOT" | "HIGH_RISK";
export type LotSize = { lot: string; riskAmount: string; actualRisk: string; warnings: LotSizeWarning[] };
export type LimitLevel = "OK" | "NEAR" | "REACHED";
/** All personal accounts together, in dollars. */
export type RiskStatus = {
  today: string;
  nextDayAt: string;
  pnl: string;
  loss: string;
  dailyLossLimit: string | null;
  lossLevel: LimitLevel;
  tradesToday: number;
  maxTradesPerDay: number | null;
  tradesLevel: LimitLevel;
};
export type Page<T> = { items: T[]; page: number; size: number; total: number };
type Used = { used: number; limit: number | null };
export type Usage = { plan: "FREE" | "PRO"; tradesThisMonth: Used; personalAccounts: Used };

export type Timeframe = "1m" | "5m" | "15m" | "1h" | "4h" | "1d";
/** Bid prices. The time is the start of the candle. */
export type Candle = { time: string; open: string; high: string; low: string; close: string };
export type PriceUpdate = {
  symbol: string;
  bid: string | null;
  ask: string | null;
  time: string | null;
  status: "LIVE" | "STALE" | "CLOSED";
  simulated: boolean;
  /** The current 1 minute candle. */
  candle: Candle | null;
};

/** The only place that calls the backend. Add a typed function here for every endpoint. */
export const api = {
  register: (input: RegisterInput) => authenticate("/auth/register", input),
  login: (input: LoginInput) => authenticate("/auth/login", input),
  logout: () =>
    exclusive(async () => {
      await send<void>("POST", "/auth/logout");
      setSession({ status: "anonymous" });
    }),
  restoreSession,

  me: () => request<Me>("GET", "/me"),
  updateMe: async (input: Settings) => {
    const me = await request<Me>("PUT", "/me", input);
    updateSessionUser({ id: me.id, email: me.email, displayName: me.displayName });
    return me;
  },

  accounts: () => request<Account[]>("GET", "/accounts"),
  createAccount: (input: CreateAccountInput) => request<Account>("POST", "/accounts", input),
  updateAccount: (id: string, input: UpdateAccountInput) => request<Account>("PUT", `/accounts/${encodeURIComponent(id)}`, input),
  latestPrice: () => request<PriceUpdate>("GET", "/price/latest"),
  candles: (timeframe: Timeframe) => request<Candle[]>("GET", `/price/candles${toQuery({ tf: timeframe, limit: 1000 })}`),

  usage: () => request<Usage>("GET", "/me/usage"),
  archiveAccount: (id: string) => request<void>("DELETE", `/accounts/${encodeURIComponent(id)}`),

  tags: () => request<Tag[]>("GET", "/tags"),
  createTag: (type: TagType, name: string) => request<Tag>("POST", "/tags", { type, name }),
  renameTag: (id: string, name: string) => request<Tag>("PUT", `/tags/${encodeURIComponent(id)}`, { name }),
  deleteTag: (id: string) => request<void>("DELETE", `/tags/${encodeURIComponent(id)}`),

  trades: (filter: TradeFilter) => request<Page<Trade>>("GET", `/trades${toQuery(filter)}`),
  month: (accountId: string, month?: string) => request<MonthSummary>("GET", `/summary/daily${toQuery({ accountId, month })}`),
  overview: (accountId: string, from?: string) => request<Overview>("GET", `/analytics/overview${toQuery({ accountId, from })}`),
  breakdown: (accountId: string, by: BreakdownBy, from?: string) =>
    request<Breakdown>("GET", `/analytics/breakdown${toQuery({ accountId, by, from })}`),
  equityCurve: (accountId: string, from?: string) => request<EquityCurve>("GET", `/analytics/equity-curve${toQuery({ accountId, from })}`),
  riskStatus: () => request<RiskStatus>("GET", "/risk/status"),
  lotSize: (input: LotSizeInput) => request<LotSize>("POST", "/risk/lot-size", input),
  trade: (id: string) => request<Trade>("GET", `/trades/${encodeURIComponent(id)}`),
  createTrade: (accountId: string, input: TradeFields) => request<Trade>("POST", "/trades", { ...input, accountId }),
  updateTrade: (id: string, version: number, input: TradeFields) =>
    request<Trade>("PUT", `/trades/${encodeURIComponent(id)}`, { ...input, version }),
  screenshot: (id: string) => request<Blob>("GET", `/trades/${encodeURIComponent(id)}/screenshot`),
  uploadScreenshot: (id: string, file: File) => {
    const form = new FormData();
    form.set("file", file);
    return request<Trade>("POST", `/trades/${encodeURIComponent(id)}/screenshot`, form);
  },
  removeScreenshot: (id: string) => request<void>("DELETE", `/trades/${encodeURIComponent(id)}/screenshot`),
  deleteTrade: (id: string) => request<void>("DELETE", `/trades/${encodeURIComponent(id)}`),
};

function toQuery(values: Record<string, string | number | undefined>): string {
  const query = new URLSearchParams();
  for (const [name, value] of Object.entries(values)) {
    if (value !== undefined) query.set(name, String(value));
  }
  const text = query.toString();
  return text && `?${text}`;
}

/** Sends an authenticated request. An expired access token is replaced once. */
async function request<T>(method: Method, path: string, body?: unknown): Promise<T> {
  const token = getAccessToken();
  try {
    return await send<T>(method, path, body, token);
  } catch (error) {
    if (!(error instanceof ApiError) || error.status !== 401) throw error;
    // Another request may have replaced the token in the meantime.
    if (getAccessToken() === token) await restoreSession();
    const replaced = getAccessToken();
    if (!replaced) throw error;
    if (replaced === token) throw unreachable(0);
    return send<T>(method, path, body, replaced);
  }
}

let restoring: Promise<void> | null = null;

/** Gets a new access token with the refresh cookie. Never throws: the result is the session status. */
function restoreSession(): Promise<void> {
  restoring ??= exclusive(refresh).finally(() => {
    restoring = null;
  });
  return restoring;
}

async function refresh() {
  const before = getSession();
  try {
    const response = await send<AuthResponse>("POST", "/auth/refresh");
    if (before.status === "authenticated" && before.user.id !== response.user.id) {
      // Someone else logged in from another tab. Drop everything loaded for the previous user.
      window.location.reload();
      return;
    }
    setSession({ status: "authenticated", user: response.user }, response.accessToken);
  } catch (error) {
    if (error instanceof ApiError && error.status === 401) setSession({ status: "anonymous" });
    // A short outage must not close the page of someone who is logged in.
    else if (before.status !== "authenticated") setSession({ status: "unavailable" });
  }
}

function authenticate(path: string, input: RegisterInput | LoginInput) {
  return exclusive(async () => {
    const response = await send<AuthResponse>("POST", path, input);
    setSession({ status: "authenticated", user: response.user }, response.accessToken);
  });
}

/**
 * Runs one auth request at a time across all tabs. A refresh token works once, and using it twice ends
 * the session, so two tabs must not send the same cookie.
 */
function exclusive<T>(task: () => Promise<T>): Promise<T> {
  // Web Locks need HTTPS or localhost.
  if (!navigator.locks) return task();
  return navigator.locks.request(LOCK, task) as Promise<T>;
}

async function send<T>(method: Method, path: string, body?: unknown, token?: string | null): Promise<T> {
  const headers = new Headers({ Accept: "application/json, image/*" });
  // The browser sets the type of a form itself, because it contains a generated boundary.
  const isForm = body instanceof FormData;
  if (body !== undefined && !isForm) headers.set("Content-Type", "application/json");
  if (token) headers.set("Authorization", `Bearer ${token}`);

  let response: Response;
  try {
    response = await fetch(BASE + path, {
      method,
      headers,
      body: isForm ? body : body === undefined ? undefined : JSON.stringify(body),
      credentials: "same-origin",
      cache: "no-store",
    });
  } catch {
    throw unreachable(0);
  }
  if (response.status === 204) return undefined as T;

  if (response.ok && response.headers.get("Content-Type")?.startsWith("image/")) return (await response.blob()) as T;

  const payload: unknown = await response.json().catch(() => null);
  if (response.ok && payload !== null) return payload as T;
  throw toError(response, payload);
}

function toError(response: Response, payload: unknown): ApiError {
  const problem = payload as { code?: ErrorCode; title?: string; detail?: string; errors?: FieldError[] } | null;
  if (!problem?.code) return unreachable(response.status);
  const retryAfter = Number(response.headers.get("Retry-After"));
  return new ApiError(
    response.status,
    problem.code,
    problem.detail ?? problem.title ?? "The request failed.",
    problem.errors,
    retryAfter > 0 ? retryAfter : null,
  );
}

function unreachable(status: number) {
  return new ApiError(status, "UNREACHABLE", "The server can't be reached. Check your connection and try again.");
}
