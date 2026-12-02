import { useEffect, useRef } from "react";

import { currentSetups, type Analysis } from "@/lib/price/ict";

/** A sound and a notification for each setup that newly waits for its entry. What is already there when the chart opens stays quiet. */
export function useSetupAlerts(analysis: Analysis, on: boolean, timeframe: string) {
  const seen = useRef<{ timeframe: string; keys: Set<string> } | null>(null);
  useEffect(() => {
    if (analysis.until === 0) return;
    const waiting = currentSetups(analysis).filter(({ state }) => state === "waiting");
    const keys = waiting.map((setup) => `${setup.at} ${setup.bull}`);
    // A new timeframe starts quiet as well.
    if (!seen.current || seen.current.timeframe !== timeframe) {
      seen.current = { timeframe, keys: new Set(keys) };
      return;
    }
    const known = seen.current.keys;
    const fresh = waiting.filter((_, index) => !known.has(keys[index]));
    keys.forEach((key) => known.add(key));
    if (!on || fresh.length === 0) return;
    beep();
    for (const setup of fresh) {
      const title = `${setup.bull ? "Buy" : "Sell"} setup on XAU/USD ${timeframe}`;
      const body = `Entry ${setup.entry.toFixed(2)} · Stop ${setup.stop.toFixed(2)} · Target ${setup.target.toFixed(2)}. Check it before you enter.`;
      if (typeof Notification !== "undefined" && Notification.permission === "granted") new Notification(title, { body, tag: `setup ${setup.at}` });
    }
  }, [analysis, on, timeframe]);
}

/** Asks once. Without permission there is still the sound. */
export async function allowNotifications(): Promise<void> {
  if (typeof Notification !== "undefined" && Notification.permission === "default") await Notification.requestPermission();
}

/** Two short tones, made here, so that no sound file is needed. */
export function beep() {
  try {
    const audio = new AudioContext();
    [0, 0.18].forEach((delay, index) => {
      const tone = audio.createOscillator();
      const volume = audio.createGain();
      tone.frequency.value = index === 0 ? 880 : 1175;
      volume.gain.setValueAtTime(0.0001, audio.currentTime + delay);
      volume.gain.exponentialRampToValueAtTime(0.2, audio.currentTime + delay + 0.02);
      volume.gain.exponentialRampToValueAtTime(0.0001, audio.currentTime + delay + 0.16);
      tone.connect(volume).connect(audio.destination);
      tone.start(audio.currentTime + delay);
      tone.stop(audio.currentTime + delay + 0.17);
    });
    setTimeout(() => void audio.close(), 600);
  } catch {
    // No sound possible.
  }
}
