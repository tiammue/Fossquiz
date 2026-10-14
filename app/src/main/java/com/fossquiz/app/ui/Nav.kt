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
import com.fossquiz.app.data.StudyRepository
import com.fossquiz.app.ui.edit.EditRoute
import com.fossquiz.app.ui.history.HistoryRoute
import com.fossquiz.app.ui.home.HomeRoute
import com.fossquiz.app.ui.imports.ImportRoute
import com.fossquiz.app.ui.server.WebServerRoute
import com.fossquiz.app.ui.set.SetRoute
import com.fossquiz.app.ui.study.FlashcardRoute
import com.fossquiz.app.ui.study.LearnRoute
import com.fossquiz.app.ui.study.MatchRoute
import com.fossquiz.app.ui.study.TestRoute
import com.fossquiz.app.update.UpdateChecker

object Routes {
    const val Home = "home"
    const val Import = "import"
    const val WebServer = "webserver"
    fun edit(id: String) = "edit/$id"
    fun set(id: String) = "set/$id"
    fun flash(id: String, missed: Boolean = false) =
        if (missed) "flash/$id?missed=true" else "flash/$id"
    fun learn(id: String) = "learn/$id"
    fun match(id: String) = "match/$id"
    fun test(id: String) = "test/$id"
    fun history(setId: String? = null) = if (setId != null) "history?setId=$setId" else "history"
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
    updateChecker: UpdateChecker,
    startDestination: String = Routes.Home,
    openRoute: String? = null,
) {
    val nav = rememberNavController()

    LaunchedEffect(openRoute) {
        if (!openRoute.isNullOrBlank() && openRoute != Routes.Home) {
            nav.navigate(openRoute) {
                launchSingleTop = true
            }
        }
    }

    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
        Box(modifier = Modifier.widthIn(max = 760.dp).fillMaxSize()) {
            NavHost(navController = nav, startDestination = startDestination) {
                composable(Routes.Home) {
                    HomeRoute(
                        repository = repository,
                        updateChecker = updateChecker,
                        nav = nav,
                        onOpenSet = { id -> nav.openSet(id) },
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
                        onHistory = { setId ->
                            nav.navigate(Routes.history(setId)) {
                                launchSingleTop = true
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
                    route = "history",
                ) {
                    HistoryRoute(
                        repository = repository,
                        initialSetId = null,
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
                        setId = setId,
                        onBack = { nav.popBackStack() },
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
                    FlashcardRoute(
                        repository = repository,
                        setId = entry.arguments?.getString("setId").orEmpty(),
                        initialMissedOnly = entry.arguments?.getBoolean("missed") ?: false,
                        onBack = { nav.popBackStack() },
                    )
                }
                composable(
                    route = "flash/{setId}",
                    arguments = listOf(navArgument("setId") { type = NavType.StringType }),
                ) { entry ->
                    FlashcardRoute(
                        repository = repository,
                        setId = entry.arguments?.getString("setId").orEmpty(),
                        initialMissedOnly = false,
                        onBack = { nav.popBackStack() },
                    )
                }
                composable(
                    route = "learn/{setId}",
                    arguments = listOf(navArgument("setId") { type = NavType.StringType }),
                ) { entry ->
                    LearnRoute(
                        repository = repository,
                        setId = entry.arguments?.getString("setId").orEmpty(),
                        onBack = { nav.popBackStack() },
                    )
                }
                composable(
                    route = "match/{setId}",
                    arguments = listOf(navArgument("setId") { type = NavType.StringType }),
                ) { entry ->
                    MatchRoute(
                        repository = repository,
                        setId = entry.arguments?.getString("setId").orEmpty(),
                        onBack = { nav.popBackStack() },
                    )
                }
                composable(
                    route = "test/{setId}",
                    arguments = listOf(navArgument("setId") { type = NavType.StringType }),
                ) { entry ->
                    TestRoute(
                        repository = repository,
                        setId = entry.arguments?.getString("setId").orEmpty(),
                        onBack = { nav.popBackStack() },
                    )
                }
            }
        }
    }
}
