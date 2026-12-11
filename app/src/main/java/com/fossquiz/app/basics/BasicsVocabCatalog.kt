package com.fossquiz.app.basics

/**
 * Multilingual vocabulary catalog for core Basics topics:
 * 1. Colors
 * 2. Numbers
 * 3. Pronouns
 * 4. Days, Months & Time
 * 5. Question Words & Essentials
 *
 * Every entry maps across all supported [BasicsLanguage] values so any
 * language pair (e.g. German -> Spanish, English -> French, etc.) works seamlessly.
 */
object BasicsVocabCatalog {

    private data class MultiEntry(
        val id: String,
        val subGroupId: String? = null,
        val colorHex: Long? = null,
        val words: Map<BasicsLanguage, String>,
        val targetNotes: Map<BasicsLanguage, String> = emptyMap(),
    )

    private fun entry(
        id: String,
        de: String,
        es: String,
        en: String,
        fr: String,
        it: String,
        pt: String,
        subGroupId: String? = null,
        colorHex: Long? = null,
        targetNotes: Map<BasicsLanguage, String> = emptyMap(),
    ) = MultiEntry(
        id = id,
        subGroupId = subGroupId,
        colorHex = colorHex,
        words = mapOf(
            BasicsLanguage.GERMAN to de,
            BasicsLanguage.SPANISH to es,
            BasicsLanguage.ENGLISH to en,
            BasicsLanguage.FRENCH to fr,
            BasicsLanguage.ITALIAN to it,
            BasicsLanguage.PORTUGUESE to pt,
        ),
        targetNotes = targetNotes,
    )

    private val colorEntries = listOf(
        entry(
            id = "red",
            de = "rot",
            es = "rojo",
            en = "red",
            fr = "rouge",
            it = "rosso",
            pt = "vermelho",
            colorHex = 0xFFD32F2F,
            targetNotes = mapOf(
                BasicsLanguage.SPANISH to "rojo / roja · rojos / rojas",
                BasicsLanguage.ITALIAN to "rosso / rossa · rossi / rosse",
                BasicsLanguage.PORTUGUESE to "vermelho / vermelha",
            ),
        ),
        entry(
            id = "blue",
            de = "blau",
            es = "azul",
            en = "blue",
            fr = "bleu",
            it = "blu",
            pt = "azul",
            colorHex = 0xFF1976D2,
            targetNotes = mapOf(
                BasicsLanguage.SPANISH to "Invariable in gender · pl. azules",
                BasicsLanguage.FRENCH to "bleu / bleue · bleus / bleues",
                BasicsLanguage.ITALIAN to "Invariable (also azzurro for light blue)",
                BasicsLanguage.PORTUGUESE to "Invariable in gender · pl. azuis",
            ),
        ),
        entry(
            id = "green",
            de = "grün",
            es = "verde",
            en = "green",
            fr = "vert",
            it = "verde",
            pt = "verde",
            colorHex = 0xFF2E7D32,
            targetNotes = mapOf(
                BasicsLanguage.SPANISH to "Invariable in gender · pl. verdes",
                BasicsLanguage.FRENCH to "vert / verte · verts / vertes",
                BasicsLanguage.ITALIAN to "verde (sg.) · verdi (pl.)",
            ),
        ),
        entry(
            id = "yellow",
            de = "gelb",
            es = "amarillo",
            en = "yellow",
            fr = "jaune",
            it = "giallo",
            pt = "amarelo",
            colorHex = 0xFFFBC02D,
            targetNotes = mapOf(
                BasicsLanguage.SPANISH to "amarillo / amarilla",
                BasicsLanguage.ITALIAN to "giallo / gialla",
                BasicsLanguage.PORTUGUESE to "amarelo / amarela",
            ),
        ),
        entry(
            id = "orange",
            de = "orange",
            es = "naranja",
            en = "orange",
            fr = "orange",
            it = "arancione",
            pt = "laranja",
            colorHex = 0xFFF57C00,
            targetNotes = mapOf(
                BasicsLanguage.SPANISH to "Also anaranjado/a; naranja is often invariable",
                BasicsLanguage.FRENCH to "Invariable in gender and number",
            ),
        ),
        entry(
            id = "purple",
            de = "lila / violett",
            es = "morado",
            en = "purple",
            fr = "violet",
            it = "viola",
            pt = "roxo",
            colorHex = 0xFF7B1FA2,
            targetNotes = mapOf(
                BasicsLanguage.SPANISH to "morado/a (also violeta, púrpura)",
                BasicsLanguage.FRENCH to "violet / violette",
                BasicsLanguage.ITALIAN to "Invariable",
                BasicsLanguage.PORTUGUESE to "roxo / roxa",
            ),
        ),
        entry(
            id = "pink",
            de = "rosa",
            es = "rosa",
            en = "pink",
            fr = "rose",
            it = "rosa",
            pt = "rosa",
            colorHex = 0xFFEC407A,
            targetNotes = mapOf(
                BasicsLanguage.SPANISH to "Also rosado/a",
                BasicsLanguage.ITALIAN to "Invariable",
            ),
        ),
        entry(
            id = "black",
            de = "schwarz",
            es = "negro",
            en = "black",
            fr = "noir",
            it = "nero",
            pt = "preto",
            colorHex = 0xFF212121,
            targetNotes = mapOf(
                BasicsLanguage.SPANISH to "negro / negra · negros / negras",
                BasicsLanguage.FRENCH to "noir / noire",
                BasicsLanguage.ITALIAN to "nero / nera",
                BasicsLanguage.PORTUGUESE to "preto / preta (also negro/a)",
            ),
        ),
        entry(
            id = "white",
            de = "weiß",
            es = "blanco",
            en = "white",
            fr = "blanc",
            it = "bianco",
            pt = "branco",
            colorHex = 0xFFF5F5F5,
            targetNotes = mapOf(
                BasicsLanguage.SPANISH to "blanco / blanca",
                BasicsLanguage.FRENCH to "blanc / blanche",
                BasicsLanguage.ITALIAN to "bianco / bianca · bianchi / bianche",
                BasicsLanguage.PORTUGUESE to "branco / branca",
            ),
        ),
        entry(
            id = "gray",
            de = "grau",
            es = "gris",
            en = "gray",
            fr = "gris",
            it = "grigio",
            pt = "cinza",
            colorHex = 0xFF757575,
            targetNotes = mapOf(
                BasicsLanguage.SPANISH to "Invariable in gender · pl. grises",
                BasicsLanguage.FRENCH to "gris / grise",
                BasicsLanguage.ITALIAN to "grigio / grigia",
            ),
        ),
        entry(
            id = "brown",
            de = "braun",
            es = "marrón",
            en = "brown",
            fr = "marron",
            it = "marrone",
            pt = "marrom",
            colorHex = 0xFF6D4C41,
            targetNotes = mapOf(
                BasicsLanguage.SPANISH to "pl. marrones (also café in Latin America)",
                BasicsLanguage.FRENCH to "Invariable (also brun/brune for hair)",
                BasicsLanguage.PORTUGUESE to "Also castanho/a in European Portuguese",
            ),
        ),
        entry(
            id = "light_blue",
            de = "hellblau",
            es = "azul claro",
            en = "light blue",
            fr = "bleu clair",
            it = "azzurro",
            pt = "azul-claro",
            colorHex = 0xFF4FC3F7,
            targetNotes = mapOf(
                BasicsLanguage.SPANISH to "Also celeste (sky blue)",
            ),
        ),
        entry(
            id = "dark_green",
            de = "dunkelgrün",
            es = "verde oscuro",
            en = "dark green",
            fr = "vert foncé",
            it = "verde scuro",
            pt = "verde-escuro",
            colorHex = 0xFF1B5E20,
            targetNotes = mapOf(
                BasicsLanguage.SPANISH to "oscuro = dark, claro = light",
            ),
        ),
        entry(
            id = "gold",
            de = "golden",
            es = "dorado",
            en = "gold",
            fr = "doré",
            it = "dorato",
            pt = "dourado",
            colorHex = 0xFFD4AF37,
            targetNotes = mapOf(
                BasicsLanguage.SPANISH to "dorado / dorada (silver = plateado)",
            ),
        ),
    )

    private val numberEntries = listOf(
        // 0–10
        entry("n0", "null (0)", "cero", "zero (0)", "zéro", "zero", "zero", subGroupId = "0_10"),
        entry(
            "n1", "eins (1)", "uno", "one (1)", "un", "uno", "um", subGroupId = "0_10",
            targetNotes = mapOf(
                BasicsLanguage.SPANISH to "un before masculine nouns (un libro), una before feminine",
                BasicsLanguage.FRENCH to "un (m.) / une (f.)",
                BasicsLanguage.PORTUGUESE to "um (m.) / uma (f.)",
            ),
        ),
        entry("n2", "zwei (2)", "dos", "two (2)", "deux", "due", "dois", subGroupId = "0_10",
            targetNotes = mapOf(BasicsLanguage.PORTUGUESE to "dois (m.) / duas (f.)")),
        entry("n3", "drei (3)", "tres", "three (3)", "trois", "tre", "três", subGroupId = "0_10"),
        entry("n4", "vier (4)", "cuatro", "four (4)", "quatre", "quattro", "quatro", subGroupId = "0_10"),
        entry("n5", "fünf (5)", "cinco", "five (5)", "cinq", "cinque", "cinco", subGroupId = "0_10"),
        entry("n6", "sechs (6)", "seis", "six (6)", "six", "sei", "seis", subGroupId = "0_10"),
        entry("n7", "sieben (7)", "siete", "seven (7)", "sept", "sette", "sete", subGroupId = "0_10"),
        entry("n8", "acht (8)", "ocho", "eight (8)", "huit", "otto", "oito", subGroupId = "0_10"),
        entry("n9", "neun (9)", "nueve", "nine (9)", "neuf", "nove", "nove", subGroupId = "0_10"),
        entry("n10", "zehn (10)", "diez", "ten (10)", "dix", "dieci", "dez", subGroupId = "0_10"),

        // 11–20
        entry("n11", "elf (11)", "once", "eleven (11)", "onze", "undici", "onze", subGroupId = "11_20"),
        entry("n12", "zwölf (12)", "doce", "twelve (12)", "douze", "dodici", "doze", subGroupId = "11_20"),
        entry("n13", "dreizehn (13)", "trece", "thirteen (13)", "treize", "tredici", "treze", subGroupId = "11_20"),
        entry("n14", "vierzehn (14)", "catorce", "fourteen (14)", "quatorze", "quattordici", "catorze", subGroupId = "11_20"),
        entry("n15", "fünfzehn (15)", "quince", "fifteen (15)", "quinze", "quindici", "quinze", subGroupId = "11_20"),
        entry("n16", "sechzehn (16)", "dieciséis", "sixteen (16)", "seize", "sedici", "dezesseis", subGroupId = "11_20",
            targetNotes = mapOf(BasicsLanguage.SPANISH to "Written as one word with accent on é")),
        entry("n17", "siebzehn (17)", "diecisiete", "seventeen (17)", "dix-sept", "diciassette", "dezessete", subGroupId = "11_20"),
        entry("n18", "achtzehn (18)", "dieciocho", "eighteen (18)", "dix-huit", "diciotto", "dezoito", subGroupId = "11_20"),
        entry("n19", "neunzehn (19)", "diecinueve", "nineteen (19)", "dix-neuf", "diciannove", "dezenove", subGroupId = "11_20"),
        entry("n20", "zwanzig (20)", "veinte", "twenty (20)", "vingt", "venti", "vinte", subGroupId = "11_20",
            targetNotes = mapOf(BasicsLanguage.SPANISH to "21–29 are one word: veintiuno, veintidós, ...")),

        // Tens & Big Numbers
        entry("n30", "dreißig (30)", "treinta", "thirty (30)", "trente", "trenta", "trinta", subGroupId = "tens",
            targetNotes = mapOf(BasicsLanguage.SPANISH to "31+ use y: treinta y uno")),
        entry("n40", "vierzig (40)", "cuarenta", "forty (40)", "quarante", "quaranta", "quarenta", subGroupId = "tens"),
        entry("n50", "fünfzig (50)", "cincuenta", "fifty (50)", "cinquante", "cinquanta", "cinquenta", subGroupId = "tens"),
        entry("n60", "sechzig (60)", "sesenta", "sixty (60)", "soixante", "sessanta", "sessenta", subGroupId = "tens"),
        entry("n70", "siebzig (70)", "setenta", "seventy (70)", "soixante-dix", "settanta", "setenta", subGroupId = "tens",
            targetNotes = mapOf(BasicsLanguage.FRENCH to "60 + 10 (septante in Belgium/Switzerland)")),
        entry("n80", "achtzig (80)", "ochenta", "eighty (80)", "quatre-vingts", "ottanta", "oitenta", subGroupId = "tens",
            targetNotes = mapOf(BasicsLanguage.FRENCH to "4 × 20 (huitante in Switzerland)")),
        entry("n90", "neunzig (90)", "noventa", "ninety (90)", "quatre-vingt-dix", "novanta", "noventa", subGroupId = "tens"),
        entry("n100", "hundert (100)", "cien", "one hundred (100)", "cent", "cento", "cem", subGroupId = "tens",
            targetNotes = mapOf(
                BasicsLanguage.SPANISH to "cien alone, ciento before other numbers (ciento uno)",
                BasicsLanguage.PORTUGUESE to "cem alone, cento before other numbers (cento e um)",
            )),
        entry("n1000", "tausend (1000)", "mil", "one thousand (1000)", "mille", "mille", "mil", subGroupId = "tens",
            targetNotes = mapOf(BasicsLanguage.SPANISH to "Never 'un mil' — just mil")),

        // Ordinals
        entry("ord1", "erste(r)", "primero", "first (1st)", "premier", "primo", "primeiro", subGroupId = "ordinals",
            targetNotes = mapOf(
                BasicsLanguage.SPANISH to "primer before masculine singular noun (el primer día)",
                BasicsLanguage.FRENCH to "premier (m.) / première (f.)",
            )),
        entry("ord2", "zweite(r)", "segundo", "second (2nd)", "deuxième", "secondo", "segundo", subGroupId = "ordinals"),
        entry("ord3", "dritte(r)", "tercero", "third (3rd)", "troisième", "terzo", "terceiro", subGroupId = "ordinals",
            targetNotes = mapOf(BasicsLanguage.SPANISH to "tercer before masculine singular noun")),
        entry("ord4", "vierte(r)", "cuarto", "fourth (4th)", "quatrième", "quarto", "quarto", subGroupId = "ordinals"),
        entry("ord5", "fünfte(r)", "quinto", "fifth (5th)", "cinquième", "quinto", "quinto", subGroupId = "ordinals"),
    )

    private val pronounEntries = listOf(
        // Personal / Subject Pronouns
        entry("p_i", "ich", "yo", "I", "je", "io", "eu", subGroupId = "personal",
            targetNotes = mapOf(BasicsLanguage.SPANISH to "Often omitted when the verb ending makes it clear")),
        entry("p_you_sg", "du", "tú", "you (singular)", "tu", "tu", "tu / você", subGroupId = "personal",
            targetNotes = mapOf(
                BasicsLanguage.SPANISH to "Accent distinguishes tú (you) from tu (your)",
                BasicsLanguage.PORTUGUESE to "você takes 3rd-person verb endings",
            )),
        entry("p_he", "er", "él", "he", "il", "lui", "ele", subGroupId = "personal",
            targetNotes = mapOf(BasicsLanguage.SPANISH to "Accent distinguishes él (he) from el (the)")),
        entry("p_she", "sie (Singular)", "ella", "she", "elle", "lei", "ela", subGroupId = "personal"),
        entry("p_you_formal", "Sie (höflich)", "usted", "you (formal)", "vous", "Lei", "o senhor / a senhora", subGroupId = "personal",
            targetNotes = mapOf(
                BasicsLanguage.SPANISH to "Uses 3rd-person singular verb form (usted habla)",
                BasicsLanguage.ITALIAN to "Uses 3rd-person singular verb form (Lei parla)",
            )),
        entry("p_we", "wir", "nosotros / nosotras", "we", "nous", "noi", "nós", subGroupId = "personal",
            targetNotes = mapOf(BasicsLanguage.SPANISH to "nosotras for all-female groups; nosotros otherwise")),
        entry("p_you_pl", "ihr", "vosotros / vosotras", "you (plural)", "vous", "voi", "vocês", subGroupId = "personal",
            targetNotes = mapOf(BasicsLanguage.SPANISH to "Spain uses vosotros/as; Latin America uses ustedes")),
        entry("p_they", "sie (Plural)", "ellos / ellas", "they", "ils / elles", "loro", "eles / elas", subGroupId = "personal"),

        // Possessive Pronouns / Determiners
        entry("pos_my", "mein / meine", "mi / mis", "my", "mon / ma / mes", "mio / mia", "meu / minha", subGroupId = "possessive",
            targetNotes = mapOf(
                BasicsLanguage.SPANISH to "mi (sg.) / mis (pl.) — no gender change",
                BasicsLanguage.ITALIAN to "Usually takes article: il mio libro",
            )),
        entry("pos_your", "dein / deine", "tu / tus", "your (sg.)", "ton / ta / tes", "tuo / tua", "teu / tua / seu", subGroupId = "possessive",
            targetNotes = mapOf(BasicsLanguage.SPANISH to "No accent (unlike tú = you)")),
        entry("pos_his_her", "sein / ihr", "su / sus", "his / her / their", "son / sa / ses", "suo / sua", "seu / sua", subGroupId = "possessive",
            targetNotes = mapOf(BasicsLanguage.SPANISH to "Covers his, her, its, their, and formal your")),
        entry("pos_our", "unser / unsere", "nuestro / nuestra", "our", "notre / nos", "nostro / nostra", "nosso / nossa", subGroupId = "possessive",
            targetNotes = mapOf(BasicsLanguage.SPANISH to "Agrees in gender & number: nuestro/a/os/as")),
        entry("pos_your_pl", "euer / eure", "vuestro / vuestra", "your (pl.)", "votre / vos", "vostro / vostra", "vosso / de vocês", subGroupId = "possessive"),

        // Object & Reflexive Pronouns
        entry("obj_me", "mich / mir", "me", "me / myself", "me / m'", "mi", "me", subGroupId = "object",
            targetNotes = mapOf(BasicsLanguage.SPANISH to "Placed before conjugated verb: me llamas")),
        entry("obj_you", "dich / dir", "te", "you / yourself", "te / t'", "ti", "te", subGroupId = "object",
            targetNotes = mapOf(BasicsLanguage.SPANISH to "Placed before conjugated verb: te veo")),
        entry("obj_him_it", "ihn / es (Akk.)", "lo", "him / it (dir. obj.)", "le / l'", "lo", "o", subGroupId = "object",
            targetNotes = mapOf(BasicsLanguage.SPANISH to "Direct object masculine; pl. los")),
        entry("obj_her", "sie (Akk.)", "la", "her / it (dir. obj.)", "la / l'", "la", "a", subGroupId = "object",
            targetNotes = mapOf(BasicsLanguage.SPANISH to "Direct object feminine; pl. las")),
        entry("obj_to_him", "ihm / ihr (Dat.)", "le", "to him / to her", "lui", "gli / le", "lhe", subGroupId = "object",
            targetNotes = mapOf(BasicsLanguage.SPANISH to "Indirect object singular; pl. les (becomes se before lo/la)")),
        entry("obj_us", "uns", "nos", "us / ourselves", "nous", "ci", "nos", subGroupId = "object"),
        entry("obj_self", "sich", "se", "himself / herself / themselves", "se / s'", "si", "se", subGroupId = "object",
            targetNotes = mapOf(BasicsLanguage.SPANISH to "Reflexive 3rd person: se llama = his/her name is")),
    )

    private val timeEntries = listOf(
        // Days of the week
        entry("d_mon", "Montag", "lunes", "Monday", "lundi", "lunedì", "segunda-feira", subGroupId = "days",
            targetNotes = mapOf(BasicsLanguage.SPANISH to "Masculine & lowercase: el lunes (on Monday)")),
        entry("d_tue", "Dienstag", "martes", "Tuesday", "mardi", "martedì", "terça-feira", subGroupId = "days"),
        entry("d_wed", "Mittwoch", "miércoles", "Wednesday", "mercredi", "mercoledì", "quarta-feira", subGroupId = "days"),
        entry("d_thu", "Donnerstag", "jueves", "Thursday", "jeudi", "giovedì", "quinta-feira", subGroupId = "days"),
        entry("d_fri", "Freitag", "viernes", "Friday", "vendredi", "venerdì", "sexta-feira", subGroupId = "days"),
        entry("d_sat", "Samstag", "sábado", "Saturday", "samedi", "sabato", "sábado", subGroupId = "days"),
        entry("d_sun", "Sonntag", "domingo", "Sunday", "dimanche", "domenica", "domingo", subGroupId = "days"),

        // Seasons
        entry("s_spring", "der Frühling", "la primavera", "spring", "le printemps", "la primavera", "a primavera", subGroupId = "seasons"),
        entry("s_summer", "der Sommer", "el verano", "summer", "l'été", "l'estate", "o verão", subGroupId = "seasons"),
        entry("s_autumn", "der Herbst", "el otoño", "autumn / fall", "l'automne", "l'autunno", "o outono", subGroupId = "seasons"),
        entry("s_winter", "der Winter", "el invierno", "winter", "l'hiver", "l'inverno", "o inverno", subGroupId = "seasons"),

        // Time expressions
        entry("t_today", "heute", "hoy", "today", "aujourd'hui", "oggi", "hoje", subGroupId = "time_words"),
        entry("t_yesterday", "gestern", "ayer", "yesterday", "hier", "ieri", "ontem", subGroupId = "time_words"),
        entry("t_tomorrow", "morgen", "mañana", "tomorrow", "demain", "domani", "amanhã", subGroupId = "time_words",
            targetNotes = mapOf(BasicsLanguage.SPANISH to "la mañana = morning; mañana = tomorrow")),
        entry("t_now", "jetzt", "ahora", "now", "maintenant", "adesso / ora", "agora", subGroupId = "time_words"),
        entry("t_always", "immer", "siempre", "always", "toujours", "sempre", "sempre", subGroupId = "time_words"),
        entry("t_never", "nie", "nunca", "never", "jamais", "mai", "nunca", subGroupId = "time_words"),
        entry("t_soon", "bald", "pronto", "soon", "bientôt", "presto", "em breve / logo", subGroupId = "time_words"),
    )

    private val questionEntries = listOf(
        // Question words
        entry("q_what", "was?", "¿qué?", "what?", "quoi / que ?", "che cosa?", "o quê?", subGroupId = "questions",
            targetNotes = mapOf(BasicsLanguage.SPANISH to "Question words always carry an accent mark")),
        entry("q_who", "wer?", "¿quién?", "who?", "qui ?", "chi?", "quem?", subGroupId = "questions",
            targetNotes = mapOf(BasicsLanguage.SPANISH to "Plural: ¿quiénes?")),
        entry("q_where", "wo?", "¿dónde?", "where?", "où ?", "dove?", "onde?", subGroupId = "questions",
            targetNotes = mapOf(BasicsLanguage.SPANISH to "¿adónde? = where to?, ¿de dónde? = where from?")),
        entry("q_when", "wann?", "¿cuándo?", "when?", "quand ?", "quando?", "quando?", subGroupId = "questions"),
        entry("q_why", "warum?", "¿por qué?", "why?", "pourquoi ?", "perché?", "por quê?", subGroupId = "questions",
            targetNotes = mapOf(BasicsLanguage.SPANISH to "¿por qué? (two words, accent) = why; porque = because")),
        entry("q_how", "wie?", "¿cómo?", "how?", "comment ?", "come?", "como?", subGroupId = "questions"),
        entry("q_howmuch", "wie viel?", "¿cuánto?", "how much?", "combien ?", "quanto?", "quanto?", subGroupId = "questions",
            targetNotes = mapOf(BasicsLanguage.SPANISH to "¿cuántos/cuántas? = how many?")),
        entry("q_which", "welche(r/s)?", "¿cuál?", "which?", "quel / quelle ?", "quale?", "qual?", subGroupId = "questions",
            targetNotes = mapOf(BasicsLanguage.SPANISH to "Plural: ¿cuáles?")),

        // Everyday essentials
        entry("e_yes", "ja", "sí", "yes", "oui", "sì", "sim", subGroupId = "everyday",
            targetNotes = mapOf(BasicsLanguage.SPANISH to "Accent distinguishes sí (yes) from si (if)")),
        entry("e_no", "nein", "no", "no", "non", "no", "não", subGroupId = "everyday"),
        entry("e_please", "bitte", "por favor", "please", "s'il vous plaît", "per favore", "por favor", subGroupId = "everyday"),
        entry("e_thanks", "danke", "gracias", "thank you", "merci", "grazie", "obrigado / obrigada", subGroupId = "everyday"),
        entry("e_welcome", "gern geschehen", "de nada", "you're welcome", "de rien", "prego", "de nada", subGroupId = "everyday"),
        entry("e_sorry", "Entschuldigung", "perdón / disculpa", "excuse me / sorry", "pardon / excusez-moi", "scusa / mi scusi", "desculpa / com licença", subGroupId = "everyday"),
    )

    fun topicsFor(from: BasicsLanguage, to: BasicsLanguage): List<BasicsTopic> {
        fun buildCards(topicId: String, entries: List<MultiEntry>): List<BasicsCardItem> {
            return entries.map { e ->
                BasicsCardItem(
                    id = "basics_${topicId}_${from.code}_${to.code}_${e.id}",
                    languageA = e.words[from].orEmpty(),
                    languageB = e.words[to].orEmpty(),
                    notes = e.targetNotes[to].orEmpty(),
                    subGroupId = e.subGroupId,
                    colorHex = e.colorHex,
                )
            }
        }

        return listOf(
            BasicsTopic(
                id = "colors",
                section = BasicsSection.BASICS,
                title = "Colors",
                subtitle = "Essential colors with gender & plural tips",
                icon = BasicsIcon.PALETTE,
                cards = buildCards("colors", colorEntries),
            ),
            BasicsTopic(
                id = "numbers",
                section = BasicsSection.BASICS,
                title = "Numbers",
                subtitle = "0–20, tens, hundreds, thousands & ordinals",
                icon = BasicsIcon.NUMBERS,
                subGroups = listOf(
                    BasicsSubGroup("0_10", "0–10"),
                    BasicsSubGroup("11_20", "11–20"),
                    BasicsSubGroup("tens", "Tens & Big"),
                    BasicsSubGroup("ordinals", "Ordinals"),
                ),
                cards = buildCards("numbers", numberEntries),
            ),
            BasicsTopic(
                id = "pronouns",
                section = BasicsSection.BASICS,
                title = "Pronouns",
                subtitle = "Personal, possessive & object pronouns",
                icon = BasicsIcon.PERSON,
                subGroups = listOf(
                    BasicsSubGroup("personal", "Personal"),
                    BasicsSubGroup("possessive", "Possessive"),
                    BasicsSubGroup("object", "Object & Reflexive"),
                ),
                cards = buildCards("pronouns", pronounEntries),
            ),
            BasicsTopic(
                id = "time",
                section = BasicsSection.BASICS,
                title = "Days & Time",
                subtitle = "Weekdays, seasons & everyday time words",
                icon = BasicsIcon.CALENDAR,
                subGroups = listOf(
                    BasicsSubGroup("days", "Days"),
                    BasicsSubGroup("seasons", "Seasons"),
                    BasicsSubGroup("time_words", "Time Words"),
                ),
                cards = buildCards("time", timeEntries),
            ),
            BasicsTopic(
                id = "questions",
                section = BasicsSection.BASICS,
                title = "Question Words",
                subtitle = "Who, what, where, why & everyday essentials",
                icon = BasicsIcon.HELP,
                subGroups = listOf(
                    BasicsSubGroup("questions", "Questions"),
                    BasicsSubGroup("everyday", "Everyday"),
                ),
                cards = buildCards("questions", questionEntries),
            ),
        )
    }
}
