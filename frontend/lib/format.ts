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
