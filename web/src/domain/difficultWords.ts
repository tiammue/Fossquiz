import type { CardStat } from '../types';

export const DIFFICULT_FAIL_THRESHOLD = 2;
export const DIFFICULT_GRADUATION_STREAK = 2;

export function recordCardResultPolicy(
  existing: CardStat | null,
  cardId: string,
  setId: string,
  correct: boolean,
  now = Date.now(),
): CardStat {
  const cur: CardStat = existing ?? {
    cardId,
    setId,
    failCount: 0,
    successCount: 0,
    consecutiveCorrect: 0,
    isDifficult: false,
    lastFailedAt: 0,
    lastStudiedAt: 0,
    updatedAt: now,
  };

  if (correct) {
    const nextConsecutive = cur.consecutiveCorrect + 1;
    const stillDifficult = cur.isDifficult ? nextConsecutive < DIFFICULT_GRADUATION_STREAK : false;
    return {
      ...cur,
      setId,
      successCount: cur.successCount + 1,
      consecutiveCorrect: nextConsecutive,
      isDifficult: stillDifficult,
      lastStudiedAt: now,
      updatedAt: now,
    };
  }

  const nextFails = cur.failCount + 1;
  return {
    ...cur,
    setId,
    failCount: nextFails,
    consecutiveCorrect: 0,
    isDifficult: cur.isDifficult || nextFails >= DIFFICULT_FAIL_THRESHOLD,
    lastFailedAt: now,
    lastStudiedAt: now,
    updatedAt: now,
  };
}

export function setManualDifficultPolicy(
  existing: CardStat | null,
  cardId: string,
  setId: string,
  difficult: boolean,
  now = Date.now(),
): CardStat {
  const cur: CardStat = existing ?? {
    cardId,
    setId,
    failCount: 0,
    successCount: 0,
    consecutiveCorrect: 0,
    isDifficult: false,
    lastFailedAt: 0,
    lastStudiedAt: 0,
    updatedAt: now,
  };

  return {
    ...cur,
    setId,
    isDifficult: difficult,
    consecutiveCorrect: difficult ? 0 : cur.consecutiveCorrect,
    lastFailedAt: difficult && cur.lastFailedAt === 0 ? now : cur.lastFailedAt,
    lastStudiedAt: now,
    updatedAt: now,
  };
}
