package com.wardy.knockwise.ui

import androidx.compose.runtime.Composable
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.wardy.knockwise.ui.home.HomeScreen
import com.wardy.knockwise.ui.questions.QuestionsScreen
import com.wardy.knockwise.ui.settings.SettingsScreen

object Routes {
    const val HOME = "home"
    const val QUESTIONS = "questions"
    const val RECORD = "record"
    const val RESULT = "result/{id}"
    const val HISTORY = "history"
    const val COMPARE = "compare/{a}/{b}"
    const val SETTINGS = "settings?notice={notice}"
    fun result(id: Long) = "result/$id"
    fun compare(a: Long, b: Long) = "compare/$a/$b"
    fun settings(notice: String? = null) = if (notice == null) "settings" else "settings?notice=" + android.net.Uri.encode(notice)
}

@Composable
fun KnockwiseNavHost() {
    val nav = rememberNavController()
    NavHost(nav, startDestination = Routes.HOME) {
        composable(Routes.HOME) {
            HomeScreen(
                onRecord = { nav.navigate(Routes.QUESTIONS) },
                onOpen = { nav.navigate(Routes.result(it)) },
                onHistory = { nav.navigate(Routes.HISTORY) },
                onSettings = { nav.navigate(Routes.settings()) },
            )
        }
        composable(Routes.QUESTIONS) {
            QuestionsScreen(onStart = { nav.navigate(Routes.RECORD) }, onBack = { nav.popBackStack() })
        }
        composable(Routes.SETTINGS, arguments = listOf(navArgument("notice") { type = NavType.StringType; nullable = true })) {
            SettingsScreen(onBack = { nav.popBackStack() }, notice = it.arguments?.getString("notice"))
        }
        screensAddedLater(nav)
    }
}
