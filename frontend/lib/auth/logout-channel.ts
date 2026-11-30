const NAME = "gold-tracker-logout";

/** Tells the other tabs that this browser logged out. */
export function announceLogout() {
  const channel = new BroadcastChannel(NAME);
  channel.postMessage("logout");
  channel.close();
}

export function onLogout(listener: () => void) {
  const channel = new BroadcastChannel(NAME);
  channel.onmessage = listener;
  return () => channel.close();
}
