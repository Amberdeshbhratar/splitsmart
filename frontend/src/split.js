/**
 * Works out what each person owes while the form is being filled in. The server does the real calculation
 * (ExpenseService.calculateAmounts); this must follow the same rules: round down, then the first person takes what is left.
 * Amounts are whole paise in BigInt, so there are no rounding surprises.
 */
const toHundredths = value => {
  const match = /^(-?)(\d*)(?:\.(\d{0,2}))?$/.exec(String(value ?? '').trim());
  if (!match || (!match[2] && !match[3])) return null;
  const size = BigInt((match[2] || '0') + (match[3] || '').padEnd(2, '0'));
  return match[1] ? -size : size;
};
const sum = list => list.reduce((a, b) => a + b, 0n);
const rupees = paise => Number(paise) / 100;

/** Returns { amounts } in rupees, in the order of `inputs`, or { problem, off } when the split can't be saved yet. */
export function previewSplit(type, amount, inputs) {
  const total = toHundredths(amount), n = BigInt(inputs.length);
  if (total === null || total <= 0n) return { problem: 'Enter the amount to see the split.' };
  if (!inputs.length) return { problem: 'Choose at least one person to split with.' };
  let shares;
  if (type === 'EQUAL') shares = inputs.map(() => total / n);
  else {
    const values = inputs.map(v => v === '' || v == null ? 0n : toHundredths(v));
    if (values.includes(null)) return { problem: 'Use numbers with at most 2 decimal places.' };
    if (type === 'EXACT') {
      if (values.some(v => v < 0n)) return { problem: 'Amounts can’t be negative.' };
      const off = total - sum(values);
      if (off !== 0n) return { problem: off > 0n ? 'left to assign' : 'too much assigned', off: rupees(off > 0n ? off : -off) };
      shares = values;
    } else if (type === 'SHARES') {
      if (values.some(v => v <= 0n)) return { problem: 'Give everyone selected at least some share.' };
      const units = sum(values);
      shares = values.map(v => total * v / units);
    } else {
      const base = (total - sum(values)) / n;
      shares = values.map(v => base + v);
      if (shares.some(v => v < 0n)) return { problem: 'An adjustment makes someone’s share negative.' };
    }
  }
  shares[0] += total - sum(shares);
  return { amounts: shares.map(rupees) };
}
