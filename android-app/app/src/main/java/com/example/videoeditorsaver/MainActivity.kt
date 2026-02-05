package com.example.videoeditorsaver

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.navigation.NavHostController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import com.example.videoeditorsaver.auth.AuthManager
import com.example.videoeditorsaver.ui.screens.InstagramLoginScreen
import com.example.videoeditorsaver.ui.screens.ImportLinkScreen
import com.example.videoeditorsaver.ui.screens.HomeScreen
import com.example.videoeditorsaver.ui.screens.SplashScreen
import com.example.videoeditorsaver.ui.theme.VideoEditorSaverTheme
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            VideoEditorSaverTheme {
                Surface(
                    modifier = Modifier,
                    color = Color.White
                ) {
                    val navController = rememberNavController()
                    val authManager = AuthManager(applicationContext)
                    VideoEditorNavHost(
                        navController = navController,
                        authManager = authManager
                    )
                }
            }
        }
    }
}

object Routes {
    const val SPLASH = "splash"
    const val LOGIN = "login"
    const val HOME = "home"
    const val IMPORT_LINK = "import_link"
}

@Composable
fun VideoEditorNavHost(
    navController: NavHostController,
    authManager: AuthManager
) {
    val scope = rememberCoroutineScope()
    NavHost(
        navController = navController,
        startDestination = Routes.SPLASH
    ) {
        composable(Routes.SPLASH) {
            val loggedIn by authManager.isLoggedInFlow.collectAsState(initial = false)
            SplashScreen()
            LaunchedEffect(loggedIn) {
                navController.navigate(if (loggedIn) Routes.HOME else Routes.LOGIN) {
                    popUpTo(Routes.SPLASH) { inclusive = true }
                }
            }
        }
        composable(Routes.LOGIN) {
            InstagramLoginScreen(
                authManager = authManager,
                onLoggedIn = {
                    navController.navigate(Routes.HOME) {
                        popUpTo(Routes.LOGIN) { inclusive = true }
                    }
                }
            )
        }
        composable(Routes.HOME) {
            HomeScreen(
                onImportClick = { navController.navigate(Routes.IMPORT_LINK) },
                onLogoutClick = {
                    // Clear local flag + webview cookies, then show login again
                    scope.launch {
                        authManager.logout()
                        navController.navigate(Routes.LOGIN) {
                            popUpTo(Routes.HOME) { inclusive = true }
                        }
                    }
                }
            )
        }
        composable(Routes.IMPORT_LINK) {
            ImportLinkScreen(
                onBack = { navController.popBackStack() },
                authManager = authManager,
                onAuthExpired = {
                    navController.navigate(Routes.LOGIN) {
                        popUpTo(Routes.IMPORT_LINK) { inclusive = true }
                    }
                }
            )
        }
    }
}










