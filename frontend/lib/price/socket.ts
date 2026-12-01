import { Client, ReconnectionTimeMode } from "@stomp/stompjs";
import { useSyncExternalStore } from "react";

import { api, type PriceUpdate } from "@/lib/api";
import { getAccessToken } from "@/lib/auth/session";

const TOPIC = "/topic/xauusd";
const TOKEN_EXPIRED = 4401;
/** A page change closes and opens the connection within moments, so closing waits a little. */
const CLOSE_AFTER_MS = 5_000;

export type PriceState = {
  connection: "connecting" | "open" | "lost" | "too-many";
  update: PriceUpdate | null;
  /** Counts up when prices may have been missed, so that candles are loaded again. */
  epoch: number;
};

const initial: PriceState = { connection: "connecting", update: null, epoch: 0 };
let state = initial;
let client: Client | null = null;
let closing: ReturnType<typeof setTimeout> | undefined;
let tokenRefused = false;
const listeners = new Set<() => void>();

function set(change: Partial<PriceState>) {
  state = { ...state, ...change };
  listeners.forEach((listener) => listener());
}

function receive(update: PriceUpdate) {
  const known = state.update;
  if (known?.time && update.time && update.time < known.time) return;
  const recovered = known?.status === "STALE" && update.status === "LIVE";
  set({ update, epoch: state.epoch + (recovered ? 1 : 0) });
}

function socketUrl(): string {
  if (process.env.NEXT_PUBLIC_WS_URL) return process.env.NEXT_PUBLIC_WS_URL;
  // In development the WebSocket goes straight to the backend. In production Traefik serves both.
  if (process.env.NODE_ENV === "development") return "ws://localhost:8080/ws";
  return `${window.location.protocol === "https:" ? "wss" : "ws"}://${window.location.host}/ws`;
}

function open() {
  const opened = new Client({
    brokerURL: socketUrl(),
    reconnectDelay: 1_000,
    maxReconnectDelay: 30_000,
    reconnectTimeMode: ReconnectionTimeMode.EXPONENTIAL,
    connectionTimeout: 10_000,
    heartbeatIncoming: 10_000,
    heartbeatOutgoing: 10_000,
    // A server that hangs never answers a closing handshake, so do not wait for one.
    discardWebsocketOnCommFailure: true,
    beforeConnect: async () => {
      if (tokenRefused || !getAccessToken()) {
        tokenRefused = false;
        await api.restoreSession();
      }
      opened.connectHeaders = { Authorization: `Bearer ${getAccessToken() ?? ""}` };
    },
    onConnect: () => {
      if (client !== opened) return;
      opened.subscribe(TOPIC, (message) => client === opened && receive(JSON.parse(message.body) as PriceUpdate));
      set({ connection: "open", epoch: state.epoch + 1 });
      // Messages only come when something changes, so the current price has to be read once.
      api.latestPrice().then(
        (update) => client === opened && receive(update),
        () => undefined,
      );
    },
    onStompError: (frame) => {
      if (client !== opened) return;
      if (frame.headers.message === "UNAUTHORIZED") tokenRefused = true;
      if (frame.headers.message === "TOO_MANY_CONNECTIONS") {
        set({ connection: "too-many" });
        void opened.deactivate();
      }
    },
    onWebSocketClose: (event: CloseEvent) => {
      if (client !== opened) return;
      if (event.code === TOKEN_EXPIRED) tokenRefused = true;
      if (state.connection !== "too-many") set({ connection: "lost" });
    },
  });
  client = opened;
  opened.activate();
}

function close() {
  const closed = client;
  client = null;
  state = { ...initial, epoch: state.epoch };
  // Without force it would first wait for an answer, and nothing is left to wait for.
  void closed?.deactivate({ force: true });
}

// The browser may keep a page that was left in memory, with its connection. It would count as an open tab.
function onPageHide() {
  close();
}

function onPageShow(event: PageTransitionEvent) {
  if (event.persisted && listeners.size > 0 && !client) {
    open();
    set({ connection: "connecting" });
  }
}

/** Connects again after it was refused because of too many open tabs. */
export function retryPrices() {
  close();
  open();
  set({ connection: "connecting" });
}

function subscribe(listener: () => void) {
  listeners.add(listener);
  clearTimeout(closing);
  window.addEventListener("pagehide", onPageHide);
  window.addEventListener("pageshow", onPageShow);
  if (!client) open();
  return () => {
    listeners.delete(listener);
    if (listeners.size === 0) closing = setTimeout(close, CLOSE_AFTER_MS);
  };
}

/** The live price. All components share one connection, which is open only while one of them is shown. */
export function usePrices(): PriceState {
  return useSyncExternalStore(
    subscribe,
    () => state,
    () => initial,
  );
}
