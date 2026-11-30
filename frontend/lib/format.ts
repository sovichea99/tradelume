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
