package com.kaifalvi.recfree

import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.navigation.NavHostController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController

/**
 * Central route definitions. Kept flat (single file) per project convention —
 * no per-feature navigation subpackages.
 */
object Routes {
    const val HOME = "home"
    const val RECORDING = "recording"
    const val SETTINGS = "settings"
    const val LIBRARY = "library"
    const val STUDIO = "studio"
    const val UTILITIES = "utilities"
}

@Composable
fun RecFreeNavHost(
    navController: NavHostController = rememberNavController()
) {
    NavHost(navController = navController, startDestination = Routes.HOME) {
        composable(Routes.HOME) {
            // Placeholder screen — replaced by the real Home screen in a later phase.
            Text("RecFree — Home (Phase 1 placeholder)")
        }
        composable(Routes.RECORDING) {
            Text("Recording screen — implemented in Phase 2/3")
        }
        composable(Routes.SETTINGS) {
            Text("Settings — implemented in a later phase")
        }
        composable(Routes.LIBRARY) {
            LibraryScreen()
        }
        composable(Routes.STUDIO) {
            Text("Creator Studio — implemented in Phase 7")
        }
        composable(Routes.UTILITIES) {
            Text("Utilities — implemented in Phase 8")
        }
    }
}
