/** Adds thousands separators to a decimal string. Works on the text, so no digit is ever lost. */
export function formatMoney(value: string): string {
  const [whole, fraction] = value.split(".");
  const grouped = whole.replace(/\B(?=(\d{3})+(?!\d))/g, ",");
  return fraction === undefined ? grouped : `${grouped}.${fraction}`;
}

/** Moves the decimal point of a cent amount: "5000.00" cents is "50.00" dollars. Keeps every digit that matters. */
export function centsToDollars(cents: string): string {
  const sign = cents.startsWith("-") ? "-" : "";
  const [whole, fraction = ""] = cents.replace("-", "").split(".");
  const digits = whole.padStart(3, "0");
  const decimals = (digits.slice(-2) + fraction).replace(/0+$/, "").padEnd(2, "0");
  return `${sign}${digits.slice(0, -2)}.${decimals}`;
}

/** Rounds half up to two decimals, for display. Works on the text, so it is exact. */
export function roundToCents(value: string): string {
  const negative = value.startsWith("-");
  const [whole, fraction = ""] = value.replace("-", "").split(".");
  let digits = BigInt(whole + fraction.slice(0, 2).padEnd(2, "0"));
  if (fraction.length > 2 && fraction[2] >= "5") digits += BigInt(1);
  const text = digits.toString().padStart(3, "0");
  return `${negative && digits > BigInt(0) ? "-" : ""}${text.slice(0, -2)}.${text.slice(-2)}`;
}

/** Always shows the sign of a profit or loss, so that color is never the only signal. */
export function formatPnl(value: string): string {
  const rounded = roundToCents(value);
  const sign = rounded.startsWith("-") || rounded === "0.00" ? "" : "+";
  return sign + formatMoney(rounded);
}

/** A short profit or loss for small spaces, always with its sign. For display only: it is not exact. */
export function formatCompactPnl(value: string): string {
  const full = formatPnl(value);
  const number = Math.abs(Number(value));
  if (full === "0.00") return "0";
  const sign = full[0];
  if (number < 10) return sign + number.toFixed(2);
  if (number < 9_999.5) return sign + Math.round(number).toString();
  if (number < 999_950) return `${sign}${(number / 1_000).toFixed(number < 99_950 ? 1 : 0)}k`;
  if (number < 999_950_000) return `${sign}${(number / 1_000_000).toFixed(1)}M`;
  return `${sign}${(number / 1_000_000_000).toFixed(1)}B`;
}
