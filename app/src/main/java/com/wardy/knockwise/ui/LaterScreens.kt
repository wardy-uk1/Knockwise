package com.wardy.knockwise.ui

import androidx.navigation.NavGraphBuilder
import androidx.navigation.NavHostController
import androidx.navigation.NavType
import androidx.navigation.compose.composable
import androidx.navigation.navArgument
import com.wardy.knockwise.ui.record.RecordOutcome
import com.wardy.knockwise.ui.record.RecordScreen
import com.wardy.knockwise.ui.result.ResultScreen

/** Record, Result, History and Compare routes. */
fun NavGraphBuilder.screensAddedLater(nav: NavHostController) {
    composable(Routes.RECORD) {
        RecordScreen(
            onOutcome = { outcome ->
                val id = when (outcome) { is RecordOutcome.Open -> outcome.id; is RecordOutcome.OpenThenSettings -> outcome.id }
                nav.navigate(Routes.result(id)) { popUpTo(Routes.HOME) }
                if (outcome is RecordOutcome.OpenThenSettings) nav.navigate(Routes.settings(outcome.notice))
            },
            onBack = { nav.popBackStack() },
        )
    }
    composable(Routes.RESULT, arguments = listOf(navArgument("id") { type = NavType.LongType })) {
        ResultScreen(
            id = it.arguments!!.getLong("id"),
            onBack = { nav.popBackStack() },
            onSettings = { nav.navigate(Routes.settings()) },
        )
    }
}
