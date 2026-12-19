import type { Card } from '../types';

export interface QuizQuestion {
  uid: string;
  cardId: string;
  setId: string;
  kind: 'written' | 'choice';
  prompt: string;
  answer: string;
  notes: string;
  promptLabel: string;
  options?: string[];
}

export type QuizTypeMode = 'mixed' | 'choice' | 'written';
export type QuizDirection = 'A_TO_B' | 'B_TO_A';

export function shuffle<T>(arr: T[]): T[] {
  const copy = [...arr];
  for (let i = copy.length - 1; i > 0; i--) {
    const j = Math.floor(Math.random() * (i + 1));
    [copy[i], copy[j]] = [copy[j], copy[i]];
  }
  return copy;
}

export function splitMatchRounds<T>(items: T[], maxPerRound = 5): T[][] {
  if (items.length === 0) return [];
  if (items.length <= maxPerRound) return [items];
  const chunks: T[][] = [];
  for (let i = 0; i < items.length; i += maxPerRound) {
    chunks.push(items.slice(i, i + maxPerRound));
  }
  if (chunks.length >= 2 && chunks[chunks.length - 1].length === 1) {
    const combined = [...chunks[chunks.length - 2], ...chunks[chunks.length - 1]];
    const firstHalf = Math.ceil(combined.length / 2);
    chunks[chunks.length - 2] = combined.slice(0, firstHalf);
    chunks[chunks.length - 1] = combined.slice(firstHalf);
  }
  return chunks;
}

export function normalizeAnswer(raw: string): string {
  return raw
    .normalize('NFD')
    .replace(/[\u0300-\u036f]/g, '')
    .toLowerCase()
    .replace(/[¡¿!?,.;:'"()[\]]/g, '')
    .replace(/\s+/g, ' ')
    .trim();
}

export function gradeWrittenAnswer(userInput: string, expected: string): boolean {
  const normUser = normalizeAnswer(userInput);
  if (!normUser) return false;
  const normExp = normalizeAnswer(expected);
  if (normUser === normExp) return true;

  // Support multi-meaning answers separated by ";" or "/" or ","
  const alternatives = expected
    .split(/[;/,]/)
    .map((s) => normalizeAnswer(s))
    .filter(Boolean);
  if (alternatives.includes(normUser)) return true;

  // Also allow ignoring parenthetical hints in expected answer
  const withoutParens = normalizeAnswer(expected.replace(/\([^)]*\)/g, ''));
  if (withoutParens && normUser === withoutParens) return true;

  return false;
}

export function buildQuizQuestions(params: {
  cards: Card[];
  mode: QuizTypeMode;
  direction: QuizDirection;
  languageAName: string;
  languageBName: string;
  cardLanguageNames?: Map<string, { a: string; b: string }>;
}): QuizQuestion[] {
  const { cards, mode, direction, languageAName, languageBName, cardLanguageNames } = params;
  if (cards.length === 0) return [];
  const reverse = direction === 'B_TO_A';

  return shuffle(cards).map((card, index) => {
    const langs = cardLanguageNames?.get(card.setId) ?? { a: languageAName, b: languageBName };
    const prompt = reverse ? card.languageB : card.languageA;
    const answer = reverse ? card.languageA : card.languageB;
    const targetLang = reverse ? langs.a : langs.b;

    const wantChoice =
      mode === 'choice' || (mode === 'mixed' && cards.length >= 2 && index % 2 === 1);

    if (wantChoice) {
      const distractors = shuffle(
        Array.from(
          new Set(
            cards
              .filter((c) => c.id !== card.id)
              .map((c) => (reverse ? c.languageA : c.languageB))
              .filter((v) => v !== answer),
          ),
        ),
      ).slice(0, 3);
      if (distractors.length > 0) {
        return {
          uid: crypto.randomUUID(),
          cardId: card.id,
          setId: card.setId,
          kind: 'choice',
          prompt,
          answer,
          notes: card.notes,
          promptLabel: `Which ${targetLang} matches?`,
          options: shuffle([answer, ...distractors]),
        };
      }
    }

    return {
      uid: crypto.randomUUID(),
      cardId: card.id,
      setId: card.setId,
      kind: 'written',
      prompt,
      answer,
      notes: card.notes,
      promptLabel: `Type the ${targetLang}`,
    };
  });
}
