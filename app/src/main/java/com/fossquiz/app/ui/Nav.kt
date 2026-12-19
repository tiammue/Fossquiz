package com.fossquiz.app.ui

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.widthIn
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.navigation.NavHostController
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.fossquiz.app.ai.AiClient
import com.fossquiz.app.ai.AiSettingsManager
import com.fossquiz.app.data.AppSettings
import com.fossquiz.app.data.StudyRepository
import com.fossquiz.app.spanish.SpanishVocabRepository
import com.fossquiz.app.sync.SyncManager
import com.fossquiz.app.sync.SyncSettingsManager
import com.fossquiz.app.ui.basics.BasicsRoute
import com.fossquiz.app.ui.basics.BasicsTopicRoute
import com.fossquiz.app.ui.difficult.DifficultWordsRoute
import com.fossquiz.app.ui.edit.EditRoute
import com.fossquiz.app.ui.history.HistoryRoute
import com.fossquiz.app.ui.home.HomeRoute
import com.fossquiz.app.ui.imports.ImportRoute
import com.fossquiz.app.ui.server.WebServerRoute
import com.fossquiz.app.ui.set.SetRoute
import com.fossquiz.app.ui.settings.SettingsRoute
import com.fossquiz.app.ui.spanish.SpanishDeckRoute
import com.fossquiz.app.ui.spanish.SpanishReviewRoute
import com.fossquiz.app.ui.study.FlashcardRoute
import com.fossquiz.app.ui.study.LearnRoute
import com.fossquiz.app.ui.study.MatchRoute
import com.fossquiz.app.ui.study.StudySource
import com.fossquiz.app.ui.study.TestRoute
import com.fossquiz.app.update.UpdateChecker

object Routes {
    const val Home = "home"
    const val Basics = "basics"
    const val Import = "import"
    const val WebServer = "webserver"
    const val Settings = "settings"
    const val SpanishSrs = "spanish_srs"
    fun basicsTopic(topicId: String, fromLang: String, toLang: String) =
        "basics_topic/$topicId/$fromLang/$toLang"
    fun studyBasics(
        mode: String,
        topicId: String,
        fromLang: String,
        toLang: String,
        subGroupId: String? = null,
    ): String = if (subGroupId.isNullOrBlank()) {
        "study_basics/$mode/$topicId/$fromLang/$toLang"
    } else {
        "study_basics/$mode/$topicId/$fromLang/$toLang?subGroup=$subGroupId"
    }
    fun spanishReview(practiceAhead: Boolean = false) = "spanish_srs/review?practiceAhead=$practiceAhead"
    fun edit(id: String) = "edit/$id"
    fun set(id: String) = "set/$id"
    fun flash(id: String, missed: Boolean = false) =
        if (missed) "flash/$id?missed=true" else "flash/$id"
    fun learn(id: String) = "learn/$id"
    fun match(id: String) = "match/$id"
    fun test(id: String) = "test/$id"
    fun history(setId: String? = null) = if (setId != null) "history?setId=$setId" else "history"
    fun difficult(setId: String? = null) = if (setId != null) "difficult?setId=$setId" else "difficult"
    fun studyMulti(mode: String, setIds: List<String>) = "study_multi/$mode/${setIds.joinToString(",")}"
    fun studyDifficult(mode: String, setId: String? = null) =
        if (setId != null) "study_difficult/$mode?setId=$setId" else "study_difficult/$mode"
}

private fun NavHostController.openSet(id: String, popImport: Boolean = false) {
    navigate(Routes.set(id)) {
        launchSingleTop = true
        if (popImport) {
            popUpTo(Routes.Import) { inclusive = true }
        }
    }
}

@Composable
fun FossquizNav(
    repository: StudyRepository,
    spanishRepository: SpanishVocabRepository,
    updateChecker: UpdateChecker,
    appSettings: AppSettings,
    aiSettingsManager: AiSettingsManager,
    aiClient: AiClient,
    syncSettingsManager: SyncSettingsManager,
    syncManager: SyncManager,
    startDestination: String = Routes.Home,
    openRoute: String? = null,
    onRouteConsumed: () -> Unit = {},
) {
    val nav = rememberNavController()

    LaunchedEffect(openRoute) {
        if (!openRoute.isNullOrBlank() && openRoute != Routes.Home) {
            nav.navigate(openRoute) {
                launchSingleTop = true
            }
            onRouteConsumed()
        }
    }

    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
        Box(modifier = Modifier.widthIn(max = 760.dp).fillMaxSize()) {
            NavHost(navController = nav, startDestination = startDestination) {
                composable(Routes.Home) {
                    HomeRoute(
                        repository = repository,
                        spanishRepository = spanishRepository,
                        syncSettingsManager = syncSettingsManager,
                        syncManager = syncManager,
                        nav = nav,
                        onOpenSet = { id -> nav.openSet(id) },
                        onOpenSpanishSrs = {
                            nav.navigate(Routes.SpanishSrs) {
                                launchSingleTop = true
                            }
                        },
                        onCreate = {
                            nav.navigate(Routes.edit("new")) {
                                launchSingleTop = true
                            }
                        },
                        onImport = {
                            nav.navigate(Routes.Import) {
                                launchSingleTop = true
                            }
                        },
                        onWebServer = {
                            nav.navigate(Routes.WebServer) {
                                launchSingleTop = true
                            }
                        },
                        onSettings = {
                            nav.navigate(Routes.Settings) {
                                launchSingleTop = true
                            }
                        },
                        onHistory = { setId ->
                            nav.navigate(Routes.history(setId)) {
                                launchSingleTop = true
                            }
                        },
                        onDifficultWords = {
                            nav.navigate(Routes.difficult(null)) {
                                launchSingleTop = true
                            }
                        },
                        onBasics = {
                            nav.navigate(Routes.Basics) {
                                launchSingleTop = true
                            }
                        },
                        onStudyMulti = { mode, setIds ->
                            if (setIds.size == 1) {
                                val id = setIds.first()
                                val route = when (mode) {
                                    "flash" -> Routes.flash(id)
                                    "learn" -> Routes.learn(id)
                                    "match" -> Routes.match(id)
                                    else -> Routes.test(id)
                                }
                                nav.navigate(route) { launchSingleTop = true }
                            } else if (setIds.size > 1) {
                                nav.navigate(Routes.studyMulti(mode, setIds)) {
                                    launchSingleTop = true
                                }
                            }
                        },
                    )
                }
                composable(Routes.Import) {
                    ImportRoute(
                        repository = repository,
                        onBack = { nav.popBackStack() },
                        onImported = { ids ->
                            when {
                                ids.isEmpty() -> nav.popBackStack()
                                ids.size == 1 -> nav.openSet(ids.first(), popImport = true)
                                else -> {
                                    runCatching {
                                        nav.getBackStackEntry(Routes.Home)
                                            .savedStateHandle["importedCount"] = ids.size
                                    }
                                    nav.popBackStack()
                                }
                            }
                        },
                    )
                }
                composable(Routes.WebServer) {
                    WebServerRoute(
                        onBack = { nav.popBackStack() },
                    )
                }
                composable(Routes.Basics) {
                    BasicsRoute(
                        onBack = { nav.popBackStack() },
                        onOpenTopic = { topicId, fromLang, toLang ->
                            nav.navigate(Routes.basicsTopic(topicId, fromLang.code, toLang.code)) {
                                launchSingleTop = true
                            }
                        },
                    )
                }
                composable(
                    route = "basics_topic/{topicId}/{fromLang}/{toLang}",
                    arguments = listOf(
                        navArgument("topicId") { type = NavType.StringType },
                        navArgument("fromLang") { type = NavType.StringType },
                        navArgument("toLang") { type = NavType.StringType },
                    ),
                ) { entry ->
                    val topicId = entry.arguments?.getString("topicId").orEmpty()
                    val fromLang = entry.arguments?.getString("fromLang").orEmpty()
                    val toLang = entry.arguments?.getString("toLang").orEmpty()
                    BasicsTopicRoute(
                        repository = repository,
                        topicId = topicId,
                        initialFromCode = fromLang,
                        initialToCode = toLang,
                        onBack = { nav.popBackStack() },
                        onOpenSavedSet = { savedId -> nav.openSet(savedId) },
                        onStudy = { mode, id, from, to, subGroupId ->
                            nav.navigate(
                                Routes.studyBasics(mode, id, from.code, to.code, subGroupId),
                            ) {
                                launchSingleTop = true
                            }
                        },
                    )
                }
                composable(
                    route = "study_basics/{mode}/{topicId}/{fromLang}/{toLang}?subGroup={subGroup}",
                    arguments = listOf(
                        navArgument("mode") { type = NavType.StringType },
                        navArgument("topicId") { type = NavType.StringType },
                        navArgument("fromLang") { type = NavType.StringType },
                        navArgument("toLang") { type = NavType.StringType },
                        navArgument("subGroup") {
                            type = NavType.StringType
                            nullable = true
                            defaultValue = null
                        },
                    ),
                ) { entry ->
                    val mode = entry.arguments?.getString("mode").orEmpty()
                    val topicId = entry.arguments?.getString("topicId").orEmpty()
                    val fromLang = entry.arguments?.getString("fromLang").orEmpty()
                    val toLang = entry.arguments?.getString("toLang").orEmpty()
                    val subGroup = entry.arguments?.getString("subGroup")
                    val source = StudySource.Basics(
                        topicId = topicId,
                        fromLangCode = fromLang,
                        toLangCode = toLang,
                        subGroupId = subGroup,
                    )
                    when (mode) {
                        "flash" -> FlashcardRoute(repository, source, onBack = { nav.popBackStack() })
                        "learn" -> LearnRoute(repository, source, onBack = { nav.popBackStack() })
                        "match" -> MatchRoute(repository, source, onBack = { nav.popBackStack() })
                        else -> TestRoute(repository, source, onBack = { nav.popBackStack() })
                    }
                }
                composable(Routes.SpanishSrs) {
                    SpanishDeckRoute(
                        repository = spanishRepository,
                        appSettings = appSettings,
                        onBack = { nav.popBackStack() },
                        onStartReview = { practiceAhead ->
                            nav.navigate(Routes.spanishReview(practiceAhead)) {
                                launchSingleTop = true
                            }
                        },
                    )
                }
                composable(
                    route = "spanish_srs/review?practiceAhead={practiceAhead}",
                    arguments = listOf(
                        navArgument("practiceAhead") {
                            type = NavType.BoolType
                            defaultValue = false
                        },
                    ),
                ) { entry ->
                    val practiceAhead = entry.arguments?.getBoolean("practiceAhead") ?: false
                    SpanishReviewRoute(
                        repository = spanishRepository,
                        practiceAhead = practiceAhead,
                        onBack = { nav.popBackStack() },
                    )
                }
                composable(Routes.Settings) {
                    SettingsRoute(
                        appSettings = appSettings,
                        aiSettingsManager = aiSettingsManager,
                        aiClient = aiClient,
                        syncSettingsManager = syncSettingsManager,
                        syncManager = syncManager,
                        updateChecker = updateChecker,
                        onBack = { nav.popBackStack() },
                        onWebServer = {
                            nav.navigate(Routes.WebServer) {
                                launchSingleTop = true
                            }
                        },
                    )
                }
                composable(
                    route = "difficult?setId={setId}",
                    arguments = listOf(
                        navArgument("setId") {
                            type = NavType.StringType
                            nullable = true
                            defaultValue = null
                        },
                    ),
                ) { entry ->
                    val setId = entry.arguments?.getString("setId")
                    DifficultWordsRoute(
                        repository = repository,
                        initialSetId = setId,
                        onBack = { nav.popBackStack() },
                        onFlashcards = { filterId ->
                            nav.navigate(Routes.studyDifficult("flash", filterId)) { launchSingleTop = true }
                        },
                        onLearn = { filterId ->
                            nav.navigate(Routes.studyDifficult("learn", filterId)) { launchSingleTop = true }
                        },
                        onMatch = { filterId ->
                            nav.navigate(Routes.studyDifficult("match", filterId)) { launchSingleTop = true }
                        },
                        onTest = { filterId ->
                            nav.navigate(Routes.studyDifficult("test", filterId)) { launchSingleTop = true }
                        },
                    )
                }
                composable(
                    route = "history?setId={setId}",
                    arguments = listOf(
                        navArgument("setId") {
                            type = NavType.StringType
                            nullable = true
                            defaultValue = null
                        },
                    ),
                ) { entry ->
                    val setId = entry.arguments?.getString("setId")
                    HistoryRoute(
                        repository = repository,
                        initialSetId = setId,
                        onBack = { nav.popBackStack() },
                    )
                }
                composable(
                    route = "edit/{setId}",
                    arguments = listOf(navArgument("setId") { type = NavType.StringType }),
                ) { entry ->
                    val raw = entry.arguments?.getString("setId")
                    val setId = raw?.takeUnless { it == "new" }
                    EditRoute(
                        repository = repository,
                        aiSettingsManager = aiSettingsManager,
                        aiClient = aiClient,
                        setId = setId,
                        onBack = { nav.popBackStack() },
                        onOpenSettings = {
                            nav.navigate(Routes.Settings) {
                                launchSingleTop = true
                            }
                        },
                        onSaved = { id ->
                            if (setId == null) {
                                nav.navigate(Routes.set(id)) {
                                    launchSingleTop = true
                                    popUpTo(Routes.edit("new")) { inclusive = true }
                                }
                            } else {
                                nav.popBackStack()
                            }
                        },
                    )
                }
                composable(
                    route = "set/{setId}",
                    arguments = listOf(navArgument("setId") { type = NavType.StringType }),
                ) { entry ->
                    val setId = entry.arguments?.getString("setId").orEmpty()
                    SetRoute(
                        repository = repository,
                        setId = setId,
                        onBack = { nav.popBackStack() },
                        onEdit = {
                            nav.navigate(Routes.edit(setId)) {
                                launchSingleTop = true
                            }
                        },
                        onFlashcards = {
                            nav.navigate(Routes.flash(setId)) { launchSingleTop = true }
                        },
                        onFlashcardsMissed = {
                            nav.navigate(Routes.flash(setId, missed = true)) { launchSingleTop = true }
                        },
                        onDifficultWords = {
                            nav.navigate(Routes.difficult(setId)) { launchSingleTop = true }
                        },
                        onLearn = {
                            nav.navigate(Routes.learn(setId)) { launchSingleTop = true }
                        },
                        onMatch = {
                            nav.navigate(Routes.match(setId)) { launchSingleTop = true }
                        },
                        onTest = {
                            nav.navigate(Routes.test(setId)) { launchSingleTop = true }
                        },
                        onHistory = {
                            nav.navigate(Routes.history(setId)) { launchSingleTop = true }
                        },
                    )
                }
                composable(
                    route = "flash/{setId}?missed={missed}",
                    arguments = listOf(
                        navArgument("setId") { type = NavType.StringType },
                        navArgument("missed") {
                            type = NavType.BoolType
                            defaultValue = false
                        },
                    ),
                ) { entry ->
                    val setId = entry.arguments?.getString("setId").orEmpty()
                    FlashcardRoute(
                        repository = repository,
                        source = StudySource.SingleSet(setId),
                        initialMissedOnly = entry.arguments?.getBoolean("missed") ?: false,
                        onBack = { nav.popBackStack() },
                    )
                }
                composable(
                    route = "learn/{setId}",
                    arguments = listOf(navArgument("setId") { type = NavType.StringType }),
                ) { entry ->
                    val setId = entry.arguments?.getString("setId").orEmpty()
                    LearnRoute(
                        repository = repository,
                        source = StudySource.SingleSet(setId),
                        onBack = { nav.popBackStack() },
                    )
                }
                composable(
                    route = "match/{setId}",
                    arguments = listOf(navArgument("setId") { type = NavType.StringType }),
                ) { entry ->
                    val setId = entry.arguments?.getString("setId").orEmpty()
                    MatchRoute(
                        repository = repository,
                        source = StudySource.SingleSet(setId),
                        onBack = { nav.popBackStack() },
                    )
                }
                composable(
                    route = "test/{setId}",
                    arguments = listOf(navArgument("setId") { type = NavType.StringType }),
                ) { entry ->
                    val setId = entry.arguments?.getString("setId").orEmpty()
                    TestRoute(
                        repository = repository,
                        source = StudySource.SingleSet(setId),
                        onBack = { nav.popBackStack() },
                    )
                }
                // Multi-unit study routes
                composable(
                    route = "study_multi/{mode}/{setIds}",
                    arguments = listOf(
                        navArgument("mode") { type = NavType.StringType },
                        navArgument("setIds") { type = NavType.StringType },
                    ),
                ) { entry ->
                    val mode = entry.arguments?.getString("mode").orEmpty()
                    val ids = entry.arguments?.getString("setIds")
                        .orEmpty()
                        .split(",")
                        .filter { it.isNotBlank() }
                    val source = StudySource.MultiSet(ids)
                    when (mode) {
                        "flash" -> FlashcardRoute(repository, source, onBack = { nav.popBackStack() })
                        "learn" -> LearnRoute(repository, source, onBack = { nav.popBackStack() })
                        "match" -> MatchRoute(repository, source, onBack = { nav.popBackStack() })
                        else -> TestRoute(repository, source, onBack = { nav.popBackStack() })
                    }
                }
                // Difficult words practice routes
                composable(
                    route = "study_difficult/{mode}?setId={setId}",
                    arguments = listOf(
                        navArgument("mode") { type = NavType.StringType },
                        navArgument("setId") {
                            type = NavType.StringType
                            nullable = true
                            defaultValue = null
                        },
                    ),
                ) { entry ->
                    val mode = entry.arguments?.getString("mode").orEmpty()
                    val setId = entry.arguments?.getString("setId")
                    val source = StudySource.DifficultWords(setId)
                    when (mode) {
                        "flash" -> FlashcardRoute(repository, source, onBack = { nav.popBackStack() })
                        "learn" -> LearnRoute(repository, source, onBack = { nav.popBackStack() })
                        "match" -> MatchRoute(repository, source, onBack = { nav.popBackStack() })
                        else -> TestRoute(repository, source, onBack = { nav.popBackStack() })
                    }
                }
            }
        }
    }
}
