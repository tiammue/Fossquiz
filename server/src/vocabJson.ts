export interface ImportedCard {
  languageA: string;
  languageB: string;
  notes: string;
}

export interface ImportedSet {
  title: string;
  description: string;
  languageAName: string;
  languageBName: string;
  cards: ImportedCard[];
}

export const LLM_PROMPT = `Extract the vocabularies from this photo(s) / PDF(s) and give them to me in this format.

Return only JSON. No markdown fences, no commentary. Prefer this exact shape:

{
  "title": "Short title for this vocabulary set",
  "description": "Optional one-line description of the source or topic",
  "languageAName": "e.g. Spanish",
  "languageBName": "e.g. English",
  "cards": [
    {
      "languageA": "word or phrase in language A",
      "languageB": "translation or phrase in language B",
      "notes": "optional hint, example sentence, gender, or other detail"
    }
  ]
}

Accepted field names (any of these work):
- Set title: title, name, topic
- Set description: description, desc, summary
- Language labels: languageAName / languageBName (or sideAName / sideBName)
- Card list: cards, vocabularies, vocabulary, terms, words, items, entries
- Language A: languageA, a, sideA, term, front, word, question, prompt, source, vocabulary, vocab, phrase
- Language B: languageB, b, sideB, definition, back, meaning, answer, translation, target, def
- Notes: notes, note, comment, hint, remark, example
- Several sets in one file: wrap them in "sets", "studySets", or "decks"
- A bare JSON array of card objects is also fine
- Arrays like [languageA, languageB] or [languageA, languageB, notes] are also fine

Rules:
- Read every attached photo and PDF. Combine all vocabulary items into one JSON object unless the sources are clearly separate topics; in that case return {"sets":[...]} with one set per topic.
- One card per vocabulary item. Do not merge unrelated entries.
- Keep original spelling, accents, articles, and capitalization.
- If an item has several meanings, join them in languageB separated by "; ".
- Put gender, register, example sentences, and other extras in "notes" (empty string if none).
- Skip page numbers, running headers, and instructions that are not vocabulary.
- Do not invent vocabularies that are not in the source.
- Prefer languageA / languageB / notes / cards when you can; the aliases above are only for flexibility.`;

const titleKeys = ['title', 'name', 'topic', 'set'];
const descriptionKeys = ['description', 'desc', 'summary'];
const languageANameKeys = ['languageAName', 'sideAName', 'languageALabel', 'langA', 'from'];
const languageBNameKeys = ['languageBName', 'sideBName', 'languageBLabel', 'langB', 'to'];
const cardListKeys = ['cards', 'vocabularies', 'vocabulary', 'terms', 'words', 'items', 'entries'];
const setListKeys = ['sets', 'studySets', 'decks'];
const languageAKeys = [
  'languageA', 'language_a', 'a', 'sideA', 'term', 'front', 'word', 'question', 'prompt', 'source', 'vocabulary', 'vocab', 'phrase',
];
const languageBKeys = [
  'languageB', 'language_b', 'b', 'sideB', 'definition', 'back', 'meaning', 'answer', 'translation', 'target', 'def',
];
const notesKeys = ['notes', 'note', 'comment', 'hint', 'remark', 'example'];

type JsonObj = Record<string, unknown>;

function isObj(v: unknown): v is JsonObj {
  return typeof v === 'object' && v !== null && !Array.isArray(v);
}

function asTrimmedText(v: unknown): string | null {
  if (v === null || v === undefined) return null;
  if (typeof v !== 'string' && typeof v !== 'number' && typeof v !== 'boolean') return null;
  const s = String(v).trim();
  return s.length === 0 || s === 'null' ? null : s;
}

function pickText(obj: JsonObj, keys: string[]): string | null {
  const entries = Object.entries(obj);
  for (const wanted of keys) {
    const lower = wanted.toLowerCase();
    const match = entries.find(([k]) => k.toLowerCase() === lower);
    if (!match) continue;
    const text = asTrimmedText(match[1]);
    if (text) return text;
  }
  return null;
}

function pickArray(obj: JsonObj, keys: string[]): unknown[] | null {
  const entries = Object.entries(obj);
  for (const wanted of keys) {
    const lower = wanted.toLowerCase();
    const match = entries.find(([k]) => k.toLowerCase() === lower);
    if (match && Array.isArray(match[1])) return match[1];
  }
  return null;
}

function looksLikeSet(obj: JsonObj): boolean {
  return pickArray(obj, cardListKeys) !== null || pickArray(obj, setListKeys) !== null;
}

function looksLikeCard(obj: JsonObj): boolean {
  return pickText(obj, languageAKeys) !== null || pickText(obj, languageBKeys) !== null;
}

function extractJson(raw: string): string {
  let source = raw.trim().replace(/^\uFEFF/, '');
  if (!source) throw new Error('The file is empty.');
  const fenced = source.match(/^```(?:json|JSON)?\s*\r?\n([\s\S]*?)\r?\n?```\s*$/);
  if (fenced) source = fenced[1].trim();
  const firstObj = source.indexOf('{');
  const firstArr = source.indexOf('[');
  const start = firstObj < 0 ? firstArr : firstArr < 0 ? firstObj : Math.min(firstObj, firstArr);
  if (start < 0) throw new Error('No JSON object or array found.');

  let depth = 0;
  let inString = false;
  let escape = false;
  for (let i = start; i < source.length; i++) {
    const ch = source[i];
    if (inString) {
      if (escape) escape = false;
      else if (ch === '\\') escape = true;
      else if (ch === '"') inString = false;
      continue;
    }
    if (ch === '"') inString = true;
    else if (ch === '{' || ch === '[') depth++;
    else if (ch === '}' || ch === ']') {
      depth--;
      if (depth === 0) return source.slice(start, i + 1);
    }
  }
  throw new Error('JSON looks incomplete.');
}

function parsePairArray(arr: unknown[], index: number): ImportedCard | null {
  if (arr.length < 2) return null;
  const languageA = asTrimmedText(arr[0]);
  const languageB = asTrimmedText(arr[1]);
  if (!languageA || !languageB) {
    throw new Error(`Every card needs language A and language B. Check pair ${index + 1}.`);
  }
  const notes = arr.length >= 3 ? asTrimmedText(arr[2]) ?? '' : '';
  return { languageA, languageB, notes };
}

function parseCards(arr: unknown[]): ImportedCard[] {
  return arr.map((el, index) => {
    if (isObj(el)) {
      const languageA = pickText(el, languageAKeys) ?? '';
      const languageB = pickText(el, languageBKeys) ?? '';
      const notes = pickText(el, notesKeys) ?? '';
      if (!languageA || !languageB) {
        const hint = (languageA || languageB).slice(0, 40) || `card ${index + 1}`;
        throw new Error(`Every card needs language A and language B. Check "${hint}".`);
      }
      return { languageA, languageB, notes };
    }
    if (Array.isArray(el)) {
      const pair = parsePairArray(el, index);
      if (!pair) throw new Error(`Card ${index + 1} must be an object or a [A, B] array.`);
      return pair;
    }
    throw new Error(`Card ${index + 1} is not an object.`);
  });
}

function parseOneSet(obj: JsonObj, fallbackTitle: string): ImportedSet {
  if (looksLikeCard(obj) && !looksLikeSet(obj)) {
    return {
      title: fallbackTitle,
      description: '',
      languageAName: 'Language A',
      languageBName: 'Language B',
      cards: parseCards([obj]),
    };
  }
  const cardArr = pickArray(obj, cardListKeys);
  if (!cardArr) throw new Error('Couldn\'t find a list of cards. Expected a "cards" array.');
  const cards = parseCards(cardArr);
  if (cards.length === 0) throw new Error('The card list is empty.');
  return {
    title: pickText(obj, titleKeys) ?? fallbackTitle,
    description: pickText(obj, descriptionKeys) ?? '',
    languageAName: pickText(obj, languageANameKeys) ?? 'Language A',
    languageBName: pickText(obj, languageBNameKeys) ?? 'Language B',
    cards,
  };
}

export function parseVocabJson(raw: string, fallbackTitle = 'Imported vocabulary'): ImportedSet[] {
  const jsonText = extractJson(raw);
  let parsed: unknown;
  try {
    parsed = JSON.parse(jsonText);
  } catch {
    throw new Error("That text isn't valid JSON.");
  }

  let sets: ImportedSet[];
  if (Array.isArray(parsed)) {
    if (parsed.length === 0) throw new Error('The JSON array is empty.');
    const objects = parsed.filter(isObj);
    const pairCards = parsed
      .map((el, i) => (Array.isArray(el) ? parsePairArray(el, i) : null))
      .filter((x): x is ImportedCard => x !== null);
    if (objects.length === 0 && pairCards.length > 0) {
      sets = [{
        title: fallbackTitle,
        description: '',
        languageAName: 'Language A',
        languageBName: 'Language B',
        cards: pairCards,
      }];
    } else if (objects.length === 0) {
      throw new Error('The JSON array has no vocabulary objects.');
    } else {
      const setLike = objects.filter(looksLikeSet).length;
      const cardLike = objects.filter(looksLikeCard).length;
      if (setLike > 0 && setLike >= cardLike) {
        sets = objects
          .filter((o) => looksLikeSet(o) || !looksLikeCard(o))
          .map((o, i) => parseOneSet(o, `${fallbackTitle} ${i + 1}`));
      } else {
        sets = [{
          title: fallbackTitle,
          description: '',
          languageAName: 'Language A',
          languageBName: 'Language B',
          cards: parseCards(parsed),
        }];
      }
    }
  } else if (isObj(parsed)) {
    const setArr = pickArray(parsed, setListKeys);
    if (setArr && setArr.some((el) => isObj(el) && looksLikeSet(el))) {
      sets = setArr
        .filter(isObj)
        .map((child, i) => parseOneSet(child, `${fallbackTitle} ${i + 1}`));
    } else {
      sets = [parseOneSet(parsed, fallbackTitle)];
    }
  } else {
    throw new Error('JSON must be an object or an array.');
  }

  if (sets.length === 0) throw new Error('No vocabulary found in that file.');
  return sets;
}

export function exportVocabJson(set: {
  title: string;
  description: string;
  languageAName: string;
  languageBName: string;
  cards: ImportedCard[];
}): string {
  return JSON.stringify(
    {
      title: set.title,
      description: set.description,
      languageAName: set.languageAName || 'Language A',
      languageBName: set.languageBName || 'Language B',
      cards: set.cards.map((c) => ({
        languageA: c.languageA,
        languageB: c.languageB,
        notes: c.notes,
      })),
    },
    null,
    2,
  );
}
