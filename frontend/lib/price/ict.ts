import type { Bar } from "@/lib/price/bars";

// Patterns on closed candles only. What was found once is never moved or taken back. Not tested for profit.

export const ICT = [
  { id: "sessions", name: "Sessions", text: "Asia, London, New York, Silver Bullet" },
  { id: "levels", name: "Levels and sweeps", text: "Previous day and Asian high and low" },
  { id: "fvg", name: "Fair value gaps", text: "Open ones, the newest 8" },
  { id: "mss", name: "Market structure shift", text: "Close beyond the last swing" },
  { id: "setup", name: "ICT entry", text: "Entry, stop and target of a setup" },
] as const;

export type IctId = (typeof ICT)[number]["id"];

export function parseIct(stored: unknown): IctId[] {
  return Array.isArray(stored) ? ICT.map(({ id }) => id).filter((id) => stored.includes(id)) : [];
}

export type Session = { name: "Asia" | "London" | "New York" | "Silver Bullet"; from: number; to: number };
export type Level = { name: "PDH" | "PDL" | "Asia H" | "Asia L" | "swing H" | "swing L"; high: boolean; price: number; from: number; until: number };
export type Sweep = { level: Level; bull: boolean; /** The furthest price beyond the level. */ extreme: number; at: number; index: number; start: number };
export type Gap = { bull: boolean; top: number; bottom: number; /** The candle in the middle. */ from: number; at: number; index: number; filledAt: number | null };
export type Shift = { bull: boolean; price: number; from: number; at: number; index: number };
/** Not at the entry yet; in between; or how it ended. Missed: the target came first. Expired: no entry in time. */
export type State = "waiting" | "entered" | "target" | "stopped" | "missed" | "expired" | "cancelled";
export type Setup = {
  bull: boolean;
  sweep: Sweep;
  /** The furthest price from the sweep to the shift. */
  extreme: number;
  shift: Shift;
  gap: Gap;
  /** When all three were there. */
  at: number;
  session: Session["name"] | null;
  /** The direction on 4h when the setup was complete, true for up. */
  trend: boolean | null;
  /** By fixed rules: the near edge of the gap, a little beyond the sweep, and three times the risk. Without spread. */
  entry: number;
  stop: number;
  target: number;
  state: State;
  /** When it was decided, or null as long as it is open. */
  endedAt: number | null;
};
export const STATE_NAMES: Record<State, string> = { waiting: "Waiting", entered: "Entered", target: "Target", stopped: "Stopped", missed: "Missed", expired: "Expired", cancelled: "Cancelled" };

/** After a sweep: a setup forms if a candle closes beyond `price`, as long as the sweep's extreme holds until `until`. */
export type Watch = { bull: boolean; sweep: Sweep; price: number; extreme: number; until: number };

export type Analysis = { sessions: Session[]; levels: Level[]; sweeps: Sweep[]; gaps: Gap[]; shifts: Shift[]; setups: Setup[]; /** The end of the newest closed candle. */ until: number; /** A sweep that may still become a setup. */ watch: Watch | null; /** The direction on 4h now, true for up. */ trend: boolean | null };

export const NOTHING: Analysis = { sessions: [], levels: [], sweeps: [], gaps: [], shifts: [], setups: [], until: 0, trend: null, watch: null };

const HOUR = 3_600;
const QUARTER = 900;
const CLOSE_BACK_WITHIN = 3;
const SWING = 2;
const SHIFT_WITHIN = 24;
// A swing that counts as a level is the furthest of this many candles on both sides, so it is known that much later.
const LEVEL_SWING = 10;
const LEVEL_LASTS = 100;
const MIN_GAP = 0.25;
const STOP_ROOM = 0.1;
// Three times the risk did best in the history test (2024 to 2026), more than two times or closing early.
const REWARD = 3;
const ENTER_WITHIN = 24;
const FOUR_HOURS = 4 * HOUR;

// ---- New York time ----

const formatter = new Intl.DateTimeFormat("en-US", { timeZone: "America/New_York", hourCycle: "h23", year: "numeric", month: "2-digit", day: "2-digit", hour: "2-digit", minute: "2-digit", second: "2-digit" });
const offsets = new Map<number, number>();

/** Seconds to add to UTC. The clock only changes at a full hour. */
function offsetAt(time: number): number {
  const hour = Math.floor(time / HOUR);
  let offset = offsets.get(hour);
  if (offset === undefined) {
    const part = Object.fromEntries(formatter.formatToParts(new Date(hour * HOUR * 1000)).map(({ type, value }) => [type, Number(value)]));
    offset = Date.UTC(part.year, part.month - 1, part.day, part.hour, part.minute, part.second) / 1000 - hour * HOUR;
    offsets.set(hour, offset);
  }
  return offset;
}

/** Hours since midnight in New York. */
export function newYorkHour(time: number): number {
  return (((time + offsetAt(time)) % 86_400) + 86_400) % 86_400 / HOUR;
}

/** The trading day starts at 17:00 in New York. */
function tradingDay(time: number): number {
  return Math.floor((time + offsetAt(time) + 7 * HOUR) / 86_400);
}

const WINDOWS: { name: Session["name"]; from: number; to: number }[] = [
  { name: "Asia", from: 20, to: 24 },
  { name: "London", from: 2, to: 5 },
  { name: "New York", from: 7, to: 10 },
  { name: "Silver Bullet", from: 10, to: 11 },
];

function sessionAt(time: number): Session["name"] | null {
  const hour = newYorkHour(time);
  return WINDOWS.find(({ from, to }) => hour >= from && hour < to)?.name ?? null;
}

export function sessionsOf(bars: Bar[], seconds: number): Session[] {
  const found: Session[] = [];
  for (const { time } of bars) {
    const name = sessionAt(time);
    if (!name) continue;
    const last = found.at(-1);
    // The same session goes on, unless a day lies in between.
    if (last?.name === name && time - last.to < HOUR) last.to = time + seconds;
    else found.push({ name, from: time, to: time + seconds });
  }
  return found;
}

// ---- Levels ----

/** From candles of 15 minutes. A level counts from the moment it can be known. */
export function levelsOf(bars: Bar[]): Level[] {
  const days = new Map<number, Bar[]>();
  for (const bar of bars) {
    const day = tradingDay(bar.time);
    const list = days.get(day);
    if (list) list.push(bar);
    else days.set(day, [bar]);
  }
  const levels: Level[] = [];
  const all = [...days.values()];
  all.forEach((day, index) => {
    const start = day[0].time;
    const end = all[index + 1]?.[0].time ?? Infinity;
    // The first day may be incomplete.
    if (index > 1) levels.push(...pair("PDH", "PDL", all[index - 1], start, end));
    const asia = day.filter(({ time }) => sessionAt(time) === "Asia");
    const after = day.find(({ time }) => asia.length > 0 && time > asia.at(-1)!.time);
    if (index > 0 && after) levels.push(...pair("Asia H", "Asia L", asia, after.time, end));
  });
  return levels;
}

function pair(high: Level["name"], low: Level["name"], bars: Bar[], from: number, until: number): Level[] {
  return [
    { name: high, high: true, price: Math.max(...bars.map((bar) => bar.high)), from, until },
    { name: low, high: false, price: Math.min(...bars.map((bar) => bar.low)), from, until },
  ];
}

/** Weaker than the levels of a day or a session. */
export function isSwing({ name }: Level): boolean {
  return name === "swing H" || name === "swing L";
}

function swingLevelsOf(bars: Bar[], seconds: number): Level[] {
  const levels: Level[] = [];
  for (let index = LEVEL_SWING; index + LEVEL_SWING < bars.length; index++) {
    const { high, low } = bars[index];
    const around = [...bars.slice(index - LEVEL_SWING, index), ...bars.slice(index + 1, index + LEVEL_SWING + 1)];
    const from = bars[index + LEVEL_SWING].time + seconds;
    const until = from + LEVEL_LASTS * seconds;
    if (around.every((bar) => bar.high < high)) levels.push({ name: "swing H", high: true, price: high, from, until });
    if (around.every((bar) => bar.low > low)) levels.push({ name: "swing L", high: false, price: low, from, until });
  }
  return levels;
}

/** The first time the price goes beyond a level and closes back within three candles. */
export function sweepsOf(bars: Bar[], levels: Level[]): Sweep[] {
  const sweeps: Sweep[] = [];
  for (const level of levels) {
    const first = bars.findIndex(({ time }) => time >= level.from);
    // Without the candles from its start, it may have been broken before.
    if (first < 0 || (first === 0 && bars[0].time > level.from)) continue;
    const start = bars.findIndex(({ time, high, low }, index) => index >= first && time < level.until && (level.high ? high > level.price : low < level.price));
    if (start < 0) continue;
    let extreme = level.price;
    for (let index = start; index < Math.min(start + CLOSE_BACK_WITHIN, bars.length); index++) {
      const { time, high, low, close } = bars[index];
      if (time >= level.until) break;
      extreme = level.high ? Math.max(extreme, high) : Math.min(extreme, low);
      if (level.high ? close < level.price : close > level.price) {
        sweeps.push({ level, bull: !level.high, extreme, at: time, index, start });
        break;
      }
    }
  }
  return sweeps.sort((a, b) => a.index - b.index);
}

// ---- Gaps and structure ----

/** The average true range of the 14 candles before. */
function ranges(bars: Bar[]): (number | null)[] {
  const all = bars.map(({ high, low }, index) => (index === 0 ? high - low : Math.max(high, bars[index - 1].close) - Math.min(low, bars[index - 1].close)));
  let sum = 0;
  return all.map((range, index) => {
    const average = index >= 14 ? sum / 14 : null;
    sum += range - (index >= 14 ? all[index - 14] : 0);
    return average;
  });
}

/** Three candles of which the first and the third don't meet. Tiny ones are left out. */
export function gapsOf(bars: Bar[]): Gap[] {
  const average = ranges(bars);
  const gaps: Gap[] = [];
  for (let index = 2; index < bars.length; index++) {
    const before = bars[index - 2];
    const after = bars[index];
    const typical = average[index - 1];
    if (typical === null) continue;
    const bull = after.low > before.high;
    if (!bull && after.high >= before.low) continue;
    const [bottom, top] = bull ? [before.high, after.low] : [after.high, before.low];
    if (top - bottom < MIN_GAP * typical) continue;
    const filled = bars.findIndex(({ low, high }, at) => at > index && (bull ? low <= bottom : high >= top));
    gaps.push({ bull, top, bottom, from: bars[index - 1].time, at: after.time, index, filledAt: filled < 0 ? null : bars[filled].time });
  }
  return gaps;
}

/** A close beyond the last swing against the direction so far. A swing is only known two candles later. */
export function shiftsOf(bars: Bar[]): Shift[] {
  const shifts: Shift[] = [];
  let high: Bar | null = null;
  let low: Bar | null = null;
  let up: boolean | null = null;
  for (let index = SWING * 2; index < bars.length; index++) {
    const at = index - SWING;
    const around = [bars[at - 2], bars[at - 1], bars[at + 1], bars[at + 2]];
    const { close, time } = bars[index];
    // Swings that were known before this candle closed come first; this candle may still complete one.
    const brokenHigh: Bar | null = high && close > high.high ? high : null;
    const brokenLow: Bar | null = low && close < low.low ? low : null;
    if (brokenHigh) {
      if (up === false) shifts.push({ bull: true, price: brokenHigh.high, from: brokenHigh.time, at: time, index });
      up = true;
      high = null;
    } else if (brokenLow) {
      if (up === true) shifts.push({ bull: false, price: brokenLow.low, from: brokenLow.time, at: time, index });
      up = false;
      low = null;
    }
    if (around.every((bar) => bar.high < bars[at].high)) high = bars[at];
    if (around.every((bar) => bar.low > bars[at].low)) low = bars[at];
  }
  return shifts;
}

// ---- Together ----

const FOCUS_SESSIONS = new Set<Session["name"] | null>(["London", "New York", "Silver Bullet"]);

/** Only the setups that agree with the 4h direction and form in London or New York, the one kind that held up in the test. */
export function focused(analysis: Analysis, now: number): Analysis {
  const setups = analysis.setups.filter(({ bull, trend, session }) => trend === bull && FOCUS_SESSIONS.has(session));
  const watch = analysis.watch && analysis.trend === analysis.watch.bull && FOCUS_SESSIONS.has(sessionAt(now)) ? analysis.watch : null;
  return { ...analysis, setups, watch };
}

/** The newest sweep that has no setup yet and may still get one. Only a hint: the setup needs the close. */
function watchOf(bars: Bar[], seconds: number, sweeps: Sweep[], setups: Setup[]): Watch | null {
  const last = bars.length - 1;
  for (let at = sweeps.length - 1; at >= 0; at--) {
    const sweep = sweeps[at];
    if (last - sweep.start > SHIFT_WITHIN) return null;
    if (setups.some((setup) => setup.sweep === sweep)) return null;
    const move = bars.slice(sweep.start);
    const extreme = sweep.bull ? Math.min(...move.map(({ low }) => low)) : Math.max(...move.map(({ high }) => high));
    // The swing it has to break: the nearest one against the move, known two candles after it.
    let price: number | null = null;
    for (let index = last - SWING; index >= SWING && price === null; index--) {
      const around = [bars[index - 2], bars[index - 1], bars[index + 1], bars[index + 2]];
      if (sweep.bull ? around.every((bar) => bar.high < bars[index].high) : around.every((bar) => bar.low > bars[index].low)) {
        price = sweep.bull ? bars[index].high : bars[index].low;
      }
    }
    if (price === null || (sweep.bull ? bars[last].close > price : bars[last].close < price)) continue;
    return { bull: sweep.bull, sweep, price, extreme, until: bars[sweep.start].time + (SHIFT_WITHIN + 1) * seconds };
  }
  return null;
}

/** Only open setups: one that is over is no entry, and showing it was mistaken for one. */
export function currentSetups({ setups }: Analysis): Setup[] {
  return setups.filter(({ endedAt }) => endedAt === null);
}

/** The direction of the last structure shift on 4h that was known at that moment. */
function trendAt(shifts: Shift[], moment: number): boolean | null {
  return shifts.findLast(({ at }) => at + FOUR_HOURS <= moment)?.bull ?? null;
}

/** Where one candle touches both the stop and the target, the stop counts: the candle does not tell which came first. */
function follow(bars: Bar[], index: number, bull: boolean, entry: number, stop: number, target: number, cancelAt: number): { state: State; endedAt: number | null } {
  let entered = false;
  for (let at = index + 1; at < bars.length; at++) {
    const { time, low, high } = bars[at];
    // A newer setup the other way replaces one that has not been entered.
    if (!entered && time >= cancelAt) return { state: "cancelled", endedAt: time };
    const enters = bull ? low <= entry : high >= entry;
    const wins = bull ? high >= target : low <= target;
    if (!entered && !enters) {
      if (wins) return { state: "missed", endedAt: time };
      if (at - index >= ENTER_WITHIN) return { state: "expired", endedAt: time };
      continue;
    }
    if (bull ? low <= stop : high >= stop) return { state: "stopped", endedAt: time };
    // In the candle of the entry, the target may have been touched before it.
    if (entered && wins) return { state: "target", endedAt: time };
    entered = true;
  }
  return { state: entered ? "entered" : "waiting", endedAt: null };
}

/** A sweep, then a shift the same way, with a gap that the move left. */
function setupsOf(bars: Bar[], seconds: number, trends: Shift[], sweeps: Sweep[], shifts: Shift[], gaps: Gap[]): Setup[] {
  const setups: (Setup & { index: number })[] = [];
  const average = ranges(bars);
  for (const shift of shifts) {
    const possible = sweeps.filter(
      (sweep) => sweep.bull === shift.bull && sweep.index <= shift.index && shift.index - sweep.start <= SHIFT_WITHIN && !setups.some((known) => known.sweep === sweep),
    );
    const sweep = possible.findLast(({ level }) => !isSwing(level)) ?? possible.at(-1);
    if (!sweep) continue;
    // The price may go a little further again before it turns.
    const move = bars.slice(sweep.start, shift.index + 1);
    const extreme = shift.bull ? Math.min(...move.map(({ low }) => low)) : Math.max(...move.map(({ high }) => high));
    // The first gap of the move that is still open. The last candle of it may be the one after the shift.
    const gap = gaps.find(
      ({ bull, index, filledAt }) => bull === shift.bull && index - 1 >= sweep.start && index <= shift.index + 1 && (filledAt === null || filledAt > shift.at),
    );
    if (!gap || setups.some((known) => known.gap === gap)) continue;
    const index = Math.max(shift.index, gap.index);
    const room = STOP_ROOM * (average[index] ?? 0);
    const entry = shift.bull ? gap.top : gap.bottom;
    const stop = shift.bull ? extreme - room : extreme + room;
    const target = entry + REWARD * (entry - stop);
    const end = bars[index];
    // The price has to come back to the entry, so it must not be there or beyond already.
    if (shift.bull ? end.close <= entry : end.close >= entry) continue;
    setups.push({ bull: shift.bull, sweep, extreme, shift, gap, at: end.time, session: sessionAt(end.time), trend: trendAt(trends, end.time + seconds), entry, stop, target, index, state: "waiting", endedAt: null });
  }
  // Known only once all setups are, because a newer one the other way cancels an older one.
  for (const setup of setups) {
    const newer = setups.find((other) => other.at > setup.at && other.bull !== setup.bull);
    Object.assign(setup, follow(bars, setup.index, setup.bull, setup.entry, setup.stop, setup.target, newer ? newer.at + seconds : Infinity));
  }
  return setups.map((setup) => {
    const { index, ...rest } = setup;
    void index;
    return rest;
  });
}

/** The loaded quarters may be a little old, and the shown candles are live. The newest quarter only tells what is over. */
function upToDate(quarters: Bar[], bars: Bar[], seconds: number): Bar[] {
  if (seconds > QUARTER || bars.length === 0) return quarters;
  // The first quarter may have begun before the first candle.
  const start = Math.ceil(bars[0].time / QUARTER) * QUARTER;
  const merged = quarters.filter(({ time }) => time < start);
  for (const bar of bars) {
    if (bar.time < start) continue;
    const time = Math.floor(bar.time / QUARTER) * QUARTER;
    const last = merged.at(-1);
    if (last?.time === time) merged[merged.length - 1] = { ...last, high: Math.max(last.high, bar.high), low: Math.min(last.low, bar.low), close: bar.close };
    else merged.push({ ...bar, time });
  }
  return merged;
}

/** `bars` and `quarters` (15 minutes) may end with a candle that is still open; patterns leave it out. */
export function analyze(bars: Bar[], seconds: number, quarters: Bar[], fourHours: Bar[], now: number): Analysis {
  const closed = bars.filter(({ time }) => time + seconds <= now);
  // Days and sessions need candles shorter than a session.
  const intraday = seconds <= HOUR;
  const levels = intraday ? levelsOf(upToDate(quarters, bars, seconds)) : [];
  const sweeps = sweepsOf(closed, intraday ? [...levels, ...swingLevelsOf(closed, seconds)] : []);
  const gaps = gapsOf(closed);
  const shifts = shiftsOf(closed);
  const trends = shiftsOf(fourHours.filter(({ time }) => time + FOUR_HOURS <= now));
  const setups = setupsOf(closed, seconds, trends, sweeps, shifts, gaps);
  return { sessions: intraday ? sessionsOf(bars, seconds) : [], levels, sweeps, gaps, shifts, setups, watch: currentSetups({ setups } as Analysis).length > 0 ? null : watchOf(closed, seconds, sweeps, setups), until: (closed.at(-1)?.time ?? -seconds) + seconds, trend: trendAt(trends, now) };
}
