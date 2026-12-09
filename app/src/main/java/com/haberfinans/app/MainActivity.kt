package com.haberfinans.app

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.haberfinans.app.ui.AppViewModel
import com.haberfinans.app.ui.ArticleScreen
import com.haberfinans.app.ui.BookmarksScreen
import com.haberfinans.app.ui.CategoriesScreen
import com.haberfinans.app.ui.HaberTheme
import com.haberfinans.app.ui.HomeScreen
import com.haberfinans.app.ui.SearchScreen
import com.haberfinans.app.ui.SettingsScreen
import com.haberfinans.app.ui.SourcesScreen
import com.haberfinans.app.work.Notifier
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.flow.MutableStateFlow
import android.net.Uri

@AndroidEntryPoint
class MainActivity : ComponentActivity() {
    private val appVm: AppViewModel by viewModels()
    /** Article id requested by a notification tap, consumed by the nav host. */
    private val pendingArticle = MutableStateFlow<String?>(null)

    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)
        if (savedInstanceState == null) handle(intent)
        setContent {
            val settings by appVm.settings.collectAsStateWithLifecycle()
            HaberTheme(settings.theme) {
                val nav = rememberNavController()
                val pending by pendingArticle.collectAsStateWithLifecycle()
                LaunchedEffect(pending) {
                    pending?.let { id ->
                        nav.navigate("article/" + Uri.encode(id)) { launchSingleTop = true }
                        pendingArticle.value = null
                    }
                }
                val open: (String) -> Unit = { id -> nav.navigate("article/" + Uri.encode(id)) }
                val back: () -> Unit = { nav.popBackStack() }
                NavHost(nav, startDestination = "home") {
                    composable("home") {
                        HomeScreen(open = open, search = { nav.navigate("search") }, bookmarks = { nav.navigate("bookmarks") }, settings = { nav.navigate("settings") })
                    }
                    composable("article/{id}", arguments = listOf(navArgument("id") { type = NavType.StringType })) { ArticleScreen(back = back) }
                    composable("search") { SearchScreen(back = back, open = open) }
                    composable("bookmarks") { BookmarksScreen(back = back, open = open) }
                    composable("settings") { SettingsScreen(back = back, categories = { nav.navigate("categories") }, sources = { nav.navigate("sources") }) }
                    composable("categories") { CategoriesScreen(back = back) }
                    composable("sources") { SourcesScreen(back = back) }
                }
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        handle(intent)
    }

    private fun handle(intent: Intent?) {
        intent?.getStringExtra(Notifier.EXTRA_ARTICLE)?.let { pendingArticle.value = it }
    }
}
