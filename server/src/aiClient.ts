import type {
  AiApiFormat,
  AiConfigDTO,
  AiVocabAction,
  AiVocabCardInput,
  AiVocabResult,
  LautschriftTarget,
} from './types.js';
import { parseVocabJson, type ImportedSet } from './vocabJson.js';

const BATCH_SIZE = 25;

export function validateAiConfig(config: AiConfigDTO): void {
  if (!config.apiKey?.trim()) throw new Error('No API key configured. Add one in Settings.');
  if (!config.baseUrl?.trim()) throw new Error('No endpoint base URL configured. Check Settings.');
  if (!config.model?.trim()) throw new Error('No model name configured. Check Settings.');
  const u = config.baseUrl.trim().toLowerCase();
  if (!u.startsWith('https://') && !u.startsWith('http://')) {
    throw new Error('Base URL must start with https:// or http://');
  }
}

export function resolveEndpointUrl(config: AiConfigDTO): string {
  const base = config.baseUrl.trim().replace(/\/+$/, '');
  switch (config.apiFormat) {
    case 'openai':
      return base.toLowerCase().endsWith('/chat/completions') ? base : `${base}/chat/completions`;
    case 'anthropic':
      return base.toLowerCase().endsWith('/messages') ? base : `${base}/messages`;
    case 'gemini': {
      if (base.toLowerCase().includes(':generatecontent')) return base;
      const cleanModel = config.model.trim().replace(/^models\//, '');
      return `${base}/models/${cleanModel}:generateContent`;
    }
  }
}

function buildHeaders(config: AiConfigDTO): Record<string, string> {
  const headers: Record<string, string> = {
    'Content-Type': 'application/json; charset=UTF-8',
    Accept: 'application/json',
  };
  const key = config.apiKey.trim();
  if (config.apiFormat === 'openai') {
    headers.Authorization = `Bearer ${key}`;
    if (config.baseUrl.toLowerCase().includes('openrouter.ai')) {
      headers['HTTP-Referer'] = 'https://github.com/tiammue/Fossquiz';
      headers['X-Title'] = 'Fossquiz';
    }
  } else if (config.apiFormat === 'anthropic') {
    headers['x-api-key'] = key;
    headers['anthropic-version'] = '2023-06-01';
  } else if (config.apiFormat === 'gemini') {
    headers['x-goog-api-key'] = key;
  }
  return headers;
}

function buildRequestBody(
  config: AiConfigDTO,
  systemPrompt: string,
  userPrompt: string,
  maxTokens: number,
): string {
  if (config.apiFormat === 'openai') {
    return JSON.stringify({
      model: config.model.trim(),
      messages: [
        { role: 'system', content: systemPrompt },
        { role: 'user', content: userPrompt },
      ],
    });
  }
  if (config.apiFormat === 'anthropic') {
    return JSON.stringify({
      model: config.model.trim(),
      max_tokens: maxTokens,
      system: systemPrompt,
      messages: [{ role: 'user', content: userPrompt }],
    });
  }
  return JSON.stringify({
    system_instruction: { parts: [{ text: systemPrompt }] },
    contents: [{ role: 'user', parts: [{ text: userPrompt }] }],
  });
}

function extractResponseText(format: AiApiFormat, rawBody: string): string {
  let root: Record<string, unknown>;
  try {
    root = JSON.parse(rawBody) as Record<string, unknown>;
  } catch {
    throw new Error(`Provider returned invalid JSON: ${rawBody.slice(0, 180)}`);
  }

  let text = '';
  if (format === 'openai') {
    const choices = root.choices as Array<{ message?: { content?: unknown } }> | undefined;
    const content = choices?.[0]?.message?.content;
    if (typeof content === 'string') {
      text = content.trim();
    } else if (Array.isArray(content)) {
      text = content
        .map((p) => (typeof p === 'object' && p && 'text' in p ? String((p as { text: unknown }).text ?? '') : ''))
        .join('')
        .trim();
    }
  } else if (format === 'anthropic') {
    const content = root.content as Array<{ type?: string; text?: string }> | undefined;
    text = (content ?? [])
      .filter((p) => !p.type || p.type === 'text')
      .map((p) => p.text ?? '')
      .join('')
      .trim();
  } else if (format === 'gemini') {
    const candidates = root.candidates as Array<{ content?: { parts?: Array<{ text?: string; thought?: boolean }> } }> | undefined;
    const parts = candidates?.[0]?.content?.parts ?? [];
    text = parts
      .filter((p) => !p.thought)
      .map((p) => p.text ?? '')
      .join('')
      .trim();
  }

  if (!text) throw new Error('AI provider returned an empty response.');
  return text;
}

function extractJsonPayload(raw: string): string {
  const trimmed = raw.trim();
  const fenced = trimmed.match(/```(?:json)?\s*([\s\S]*?)```/i);
  const candidate = fenced ? fenced[1].trim() : trimmed;
  const firstObj = candidate.indexOf('{');
  const firstArr = candidate.indexOf('[');
  const start = firstObj < 0 ? firstArr : firstArr < 0 ? firstObj : Math.min(firstObj, firstArr);
  if (start < 0) return candidate;
  const closeChar = candidate[start] === '{' ? '}' : ']';
  const end = candidate.lastIndexOf(closeChar);
  return end > start ? candidate.slice(start, end + 1) : candidate;
}

async function sendCompletion(
  config: AiConfigDTO,
  systemPrompt: string,
  userPrompt: string,
  maxTokens: number,
): Promise<string> {
  const url = resolveEndpointUrl(config);
  const headers = buildHeaders(config);
  const body = buildRequestBody(config, systemPrompt, userPrompt, maxTokens);

  const resp = await fetch(url, { method: 'POST', headers, body });
  const respText = await resp.text();
  if (!resp.ok) {
    let msg = `AI request failed (HTTP ${resp.status})`;
    try {
      const parsed = JSON.parse(respText) as { error?: { message?: string }; message?: string; detail?: string };
      const detail = parsed.error?.message || parsed.message || parsed.detail;
      if (detail) msg += `: ${detail.slice(0, 240)}`;
    } catch {
      // ignore
    }
    throw new Error(msg);
  }
  return extractResponseText(config.apiFormat, respText);
}

export async function testAiConnection(config: AiConfigDTO): Promise<string> {
  validateAiConfig(config);
  const reply = await sendCompletion(
    config,
    'You are a connectivity test. Reply with a short OK.',
    'Reply with OK.',
    32,
  );
  return reply.trim() || 'OK';
}

function buildSystemPrompt(action: AiVocabAction, target: LautschriftTarget): string {
  const lautschriftRule =
    target === 'LANGUAGE_A'
      ? 'Add accurate IPA phonetic transcription (Lautschrift) enclosed in slashes /.../ for the Language A word or phrase.'
      : target === 'LANGUAGE_B'
        ? 'Add accurate IPA phonetic transcription (Lautschrift) enclosed in slashes /.../ for the Language B word or phrase.'
        : 'Add accurate IPA phonetic transcription (Lautschrift) enclosed in slashes /.../ for both Language A and Language B.';

  if (action === 'FIX_ALL') {
    return `You are a meticulous language teacher and vocabulary editor.
Your job is to verify and fix vocabulary flashcards so every entry is accurate, natural, and free of errors.

Rules:
- Fix spelling mistakes, typos, missing accents/diacritics, capitalization, articles/genders, and inaccurate or unnatural translations.
- Fix any mistakes in existing notes, and keep useful existing notes intact.
- Keep the exact same cards in the exact same order with the exact same "id" values. Do not drop, merge, or invent cards.
- If a card is already correct, return it unchanged.
- Return ONLY a valid JSON object matching the requested schema. No markdown fences, no commentary.`;
  }
  if (action === 'ADD_LAUTSCHRIFT') {
    return `You are a phonetics and language expert adding IPA phonetic transcriptions (Lautschrift) to vocabulary flashcards.

Rules:
- ${lautschriftRule}
- Put the Lautschrift into each card's "notes" field.
- Preserve existing notes! If a card already has notes, format cleanly as "/.../ · <existing notes>" (or update existing Lautschrift in place without duplicating it). If notes is empty, set notes to just "/.../".
- Do NOT change "languageA" or "languageB" text — keep them identical to the input.
- Keep the exact same cards in the exact same order with the exact same "id" values.
- Return ONLY a valid JSON object matching the requested schema. No markdown fences, no commentary.`;
  }
  return `You are a meticulous language teacher and phonetics expert.
Your job is to verify and fix vocabulary flashcards AND add accurate IPA phonetic transcription (Lautschrift) to the notes.

Rules:
- Fix spelling mistakes, typos, missing accents/diacritics, capitalization, articles/genders, and inaccurate or unnatural translations.
- ${lautschriftRule}
- Put the Lautschrift into each card's "notes" field while preserving and correcting any existing notes.
- Keep the exact same cards in the exact same order with the exact same "id" values. Do not drop, merge, or invent cards.
- Return ONLY a valid JSON object matching the requested schema. No markdown fences, no commentary.`;
}

function isGenericLanguageName(name: string): boolean {
  const n = name.trim().toLowerCase();
  return !n || n === 'language a' || n === 'language b' || n === 'side a' || n === 'side b';
}

export async function processVocabularyWithAi(params: {
  config: AiConfigDTO;
  action: AiVocabAction;
  lautschriftTarget: LautschriftTarget;
  title: string;
  languageAName: string;
  languageBName: string;
  cards: AiVocabCardInput[];
}): Promise<AiVocabResult> {
  validateAiConfig(params.config);
  const nonEmpty = params.cards.filter((c) => c.languageA.trim() || c.languageB.trim());
  if (nonEmpty.length === 0) {
    throw new Error('Add at least one card before using AI.');
  }

  const updatedById = new Map<string, AiVocabCardInput>();
  let suggestedLangA: string | null = null;
  let suggestedLangB: string | null = null;

  for (let offset = 0; offset < nonEmpty.length; offset += BATCH_SIZE) {
    const batch = nonEmpty.slice(offset, offset + BATCH_SIZE);
    const systemPrompt = buildSystemPrompt(params.action, params.lautschriftTarget);
    const inferNames =
      offset === 0 &&
      params.action !== 'ADD_LAUTSCHRIFT' &&
      (isGenericLanguageName(params.languageAName) || isGenericLanguageName(params.languageBName));

    const targetDesc =
      params.lautschriftTarget === 'LANGUAGE_A'
        ? params.languageAName
        : params.lautschriftTarget === 'LANGUAGE_B'
          ? params.languageBName
          : `${params.languageAName} and ${params.languageBName}`;

    const taskLine =
      params.action === 'FIX_ALL'
        ? 'Check and fix all cards below so every word, translation, and note is completely correct.'
        : params.action === 'ADD_LAUTSCHRIFT'
          ? `Add IPA phonetic transcription (Lautschrift) for ${targetDesc} to the notes field of each card below.`
          : `Fix any errors in all cards below AND add IPA phonetic transcription (Lautschrift) for ${targetDesc} to each card's notes.`;

    const payload = JSON.stringify({
      title: params.title,
      languageAName: params.languageAName,
      languageBName: params.languageBName,
      cards: batch,
    });

    const userPrompt = `${taskLine}${
      inferNames
        ? '\nAlso infer the actual language names for "languageAName" and "languageBName" if they are currently generic placeholders.'
        : ''
    }

Return ONLY JSON with this exact shape:
{
  "languageAName": "${params.languageAName}",
  "languageBName": "${params.languageBName}",
  "cards": [
    {"id": "...", "languageA": "...", "languageB": "...", "notes": "..."}
  ]
}

Input:
${payload}`;

    const rawReply = await sendCompletion(params.config, systemPrompt, userPrompt, 8192);
    const jsonText = extractJsonPayload(rawReply);
    const parsed = JSON.parse(jsonText) as
      | { languageAName?: string; languageBName?: string; cards?: AiVocabCardInput[] }
      | AiVocabCardInput[];

    const returnedCards = Array.isArray(parsed) ? parsed : parsed.cards ?? [];
    if (!Array.isArray(parsed) && params.action !== 'ADD_LAUTSCHRIFT') {
      if (!suggestedLangA && parsed.languageAName?.trim()) suggestedLangA = parsed.languageAName.trim();
      if (!suggestedLangB && parsed.languageBName?.trim()) suggestedLangB = parsed.languageBName.trim();
    }

    const byId = new Map<string, AiVocabCardInput>();
    for (const rc of returnedCards) {
      if (rc?.id) byId.set(String(rc.id), rc);
    }

    batch.forEach((orig, idx) => {
      const hit = byId.get(orig.id) ?? (returnedCards.length === batch.length ? returnedCards[idx] : undefined);
      if (!hit) {
        updatedById.set(orig.id, orig);
        return;
      }
      const newNotes = typeof hit.notes === 'string' ? hit.notes.trim() : orig.notes;
      if (params.action === 'ADD_LAUTSCHRIFT') {
        updatedById.set(orig.id, { ...orig, notes: newNotes });
      } else {
        updatedById.set(orig.id, {
          ...orig,
          languageA: hit.languageA?.trim() || orig.languageA,
          languageB: hit.languageB?.trim() || orig.languageB,
          notes: newNotes,
        });
      }
    });
  }

  return {
    languageAName: suggestedLangA,
    languageBName: suggestedLangB,
    cards: params.cards.map((orig) => updatedById.get(orig.id) ?? orig),
  };
}

export async function generateVocabularySetWithAi(params: {
  config: AiConfigDTO;
  topic: string;
  languageAName: string;
  languageBName: string;
  count: number;
  includeNotes: boolean;
}): Promise<ImportedSet> {
  validateAiConfig(params.config);
  const topic = params.topic.trim();
  if (!topic) throw new Error('Enter a topic to generate vocabulary for.');
  const count = Math.max(3, Math.min(40, Math.round(params.count || 15)));
  const langA = params.languageAName.trim() || 'German';
  const langB = params.languageBName.trim() || 'Spanish';

  const systemPrompt = `You are a meticulous language teacher creating high-utility vocabulary flashcards.
Return ONLY valid JSON with no markdown fences and no extra commentary.
Rules:
- Always include grammatical articles with nouns (e.g., "der/die/das" in German, "el/la" in Spanish, "le/la" in French).
- Keep spelling, capitalization, and accents 100% accurate.
- Provide practical, natural vocabulary directly matching the requested topic and level.
${params.includeNotes ? '- Include concise helpful notes (IPA pronunciation, gender hints, irregular forms, or short example phrase) in "notes".' : '- Set "notes" to an empty string "".'}`;

  const userPrompt = `Generate ${count} vocabulary flashcards for the topic: "${topic}".
Language A: ${langA}
Language B: ${langB}

Return ONLY JSON matching this exact shape:
{
  "title": "${topic}",
  "description": "Short 1-line description",
  "languageAName": "${langA}",
  "languageBName": "${langB}",
  "cards": [
    { "languageA": "...", "languageB": "...", "notes": "..." }
  ]
}`;

  const rawReply = await sendCompletion(params.config, systemPrompt, userPrompt, 4096);
  const sets = parseVocabJson(rawReply, topic);
  return sets[0];
}
