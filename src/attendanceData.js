export const STATUS_OPTIONS = [
  { code: 'P', label: 'Present', short: 'P', color: '#052e16', textColor: '#4ade80', border: '#16a34a', defaults: { sick: '', comp: '', paid: '' } },
  { code: 'OD', label: 'On Duty', short: 'OD', color: '#052e16', textColor: '#4ade80', border: '#16a34a', defaults: { sick: '', comp: '', paid: '' } },
  { code: 'WOH', label: 'Worked on Holiday', short: 'WOH', color: '#022c22', textColor: '#10b981', border: '#047857', defaults: { sick: '', comp: 1.0, paid: '' } },
  { code: 'CO', label: 'Compensation Off', short: 'CO', color: '#431407', textColor: '#fb923c', border: '#c2410c', defaults: { sick: '', comp: -1.0, paid: '' } },
  { code: 'W-OFF', label: 'Week Off', short: 'W-OFF', color: '#1e293b', textColor: '#94a3b8', border: '#475569', defaults: { sick: '', comp: '', paid: '' } },
  { code: 'PH', label: 'Public Holiday', short: 'PH', color: '#172554', textColor: '#60a5fa', border: '#2563eb', defaults: { sick: '', comp: '', paid: '' } },
  { code: 'SL', label: 'Sick Leave', short: 'SL', color: '#431407', textColor: '#fb923c', border: '#c2410c', defaults: { sick: -1.0, comp: '', paid: '' } },
  { code: 'PL', label: 'Paid Leave', short: 'PL', color: '#431407', textColor: '#fb923c', border: '#c2410c', defaults: { sick: '', comp: '', paid: -1.0 } },
  { code: 'A', label: 'Absent / Unpaid', short: 'A', color: '#450a0a', textColor: '#f87171', border: '#dc2626', defaults: { sick: '', comp: '', paid: '' } },
];

export const STATUS_MAP = Object.fromEntries(STATUS_OPTIONS.map((s) => [s.code, s]));

const STORAGE_KEY = 'attendance_tracker_v1';

export const DEFAULT_STATE = {
  entries: {},
  openingBalances: {
    sick: 0,
    comp: 0,
    paid: 0,
  },
};

export function loadState() {
  try {
    const raw = localStorage.getItem(STORAGE_KEY);
    if (!raw) return DEFAULT_STATE;
    const parsed = JSON.parse(raw);
    return {
      entries: parsed.entries || {},
      openingBalances: {
        sick: Number(parsed.openingBalances?.sick) || 0,
        comp: Number(parsed.openingBalances?.comp) || 0,
        paid: Number(parsed.openingBalances?.paid) || 0,
      },
    };
  } catch {
    return DEFAULT_STATE;
  }
}

export function saveState(state) {
  try {
    localStorage.setItem(STORAGE_KEY, JSON.stringify(state));
  } catch (err) {
    console.error('Failed to save attendance state:', err);
  }
}

const MONTH_NAMES_SHORT = ['Jan', 'Feb', 'Mar', 'Apr', 'May', 'Jun', 'Jul', 'Aug', 'Sep', 'Oct', 'Nov', 'Dec'];
export const MONTH_NAMES_FULL = [
  'January', 'February', 'March', 'April', 'May', 'June',
  'July', 'August', 'September', 'October', 'November', 'December',
];
const DAY_NAMES = ['Sunday', 'Monday', 'Tuesday', 'Wednesday', 'Thursday', 'Friday', 'Saturday'];

export function toDateKey(year, monthIndex, day) {
  const m = String(monthIndex + 1).padStart(2, '0');
  const d = String(day).padStart(2, '0');
  return `${year}-${m}-${d}`;
}

export function formatDisplayDate(dateKey) {
  const [y, m, d] = dateKey.split('-').map(Number);
  if (!y || !m || !d) return dateKey;
  const date = new Date(y, m - 1, d);
  const dd = String(d).padStart(2, '0');
  const mon = MONTH_NAMES_SHORT[m - 1];
  const yy = String(y).slice(-2);
  const dayShort = DAY_NAMES[date.getDay()].slice(0, 3);
  return `${dd}-${mon}-${yy} [${dayShort}]`;
}

export function isFixedWeekOff(year, monthIndex, day) {
  const dow = new Date(year, monthIndex, day).getDay();
  if (dow === 0) return true; // All Sundays
  if (dow === 6) {
    const weekOfMonth = Math.ceil(day / 7);
    return weekOfMonth === 1 || weekOfMonth === 3; // 1st and 3rd Saturdays
  }
  return false;
}

export function isFixedWeekOffDate(dateKey) {
  const [y, m, d] = (dateKey || '').split('-').map(Number);
  if (!y || !m || !d) return false;
  return isFixedWeekOff(y, m - 1, d);
}

export function getAutoCompOffPatch(dateKey, statusCode, currentEntry = {}) {
  if (statusCode !== 'WOH') return null;

  const isWeekOff = isFixedWeekOffDate(dateKey);
  const isPublicHoliday = currentEntry.status === 'PH';
  if (!isWeekOff && !isPublicHoliday) return null;

  const displayDate = formatDisplayDate(dateKey);
  let reason = '';
  if (isPublicHoliday) {
    const holidayName =
      currentEntry.notes && currentEntry.notes !== 'Public Holiday'
        ? `: ${currentEntry.notes}`
        : '';
    reason = `Worked on ${displayDate} (Public Holiday${holidayName})`;
  } else {
    reason = `Worked on ${displayDate} (Week-Off)`;
  }

  return {
    comp: 1.0,
    notes: reason,
  };
}

export function getMonthDays(year, monthIndex) {
  const daysInMonth = new Date(year, monthIndex + 1, 0).getDate();
  const result = [];
  for (let day = 1; day <= daysInMonth; day++) {
    const date = new Date(year, monthIndex, day);
    const dow = date.getDay();
    const isWeekOff = isFixedWeekOff(year, monthIndex, day);
    const dd = String(day).padStart(2, '0');
    result.push({
      dateKey: toDateKey(year, monthIndex, day),
      day,
      dayName: DAY_NAMES[dow],
      dayShort: DAY_NAMES[dow].slice(0, 3),
      isWeekend: isWeekOff,
      isWeekOff,
      formattedDate: `${dd}-${MONTH_NAMES_SHORT[monthIndex]}-${year}`,
    });
  }
  return result;
}

export function calculateMonthTotals(entries, year, monthIndex) {
  const prefix = `${year}-${String(monthIndex + 1).padStart(2, '0')}-`;
  let sick = 0;
  let comp = 0;
  let paid = 0;
  let presentDays = 0;
  let wohDays = 0;
  let coDays = 0;
  let phDays = 0;

  for (const [key, entry] of Object.entries(entries)) {
    if (!key.startsWith(prefix) || !entry) continue;
    sick += Number(entry.sick) || 0;
    comp += Number(entry.comp) || 0;
    paid += Number(entry.paid) || 0;
    if (entry.status === 'P' || entry.status === 'OD') presentDays += 1;
    if (entry.status === 'WOH') wohDays += 1;
    if (entry.status === 'CO') coDays += 1;
    if (entry.status === 'PH') phDays += 1;
  }

  return { sick, comp, paid, presentDays, wohDays, coDays, phDays };
}

export function calculateTillDateTotals(entries, openingBalances, upToYear, upToMonthIndex) {
  const endPrefix = `${upToYear}-${String(upToMonthIndex + 1).padStart(2, '0')}-31`;
  // Credit 1 Sick Leave and 1 Paid Leave for each month elapsed in the current year (up to 12/year)
  const monthlyCredits = upToMonthIndex + 1;
  let sick = (Number(openingBalances?.sick) || 0) + monthlyCredits;
  let comp = Number(openingBalances?.comp) || 0;
  let paid = (Number(openingBalances?.paid) || 0) + monthlyCredits;

  for (const [key, entry] of Object.entries(entries)) {
    if (key > endPrefix || !entry) continue;
    sick += Number(entry.sick) || 0;
    comp += Number(entry.comp) || 0;
    paid += Number(entry.paid) || 0;
  }

  return { sick, comp, paid };
}

export function formatNum(val) {
  if (val === '' || val === null || val === undefined) return '';
  const n = Number(val);
  if (Number.isNaN(n)) return '';
  return String(n);
}

export function exportMonthCSV(entries, year, monthIndex) {
  const days = getMonthDays(year, monthIndex);
  const rows = [['Date', 'Day', 'Status', 'Sick', 'Comp', 'Paid', 'Notes']];
  for (const d of days) {
    const e = entries[d.dateKey] || {};
    const notes = (e.notes || '').replace(/"/g, '""');
    rows.push([
      d.formattedDate,
      d.dayName,
      e.status || (d.isWeekOff ? 'W-OFF' : ''),
      e.sick !== '' && e.sick !== undefined ? e.sick : '',
      e.comp !== '' && e.comp !== undefined ? e.comp : '',
      e.paid !== '' && e.paid !== undefined ? e.paid : '',
      `"${notes}"`,
    ]);
  }
  const totals = calculateMonthTotals(entries, year, monthIndex);
  rows.push([
    `${MONTH_NAMES_SHORT[monthIndex].toUpperCase()} TOTAL`,
    '',
    '',
    totals.sick,
    totals.comp,
    totals.paid,
    '',
  ]);
  return rows.map((r) => r.join(',')).join('\n');
}
