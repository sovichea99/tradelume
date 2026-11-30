/** Made-up prices for the landing page animation. Never use them for real data. */
export type Candle = { open: number; high: number; low: number; close: number };

export type Random = () => number;

/** Deterministic, so that the first frame is the same on every visit. */
export function createRandom(seed: number): Random {
  let state = seed;
  return () => {
    state = (state + 0x6d2b79f5) | 0;
    let t = Math.imul(state ^ (state >>> 15), 1 | state);
    t = (t + Math.imul(t ^ (t >>> 7), 61 | t)) ^ t;
    return ((t ^ (t >>> 14)) >>> 0) / 4294967296;
  };
}

const ANCHOR = 2650;

export function openCandle(price: number): Candle {
  return { open: price, high: price, low: price, close: price };
}

/** Random walk with a slight pull towards the anchor price. */
export function tick(candle: Candle, random: Random): Candle {
  const close = candle.close + (random() - 0.5) * 0.95 + (ANCHOR - candle.close) * 0.004;
  return { ...candle, close, high: Math.max(candle.high, close), low: Math.min(candle.low, close) };
}

export function createHistory(count: number, random: Random): Candle[] {
  const candles: Candle[] = [];
  let price = ANCHOR - 2;
  for (let i = 0; i < count; i++) {
    let candle = openCandle(price);
    for (let j = 0; j < 22; j++) candle = tick(candle, random);
    candles.push(candle);
    price = candle.close;
  }
  return candles;
}
