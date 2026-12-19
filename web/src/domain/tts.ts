const LANG_HINTS: Array<[RegExp, string]> = [
  [/span|espa|(^|\b)es(\b|$)/i, 'es-ES'],
  [/germ|deut|(^|\b)de(\b|$)/i, 'de-DE'],
  [/fren|fran|(^|\b)fr(\b|$)/i, 'fr-FR'],
  [/ital|(^|\b)it(\b|$)/i, 'it-IT'],
  [/port|(^|\b)pt(\b|$)/i, 'pt-PT'],
  [/engl|(^|\b)en(\b|$)/i, 'en-US'],
  [/dutch|neder|(^|\b)nl(\b|$)/i, 'nl-NL'],
  [/japan|(^|\b)ja(\b|$)/i, 'ja-JP'],
  [/kore|(^|\b)ko(\b|$)/i, 'ko-KR'],
  [/chin|mandar|(^|\b)zh(\b|$)/i, 'zh-CN'],
  [/russ|(^|\b)ru(\b|$)/i, 'ru-RU'],
  [/poli|(^|\b)pl(\b|$)/i, 'pl-PL'],
];

export function inferBcp47(languageLabel: string): string {
  for (const [pattern, code] of LANG_HINTS) {
    if (pattern.test(languageLabel)) return code;
  }
  return 'en-US';
}

export function speakText(text: string, languageLabel = 'Spanish'): void {
  if (typeof window === 'undefined' || !('speechSynthesis' in window)) return;
  const cleaned = text.trim();
  if (!cleaned) return;
  try {
    window.speechSynthesis.cancel();
    const utter = new SpeechSynthesisUtterance(cleaned);
    utter.lang = inferBcp47(languageLabel);
    utter.rate = 0.94;
    window.speechSynthesis.speak(utter);
  } catch {
    // ignore unsupported environments
  }
}
