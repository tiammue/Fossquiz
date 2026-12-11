package com.fossquiz.app.basics

/**
 * Target-language Grammar curriculum for the Basics menu:
 * 1. Tempus (Verb Tenses)
 * 2. Word Endings (Gender, Plurals, Adjectives & Suffixes)
 * 3. Articles & Gender / Cases
 * 4. Prepositions & Connectors
 * 5. Core Language Distinctions (e.g., Ser vs. Estar, Negation, Cases)
 *
 * Prompts and notes automatically localize to German when [from] is [BasicsLanguage.GERMAN],
 * and fall back cleanly to English for other source languages.
 */
object GrammarCatalog {

    private fun pick(from: BasicsLanguage, de: String, en: String): String =
        if (from == BasicsLanguage.GERMAN) de else en

    private fun card(
        topicId: String,
        to: BasicsLanguage,
        id: String,
        prompt: String,
        answer: String,
        notes: String = "",
        subGroupId: String? = null,
    ) = BasicsCardItem(
        id = "grammar_${topicId}_${to.code}_$id",
        languageA = prompt,
        languageB = answer,
        notes = notes,
        subGroupId = subGroupId,
    )

    fun topicsFor(from: BasicsLanguage, to: BasicsLanguage): List<BasicsTopic> {
        return when (to) {
            BasicsLanguage.SPANISH -> spanishGrammar(from)
            BasicsLanguage.FRENCH -> frenchGrammar(from)
            BasicsLanguage.GERMAN -> germanGrammar(from)
            BasicsLanguage.ENGLISH -> englishGrammar(from)
            BasicsLanguage.ITALIAN -> italianGrammar(from)
            BasicsLanguage.PORTUGUESE -> portugueseGrammar(from)
        }
    }

    // -------------------------------------------------------------------------
    // SPANISH GRAMMAR
    // -------------------------------------------------------------------------
    private fun spanishGrammar(from: BasicsLanguage): List<BasicsTopic> {
        val tempus = BasicsTopic(
            id = "grammar_tempus",
            section = BasicsSection.GRAMMAR,
            title = "Tempus",
            subtitle = pick(
                from,
                "Presente, Indefinido, Imperfecto, Futuro & Unregelmäßige",
                "Presente, Indefinido, Imperfecto, Futuro & Irregulars",
            ),
            icon = BasicsIcon.SCHEDULE,
            subGroups = listOf(
                BasicsSubGroup("present", "Presente"),
                BasicsSubGroup("indefinido", "Indefinido"),
                BasicsSubGroup("imperfecto", "Imperfecto"),
                BasicsSubGroup("future", "Futuro & Perfekt"),
                BasicsSubGroup("irregular", pick(from, "Unregelmäßig", "Irregulars")),
            ),
            rules = listOf(
                GrammarRule(
                    title = pick(from, "Presente — Regelmäßige Endungen", "Presente — Regular Endings"),
                    summary = pick(
                        from,
                        "Stamm + Endung je nach Infinitiv (-ar, -er, -ir).",
                        "Drop -ar / -er / -ir and add the person ending.",
                    ),
                    tableHeader = listOf("Person", "-ar (hablar)", "-er (comer)", "-ir (vivir)"),
                    tableRows = listOf(
                        listOf("yo", "-o", "-o", "-o"),
                        listOf("tú", "-as", "-es", "-es"),
                        listOf("él / ella / ud.", "-a", "-e", "-e"),
                        listOf("nosotros/as", "-amos", "-emos", "-imos"),
                        listOf("vosotros/as", "-áis", "-éis", "-ís"),
                        listOf("ellos / uds.", "-an", "-en", "-en"),
                    ),
                ),
                GrammarRule(
                    title = pick(from, "Indefinido vs. Imperfecto", "Indefinido vs. Imperfecto"),
                    summary = pick(
                        from,
                        "Indefinido = abgeschlossene Handlung (ayer hablé). Imperfecto = Gewohnheit / Hintergrund (antes hablaba).",
                        "Indefinido = completed past event (ayer hablé). Imperfecto = habit / background (antes hablaba).",
                    ),
                    tableHeader = listOf("Person", "Indef. -ar", "Indef. -er/-ir", "Imperf. -ar", "Imperf. -er/-ir"),
                    tableRows = listOf(
                        listOf("yo", "-é", "-í", "-aba", "-ía"),
                        listOf("tú", "-aste", "-iste", "-abas", "-ías"),
                        listOf("él / ella", "-ó", "-ió", "-aba", "-ía"),
                        listOf("nosotros", "-amos", "-imos", "-ábamos", "-íamos"),
                        listOf("ellos", "-aron", "-ieron", "-aban", "-ían"),
                    ),
                ),
                GrammarRule(
                    title = pick(from, "Futuro Simple & Pretérito Perfecto", "Futuro Simple & Present Perfect"),
                    summary = pick(
                        from,
                        "Futuro: ganzer Infinitiv + -é, -ás, -á, -emos, -éis, -án. Perfecto: haber (he/has/ha/hemos/habéis/han) + -ado/-ido.",
                        "Futuro: full infinitive + -é, -ás, -á, -emos, -éis, -án. Perfecto: haber + -ado / -ido.",
                    ),
                    examples = listOf(
                        "hablar + -é" to "hablaré",
                        "he + hablado" to pick(from, "ich habe gesprochen", "I have spoken"),
                    ),
                ),
            ),
            cards = listOf(
                // Presente
                card("tempus", BasicsLanguage.SPANISH, "es_p1", pick(from, "ich spreche (hablar · Presente)", "I speak (hablar · Presente)"), "hablo", "-ar → -o (yo)", "present"),
                card("tempus", BasicsLanguage.SPANISH, "es_p2", pick(from, "du sprichst (hablar · Presente)", "you speak (hablar · Presente)"), "hablas", "-ar → -as (tú)", "present"),
                card("tempus", BasicsLanguage.SPANISH, "es_p3", pick(from, "wir sprechen (hablar · Presente)", "we speak (hablar · Presente)"), "hablamos", "-ar → -amos (nosotros)", "present"),
                card("tempus", BasicsLanguage.SPANISH, "es_p4", pick(from, "er isst (comer · Presente)", "he eats (comer · Presente)"), "come", "-er → -e (él/ella)", "present"),
                card("tempus", BasicsLanguage.SPANISH, "es_p5", pick(from, "sie essen (comer · Presente)", "they eat (comer · Presente)"), "comen", "-er → -en (ellos)", "present"),
                card("tempus", BasicsLanguage.SPANISH, "es_p6", pick(from, "wir wohnen (vivir · Presente)", "we live (vivir · Presente)"), "vivimos", "-ir → -imos (nosotros)", "present"),

                // Indefinido
                card("tempus", BasicsLanguage.SPANISH, "es_i1", pick(from, "ich sprach (hablar · Indefinido)", "I spoke (hablar · Indefinido)"), "hablé", pick(from, "Abgeschlossene Vergangenheit: -ar → -é", "Completed past: -ar → -é"), "indefinido"),
                card("tempus", BasicsLanguage.SPANISH, "es_i2", pick(from, "er sprach (hablar · Indefinido)", "he spoke (hablar · Indefinido)"), "habló", pick(from, "Akzent auf ó unterscheidet von hablo (ich spreche)!", "Accent on ó distinguishes from hablo (I speak)!"), "indefinido"),
                card("tempus", BasicsLanguage.SPANISH, "es_i3", pick(from, "sie sprachen (hablar · Indefinido)", "they spoke (hablar · Indefinido)"), "hablaron", "-ar → -aron", "indefinido"),
                card("tempus", BasicsLanguage.SPANISH, "es_i4", pick(from, "ich aß (comer · Indefinido)", "I ate (comer · Indefinido)"), "comí", "-er / -ir → -í", "indefinido"),
                card("tempus", BasicsLanguage.SPANISH, "es_i5", pick(from, "du lebtest (vivir · Indefinido)", "you lived (vivir · Indefinido)"), "viviste", "-er / -ir → -iste", "indefinido"),
                card("tempus", BasicsLanguage.SPANISH, "es_i6", pick(from, "er aß (comer · Indefinido)", "he ate (comer · Indefinido)"), "comió", "-er / -ir → -ió", "indefinido"),

                // Imperfecto
                card("tempus", BasicsLanguage.SPANISH, "es_imp1", pick(from, "ich sprach oft (hablar · Imperfecto)", "I used to speak (hablar · Imperfecto)"), "hablaba", "-ar → -aba (yo / él / ella)", "imperfecto"),
                card("tempus", BasicsLanguage.SPANISH, "es_imp2", pick(from, "wir sprachen oft (hablar · Imperfecto)", "we used to speak (hablar · Imperfecto)"), "hablábamos", "-ar → -ábamos (Akzent auf á)", "imperfecto"),
                card("tempus", BasicsLanguage.SPANISH, "es_imp3", pick(from, "ich aß immer (comer · Imperfecto)", "I used to eat (comer · Imperfecto)"), "comía", "-er / -ir → -ía", "imperfecto"),
                card("tempus", BasicsLanguage.SPANISH, "es_imp4", pick(from, "sie lebten früher (vivir · Imperfecto)", "they used to live (vivir · Imperfecto)"), "vivían", "-er / -ir → -ían", "imperfecto"),
                card("tempus", BasicsLanguage.SPANISH, "es_imp5", pick(from, "ich war (ser · Imperfecto)", "I was (ser · Imperfecto)"), "era", pick(from, "Nur 3 Verben sind im Imperfecto unregelmäßig: ser, ir, ver", "Only 3 verbs are irregular in Imperfecto: ser, ir, ver"), "imperfecto"),
                card("tempus", BasicsLanguage.SPANISH, "es_imp6", pick(from, "ich ging oft (ir · Imperfecto)", "I used to go (ir · Imperfecto)"), "iba", "ir → iba, ibas, iba, íbamos, iban", "imperfecto"),

                // Futuro & Perfecto
                card("tempus", BasicsLanguage.SPANISH, "es_f1", pick(from, "ich werde sprechen (hablar · Futuro)", "I will speak (hablar · Futuro)"), "hablaré", "Infinitiv + -é", "future"),
                card("tempus", BasicsLanguage.SPANISH, "es_f2", pick(from, "du wirst essen (comer · Futuro)", "you will eat (comer · Futuro)"), "comerás", "Infinitiv + -ás", "future"),
                card("tempus", BasicsLanguage.SPANISH, "es_f3", pick(from, "wir werden leben (vivir · Futuro)", "we will live (vivir · Futuro)"), "viviremos", "Infinitiv + -emos", "future"),
                card("tempus", BasicsLanguage.SPANISH, "es_f4", pick(from, "ich habe gesprochen (hablar · Perfecto)", "I have spoken (hablar · Perfecto)"), "he hablado", "haber (he) + Partizip (-ado)", "future"),
                card("tempus", BasicsLanguage.SPANISH, "es_f5", pick(from, "wir haben gegessen (comer · Perfecto)", "we have eaten (comer · Perfecto)"), "hemos comido", "haber (hemos) + Partizip (-ido)", "future"),
                card("tempus", BasicsLanguage.SPANISH, "es_f6", pick(from, "ich gehe gleich essen (ir a + Inf.)", "I am going to eat (near future)"), "voy a comer", pick(from, "Nahe Zukunft: ir (Presente) + a + Infinitiv", "Near future: ir (present) + a + infinitive"), "future"),

                // Key Irregulars
                card("tempus", BasicsLanguage.SPANISH, "es_ir1", pick(from, "ich gehe (ir · Presente)", "I go (ir · Presente)"), "voy", "ir: voy, vas, va, vamos, vais, van", "irregular"),
                card("tempus", BasicsLanguage.SPANISH, "es_ir2", pick(from, "ich ging / war (ir & ser · Indefinido)", "I went / was (ir & ser · Indefinido)"), "fui", pick(from, "ir und ser haben dieselben Indefinido-Formen: fui, fuiste, fue...", "ir and ser share Indefinido forms: fui, fuiste, fue..."), "irregular"),
                card("tempus", BasicsLanguage.SPANISH, "es_ir3", pick(from, "ich habe (tener · Presente)", "I have (tener · Presente)"), "tengo", "tener: tengo, tienes, tiene, tenemos...", "irregular"),
                card("tempus", BasicsLanguage.SPANISH, "es_ir4", pick(from, "ich hatte (tener · Indefinido)", "I had (tener · Indefinido)"), "tuve", "tuv- + -e, -iste, -o, -imos, -ieron", "irregular"),
                card("tempus", BasicsLanguage.SPANISH, "es_ir5", pick(from, "ich mache (hacer · Presente)", "I do / make (hacer · Presente)"), "hago", "hacer: hago, haces, hace...", "irregular"),
                card("tempus", BasicsLanguage.SPANISH, "es_ir6", pick(from, "ich machte (hacer · Indefinido)", "I did / made (hacer · Indefinido)"), "hice", "hacer Indefinido: hice, hiciste, hizo, hicimos, hicieron", "irregular"),
            ),
        )

        val wordEndings = BasicsTopic(
            id = "grammar_endings",
            section = BasicsSection.GRAMMAR,
            title = "Word Endings",
            subtitle = pick(
                from,
                "Genus-Endungen (-o/-a/-ción/-ma), Plural & Adjektive",
                "Gender endings (-o/-a/-ción/-ma), plurals & adjectives",
            ),
            icon = BasicsIcon.SPELLCHECK,
            subGroups = listOf(
                BasicsSubGroup("gender", pick(from, "Genus", "Gender")),
                BasicsSubGroup("plurals", "Plural"),
                BasicsSubGroup("adjectives", pick(from, "Adjektive", "Adjectives")),
            ),
            rules = listOf(
                GrammarRule(
                    title = pick(from, "Genus-Regeln nach Wortendung", "Gender by Word Ending"),
                    summary = pick(
                        from,
                        "Endungen verraten meist das Geschlecht — achte auf griechische -ma/-pa/-ta Wörter!",
                        "Endings reliably signal masculine (el) or feminine (la) — watch Greek -ma/-pa/-ta exceptions!",
                    ),
                    tableHeader = listOf(pick(from, "Endung", "Ending"), pick(from, "Genus", "Gender"), pick(from, "Beispiel", "Example")),
                    tableRows = listOf(
                        listOf("-o, -or, -aje", "el (m.)", "el libro, el viaje"),
                        listOf("-a, -ción, -sión", "la (f.)", "la casa, la nación"),
                        listOf("-dad, -tad, -tud", "la (f.)", "la ciudad, la verdad"),
                        listOf("-ma, -pa, -ta (gr.)", "el (m.)", "el problema, el mapa"),
                        listOf(pick(from, "Ausnahmen", "Exceptions"), "!", "el día, la mano, la foto"),
                    ),
                ),
                GrammarRule(
                    title = pick(from, "Plural- & Adjektiv-Endungen", "Plural & Adjective Endings"),
                    summary = pick(
                        from,
                        "Vokal + -s (casas), Konsonant + -es (ciudades), -z → -ces (lápices). Adjektive auf -o passen sich an (-o/-a/-os/-as).",
                        "Vowel + -s (casas), consonant + -es (ciudades), -z → -ces (lápices). -o adjectives agree in gender & number.",
                    ),
                ),
            ),
            cards = listOf(
                // Gender endings
                card("endings", BasicsLanguage.SPANISH, "es_g1", pick(from, "Endung -ción / -sión (z.B. situación)", "Ending -ción / -sión (e.g. situación)"), "la (feminin)", pick(from, "Immer weiblich (DE -tion): la situación, la televisión", "Always feminine: la situación, la televisión"), "gender"),
                card("endings", BasicsLanguage.SPANISH, "es_g2", pick(from, "Endung -dad / -tad (z.B. ciudad, libertad)", "Ending -dad / -tad (e.g. ciudad, libertad)"), "la (feminin)", pick(from, "Immer weiblich (DE -tät): la universidad, la realidad", "Always feminine: la universidad, la realidad"), "gender"),
                card("endings", BasicsLanguage.SPANISH, "es_g3", pick(from, "Endung -aje (z.B. viaje, garaje)", "Ending -aje (e.g. viaje, garaje)"), "el (maskulin)", pick(from, "Fast immer männlich: el viaje (die Reise)", "Almost always masculine: el viaje"), "gender"),
                card("endings", BasicsLanguage.SPANISH, "es_g4", pick(from, "Griechisches -ma (problema, sistema, tema)", "Greek -ma ending (problema, sistema, tema)"), "el (maskulin)", pick(from, "Wichtige Ausnahme zu -a: el problema, el sistema", "Important -a exception: el problema, el sistema"), "gender"),
                card("endings", BasicsLanguage.SPANISH, "es_g5", pick(from, "Griechisches -pa / -ta (mapa, planeta)", "Greek -pa / -ta (mapa, planeta)"), "el (maskulin)", "el mapa, el planeta, el poeta", "gender"),
                card("endings", BasicsLanguage.SPANISH, "es_g6", pick(from, "Ausnahme: ___ día (der Tag)", "Exception: ___ día (the day)"), "el día", pick(from, "Endet auf -a, aber maskulin (los días)", "Ends in -a but masculine (los días)"), "gender"),
                card("endings", BasicsLanguage.SPANISH, "es_g7", pick(from, "Ausnahme: ___ mano (die Hand)", "Exception: ___ mano (the hand)"), "la mano", pick(from, "Endet auf -o, aber feminin (las manos)", "Ends in -o but feminine (las manos)"), "gender"),
                card("endings", BasicsLanguage.SPANISH, "es_g8", pick(from, "Ausnahme: ___ foto / ___ moto", "Exception: ___ foto / ___ moto"), "la foto / la moto", pick(from, "Kurzform von la fotografía / la motocicleta", "Short for la fotografía / la motocicleta"), "gender"),

                // Plurals
                card("endings", BasicsLanguage.SPANISH, "es_pl1", pick(from, "Plural nach Vokal: el libro →", "Plural after vowel: el libro →"), "los libros", pick(from, "Unbetonter Vokal → + -s", "Unstressed vowel → add -s"), "plurals"),
                card("endings", BasicsLanguage.SPANISH, "es_pl2", pick(from, "Plural nach Konsonant: la ciudad →", "Plural after consonant: la ciudad →"), "las ciudades", pick(from, "Konsonant → + -es", "Consonant → add -es"), "plurals"),
                card("endings", BasicsLanguage.SPANISH, "es_pl3", pick(from, "Plural auf -z: el lápiz →", "Plural ending in -z: el lápiz →"), "los lápices", pick(from, "-z wird zu -ces (la luz → las luces)", "-z changes to -ces (la luz → las luces)"), "plurals"),
                card("endings", BasicsLanguage.SPANISH, "es_pl4", pick(from, "Plural auf -ción: la canción →", "Plural ending in -ción: la canción →"), "las canciones", pick(from, "Akzent fällt im Plural weg!", "Accent mark drops in plural!"), "plurals"),
                card("endings", BasicsLanguage.SPANISH, "es_pl5", pick(from, "Plural auf -s (Wochentag): el lunes →", "Plural ending in -s: el lunes →"), "los lunes", pick(from, "Wörter auf unbetontes -es bleiben unverändert", "Words ending in unstressed -es stay unchanged"), "plurals"),

                // Adjectives & Diminutives
                card("endings", BasicsLanguage.SPANISH, "es_adj1", pick(from, "Adjektiv -o (fem. Plural): nuevo →", "Adjective -o (fem. pl.): nuevo →"), "nuevas", "nuevo / nueva / nuevos / nuevas", "adjectives"),
                card("endings", BasicsLanguage.SPANISH, "es_adj2", pick(from, "Adjektiv auf -e (fem. Sg.): grande →", "Adjective in -e (fem. sg.): grande →"), "grande", pick(from, "Adjektive auf -e ändern das Genus nicht (pl. grandes)", "Adjectives in -e keep same form for m./f. (pl. grandes)"), "adjectives"),
                card("endings", BasicsLanguage.SPANISH, "es_adj3", pick(from, "Adjektiv auf -dor (fem. Sg.): trabajador →", "Adjective in -dor (fem. sg.): trabajador →"), "trabajadora", "-dor → -dora (auch Nationalitäten: español → española)", "adjectives"),
                card("endings", BasicsLanguage.SPANISH, "es_adj4", pick(from, "Adverb bilden: rápido → (schnell)", "Form adverb: rápido → (quickly)"), "rápidamente", pick(from, "Weibliche Form + -mente (lenta → lentamente)", "Feminine form + -mente"), "adjectives"),
                card("endings", BasicsLanguage.SPANISH, "es_adj5", pick(from, "Verkleinerung (-ito/-ita): casa →", "Diminutive (-ito/-ita): casa →"), "casita", pick(from, "-ito/-ita macht Wörter kleiner oder freundlicher (cafecito)", "-ito/-ita makes nouns smaller or warmer"), "adjectives"),
            ),
        )

        val articles = BasicsTopic(
            id = "grammar_articles",
            section = BasicsSection.GRAMMAR,
            title = pick(from, "Articles & Gender", "Articles & Gender"),
            subtitle = pick(from, "el/la/los/las, un/una, al/del & el agua", "el/la/los/las, un/una, al/del & stressed a-"),
            icon = BasicsIcon.ARTICLE,
            rules = listOf(
                GrammarRule(
                    title = pick(from, "Bestimmte & unbestimmte Artikel", "Definite & Indefinite Articles"),
                    summary = pick(
                        from,
                        "Verschmelzungen: a + el = al, de + el = del. Bei betontem a- (agua, alma): el agua (Sg.), aber las aguas (Pl.)!",
                        "Contractions: a + el = al, de + el = del. Stressed initial a- takes singular el (el agua fría), plural las (las aguas).",
                    ),
                    tableHeader = listOf("", "Mask. Sg.", "Fem. Sg.", "Mask. Pl.", "Fem. Pl."),
                    tableRows = listOf(
                        listOf(pick(from, "Bestimmt", "Definite"), "el", "la", "los", "las"),
                        listOf(pick(from, "Unbestimmt", "Indefinite"), "un", "una", "unos", "unas"),
                    ),
                ),
            ),
            cards = listOf(
                card("articles", BasicsLanguage.SPANISH, "es_a1", pick(from, "der / das (mask. Singular)", "the (masc. singular)"), "el", "el libro, el tiempo"),
                card("articles", BasicsLanguage.SPANISH, "es_a2", pick(from, "die (fem. Singular)", "the (fem. singular)"), "la", "la casa, la mesa"),
                card("articles", BasicsLanguage.SPANISH, "es_a3", pick(from, "die (mask. / gemischter Plural)", "the (masc. / mixed plural)"), "los", "los libros, los amigos"),
                card("articles", BasicsLanguage.SPANISH, "es_a4", pick(from, "die (fem. Plural)", "the (fem. plural)"), "las", "las casas, las amigas"),
                card("articles", BasicsLanguage.SPANISH, "es_a5", pick(from, "ein (mask. Singular)", "a / an (masc. singular)"), "un", "un coche, un perro"),
                card("articles", BasicsLanguage.SPANISH, "es_a6", pick(from, "eine (fem. Singular)", "a / an (fem. singular)"), "una", "una idea, una ciudad"),
                card("articles", BasicsLanguage.SPANISH, "es_a7", pick(from, "einige (mask. Plural)", "some (masc. plural)"), "unos", "unos días"),
                card("articles", BasicsLanguage.SPANISH, "es_a8", pick(from, "einige (fem. Plural)", "some (fem. plural)"), "unas", "unas semanas"),
                card("articles", BasicsLanguage.SPANISH, "es_a9", pick(from, "a + el (zum / ins)", "a + el (to the)"), "al", "Voy al cine."),
                card("articles", BasicsLanguage.SPANISH, "es_a10", pick(from, "de + el (vom / des)", "de + el (of / from the)"), "del", "El libro del profesor."),
                card("articles", BasicsLanguage.SPANISH, "es_a11", pick(from, "das kalte Wasser (betontes a-)", "the cold water (stressed a- rule)"), "el agua fría", pick(from, "el im Singular wegen betontem a-, Adjektiv bleibt feminin!", "el in singular for stressed a-, adjective stays feminine!")),
                card("articles", BasicsLanguage.SPANISH, "es_a12", pick(from, "das Gute / das Wichtige (neutral)", "the good / the important thing (neuter)"), "lo bueno / lo importante", pick(from, "lo + Adjektiv macht abstrakte Substantive", "lo + adjective creates abstract nouns")),
            ),
        )

        val prepositions = BasicsTopic(
            id = "grammar_prepositions",
            section = BasicsSection.GRAMMAR,
            title = "Prepositions",
            subtitle = pick(from, "por vs. para, a, de, en, con & Konnektoren", "por vs. para, a, de, en, con & connectors"),
            icon = BasicsIcon.LINK,
            subGroups = listOf(
                BasicsSubGroup("por_para", "por vs. para"),
                BasicsSubGroup("core_prep", pick(from, "Präpositionen", "Core Prepositions")),
                BasicsSubGroup("connectors", pick(from, "Konnektoren", "Connectors")),
            ),
            rules = listOf(
                GrammarRule(
                    title = "por vs. para",
                    summary = pick(
                        from,
                        "por = Ursache, Dauer, Tausch, Weg (gracias por, por la mañana). para = Ziel, Empfänger, Frist (para ti, para mañana).",
                        "por = cause, duration, exchange, route. para = goal, recipient, deadline, destination.",
                    ),
                    examples = listOf(
                        "Gracias por tu ayuda." to pick(from, "Grund / Dank → por", "Reason / thanks → por"),
                        "Este regalo es para ti." to pick(from, "Empfänger → para", "Recipient → para"),
                    ),
                ),
            ),
            cards = listOf(
                card("prep", BasicsLanguage.SPANISH, "es_pp1", pick(from, "für (Empfänger / Ziel: für dich)", "for (recipient / goal: for you)"), "para", "para ti, para estudiar", "por_para"),
                card("prep", BasicsLanguage.SPANISH, "es_pp2", pick(from, "wegen / durch / für (Tausch, Dank)", "because of / through / in exchange for"), "por", "gracias por todo, por 10 euros", "por_para"),
                card("prep", BasicsLanguage.SPANISH, "es_pp3", pick(from, "bis morgen (Frist)", "by tomorrow (deadline)"), "para mañana", pick(from, "Fristen stehen immer mit para", "Deadlines always use para"), "por_para"),
                card("prep", BasicsLanguage.SPANISH, "es_pp4", pick(from, "am Morgen / morgens", "in the morning"), "por la mañana", pick(from, "Tageszeiten ohne Uhrzeit → por", "General times of day → por"), "por_para"),
                card("prep", BasicsLanguage.SPANISH, "es_p1", pick(from, "in / auf / an (Ort)", "in / on / at"), "en", "en casa, en la mesa", "core_prep"),
                card("prep", BasicsLanguage.SPANISH, "es_p2", pick(from, "nach / zu / um (Uhrzeit)", "to / at (time)"), "a", "voy a Madrid, a las ocho", "core_prep"),
                card("prep", BasicsLanguage.SPANISH, "es_p3", pick(from, "von / aus", "of / from"), "de", "soy de Alemania", "core_prep"),
                card("prep", BasicsLanguage.SPANISH, "es_p4", pick(from, "mit", "with"), "con", "con leche (mit mir = conmigo)", "core_prep"),
                card("prep", BasicsLanguage.SPANISH, "es_p5", pick(from, "ohne", "without"), "sin", "sin azúcar", "core_prep"),
                card("prep", BasicsLanguage.SPANISH, "es_p6", pick(from, "seit / ab (Startpunkt)", "since / from"), "desde", "desde ayer", "core_prep"),
                card("prep", BasicsLanguage.SPANISH, "es_p7", pick(from, "bis (Endpunkt)", "until / up to"), "hasta", "hasta luego, hasta mañana", "core_prep"),
                card("prep", BasicsLanguage.SPANISH, "es_p8", pick(from, "zwischen", "between / among"), "entre", "entre nosotros", "core_prep"),
                card("prep", BasicsLanguage.SPANISH, "es_c1", pick(from, "weil", "because"), "porque", pick(from, "Ein Wort ohne Akzent (vs. ¿por qué?)", "One word, no accent (vs. ¿por qué?)"), "connectors"),
                card("prep", BasicsLanguage.SPANISH, "es_c2", pick(from, "aber", "but"), "pero", "Es pequeño pero bonito.", "connectors"),
                card("prep", BasicsLanguage.SPANISH, "es_c3", pick(from, "sondern", "but rather"), "sino", "No es rojo, sino azul.", "connectors"),
                card("prep", BasicsLanguage.SPANISH, "es_c4", pick(from, "obwohl", "although"), "aunque", "Aunque llueve, salimos.", "connectors"),
            ),
        )

        val serEstar = BasicsTopic(
            id = "grammar_core",
            section = BasicsSection.GRAMMAR,
            title = "Ser vs. Estar",
            subtitle = pick(
                from,
                "Wann benutzt man ser und wann estar?",
                "Permanent identity (DOCTOR) vs. state & location (PLACE)",
            ),
            icon = BasicsIcon.COMPARE,
            rules = listOf(
                GrammarRule(
                    title = "SER (DOCTOR) vs. ESTAR (PLACE)",
                    summary = pick(
                        from,
                        "SER: Eigenschaften, Beruf, Herkunft, Uhrzeit, Material. ESTAR: Ort/Lage, Gefühle, Zustände, Verlaufsform (-ndo).",
                        "SER: Description, Occupation, Characteristic, Time, Origin, Relationship. ESTAR: Position, Location, Action, Condition, Emotion.",
                    ),
                    tableHeader = listOf("Person", "ser", "estar"),
                    tableRows = listOf(
                        listOf("yo", "soy", "estoy"),
                        listOf("tú", "eres", "estás"),
                        listOf("él / ella / ud.", "es", "está"),
                        listOf("nosotros/as", "somos", "estamos"),
                        listOf("vosotros/as", "sois", "estáis"),
                        listOf("ellos / uds.", "son", "están"),
                    ),
                ),
            ),
            cards = listOf(
                card("core", BasicsLanguage.SPANISH, "es_se1", pick(from, "Ich komme aus Deutschland. (Herkunft)", "I am from Germany. (origin)"), "Soy de Alemania.", pick(from, "Herkunft → ser", "Origin → ser")),
                card("core", BasicsLanguage.SPANISH, "es_se2", pick(from, "Ich bin in Madrid. (Ort)", "I am in Madrid. (location)"), "Estoy en Madrid.", pick(from, "Ort / Lage → estar", "Location → estar")),
                card("core", BasicsLanguage.SPANISH, "es_se3", pick(from, "Ich bin müde. (Zustand)", "I am tired. (condition)"), "Estoy cansado.", pick(from, "Vorübergehender Zustand → estar", "Temporary state → estar")),
                card("core", BasicsLanguage.SPANISH, "es_se4", pick(from, "Sie ist Ärztin. (Beruf)", "She is a doctor. (occupation)"), "Es médica.", pick(from, "Beruf → ser (ohne Artikel)", "Occupation → ser (no article)")),
                card("core", BasicsLanguage.SPANISH, "es_se5", pick(from, "Es ist drei Uhr. (Uhrzeit)", "It is three o'clock. (time)"), "Son las tres.", pick(from, "Uhrzeit & Datum → ser", "Time & date → ser")),
                card("core", BasicsLanguage.SPANISH, "es_se6", pick(from, "Die Tür ist offen. (Zustand)", "The door is open. (state)"), "La puerta está abierta.", pick(from, "Ergebnis / Zustand → estar", "State / result → estar")),
                card("core", BasicsLanguage.SPANISH, "es_se7", pick(from, "Das Buch ist interessant. (Eigenschaft)", "The book is interesting. (trait)"), "El libro es interesante.", pick(from, "Grundlegende Eigenschaft → ser", "Inherent characteristic → ser")),
                card("core", BasicsLanguage.SPANISH, "es_se8", pick(from, "Ich lerne gerade Spanisch. (Verlaufsform)", "I am studying Spanish right now. (action)"), "Estoy estudiando español.", pick(from, "estar + Gerundio (-ando/-iendo)", "estar + gerund (-ando/-iendo)")),
                card("core", BasicsLanguage.SPANISH, "es_se9", pick(from, "Er ist langweilig. (vs. ihm ist langweilig)", "He is boring. (trait, not bored)"), "Él es aburrido.", pick(from, "ser aburrido = langweilig; estar aburrido = gelangweilt", "ser aburrido = boring; estar aburrido = bored")),
                card("core", BasicsLanguage.SPANISH, "es_se10", pick(from, "Mir ist langweilig. (Gefühl)", "I am bored. (emotion)"), "Estoy aburrido.", pick(from, "Gefühl → estar", "Emotion → estar")),
                card("core", BasicsLanguage.SPANISH, "es_se11", pick(from, "Die Party ist im Park. (Veranstaltungsort!)", "The party is in the park. (event location!)"), "La fiesta es en el parque.", pick(from, "Achtung: Orte von Veranstaltungen nehmen SER!", "Watch out: event locations take SER!")),
                card("core", BasicsLanguage.SPANISH, "es_se12", pick(from, "Der Kaffee ist heiß. (Zustand)", "The coffee is hot. (condition)"), "El café está caliente.", pick(from, "Temperatur / Zustand → estar", "Condition / temperature → estar")),
            ),
        )

        return listOf(tempus, wordEndings, articles, prepositions, serEstar)
    }

    // -------------------------------------------------------------------------
    // FRENCH GRAMMAR
    // -------------------------------------------------------------------------
    private fun frenchGrammar(from: BasicsLanguage): List<BasicsTopic> {
        val tempus = BasicsTopic(
            id = "grammar_tempus",
            section = BasicsSection.GRAMMAR,
            title = "Tempus",
            subtitle = "Présent, Passé Composé, Imparfait & Futur Simple",
            icon = BasicsIcon.SCHEDULE,
            subGroups = listOf(
                BasicsSubGroup("present", "Présent"),
                BasicsSubGroup("past", "Passé & Imparfait"),
                BasicsSubGroup("future", "Futur"),
                BasicsSubGroup("irregular", pick(from, "Unregelmäßig", "Irregulars")),
            ),
            rules = listOf(
                GrammarRule(
                    title = "Présent (-er, -ir, -re)",
                    summary = pick(
                        from,
                        "Verben auf -er sind die größte Gruppe (parler: -e, -es, -e, -ons, -ez, -ent).",
                        "-er verbs are the largest group (parler: -e, -es, -e, -ons, -ez, -ent).",
                    ),
                    tableHeader = listOf("Person", "-er (parler)", "-ir (finir)", "-re (vendre)"),
                    tableRows = listOf(
                        listOf("je", "-e", "-is", "-s"),
                        listOf("tu", "-es", "-is", "-s"),
                        listOf("il / elle", "-e", "-it", "—"),
                        listOf("nous", "-ons", "-issons", "-ons"),
                        listOf("vous", "-ez", "-issez", "-ez"),
                        listOf("ils / elles", "-ent", "-issent", "-ent"),
                    ),
                ),
                GrammarRule(
                    title = "Passé Composé, Imparfait & Futur",
                    summary = pick(
                        from,
                        "Passé Composé: avoir/être + Partizip. Imparfait: nous-Stamm + -ais/-ais/-ait/-ions/-iez/-aient. Futur: Infinitiv + -ai/-as/-a/-ons/-ez/-ont.",
                        "Passé Composé: avoir/être + participle. Imparfait: nous-stem + -ais/-ait/-ions/-aient. Futur: infinitive + -ai/-as/-a/-ons/-ez/-ont.",
                    ),
                ),
            ),
            cards = listOf(
                card("tempus", BasicsLanguage.FRENCH, "fr_p1", pick(from, "ich spreche (parler · Présent)", "I speak (parler · Présent)"), "je parle", "-er → -e", "present"),
                card("tempus", BasicsLanguage.FRENCH, "fr_p2", pick(from, "wir sprechen (parler · Présent)", "we speak (parler · Présent)"), "nous parlons", "-er → -ons", "present"),
                card("tempus", BasicsLanguage.FRENCH, "fr_p3", pick(from, "wir beenden (finir · Présent)", "we finish (finir · Présent)"), "nous finissons", "-ir → -issons", "present"),
                card("tempus", BasicsLanguage.FRENCH, "fr_p4", pick(from, "er verkauft (vendre · Présent)", "he sells (vendre · Présent)"), "il vend", "-re → Stamm ohne Endung", "present"),
                card("tempus", BasicsLanguage.FRENCH, "fr_pa1", pick(from, "ich habe gesprochen (Passé Composé)", "I spoke / have spoken (Passé Composé)"), "j'ai parlé", "avoir + parlé", "past"),
                card("tempus", BasicsLanguage.FRENCH, "fr_pa2", pick(from, "ich bin gegangen (aller · Passé Composé)", "I went (aller · Passé Composé)"), "je suis allé", pick(from, "Bewegungsverben mit être!", "Motion verbs take être!"), "past"),
                card("tempus", BasicsLanguage.FRENCH, "fr_pa3", pick(from, "ich sprach oft (Imparfait)", "I used to speak (Imparfait)"), "je parlais", "parl- + -ais", "past"),
                card("tempus", BasicsLanguage.FRENCH, "fr_pa4", pick(from, "wir waren (être · Imparfait)", "we were (être · Imparfait)"), "nous étions", "ét- + -ions", "past"),
                card("tempus", BasicsLanguage.FRENCH, "fr_f1", pick(from, "ich werde sprechen (Futur Simple)", "I will speak (Futur Simple)"), "je parlerai", "Infinitiv + -ai", "future"),
                card("tempus", BasicsLanguage.FRENCH, "fr_f2", pick(from, "wir werden gehen (aller · Futur Simple)", "we will go (aller · Futur Simple)"), "nous irons", "Unregelmäßiger Stamm: ir-", "future"),
                card("tempus", BasicsLanguage.FRENCH, "fr_f3", pick(from, "ich werde essen (Futur Proche)", "I am going to eat (Futur Proche)"), "je vais manger", "aller (Présent) + Infinitiv", "future"),
                card("tempus", BasicsLanguage.FRENCH, "fr_ir1", pick(from, "ich bin (être · Présent)", "I am (être · Présent)"), "je suis", "suis, es, est, sommes, êtes, sont", "irregular"),
                card("tempus", BasicsLanguage.FRENCH, "fr_ir2", pick(from, "ich habe (avoir · Présent)", "I have (avoir · Présent)"), "j'ai", "ai, as, a, avons, avez, ont", "irregular"),
                card("tempus", BasicsLanguage.FRENCH, "fr_ir3", pick(from, "ich gehe (aller · Présent)", "I go (aller · Présent)"), "je vais", "vais, vas, va, allons, allez, vont", "irregular"),
                card("tempus", BasicsLanguage.FRENCH, "fr_ir4", pick(from, "ich mache (faire · Présent)", "I do / make (faire · Présent)"), "je fais", "fais, fais, fait, faisons, faites, font", "irregular"),
            ),
        )

        val endings = BasicsTopic(
            id = "grammar_endings",
            section = BasicsSection.GRAMMAR,
            title = "Word Endings",
            subtitle = pick(from, "Genus (-tion/-ment/-age), Plural (-s/-x/-aux) & Adjektive", "Gender (-tion/-ment/-age), plurals & adjectives"),
            icon = BasicsIcon.SPELLCHECK,
            rules = listOf(
                GrammarRule(
                    title = pick(from, "Typische Endungen im Französischen", "Typical French Endings"),
                    summary = pick(
                        from,
                        "-tion, -sion, -té, -ette sind meist feminin (la). -ment, -age, -isme, -eau sind meist maskulin (le).",
                        "-tion, -sion, -té, -ette are usually feminine (la). -ment, -age, -isme, -eau are usually masculine (le).",
                    ),
                    tableHeader = listOf(pick(from, "Endung", "Ending"), pick(from, "Genus / Regel", "Gender / Rule"), pick(from, "Beispiel", "Example")),
                    tableRows = listOf(
                        listOf("-tion / -té", "la (f.)", "la nation, la liberté"),
                        listOf("-ment / -age", "le (m.)", "le moment, le voyage"),
                        listOf("-eau / -eu (Pl.)", "+ -x", "les châteaux, les jeux"),
                        listOf("-al (Pl.)", "→ -aux", "un journal → des journaux"),
                    ),
                ),
            ),
            cards = listOf(
                card("endings", BasicsLanguage.FRENCH, "fr_e1", pick(from, "Endung -tion / -sion (nation)", "Ending -tion / -sion (nation)"), "la (feminin)", "la nation, la décision"),
                card("endings", BasicsLanguage.FRENCH, "fr_e2", pick(from, "Endung -té (liberté, université)", "Ending -té (liberté, université)"), "la (feminin)", "la liberté, la beauté"),
                card("endings", BasicsLanguage.FRENCH, "fr_e3", pick(from, "Endung -ment (moment, gouvernement)", "Ending -ment (moment, gouvernement)"), "le (maskulin)", "le moment, le changement"),
                card("endings", BasicsLanguage.FRENCH, "fr_e4", pick(from, "Endung -age (voyage, fromage)", "Ending -age (voyage, fromage)"), "le (maskulin)", pick(from, "Ausnahmen: la plage, la page, l'image", "Exceptions: la plage, la page, l'image")),
                card("endings", BasicsLanguage.FRENCH, "fr_e5", pick(from, "Plural: le château →", "Plural: le château →"), "les châteaux", "-eau / -au / -eu → + -x"),
                card("endings", BasicsLanguage.FRENCH, "fr_e6", pick(from, "Plural: le journal →", "Plural: le journal →"), "les journaux", "-al → -aux"),
                card("endings", BasicsLanguage.FRENCH, "fr_e7", pick(from, "Adjektiv (fem.): heureux →", "Adjective (fem.): heureux →"), "heureuse", "-eux → -euse"),
                card("endings", BasicsLanguage.FRENCH, "fr_e8", pick(from, "Adjektiv (fem.): sportif →", "Adjective (fem.): sportif →"), "sportive", "-if → -ive"),
            ),
        )

        val articles = BasicsTopic(
            id = "grammar_articles",
            section = BasicsSection.GRAMMAR,
            title = "Articles & Contractions",
            subtitle = "le/la/l'/les, un/une/des, du/au/aux",
            icon = BasicsIcon.ARTICLE,
            cards = listOf(
                card("articles", BasicsLanguage.FRENCH, "fr_a1", pick(from, "der / das (mask. Sg.)", "the (masc. sg.)"), "le", "le livre (l' vor Vokal/stummem h)"),
                card("articles", BasicsLanguage.FRENCH, "fr_a2", pick(from, "die (fem. Sg.)", "the (fem. sg.)"), "la", "la maison (l' vor Vokal)"),
                card("articles", BasicsLanguage.FRENCH, "fr_a3", pick(from, "die (Plural)", "the (plural)"), "les", "les amis"),
                card("articles", BasicsLanguage.FRENCH, "fr_a4", pick(from, "ein / eine / einige", "a / an / some (pl.)"), "un / une / des", "un chat, une fleur, des livres"),
                card("articles", BasicsLanguage.FRENCH, "fr_a5", pick(from, "à + le (zum)", "à + le (to the)"), "au", "Je vais au cinéma."),
                card("articles", BasicsLanguage.FRENCH, "fr_a6", pick(from, "à + les (zu den)", "à + les (to the pl.)"), "aux", "aux États-Unis"),
                card("articles", BasicsLanguage.FRENCH, "fr_a7", pick(from, "de + le (vom / Teilungsartikel)", "de + le (of the / some)"), "du", "du pain, du café"),
                card("articles", BasicsLanguage.FRENCH, "fr_a8", pick(from, "de + les (von den)", "de + les (of the pl.)"), "des", "la porte des voisins"),
            ),
        )

        val prepositions = BasicsTopic(
            id = "grammar_prepositions",
            section = BasicsSection.GRAMMAR,
            title = "Prepositions",
            subtitle = "à, de, dans, chez, pour, avec, sans",
            icon = BasicsIcon.LINK,
            cards = listOf(
                card("prep", BasicsLanguage.FRENCH, "fr_pr1", pick(from, "in / nach (Stadt) / um (Uhrzeit)", "in / to (city) / at"), "à", "à Paris, à huit heures"),
                card("prep", BasicsLanguage.FRENCH, "fr_pr2", pick(from, "von / aus", "of / from"), "de", "de Berlin"),
                card("prep", BasicsLanguage.FRENCH, "fr_pr3", pick(from, "in (drinnen)", "inside / in"), "dans", "dans la maison"),
                card("prep", BasicsLanguage.FRENCH, "fr_pr4", pick(from, "bei (Person / Zuhause)", "at someone's place"), "chez", "chez moi, chez le médecin"),
                card("prep", BasicsLanguage.FRENCH, "fr_pr5", pick(from, "für", "for"), "pour", "pour toi"),
                card("prep", BasicsLanguage.FRENCH, "fr_pr6", pick(from, "mit / ohne", "with / without"), "avec / sans", "avec plaisir, sans sucre"),
                card("prep", BasicsLanguage.FRENCH, "fr_pr7", pick(from, "auf / unter", "on / under"), "sur / sous", "sur la table"),
                card("prep", BasicsLanguage.FRENCH, "fr_pr8", pick(from, "weil / aber", "because / but"), "parce que / mais", "parce qu'il pleut"),
            ),
        )

        val negation = BasicsTopic(
            id = "grammar_core",
            section = BasicsSection.GRAMMAR,
            title = "Negation & Essentials",
            subtitle = "ne...pas, ne...jamais, ne...rien, ne...plus",
            icon = BasicsIcon.COMPARE,
            rules = listOf(
                GrammarRule(
                    title = pick(from, "Französische Verneinung (Klammer)", "French Negation Bracket"),
                    summary = pick(
                        from,
                        "ne (n' vor Vokal) steht vor dem konjugierten Verb, pas/jamais/rien danach: Je ne comprends pas.",
                        "Wrap the conjugated verb with ne (n' before vowel) ... pas / jamais / rien / plus.",
                    ),
                ),
            ),
            cards = listOf(
                card("core", BasicsLanguage.FRENCH, "fr_n1", pick(from, "nicht (Verneinung)", "not"), "ne ... pas", "Je ne parle pas."),
                card("core", BasicsLanguage.FRENCH, "fr_n2", pick(from, "niemals", "never"), "ne ... jamais", "Je ne fume jamais."),
                card("core", BasicsLanguage.FRENCH, "fr_n3", pick(from, "nichts", "nothing"), "ne ... rien", "Je ne vois rien."),
                card("core", BasicsLanguage.FRENCH, "fr_n4", pick(from, "nicht mehr", "no longer / no more"), "ne ... plus", "Il n'y a plus de café."),
                card("core", BasicsLanguage.FRENCH, "fr_n5", pick(from, "niemand", "nobody"), "ne ... personne", "Je ne connais personne."),
                card("core", BasicsLanguage.FRENCH, "fr_n6", pick(from, "nur", "only"), "ne ... que", "Je n'ai que cinq euros."),
            ),
        )

        return listOf(tempus, endings, articles, prepositions, negation)
    }

    // -------------------------------------------------------------------------
    // GERMAN GRAMMAR
    // -------------------------------------------------------------------------
    private fun germanGrammar(from: BasicsLanguage): List<BasicsTopic> {
        val tempus = BasicsTopic(
            id = "grammar_tempus",
            section = BasicsSection.GRAMMAR,
            title = "Tempus",
            subtitle = "Präsens, Präteritum, Perfekt & Futur I",
            icon = BasicsIcon.SCHEDULE,
            subGroups = listOf(
                BasicsSubGroup("present", "Präsens"),
                BasicsSubGroup("past", "Präteritum & Perfekt"),
                BasicsSubGroup("future", "Futur I"),
            ),
            rules = listOf(
                GrammarRule(
                    title = "Präsens Endungen (e-st-t-en-t-en)",
                    summary = "Regular German verbs drop -en and add -e, -st, -t, -en, -t, -en.",
                    tableHeader = listOf("Person", "Endung", "machen", "sein", "haben"),
                    tableRows = listOf(
                        listOf("ich", "-e", "mache", "bin", "habe"),
                        listOf("du", "-st", "machst", "bist", "hast"),
                        listOf("er/sie/es", "-t", "macht", "ist", "hat"),
                        listOf("wir", "-en", "machen", "sind", "haben"),
                        listOf("ihr", "-t", "macht", "seid", "habt"),
                        listOf("sie/Sie", "-en", "machen", "sind", "haben"),
                    ),
                ),
            ),
            cards = listOf(
                card("tempus", BasicsLanguage.GERMAN, "de_p1", "I make (machen · Präsens)", "ich mache", "Stem + -e", "present"),
                card("tempus", BasicsLanguage.GERMAN, "de_p2", "you speak (sprechen · Präsens)", "du sprichst", "Vowel change e → i in du/er/sie/es", "present"),
                card("tempus", BasicsLanguage.GERMAN, "de_p3", "he drives (fahren · Präsens)", "er fährt", "Vowel change a → ä in du/er/sie/es", "present"),
                card("tempus", BasicsLanguage.GERMAN, "de_p4", "we are (sein · Präsens)", "wir sind", "sein: bin, bist, ist, sind, seid, sind", "present"),
                card("tempus", BasicsLanguage.GERMAN, "de_pa1", "I made (machen · Präteritum)", "ich machte", "Regular past: stem + -te", "past"),
                card("tempus", BasicsLanguage.GERMAN, "de_pa2", "I was (sein · Präteritum)", "ich war", "war, warst, war, waren, wart, waren", "past"),
                card("tempus", BasicsLanguage.GERMAN, "de_pa3", "I have made (machen · Perfekt)", "ich habe gemacht", "haben + ge-...-t", "past"),
                card("tempus", BasicsLanguage.GERMAN, "de_pa4", "I went / have gone (gehen · Perfekt)", "ich bin gegangen", "Motion/change of state uses sein!", "past"),
                card("tempus", BasicsLanguage.GERMAN, "de_f1", "I will go (gehen · Futur I)", "ich werde gehen", "werden (conjugated) + infinitive at end", "future"),
                card("tempus", BasicsLanguage.GERMAN, "de_f2", "we will learn (lernen · Futur I)", "wir werden lernen", "werden + infinitive", "future"),
            ),
        )

        val endings = BasicsTopic(
            id = "grammar_endings",
            section = BasicsSection.GRAMMAR,
            title = "Word Endings",
            subtitle = "Gender suffixes (-ung/-heit/-chen/-er) & plurals",
            icon = BasicsIcon.SPELLCHECK,
            rules = listOf(
                GrammarRule(
                    title = "Noun Gender by Ending",
                    summary = "Suffixes reliably predict der / die / das in German.",
                    tableHeader = listOf("Endings", "Article", "Examples"),
                    tableRows = listOf(
                        listOf("-ung, -heit, -keit, -schaft, -ion", "die (f.)", "die Zeitung, die Freiheit"),
                        listOf("-chen, -lein, -ment, -um", "das (n.)", "das Mädchen, das Zentrum"),
                        listOf("-ling, -ismus, -or, -ig", "der (m.)", "der Frühling, der Motor"),
                    ),
                ),
            ),
            cards = listOf(
                card("endings", BasicsLanguage.GERMAN, "de_e1", "Ending -ung (Zeitung, Wohnung)", "die (feminin)", "Always feminine: die Übung"),
                card("endings", BasicsLanguage.GERMAN, "de_e2", "Ending -heit / -keit (Freiheit, Möglichkeit)", "die (feminin)", "Always feminine"),
                card("endings", BasicsLanguage.GERMAN, "de_e3", "Ending -chen / -lein (Mädchen, Brötchen)", "das (neutrum)", "Diminutives are always neuter (das)"),
                card("endings", BasicsLanguage.GERMAN, "de_e4", "Ending -schaft (Freundschaft, Wirtschaft)", "die (feminin)", "Always feminine"),
                card("endings", BasicsLanguage.GERMAN, "de_e5", "Ending -ismus (Tourismus, Optimismus)", "der (maskulin)", "Always masculine"),
                card("endings", BasicsLanguage.GERMAN, "de_e6", "Ending -ment / -um (Instrument, Museum)", "das (neutrum)", "Almost always neuter"),
                card("endings", BasicsLanguage.GERMAN, "de_e7", "Plural of -ung nouns: die Zeitung →", "die Zeitungen", "-ung always adds -en"),
                card("endings", BasicsLanguage.GERMAN, "de_e8", "Plural of -chen nouns: das Mädchen →", "die Mädchen", "-chen stays unchanged in plural"),
            ),
        )

        val articles = BasicsTopic(
            id = "grammar_articles",
            section = BasicsSection.GRAMMAR,
            title = "Articles & Cases",
            subtitle = "Nominativ, Akkusativ, Dativ & Genitiv",
            icon = BasicsIcon.ARTICLE,
            rules = listOf(
                GrammarRule(
                    title = "Definite Articles by Case",
                    summary = "Only masculine changes in Akkusativ (der → den). Dativ plural adds -n to the noun too.",
                    tableHeader = listOf("Case", "Masc.", "Fem.", "Neut.", "Plural"),
                    tableRows = listOf(
                        listOf("Nominativ", "der", "die", "das", "die"),
                        listOf("Akkusativ", "den", "die", "das", "die"),
                        listOf("Dativ", "dem", "der", "dem", "den (+n)"),
                        listOf("Genitiv", "des", "der", "des", "der"),
                    ),
                ),
            ),
            cards = listOf(
                card("articles", BasicsLanguage.GERMAN, "de_a1", "Masculine Akkusativ (der Mann →)", "den Mann", "Ich sehe den Mann."),
                card("articles", BasicsLanguage.GERMAN, "de_a2", "Masculine Dativ (der Mann →)", "dem Mann", "Ich helfe dem Mann."),
                card("articles", BasicsLanguage.GERMAN, "de_a3", "Feminine Dativ (die Frau →)", "der Frau", "Ich gebe der Frau das Buch."),
                card("articles", BasicsLanguage.GERMAN, "de_a4", "Neuter Dativ (das Kind →)", "dem Kind", "Ich spiele mit dem Kind."),
                card("articles", BasicsLanguage.GERMAN, "de_a5", "Plural Dativ (die Freunde →)", "den Freunden", "Dativ plural: den + noun-n"),
                card("articles", BasicsLanguage.GERMAN, "de_a6", "Masculine Genitiv (der Vater →)", "des Vaters", "Masculine/neuter nouns add -(e)s"),
            ),
        )

        val prepositions = BasicsTopic(
            id = "grammar_prepositions",
            section = BasicsSection.GRAMMAR,
            title = "Prepositions",
            subtitle = "Akkusativ, Dativ & Wechselpräpositionen",
            icon = BasicsIcon.LINK,
            cards = listOf(
                card("prep", BasicsLanguage.GERMAN, "de_pr1", "für, durch, ohne, gegen, um → which case?", "Akkusativ", "Mnemonic: DOGFU"),
                card("prep", BasicsLanguage.GERMAN, "de_pr2", "mit, nach, aus, zu, von, bei, seit → which case?", "Dativ", "Always followed by Dativ"),
                card("prep", BasicsLanguage.GERMAN, "de_pr3", "in/auf/an + Wohin? (direction/movement)", "Akkusativ", "Ich gehe in den Park."),
                card("prep", BasicsLanguage.GERMAN, "de_pr4", "in/auf/an + Wo? (static location)", "Dativ", "Ich bin im (in dem) Park."),
                card("prep", BasicsLanguage.GERMAN, "de_pr5", "zu + dem / in + dem (contractions)", "zum / im", "Also: am, beim, vom, ins, ans"),
                card("prep", BasicsLanguage.GERMAN, "de_pr6", "because (sends verb to the end)", "weil", "weil ich keine Zeit habe"),
            ),
        )

        val core = BasicsTopic(
            id = "grammar_core",
            section = BasicsSection.GRAMMAR,
            title = "Word Order (Satzbau)",
            subtitle = "V2 rule, Nebensatz verb-final & TeKaMoLo",
            icon = BasicsIcon.COMPARE,
            cards = listOf(
                card("core", BasicsLanguage.GERMAN, "de_wo1", "Main clause verb position (Hauptsatz)", "Position 2 (V2)", "Heute gehe ich ins Kino."),
                card("core", BasicsLanguage.GERMAN, "de_wo2", "Subordinate clause with weil/dass/wenn", "Verb at the end", "Ich weiß, dass er heute kommt."),
                card("core", BasicsLanguage.GERMAN, "de_wo3", "Order of adverbials: Time, Cause, Manner, Place", "TeKaMoLo", "Temporal → Kausal → Modal → Lokal"),
                card("core", BasicsLanguage.GERMAN, "de_wo4", "Negating a noun (ein Buch →)", "kein Buch", "Use kein(e) instead of nicht ein"),
                card("core", BasicsLanguage.GERMAN, "de_wo5", "Separable verb in Präsens (aufstehen · ich)", "ich stehe auf", "Prefix moves to the end"),
            ),
        )

        return listOf(tempus, endings, articles, prepositions, core)
    }

    // -------------------------------------------------------------------------
    // ENGLISH GRAMMAR
    // -------------------------------------------------------------------------
    private fun englishGrammar(from: BasicsLanguage): List<BasicsTopic> {
        val tempus = BasicsTopic(
            id = "grammar_tempus",
            section = BasicsSection.GRAMMAR,
            title = "Tempus",
            subtitle = pick(from, "Simple/Progressive, Past, Present Perfect & Future", "Simple/Continuous, Past, Present Perfect & Future"),
            icon = BasicsIcon.SCHEDULE,
            subGroups = listOf(
                BasicsSubGroup("present", "Present"),
                BasicsSubGroup("past", "Past & Perfect"),
                BasicsSubGroup("future", "Future"),
            ),
            rules = listOf(
                GrammarRule(
                    title = pick(from, "Zeitformen im Überblick", "English Tenses Overview"),
                    summary = pick(
                        from,
                        "Simple Present = Gewohnheit (he works). Present Continuous = gerade jetzt (he is working). Simple Past = abgeschlossen (yesterday). Present Perfect = Bezug zur Gegenwart (since/for/ever).",
                        "Simple Present = habits. Continuous = right now. Past Simple = finished time. Present Perfect = connection to now.",
                    ),
                ),
            ),
            cards = listOf(
                card("tempus", BasicsLanguage.ENGLISH, "en_t1", pick(from, "er arbeitet (he · Simple Present)", "he works (3rd person -s)"), "he works", "He/she/it → + -s!", "present"),
                card("tempus", BasicsLanguage.ENGLISH, "en_t2", pick(from, "sie lernt gerade (Present Continuous)", "she is studying right now"), "she is studying", "be + verb-ing", "present"),
                card("tempus", BasicsLanguage.ENGLISH, "en_t3", pick(from, "er geht (go · 3. Person Sg.)", "he goes (go · 3rd person)"), "he goes", "-o/-ch/-sh/-ss/-x → + -es", "present"),
                card("tempus", BasicsLanguage.ENGLISH, "en_t4", pick(from, "ich ging gestern (go · Past Simple)", "I went yesterday (go · Past)"), "I went", "go → went → gone", "past"),
                card("tempus", BasicsLanguage.ENGLISH, "en_t5", pick(from, "ich habe gesehen (see · Present Perfect)", "I have seen (see · Present Perfect)"), "I have seen", "have/has + 3rd form (seen)", "past"),
                card("tempus", BasicsLanguage.ENGLISH, "en_t6", pick(from, "wir kauften (buy · Past Simple)", "we bought (buy · Past Simple)"), "we bought", "buy → bought → bought", "past"),
                card("tempus", BasicsLanguage.ENGLISH, "en_t7", pick(from, "er schrieb (write · Past Simple)", "he wrote (write · Past Simple)"), "he wrote", "write → wrote → written", "past"),
                card("tempus", BasicsLanguage.ENGLISH, "en_t8", pick(from, "ich werde helfen (spontan · will)", "I will help (spontaneous decision)"), "I will help", "will + infinitive", "future"),
                card("tempus", BasicsLanguage.ENGLISH, "en_t9", pick(from, "ich werde reisen (Plan · going to)", "I am going to travel (plan)"), "I am going to travel", "be + going to + infinitive", "future"),
            ),
        )

        val endings = BasicsTopic(
            id = "grammar_endings",
            section = BasicsSection.GRAMMAR,
            title = "Word Endings",
            subtitle = pick(from, "Plural (-s/-ies), Steigerung (-er/-est) & Adverbien (-ly)", "Plurals, comparatives (-er/-est) & adverbs (-ly)"),
            icon = BasicsIcon.SPELLCHECK,
            cards = listOf(
                card("endings", BasicsLanguage.ENGLISH, "en_e1", pick(from, "Plural: city →", "Plural: city →"), "cities", "Consonant + y → -ies"),
                card("endings", BasicsLanguage.ENGLISH, "en_e2", pick(from, "Plural: box / watch →", "Plural: box / watch →"), "boxes / watches", "-s/-x/-ch/-sh → + -es"),
                card("endings", BasicsLanguage.ENGLISH, "en_e3", pick(from, "Unregelmäßiger Plural: child →", "Irregular plural: child →"), "children", "Also: person → people, tooth → teeth"),
                card("endings", BasicsLanguage.ENGLISH, "en_e4", pick(from, "Komparativ / Superlativ: big →", "Comparative / Superlative: big →"), "bigger / biggest", "Short vowel + consonant doubles"),
                card("endings", BasicsLanguage.ENGLISH, "en_e5", pick(from, "Unregelmäßige Steigerung: good →", "Irregular comparison: good →"), "better / best", "bad → worse → worst"),
                card("endings", BasicsLanguage.ENGLISH, "en_e6", pick(from, "Adverb bilden: quick →", "Form adverb: quick →"), "quickly", "Adjective + -ly (happy → happily; good → well)"),
                card("endings", BasicsLanguage.ENGLISH, "en_e7", pick(from, "Substantiv-Suffix: happy → (Glück)", "Noun suffix: happy →"), "happiness", "-ness forms nouns from adjectives"),
            ),
        )

        val articles = BasicsTopic(
            id = "grammar_articles",
            section = BasicsSection.GRAMMAR,
            title = "Articles & Determiners",
            subtitle = "a vs. an, the, some/any, much/many",
            icon = BasicsIcon.ARTICLE,
            cards = listOf(
                card("articles", BasicsLanguage.ENGLISH, "en_a1", pick(from, "___ apple / ___ hour (Vokallaut)", "___ apple / ___ hour (vowel sound)"), "an", "Use 'an' before vowel SOUNDS (an hour, a university)"),
                card("articles", BasicsLanguage.ENGLISH, "en_a2", pick(from, "___ university (Konsonantenlaut /j/)", "___ university (consonant sound)"), "a", "Starts with /j/ sound → a university"),
                card("articles", BasicsLanguage.ENGLISH, "en_a3", pick(from, "etwas / einige (Aussagesatz)", "some (positive statements)"), "some", "I have some time."),
                card("articles", BasicsLanguage.ENGLISH, "en_a4", pick(from, "irgendwelche (Frage & Verneinung)", "any (questions & negatives)"), "any", "Do you have any questions?"),
                card("articles", BasicsLanguage.ENGLISH, "en_a5", pick(from, "viel (unzählbar: Wasser, Zeit)", "much (uncountable nouns)"), "much", "How much water?"),
                card("articles", BasicsLanguage.ENGLISH, "en_a6", pick(from, "viele (zählbar: Bücher, Freunde)", "many (countable plural nouns)"), "many", "How many books?"),
            ),
        )

        val prepositions = BasicsTopic(
            id = "grammar_prepositions",
            section = BasicsSection.GRAMMAR,
            title = "Prepositions",
            subtitle = "in / on / at, since vs. for",
            icon = BasicsIcon.LINK,
            cards = listOf(
                card("prep", BasicsLanguage.ENGLISH, "en_pr1", pick(from, "___ 8 o'clock / ___ night (genaue Zeit)", "___ 8 o'clock / ___ night (exact time)"), "at", "at for exact times & points"),
                card("prep", BasicsLanguage.ENGLISH, "en_pr2", pick(from, "___ Monday / ___ May 5th (Tag / Datum)", "___ Monday / ___ May 5th (days & dates)"), "on", "on for days and dates"),
                card("prep", BasicsLanguage.ENGLISH, "en_pr3", pick(from, "___ July / ___ 2026 (Monat / Jahr)", "___ July / ___ 2026 (months & years)"), "in", "in for months, years, seasons"),
                card("prep", BasicsLanguage.ENGLISH, "en_pr4", pick(from, "seit 2020 (Zeitpunkt)", "since 2020 (starting point)"), "since", "since + point in time"),
                card("prep", BasicsLanguage.ENGLISH, "en_pr5", pick(from, "seit drei Jahren (Zeitspanne)", "for three years (duration)"), "for", "for + duration"),
            ),
        )

        val core = BasicsTopic(
            id = "grammar_core",
            section = BasicsSection.GRAMMAR,
            title = "Auxiliaries & Questions",
            subtitle = "do/does/did, modal verbs & word order",
            icon = BasicsIcon.COMPARE,
            cards = listOf(
                card("core", BasicsLanguage.ENGLISH, "en_c1", pick(from, "Spricht er Spanisch? (Frage im Präsens)", "Does he speak Spanish?"), "Does he speak Spanish?", "does + base verb (no -s on speak)"),
                card("core", BasicsLanguage.ENGLISH, "en_c2", pick(from, "Ich wusste es nicht. (Past Negative)", "I didn't know."), "I didn't know.", "didn't + base verb"),
                card("core", BasicsLanguage.ENGLISH, "en_c3", pick(from, "Satzstellung: Ort vor Zeit", "Word order: place before time"), "Place before Time", "I went to the cinema yesterday."),
                card("core", BasicsLanguage.ENGLISH, "en_c4", pick(from, "Modalverben: er kann (kein -s!)", "Modal verb: he can (no -s)"), "he can", "can, must, should never take -s"),
            ),
        )

        return listOf(tempus, endings, articles, prepositions, core)
    }

    // -------------------------------------------------------------------------
    // ITALIAN GRAMMAR
    // -------------------------------------------------------------------------
    private fun italianGrammar(from: BasicsLanguage): List<BasicsTopic> {
        val tempus = BasicsTopic(
            id = "grammar_tempus",
            section = BasicsSection.GRAMMAR,
            title = "Tempus",
            subtitle = "Presente, Passato Prossimo, Imperfetto & Futuro",
            icon = BasicsIcon.SCHEDULE,
            subGroups = listOf(
                BasicsSubGroup("present", "Presente"),
                BasicsSubGroup("past", "Passato & Imperfetto"),
                BasicsSubGroup("future", "Futuro"),
            ),
            rules = listOf(
                GrammarRule(
                    title = "Presente (-are, -ere, -ire)",
                    summary = pick(
                        from,
                        "Stamm + Endung (-o, -i, -a/-e, -iamo, -ate/-ete/-ite, -ano/-ono).",
                        "Drop -are / -ere / -ire and attach the person ending.",
                    ),
                    tableHeader = listOf("Person", "-are (parlare)", "-ere (prendere)", "-ire (dormire)"),
                    tableRows = listOf(
                        listOf("io", "-o", "-o", "-o"),
                        listOf("tu", "-i", "-i", "-i"),
                        listOf("lui / lei", "-a", "-e", "-e"),
                        listOf("noi", "-iamo", "-iamo", "-iamo"),
                        listOf("voi", "-ate", "-ete", "-ite"),
                        listOf("loro", "-ano", "-ono", "-ono"),
                    ),
                ),
            ),
            cards = listOf(
                card("tempus", BasicsLanguage.ITALIAN, "it_p1", pick(from, "ich spreche (parlare · Presente)", "I speak (parlare · Presente)"), "parlo", "-are → -o", "present"),
                card("tempus", BasicsLanguage.ITALIAN, "it_p2", pick(from, "wir sprechen (parlare · Presente)", "we speak (parlare · Presente)"), "parliamo", "-iamo for all three verb classes!", "present"),
                card("tempus", BasicsLanguage.ITALIAN, "it_p3", pick(from, "er nimmt (prendere · Presente)", "he takes (prendere · Presente)"), "prende", "-ere → -e", "present"),
                card("tempus", BasicsLanguage.ITALIAN, "it_p4", pick(from, "ich bin / ich habe (essere / avere)", "I am / I have (essere / avere)"), "sono / ho", "sono, sei, è, siamo, siete, sono", "present"),
                card("tempus", BasicsLanguage.ITALIAN, "it_pa1", pick(from, "ich habe gesprochen (Passato Prossimo)", "I spoke (Passato Prossimo)"), "ho parlato", "avere + -ato", "past"),
                card("tempus", BasicsLanguage.ITALIAN, "it_pa2", pick(from, "ich bin gegangen (andare · Passato)", "I went (andare · Passato Prossimo)"), "sono andato", "Motion verbs take essere (+ gender agreement)", "past"),
                card("tempus", BasicsLanguage.ITALIAN, "it_pa3", pick(from, "ich sprach oft (Imperfetto)", "I used to speak (Imperfetto)"), "parlavo", "-vo, -vi, -va, -vamo, -vate, -vano", "past"),
                card("tempus", BasicsLanguage.ITALIAN, "it_f1", pick(from, "ich werde sprechen (Futuro Semplice)", "I will speak (Futuro Semplice)"), "parlerò", "-are changes a → e before -rò", "future"),
                card("tempus", BasicsLanguage.ITALIAN, "it_f2", pick(from, "wir werden sehen (vedere · Futuro)", "we will see (vedere · Futuro)"), "vedremo", "vedr- + -emo", "future"),
            ),
        )

        val endings = BasicsTopic(
            id = "grammar_endings",
            section = BasicsSection.GRAMMAR,
            title = "Word Endings",
            subtitle = "-o → -i, -a → -e, -e → -i & gender rules",
            icon = BasicsIcon.SPELLCHECK,
            rules = listOf(
                GrammarRule(
                    title = pick(from, "Singular → Plural Endungen", "Singular → Plural Endings"),
                    summary = pick(
                        from,
                        "Maskulin -o → -i (libri), Feminin -a → -e (case), -e → -i (notti). -zione und -tà sind immer feminin.",
                        "Masc. -o → -i, Fem. -a → -e, -e → -i. -zione and -tà are always feminine.",
                    ),
                ),
            ),
            cards = listOf(
                card("endings", BasicsLanguage.ITALIAN, "it_e1", pick(from, "Plural: il libro →", "Plural: il libro →"), "i libri", "-o → -i"),
                card("endings", BasicsLanguage.ITALIAN, "it_e2", pick(from, "Plural: la casa →", "Plural: la casa →"), "le case", "-a → -e"),
                card("endings", BasicsLanguage.ITALIAN, "it_e3", pick(from, "Plural: la notte →", "Plural: la notte →"), "le notti", "-e → -i (m. & f.)"),
                card("endings", BasicsLanguage.ITALIAN, "it_e4", pick(from, "Endung -zione / -tà (stazione, città)", "Ending -zione / -tà (stazione, città)"), "la (feminin)", "città stays unchanged in plural (le città)"),
                card("endings", BasicsLanguage.ITALIAN, "it_e5", pick(from, "Griechisches -ma (problema, tema)", "Greek -ma (problema, tema)"), "il (maskulin)", "il problema → i problemi"),
                card("endings", BasicsLanguage.ITALIAN, "it_e6", pick(from, "Plural auf -ca: l'amica →", "Plural in -ca: l'amica →"), "le amiche", "Adds h to keep hard /k/ sound"),
            ),
        )

        val articles = BasicsTopic(
            id = "grammar_articles",
            section = BasicsSection.GRAMMAR,
            title = "Articles & Prepositions",
            subtitle = "il/lo/l'/la, i/gli/le & al/del/nel",
            icon = BasicsIcon.ARTICLE,
            cards = listOf(
                card("articles", BasicsLanguage.ITALIAN, "it_a1", pick(from, "der (Standard mask. Sg.)", "the (standard masc. sg.)"), "il", "il libro (pl. i libri)"),
                card("articles", BasicsLanguage.ITALIAN, "it_a2", pick(from, "der (vor s+Konsonant, z, gn, ps)", "the (before s+consonant, z)"), "lo", "lo studente, lo zaino (pl. gli)"),
                card("articles", BasicsLanguage.ITALIAN, "it_a3", pick(from, "die (fem. Sg. / Pl.)", "the (fem. sg. / pl.)"), "la / le", "la casa / le case"),
                card("articles", BasicsLanguage.ITALIAN, "it_a4", pick(from, "a + il / in + il", "a + il / in + il"), "al / nel", "al mare, nel parco"),
                card("articles", BasicsLanguage.ITALIAN, "it_a5", pick(from, "di + il / su + il", "di + il / su + il"), "del / sul", "sul tavolo"),
            ),
        )

        val prepositions = BasicsTopic(
            id = "grammar_prepositions",
            section = BasicsSection.GRAMMAR,
            title = "Prepositions",
            subtitle = "a, in, da, di, per, con, su",
            icon = BasicsIcon.LINK,
            cards = listOf(
                card("prep", BasicsLanguage.ITALIAN, "it_p1", pick(from, "in / nach (Städte: nach Rom)", "in / to (cities: to Rome)"), "a", "a Roma, a casa"),
                card("prep", BasicsLanguage.ITALIAN, "it_p2", pick(from, "in / nach (Länder: nach Italien)", "in / to (countries: to Italy)"), "in", "in Italia, in treno"),
                card("prep", BasicsLanguage.ITALIAN, "it_p3", pick(from, "von / seit / bei (Person)", "from / since / at (person's place)"), "da", "vengo da Berlino, dal medico"),
                card("prep", BasicsLanguage.ITALIAN, "it_p4", pick(from, "für / durch", "for / through"), "per", "per te"),
                card("prep", BasicsLanguage.ITALIAN, "it_p5", pick(from, "mit / ohne", "with / without"), "con / senza", "con latte, senza zucchero"),
            ),
        )

        val core = BasicsTopic(
            id = "grammar_core",
            section = BasicsSection.GRAMMAR,
            title = "Essere vs. Stare",
            subtitle = pick(from, "Sein, Befinden & Verlaufsform", "Being, well-being & progressive actions"),
            icon = BasicsIcon.COMPARE,
            cards = listOf(
                card("core", BasicsLanguage.ITALIAN, "it_c1", pick(from, "Wie geht es dir? (stare)", "How are you? (stare)"), "Come stai?", "stare for health & well-being"),
                card("core", BasicsLanguage.ITALIAN, "it_c2", pick(from, "Ich bin in Rom. (essere)", "I am in Rome. (essere)"), "Sono a Roma.", "Unlike Spanish, Italian uses essere for location!"),
                card("core", BasicsLanguage.ITALIAN, "it_c3", pick(from, "Ich esse gerade. (stare + Gerundio)", "I am eating right now."), "Sto mangiando.", "stare + -ando / -endo"),
                card("core", BasicsLanguage.ITALIAN, "it_c4", pick(from, "Es gibt (Sg. / Pl.)", "There is / There are"), "c'è / ci sono", "C'è un problema. Ci sono due libri."),
            ),
        )

        return listOf(tempus, endings, articles, prepositions, core)
    }

    // -------------------------------------------------------------------------
    // PORTUGUESE GRAMMAR
    // -------------------------------------------------------------------------
    private fun portugueseGrammar(from: BasicsLanguage): List<BasicsTopic> {
        val tempus = BasicsTopic(
            id = "grammar_tempus",
            section = BasicsSection.GRAMMAR,
            title = "Tempus",
            subtitle = "Presente, Pretérito Perfeito, Imperfeito & Futuro",
            icon = BasicsIcon.SCHEDULE,
            subGroups = listOf(
                BasicsSubGroup("present", "Presente"),
                BasicsSubGroup("past", "Perfeito & Imperfeito"),
                BasicsSubGroup("future", "Futuro"),
            ),
            rules = listOf(
                GrammarRule(
                    title = "Presente (-ar, -er, -ir)",
                    summary = pick(
                        from,
                        "Endungen im Presente für eu, você/ele/ela, nós, vocês/eles.",
                        "Present endings for eu, você/ele/ela, nós, vocês/eles.",
                    ),
                    tableHeader = listOf("Person", "-ar (falar)", "-er (comer)", "-ir (abrir)"),
                    tableRows = listOf(
                        listOf("eu", "-o", "-o", "-o"),
                        listOf("você / ele / ela", "-a", "-e", "-e"),
                        listOf("nós", "-amos", "-emos", "-imos"),
                        listOf("vocês / eles", "-am", "-em", "-em"),
                    ),
                ),
            ),
            cards = listOf(
                card("tempus", BasicsLanguage.PORTUGUESE, "pt_p1", pick(from, "ich spreche (falar · Presente)", "I speak (falar · Presente)"), "falo", "-ar → -o", "present"),
                card("tempus", BasicsLanguage.PORTUGUESE, "pt_p2", pick(from, "wir essen (comer · Presente)", "we eat (comer · Presente)"), "comemos", "-er → -emos", "present"),
                card("tempus", BasicsLanguage.PORTUGUESE, "pt_p3", pick(from, "ich habe (ter · Presente)", "I have (ter · Presente)"), "tenho", "ter: tenho, tem, temos, têm", "present"),
                card("tempus", BasicsLanguage.PORTUGUESE, "pt_pa1", pick(from, "ich sprach (falar · Perfeito)", "I spoke (falar · Perfeito)"), "falei", "-ar → -ei (eu)", "past"),
                card("tempus", BasicsLanguage.PORTUGUESE, "pt_pa2", pick(from, "er sprach (falar · Perfeito)", "he spoke (falar · Perfeito)"), "falou", "-ar → -ou (ele/você)", "past"),
                card("tempus", BasicsLanguage.PORTUGUESE, "pt_pa3", pick(from, "ich sprach oft (Imperfeito)", "I used to speak (Imperfeito)"), "falava", "-ar → -ava", "past"),
                card("tempus", BasicsLanguage.PORTUGUESE, "pt_f1", pick(from, "ich werde sprechen (ir + Inf.)", "I am going to speak"), "vou falar", "Most common everyday future in Portuguese", "future"),
                card("tempus", BasicsLanguage.PORTUGUESE, "pt_f2", pick(from, "ich werde sprechen (Futuro Simples)", "I will speak (Futuro Simples)"), "falarei", "Infinitive + -ei, -á, -emos, -ão", "future"),
            ),
        )

        val endings = BasicsTopic(
            id = "grammar_endings",
            section = BasicsSection.GRAMMAR,
            title = "Word Endings",
            subtitle = "-o/-a, -ção → -ções, -dade & -inho/-inha",
            icon = BasicsIcon.SPELLCHECK,
            cards = listOf(
                card("endings", BasicsLanguage.PORTUGUESE, "pt_e1", pick(from, "Endung -ção / -dade (nação, cidade)", "Ending -ção / -dade (nação, cidade)"), "a (feminin)", "Always feminine: a informação, a verdade"),
                card("endings", BasicsLanguage.PORTUGUESE, "pt_e2", pick(from, "Plural auf -ção: a estação →", "Plural in -ção: a estação →"), "as estações", "-ção → -ções (most common)"),
                card("endings", BasicsLanguage.PORTUGUESE, "pt_e3", pick(from, "Plural auf -m: o homem →", "Plural in -m: o homem →"), "os homens", "-m → -ns"),
                card("endings", BasicsLanguage.PORTUGUESE, "pt_e4", pick(from, "Plural auf -l: o hotel →", "Plural in -l: o hotel →"), "os hotéis", "-al/-el/-ol → -ais/-éis/-óis"),
                card("endings", BasicsLanguage.PORTUGUESE, "pt_e5", pick(from, "Verkleinerung: café →", "Diminutive: café →"), "cafezinho", "-inho/-inha or -zinho/-zinha"),
            ),
        )

        val articles = BasicsTopic(
            id = "grammar_articles",
            section = BasicsSection.GRAMMAR,
            title = "Articles & Contractions",
            subtitle = "o/a/os/as, do/da, no/na, ao, pelo",
            icon = BasicsIcon.ARTICLE,
            cards = listOf(
                card("articles", BasicsLanguage.PORTUGUESE, "pt_a1", pick(from, "der / die (Sg.)", "the (m. / f. sg.)"), "o / a", "o livro, a casa (pl. os / as)"),
                card("articles", BasicsLanguage.PORTUGUESE, "pt_a2", pick(from, "de + o / de + a", "of the (m. / f.)"), "do / da", "do Brasil, da cidade"),
                card("articles", BasicsLanguage.PORTUGUESE, "pt_a3", pick(from, "em + o / em + a", "in / on the (m. / f.)"), "no / na", "no parque, na mesa"),
                card("articles", BasicsLanguage.PORTUGUESE, "pt_a4", pick(from, "a + o / a + a", "to the (m. / f.)"), "ao / à", "Vou ao cinema / à praia."),
                card("articles", BasicsLanguage.PORTUGUESE, "pt_a5", pick(from, "por + o / por + a", "by / through the"), "pelo / pela", "obrigado pela ajuda"),
            ),
        )

        val prepositions = BasicsTopic(
            id = "grammar_prepositions",
            section = BasicsSection.GRAMMAR,
            title = "Prepositions",
            subtitle = "por vs. para, em, de, com, sem, até",
            icon = BasicsIcon.LINK,
            cards = listOf(
                card("prep", BasicsLanguage.PORTUGUESE, "pt_p1", pick(from, "für (Empfänger / Ziel)", "for (recipient / destination)"), "para", "para você, vou para Lisboa"),
                card("prep", BasicsLanguage.PORTUGUESE, "pt_p2", pick(from, "durch / wegen / Dank", "through / because of / thanks for"), "por", "obrigado por tudo"),
                card("prep", BasicsLanguage.PORTUGUESE, "pt_p3", pick(from, "in / auf / an", "in / on / at"), "em", "em casa (contracts to no/na with article)"),
                card("prep", BasicsLanguage.PORTUGUESE, "pt_p4", pick(from, "mit / ohne", "with / without"), "com / sem", "com leite, sem açúcar"),
                card("prep", BasicsLanguage.PORTUGUESE, "pt_p5", pick(from, "bis", "until"), "até", "até logo, até amanhã"),
            ),
        )

        val core = BasicsTopic(
            id = "grammar_core",
            section = BasicsSection.GRAMMAR,
            title = "Ser vs. Estar",
            subtitle = pick(from, "Dauerhafte Eigenschaft vs. Zustand", "Permanent traits vs. temporary states"),
            icon = BasicsIcon.COMPARE,
            cards = listOf(
                card("core", BasicsLanguage.PORTUGUESE, "pt_c1", pick(from, "Ich bin aus Deutschland. (Herkunft)", "I am from Germany."), "Sou da Alemanha.", "Origin → ser"),
                card("core", BasicsLanguage.PORTUGUESE, "pt_c2", pick(from, "Ich bin müde. (Zustand)", "I am tired."), "Estou cansado.", "Temporary state → estar"),
                card("core", BasicsLanguage.PORTUGUESE, "pt_c3", pick(from, "Ich lerne gerade. (Verlaufsform)", "I am studying right now."), "Estou estudando.", "Brazil: estar + -ndo; Portugal: estar a + inf."),
                card("core", BasicsLanguage.PORTUGUESE, "pt_c4", pick(from, "Wo ist der Bahnhof? (fester Ort)", "Where is the station? (fixed place)"), "Onde fica a estação?", "Portuguese often uses ficar for fixed locations!"),
            ),
        )

        return listOf(tempus, endings, articles, prepositions, core)
    }
}
