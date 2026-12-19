import type { StudySession } from '../types';

export interface StreakInfo {
  currentStreak: number;
  bestStreak: number;
  studiedToday: boolean;
  totalSessions: number;
  cardsToday: number;
}

function toLocalDateKey(ms: number): string {
  const d = new Date(ms);
  const y = d.getFullYear();
  const m = String(d.getMonth() + 1).padStart(2, '0');
  const day = String(d.getDate()).padStart(2, '0');
  return `${y}-${m}-${day}`;
}

function addDays(dateKey: string, delta: number): string {
  const [y, m, d] = dateKey.split('-').map(Number);
  const dt = new Date(y, m - 1, d + delta);
  return toLocalDateKey(dt.getTime());
}

export function calculateStreak(sessions: StudySession[], now = Date.now()): StreakInfo {
  if (sessions.length === 0) {
    return {
      currentStreak: 0,
      bestStreak: 0,
      studiedToday: false,
      totalSessions: 0,
      cardsToday: 0,
    };
  }

  const today = toLocalDateKey(now);
  const byDay = new Map<string, StudySession[]>();
  for (const s of sessions) {
    const key = toLocalDateKey(s.timestamp);
    const list = byDay.get(key) ?? [];
    list.push(s);
    byDay.set(key, list);
  }

  const studiedToday = byDay.has(today);
  const cardsToday = (byDay.get(today) ?? []).reduce((acc, s) => acc + s.totalCount, 0);

  let currentStreak = 0;
  let cursor = studiedToday ? today : addDays(today, -1);
  while (byDay.has(cursor)) {
    currentStreak++;
    cursor = addDays(cursor, -1);
  }

  const sortedDays = Array.from(byDay.keys()).sort();
  let bestStreak = 0;
  let temp = 0;
  let prev: string | null = null;
  for (const day of sortedDays) {
    if (prev === null || addDays(prev, 1) === day) {
      temp++;
    } else {
      temp = 1;
    }
    if (temp > bestStreak) bestStreak = temp;
    prev = day;
  }

  return {
    currentStreak,
    bestStreak: Math.max(currentStreak, bestStreak),
    studiedToday,
    totalSessions: sessions.length,
    cardsToday,
  };
}
