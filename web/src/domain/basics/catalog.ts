export type BasicsLangCode = 'de' | 'es' | 'en' | 'fr' | 'it' | 'pt';

export interface BasicsLanguage {
  code: BasicsLangCode;
  displayName: string;
  nativeName: string;
  shortBadge: string;
}

export const BASICS_LANGUAGES: BasicsLanguage[] = [
  { code: 'de', displayName: 'German', nativeName: 'Deutsch', shortBadge: 'DE' },
  { code: 'es', displayName: 'Spanish', nativeName: 'Español', shortBadge: 'ES' },
  { code: 'en', displayName: 'English', nativeName: 'English', shortBadge: 'EN' },
  { code: 'fr', displayName: 'French', nativeName: 'Français', shortBadge: 'FR' },
  { code: 'it', displayName: 'Italian', nativeName: 'Italiano', shortBadge: 'IT' },
  { code: 'pt', displayName: 'Portuguese', nativeName: 'Português', shortBadge: 'PT' },
];

export interface BasicsSubGroup {
  id: string;
  label: string;
}

export interface GrammarRule {
  title: string;
  summary: string;
  examples?: Array<[string, string]>;
  tableHeader?: string[];
  tableRows?: string[][];
}

export interface BasicsCardItem {
  id: string;
  languageA: string;
  languageB: string;
  notes: string;
  subGroupId?: string;
  colorHex?: string;
}

export interface BasicsTopic {
  id: string;
  section: 'BASICS' | 'GRAMMAR';
  title: string;
  subtitle: string;
  subGroups: BasicsSubGroup[];
  rules: GrammarRule[];
  cards: BasicsCardItem[];
}

interface MultiEntry {
  id: string;
  subGroupId?: string;
  colorHex?: string;
  words: Record<BasicsLangCode, string>;
  targetNotes?: Partial<Record<BasicsLangCode, string>>;
}

const COLORS: MultiEntry[] = [
  { id: 'red', colorHex: '#D32F2F', words: { de: 'rot', es: 'rojo', en: 'red', fr: 'rouge', it: 'rosso', pt: 'vermelho' }, targetNotes: { es: 'rojo / roja · rojos / rojas' } },
  { id: 'blue', colorHex: '#1976D2', words: { de: 'blau', es: 'azul', en: 'blue', fr: 'bleu', it: 'blu', pt: 'azul' }, targetNotes: { es: 'Invariable in gender · pl. azules' } },
  { id: 'green', colorHex: '#2E7D32', words: { de: 'grün', es: 'verde', en: 'green', fr: 'vert', it: 'verde', pt: 'verde' }, targetNotes: { es: 'Invariable in gender · pl. verdes' } },
  { id: 'yellow', colorHex: '#FBC02D', words: { de: 'gelb', es: 'amarillo', en: 'yellow', fr: 'jaune', it: 'giallo', pt: 'amarelo' }, targetNotes: { es: 'amarillo / amarilla' } },
  { id: 'orange', colorHex: '#F57C00', words: { de: 'orange', es: 'naranja', en: 'orange', fr: 'orange', it: 'arancione', pt: 'laranja' } },
  { id: 'purple', colorHex: '#7B1FA2', words: { de: 'lila / violett', es: 'morado', en: 'purple', fr: 'violet', it: 'viola', pt: 'roxo' } },
  { id: 'pink', colorHex: '#EC407A', words: { de: 'rosa', es: 'rosa', en: 'pink', fr: 'rose', it: 'rosa', pt: 'rosa' } },
  { id: 'brown', colorHex: '#6D4C41', words: { de: 'braun', es: 'marrón', en: 'brown', fr: 'marron', it: 'marrone', pt: 'marrom' } },
  { id: 'black', colorHex: '#212121', words: { de: 'schwarz', es: 'negro', en: 'black', fr: 'noir', it: 'nero', pt: 'preto' }, targetNotes: { es: 'negro / negra' } },
  { id: 'white', colorHex: '#F5F5F5', words: { de: 'weiß', es: 'blanco', en: 'white', fr: 'blanc', it: 'bianco', pt: 'branco' }, targetNotes: { es: 'blanco / blanca' } },
  { id: 'gray', colorHex: '#757575', words: { de: 'grau', es: 'gris', en: 'gray', fr: 'gris', it: 'grigio', pt: 'cinza' } },
  { id: 'gold', colorHex: '#D4AF37', words: { de: 'golden', es: 'dorado', en: 'gold', fr: 'doré', it: 'dorato', pt: 'dourado' } },
];

const NUMBERS: MultiEntry[] = [
  { id: 'n0', subGroupId: '0_10', words: { de: 'null (0)', es: 'cero', en: 'zero', fr: 'zéro', it: 'zero', pt: 'zero' } },
  { id: 'n1', subGroupId: '0_10', words: { de: 'eins (1)', es: 'uno', en: 'one', fr: 'un', it: 'uno', pt: 'um' } },
  { id: 'n2', subGroupId: '0_10', words: { de: 'zwei (2)', es: 'dos', en: 'two', fr: 'deux', it: 'due', pt: 'dois' } },
  { id: 'n3', subGroupId: '0_10', words: { de: 'drei (3)', es: 'tres', en: 'three', fr: 'trois', it: 'tre', pt: 'três' } },
  { id: 'n4', subGroupId: '0_10', words: { de: 'vier (4)', es: 'cuatro', en: 'four', fr: 'quatre', it: 'quattro', pt: 'quatro' } },
  { id: 'n5', subGroupId: '0_10', words: { de: 'fünf (5)', es: 'cinco', en: 'five', fr: 'cinq', it: 'cinque', pt: 'cinco' } },
  { id: 'n6', subGroupId: '0_10', words: { de: 'sechs (6)', es: 'seis', en: 'six', fr: 'six', it: 'sei', pt: 'seis' } },
  { id: 'n7', subGroupId: '0_10', words: { de: 'sieben (7)', es: 'siete', en: 'seven', fr: 'sept', it: 'sette', pt: 'sete' } },
  { id: 'n8', subGroupId: '0_10', words: { de: 'acht (8)', es: 'ocho', en: 'eight', fr: 'huit', it: 'otto', pt: 'oito' } },
  { id: 'n9', subGroupId: '0_10', words: { de: 'neun (9)', es: 'nueve', en: 'nine', fr: 'neuf', it: 'nove', pt: 'nove' } },
  { id: 'n10', subGroupId: '0_10', words: { de: 'zehn (10)', es: 'diez', en: 'ten', fr: 'dix', it: 'dieci', pt: 'dez' } },
  { id: 'n11', subGroupId: '11_20', words: { de: 'elf (11)', es: 'once', en: 'eleven', fr: 'onze', it: 'undici', pt: 'onze' } },
  { id: 'n12', subGroupId: '11_20', words: { de: 'zwölf (12)', es: 'doce', en: 'twelve', fr: 'douze', it: 'dodici', pt: 'doze' } },
  { id: 'n13', subGroupId: '11_20', words: { de: 'dreizehn (13)', es: 'trece', en: 'thirteen', fr: 'treize', it: 'tredici', pt: 'treze' } },
  { id: 'n14', subGroupId: '11_20', words: { de: 'vierzehn (14)', es: 'catorce', en: 'fourteen', fr: 'quatorze', it: 'quattordici', pt: 'catorze' } },
  { id: 'n15', subGroupId: '11_20', words: { de: 'fünfzehn (15)', es: 'quince', en: 'fifteen', fr: 'quinze', it: 'quindici', pt: 'quinze' } },
  { id: 'n16', subGroupId: '11_20', words: { de: 'sechzehn (16)', es: 'dieciséis', en: 'sixteen', fr: 'seize', it: 'sedici', pt: 'dezesseis' } },
  { id: 'n17', subGroupId: '11_20', words: { de: 'siebzehn (17)', es: 'diecisiete', en: 'seventeen', fr: 'dix-sept', it: 'diciassette', pt: 'dezessete' } },
  { id: 'n18', subGroupId: '11_20', words: { de: 'achtzehn (18)', es: 'dieciocho', en: 'eighteen', fr: 'dix-huit', it: 'diciotto', pt: 'dezoito' } },
  { id: 'n19', subGroupId: '11_20', words: { de: 'neunzehn (19)', es: 'diecinueve', en: 'nineteen', fr: 'dix-neuf', it: 'diciannove', pt: 'dezenove' } },
  { id: 'n20', subGroupId: '11_20', words: { de: 'zwanzig (20)', es: 'veinte', en: 'twenty', fr: 'vingt', it: 'venti', pt: 'vinte' } },
  { id: 'n30', subGroupId: 'tens', words: { de: 'dreißig (30)', es: 'treinta', en: 'thirty', fr: 'trente', it: 'trenta', pt: 'trinta' } },
  { id: 'n40', subGroupId: 'tens', words: { de: 'vierzig (40)', es: 'cuarenta', en: 'forty', fr: 'quarante', it: 'quaranta', pt: 'quarenta' } },
  { id: 'n50', subGroupId: 'tens', words: { de: 'fünfzig (50)', es: 'cincuenta', en: 'fifty', fr: 'cinquante', it: 'cinquanta', pt: 'cinquenta' } },
  { id: 'n60', subGroupId: 'tens', words: { de: 'sechzig (60)', es: 'sesenta', en: 'sixty', fr: 'soixante', it: 'sessanta', pt: 'sessenta' } },
  { id: 'n70', subGroupId: 'tens', words: { de: 'siebzig (70)', es: 'setenta', en: 'seventy', fr: 'soixante-dix', it: 'settanta', pt: 'setenta' } },
  { id: 'n80', subGroupId: 'tens', words: { de: 'achtzig (80)', es: 'ochenta', en: 'eighty', fr: 'quatre-vingts', it: 'ottanta', pt: 'oitenta' } },
  { id: 'n90', subGroupId: 'tens', words: { de: 'neunzig (90)', es: 'noventa', en: 'ninety', fr: 'quatre-vingt-dix', it: 'novanta', pt: 'noventa' } },
  { id: 'n100', subGroupId: 'tens', words: { de: 'hundert (100)', es: 'cien', en: 'one hundred', fr: 'cent', it: 'cento', pt: 'cem' } },
  { id: 'n1000', subGroupId: 'tens', words: { de: 'tausend (1000)', es: 'mil', en: 'one thousand', fr: 'mille', it: 'mille', pt: 'mil' } },
];

const PRONOUNS: MultiEntry[] = [
  { id: 'p_i', words: { de: 'ich', es: 'yo', en: 'I', fr: 'je', it: 'io', pt: 'eu' } },
  { id: 'p_you_sg', words: { de: 'du', es: 'tú', en: 'you (sg.)', fr: 'tu', it: 'tu', pt: 'tu / você' } },
  { id: 'p_he', words: { de: 'er', es: 'él', en: 'he', fr: 'il', it: 'lui', pt: 'ele' } },
  { id: 'p_she', words: { de: 'sie (Sg.)', es: 'ella', en: 'she', fr: 'elle', it: 'lei', pt: 'ela' } },
  { id: 'p_formal', words: { de: 'Sie (höflich)', es: 'usted', en: 'you (formal)', fr: 'vous', it: 'Lei', pt: 'o senhor / a senhora' } },
  { id: 'p_we', words: { de: 'wir', es: 'nosotros / nosotras', en: 'we', fr: 'nous', it: 'noi', pt: 'nós' } },
  { id: 'p_you_pl', words: { de: 'ihr', es: 'vosotros / vosotras', en: 'you (pl.)', fr: 'vous', it: 'voi', pt: 'vocês' } },
  { id: 'p_they', words: { de: 'sie (Pl.)', es: 'ellos / ellas', en: 'they', fr: 'ils / elles', it: 'loro', pt: 'eles / elas' } },
];

const TIME_DAYS: MultiEntry[] = [
  { id: 'd_mon', subGroupId: 'days', words: { de: 'Montag', es: 'lunes', en: 'Monday', fr: 'lundi', it: 'lunedì', pt: 'segunda-feira' } },
  { id: 'd_tue', subGroupId: 'days', words: { de: 'Dienstag', es: 'martes', en: 'Tuesday', fr: 'mardi', it: 'martedì', pt: 'terça-feira' } },
  { id: 'd_wed', subGroupId: 'days', words: { de: 'Mittwoch', es: 'miércoles', en: 'Wednesday', fr: 'mercredi', it: 'mercoledì', pt: 'quarta-feira' } },
  { id: 'd_thu', subGroupId: 'days', words: { de: 'Donnerstag', es: 'jueves', en: 'Thursday', fr: 'jeudi', it: 'giovedì', pt: 'quinta-feira' } },
  { id: 'd_fri', subGroupId: 'days', words: { de: 'Freitag', es: 'viernes', en: 'Friday', fr: 'vendredi', it: 'venerdì', pt: 'sexta-feira' } },
  { id: 'd_sat', subGroupId: 'days', words: { de: 'Samstag', es: 'sábado', en: 'Saturday', fr: 'samedi', it: 'sabato', pt: 'sábado' } },
  { id: 'd_sun', subGroupId: 'days', words: { de: 'Sonntag', es: 'domingo', en: 'Sunday', fr: 'dimanche', it: 'domenica', pt: 'domingo' } },
  { id: 't_today', subGroupId: 'time', words: { de: 'heute', es: 'hoy', en: 'today', fr: "aujourd'hui", it: 'oggi', pt: 'hoje' } },
  { id: 't_tomorrow', subGroupId: 'time', words: { de: 'morgen', es: 'mañana', en: 'tomorrow', fr: 'demain', it: 'domani', pt: 'amanhã' } },
  { id: 't_yesterday', subGroupId: 'time', words: { de: 'gestern', es: 'ayer', en: 'yesterday', fr: 'hier', it: 'ieri', pt: 'ontem' } },
  { id: 't_now', subGroupId: 'time', words: { de: 'jetzt', es: 'ahora', en: 'now', fr: 'maintenant', it: 'adesso', pt: 'agora' } },
  { id: 't_always', subGroupId: 'time', words: { de: 'immer', es: 'siempre', en: 'always', fr: 'toujours', it: 'sempre', pt: 'sempre' } },
  { id: 't_never', subGroupId: 'time', words: { de: 'nie', es: 'nunca', en: 'never', fr: 'jamais', it: 'mai', pt: 'nunca' } },
  { id: 'm_jan', subGroupId: 'months', words: { de: 'Januar', es: 'enero', en: 'January', fr: 'janvier', it: 'gennaio', pt: 'janeiro' } },
  { id: 'm_feb', subGroupId: 'months', words: { de: 'Februar', es: 'febrero', en: 'February', fr: 'février', it: 'febbraio', pt: 'fevereiro' } },
  { id: 'm_mar', subGroupId: 'months', words: { de: 'März', es: 'marzo', en: 'March', fr: 'mars', it: 'marzo', pt: 'março' } },
  { id: 'm_apr', subGroupId: 'months', words: { de: 'April', es: 'abril', en: 'April', fr: 'avril', it: 'aprile', pt: 'abril' } },
  { id: 'm_may', subGroupId: 'months', words: { de: 'Mai', es: 'mayo', en: 'May', fr: 'mai', it: 'maggio', pt: 'maio' } },
  { id: 'm_jun', subGroupId: 'months', words: { de: 'Juni', es: 'junio', en: 'June', fr: 'juin', it: 'giugno', pt: 'junho' } },
  { id: 'm_jul', subGroupId: 'months', words: { de: 'Juli', es: 'julio', en: 'July', fr: 'juillet', it: 'luglio', pt: 'julho' } },
  { id: 'm_aug', subGroupId: 'months', words: { de: 'August', es: 'agosto', en: 'August', fr: 'août', it: 'agosto', pt: 'agosto' } },
  { id: 'm_sep', subGroupId: 'months', words: { de: 'September', es: 'septiembre', en: 'September', fr: 'septembre', it: 'settembre', pt: 'setembro' } },
  { id: 'm_oct', subGroupId: 'months', words: { de: 'Oktober', es: 'octubre', en: 'October', fr: 'octobre', it: 'ottobre', pt: 'outubro' } },
  { id: 'm_nov', subGroupId: 'months', words: { de: 'November', es: 'noviembre', en: 'November', fr: 'novembre', it: 'novembre', pt: 'novembro' } },
  { id: 'm_dec', subGroupId: 'months', words: { de: 'Dezember', es: 'diciembre', en: 'December', fr: 'décembre', it: 'dicembre', pt: 'dezembro' } },
];

const QUESTIONS: MultiEntry[] = [
  { id: 'q_what', words: { de: 'was?', es: '¿qué?', en: 'what?', fr: 'quoi / que ?', it: 'che cosa?', pt: 'o quê?' } },
  { id: 'q_who', words: { de: 'wer?', es: '¿quién?', en: 'who?', fr: 'qui ?', it: 'chi?', pt: 'quem?' } },
  { id: 'q_where', words: { de: 'wo?', es: '¿dónde?', en: 'where?', fr: 'où ?', it: 'dove?', pt: 'onde?' } },
  { id: 'q_when', words: { de: 'wann?', es: '¿cuándo?', en: 'when?', fr: 'quand ?', it: 'quando?', pt: 'quando?' } },
  { id: 'q_why', words: { de: 'warum?', es: '¿por qué?', en: 'why?', fr: 'pourquoi ?', it: 'perché?', pt: 'por quê?' } },
  { id: 'q_how', words: { de: 'wie?', es: '¿cómo?', en: 'how?', fr: 'comment ?', it: 'come?', pt: 'como?' } },
  { id: 'q_howmuch', words: { de: 'wie viel?', es: '¿cuánto?', en: 'how much?', fr: 'combien ?', it: 'quanto?', pt: 'quanto?' } },
  { id: 'q_which', words: { de: 'welcher / welche?', es: '¿cuál?', en: 'which?', fr: 'quel / quelle ?', it: 'quale?', pt: 'qual?' } },
];

function buildCards(topicId: string, entries: MultiEntry[], from: BasicsLangCode, to: BasicsLangCode): BasicsCardItem[] {
  return entries.map((e) => ({
    id: `${topicId}_${from}_${to}_${e.id}`,
    languageA: e.words[from],
    languageB: e.words[to],
    notes: e.targetNotes?.[to] ?? '',
    subGroupId: e.subGroupId,
    colorHex: e.colorHex,
  }));
}

function grammarTopicsFor(from: BasicsLangCode, to: BasicsLangCode): BasicsTopic[] {
  const de = from === 'de';
  if (to === 'es') {
    return [
      {
        id: 'grammar_tempus',
        section: 'GRAMMAR',
        title: 'Tempus',
        subtitle: de ? 'Presente, Indefinido, Imperfecto & Futuro' : 'Presente, Indefinido, Imperfecto & Futuro',
        subGroups: [
          { id: 'present', label: 'Presente' },
          { id: 'indefinido', label: 'Indefinido' },
          { id: 'imperfecto', label: 'Imperfecto' },
          { id: 'future', label: 'Futuro & Perfekt' },
        ],
        rules: [
          {
            title: de ? 'Presente — Regelmäßige Endungen' : 'Presente — Regular Endings',
            summary: de ? 'Stamm + Endung je nach Infinitiv (-ar, -er, -ir).' : 'Drop -ar / -er / -ir and add the person ending.',
            tableHeader: ['Person', '-ar (hablar)', '-er (comer)', '-ir (vivir)'],
            tableRows: [
              ['yo', '-o', '-o', '-o'],
              ['tú', '-as', '-es', '-es'],
              ['él / ella / ud.', '-a', '-e', '-e'],
              ['nosotros/as', '-amos', '-emos', '-imos'],
              ['vosotros/as', '-áis', '-éis', '-ís'],
              ['ellos / uds.', '-an', '-en', '-en'],
            ],
          },
          {
            title: 'Indefinido vs. Imperfecto',
            summary: de
              ? 'Indefinido = abgeschlossene Handlung (ayer hablé). Imperfecto = Gewohnheit / Hintergrund (antes hablaba).'
              : 'Indefinido = completed past event (ayer hablé). Imperfecto = habit / background (antes hablaba).',
            tableHeader: ['Person', 'Indef. -ar', 'Indef. -er/-ir', 'Imperf. -ar', 'Imperf. -er/-ir'],
            tableRows: [
              ['yo', '-é', '-í', '-aba', '-ía'],
              ['tú', '-aste', '-iste', '-abas', '-ías'],
              ['él / ella', '-ó', '-ió', '-aba', '-ía'],
              ['nosotros', '-amos', '-imos', '-ábamos', '-íamos'],
              ['ellos', '-aron', '-ieron', '-aban', '-ían'],
            ],
          },
        ],
        cards: [
          { id: 'es_p1', languageA: de ? 'ich spreche (hablar · Presente)' : 'I speak (hablar · Presente)', languageB: 'hablo', notes: '-ar → -o (yo)', subGroupId: 'present' },
          { id: 'es_p2', languageA: de ? 'du sprichst (hablar · Presente)' : 'you speak (hablar · Presente)', languageB: 'hablas', notes: '-ar → -as (tú)', subGroupId: 'present' },
          { id: 'es_p3', languageA: de ? 'wir sprechen (hablar · Presente)' : 'we speak (hablar · Presente)', languageB: 'hablamos', notes: '-ar → -amos', subGroupId: 'present' },
          { id: 'es_p4', languageA: de ? 'er isst (comer · Presente)' : 'he eats (comer · Presente)', languageB: 'come', notes: '-er → -e', subGroupId: 'present' },
          { id: 'es_i1', languageA: de ? 'gestern sprach ich (hablar · Indefinido)' : 'yesterday I spoke (Indefinido)', languageB: 'hablé', notes: '-ar → -é (yo)', subGroupId: 'indefinido' },
          { id: 'es_i2', languageA: de ? 'er aß (comer · Indefinido)' : 'he ate (Indefinido)', languageB: 'comió', notes: '-er → -ió (él/ella)', subGroupId: 'indefinido' },
          { id: 'es_imp1', languageA: de ? 'früher sprach ich (Imperfecto)' : 'I used to speak (Imperfecto)', languageB: 'hablaba', notes: '-ar → -aba', subGroupId: 'imperfecto' },
          { id: 'es_imp2', languageA: de ? 'wir wohnten früher (vivir · Imperfecto)' : 'we used to live (Imperfecto)', languageB: 'vivíamos', notes: '-ir → -íamos', subGroupId: 'imperfecto' },
          { id: 'es_f1', languageA: de ? 'ich werde sprechen (Futuro)' : 'I will speak (Futuro)', languageB: 'hablaré', notes: 'Infinitiv + -é', subGroupId: 'future' },
          { id: 'es_f2', languageA: de ? 'ich habe gesprochen (Perfecto)' : 'I have spoken (Perfecto)', languageB: 'he hablado', notes: 'haber + -ado', subGroupId: 'future' },
        ],
      },
      {
        id: 'grammar_ser_estar',
        section: 'GRAMMAR',
        title: 'Ser vs. Estar',
        subtitle: de ? 'Wesen & Identität vs. Zustand & Ort' : 'Identity & essence vs. state & location',
        subGroups: [],
        rules: [
          {
            title: 'Ser (DOCTOR) vs. Estar (PLACE)',
            summary: de
              ? 'SER = Dauerhafte Eigenschaften, Beruf, Herkunft, Uhrzeit. ESTAR = Ort, Befinden, vorübergehender Zustand.'
              : 'SER = Identity, origin, profession, time. ESTAR = Location, emotion, temporary state.',
            tableHeader: ['Person', 'ser', 'estar'],
            tableRows: [
              ['yo', 'soy', 'estoy'],
              ['tú', 'eres', 'estás'],
              ['él / ella', 'es', 'está'],
              ['nosotros', 'somos', 'estamos'],
              ['ellos', 'son', 'están'],
            ],
          },
        ],
        cards: [
          { id: 'se1', languageA: de ? 'Ich bin aus Deutschland.' : 'I am from Germany.', languageB: 'Soy de Alemania.', notes: 'ser = origin' },
          { id: 'se2', languageA: de ? 'Madrid liegt in Spanien.' : 'Madrid is in Spain.', languageB: 'Madrid está en España.', notes: 'estar = location' },
          { id: 'se3', languageA: de ? 'Ich bin müde.' : 'I am tired.', languageB: 'Estoy cansado.', notes: 'estar = temporary state' },
          { id: 'se4', languageA: de ? 'Sie ist Ärztin.' : 'She is a doctor.', languageB: 'Es médica.', notes: 'ser = profession' },
          { id: 'se5', languageA: de ? 'Es ist drei Uhr.' : 'It is three o’clock.', languageB: 'Son las tres.', notes: 'ser = clock time' },
        ],
      },
      {
        id: 'grammar_articles',
        section: 'GRAMMAR',
        title: de ? 'Artikel & Genus' : 'Articles & Gender',
        subtitle: 'el / la / los / las · un / una & Ausnahmen',
        subGroups: [],
        rules: [
          {
            title: de ? 'Bestimmte & Unbestimmte Artikel' : 'Definite & Indefinite Articles',
            summary: de
              ? 'Maskulin meist -o (el), Feminin meist -a, -ción, -dad (la). Griechische -ma/-pa/-ta Nomen sind maskulin (el problema)!'
              : 'Masculine usually -o (el), feminine -a, -ción, -dad (la). Greek -ma/-pa/-ta nouns are masculine (el problema)!',
            tableHeader: ['Gender', 'Definite Sg/Pl', 'Indefinite Sg/Pl'],
            tableRows: [
              ['Masculine', 'el / los', 'un / unos'],
              ['Feminine', 'la / las', 'una / unas'],
            ],
          },
        ],
        cards: [
          { id: 'ga1', languageA: de ? 'das Problem' : 'the problem', languageB: 'el problema', notes: 'Greek -ma → el' },
          { id: 'ga2', languageA: de ? 'die Hand' : 'the hand', languageB: 'la mano', notes: 'Irregular -o → la' },
          { id: 'ga3', languageA: de ? 'der Tag' : 'the day', languageB: 'el día', notes: 'Irregular -a → el' },
          { id: 'ga4', languageA: de ? 'das kalte Wasser' : 'the cold water', languageB: 'el agua fría', notes: 'Stressed a- takes el in sg., fem. adj.' },
          { id: 'ga5', languageA: de ? 'die Universität' : 'the university', languageB: 'la universidad', notes: '-dad → always feminine' },
        ],
      },
    ];
  }

  return [
    {
      id: `grammar_core_${to}`,
      section: 'GRAMMAR',
      title: de ? 'Grundgrammatik' : 'Core Grammar',
      subtitle: de ? `Artikel, Verben & Satzbau (${to.toUpperCase()})` : `Articles, verbs & essentials (${to.toUpperCase()})`,
      subGroups: [],
      rules: [
        {
          title: de ? 'Überblick' : 'Overview',
          summary: de
            ? 'Übe die wichtigsten Grundstrukturen direkt in Flashcards, Learn, Match oder Test.'
            : 'Practice essential structures directly in Flashcards, Learn, Match, or Test.',
        },
      ],
      cards: buildCards('grammar_pron', PRONOUNS, from, to),
    },
  ];
}

export function getBasicsTopics(from: BasicsLangCode, to: BasicsLangCode): BasicsTopic[] {
  const de = from === 'de';
  return [
    {
      id: 'basics_colors',
      section: 'BASICS',
      title: de ? 'Farben' : 'Colors',
      subtitle: de ? '12 Grundfarben mit Farbmustern' : '12 essential colors with visual swatches',
      subGroups: [],
      rules: [],
      cards: buildCards('colors', COLORS, from, to),
    },
    {
      id: 'basics_numbers',
      section: 'BASICS',
      title: de ? 'Zahlen' : 'Numbers',
      subtitle: '0–20, 30, 40, 50, 100, 1000',
      subGroups: [
        { id: '0_10', label: '0–10' },
        { id: '11_20', label: '11–20' },
        { id: 'tens', label: '30–1000' },
      ],
      rules: [],
      cards: buildCards('numbers', NUMBERS, from, to),
    },
    {
      id: 'basics_pronouns',
      section: 'BASICS',
      title: de ? 'Pronomen' : 'Pronouns',
      subtitle: de ? 'Personalpronomen (Singular & Plural)' : 'Personal pronouns (singular & plural)',
      subGroups: [],
      rules: [],
      cards: buildCards('pronouns', PRONOUNS, from, to),
    },
    {
      id: 'basics_time',
      section: 'BASICS',
      title: de ? 'Tage & Zeit' : 'Days & Time',
      subtitle: de ? 'Wochentage & Zeitausdrücke' : 'Weekdays & core time adverbs',
      subGroups: [
        { id: 'days', label: de ? 'Wochentage' : 'Weekdays' },
        { id: 'months', label: de ? 'Monate' : 'Months' },
        { id: 'time', label: de ? 'Zeitwörter' : 'Time words' },
      ],
      rules: [],
      cards: buildCards('time', TIME_DAYS, from, to),
    },
    {
      id: 'basics_questions',
      section: 'BASICS',
      title: de ? 'Fragewörter' : 'Question Words',
      subtitle: de ? 'Was, Wer, Wo, Wann, Warum, Wie...' : 'What, Who, Where, When, Why, How...',
      subGroups: [],
      rules: [],
      cards: buildCards('questions', QUESTIONS, from, to),
    },
    ...grammarTopicsFor(from, to),
  ];
}
