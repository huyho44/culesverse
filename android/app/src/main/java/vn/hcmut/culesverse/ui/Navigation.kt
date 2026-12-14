package vn.hcmut.culesverse.ui

import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Article
import androidx.compose.material.icons.automirrored.filled.Chat
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Place
import androidx.compose.material.icons.filled.SportsSoccer
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.navigation.NavBackStackEntry
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavHostController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import kotlinx.coroutines.launch
import vn.hcmut.culesverse.CulesApp
import vn.hcmut.culesverse.domain.model.Session
import vn.hcmut.culesverse.ui.admin.AdminDashboardScreen
import vn.hcmut.culesverse.ui.admin.AdminHighlightsScreen
import vn.hcmut.culesverse.ui.admin.AdminHistoryScreen
import vn.hcmut.culesverse.ui.admin.AdminNewsScreen
import vn.hcmut.culesverse.ui.admin.AdminPollsScreen
import vn.hcmut.culesverse.ui.admin.AdminQuizScreen
import vn.hcmut.culesverse.ui.admin.AdminStoriesScreen
import vn.hcmut.culesverse.ui.admin.AdminSyncScreen
import vn.hcmut.culesverse.ui.admin.AdminUsersScreen
import vn.hcmut.culesverse.ui.admin.AuditLogScreen
import vn.hcmut.culesverse.ui.admin.AdminVenuesScreen
import vn.hcmut.culesverse.ui.common.LocalSnackbar
import vn.hcmut.culesverse.ui.club.PlayerScreen
import vn.hcmut.culesverse.ui.community.CommunityScreen
import vn.hcmut.culesverse.ui.community.DailyQuizScreen
import vn.hcmut.culesverse.ui.community.DiscussionScreen
import vn.hcmut.culesverse.ui.matches.MatchScreen
import vn.hcmut.culesverse.ui.matches.MatchesScreen
import vn.hcmut.culesverse.ui.matches.StandingsScreen
import vn.hcmut.culesverse.ui.news.NewsDetailScreen
import vn.hcmut.culesverse.ui.news.NewsScreen
import vn.hcmut.culesverse.ui.news.StoryScreen
import vn.hcmut.culesverse.ui.profile.ModerationScreen
import vn.hcmut.culesverse.ui.profile.MyReviewsScreen
import vn.hcmut.culesverse.ui.profile.MyWatchPartiesScreen
import vn.hcmut.culesverse.ui.profile.ProfileScreen
import vn.hcmut.culesverse.ui.profile.SignInScreen
import vn.hcmut.culesverse.ui.theme.Gold
import vn.hcmut.culesverse.ui.theme.Ink
import vn.hcmut.culesverse.ui.theme.Line
import vn.hcmut.culesverse.ui.theme.Muted
import vn.hcmut.culesverse.ui.venues.VenueDetailScreen
import vn.hcmut.culesverse.ui.venues.VenuesScreen
import vn.hcmut.culesverse.ui.venues.WatchPartyScreen

/** Screens navigate through this local instead of receiving callbacks. */
val LocalNav = staticCompositionLocalOf<NavHostController> { error("No NavController") }

/** All destinations. Functions build a route with its argument. */
object Routes {
    const val NEWS = "news"
    const val MATCHES = "matches"
    const val VENUES = "venues"
    const val COMMUNITY = "community"
    const val PROFILE = "profile"
    const val SIGN_IN = "sign-in"
    const val MY_WATCH_PARTIES = "profile/watch-parties"
    const val MY_REVIEWS = "profile/reviews"
    const val MODERATION = "moderation"
    const val ADMIN_NEWS = "admin-news"
    const val ADMIN_HISTORY = "admin-history"
    const val ADMIN_HIGHLIGHTS = "admin-highlights"
    const val ADMIN_VENUES = "admin-venues"
    const val ADMIN_STORIES = "admin-stories"
    const val ADMIN_POLLS = "admin-polls"
    const val ADMIN_QUIZ = "admin-quiz"
    const val ADMIN_SYNC = "admin-sync"
    const val ADMIN_DASHBOARD = "admin-dashboard"
    const val ADMIN_USERS = "admin-users"
    const val ADMIN_LOG = "admin-log"
    const val MODERATION_LOG = "moderation/log"
    const val DAILY_QUIZ = "quiz/today" // A-13 / M-08: the daily quiz from the question bank

    fun news(id: String) = "news/$id"
    fun story(id: String) = "story/$id"
    fun match(id: String) = "match/$id"
    fun standings(competitionId: String) = "standings/$competitionId"
    fun discussion(id: String) = "discussion/$id"
    // Its own destination, not "venues?matchId=": sharing the Venues tab's destination made the
    // saved Matches stack come back whenever that tab was opened, so the user was stuck on it.
    fun venuesForMatch(matchId: String) = "match/$matchId/venues"
    fun venue(id: String) = "venue/$id"
    fun party(id: String) = "party/$id"
    fun player(id: String) = "player/$id"
}

/** Bottom navigation tabs. [owns] lists the route prefixes that keep the tab highlighted. */
private data class Tab(val route: String, val label: String, val icon: ImageVector, val owns: List<String>)

private val TABS = listOf(
    Tab(Routes.NEWS, "News", Icons.AutoMirrored.Filled.Article, listOf("news", "story", "player")),
    Tab(Routes.MATCHES, "Matches", Icons.Filled.SportsSoccer, listOf("matches", "match", "standings")),
    Tab(Routes.VENUES, "Venues", Icons.Filled.Place, listOf("venue", "party")),
    Tab(Routes.COMMUNITY, "Community", Icons.AutoMirrored.Filled.Chat, listOf("community", "discussion", "quiz")),
    Tab(Routes.PROFILE, "Profile", Icons.Filled.Person, listOf("profile", "sign-in", "moderation", "admin")),
)

/**
 * The highlighted tab. [openTab] keeps at most one tab root above News in the back stack, so the
 * tab whose root is there owns everything opened from it (a venue opened from a match stays under
 * Matches). With no tab root in the stack, the tab that owns the current screen.
 */
private fun NavHostController.selectedTab(route: String): Tab? =
    TABS.drop(1).firstOrNull { tab -> runCatching { getBackStackEntry(tab.route) }.isSuccess }
        ?: TABS.firstOrNull { tab -> tab.owns.any { route.startsWith(it) } }

/** Tapping the tab already selected goes back to its first screen; another tab opens that tab. */
private fun NavHostController.onTabClick(tab: Tab, selected: Boolean) {
    if (selected && popBackStack(tab.route, inclusive = false)) return
    openTab(tab.route)
}

fun NavHostController.openTab(route: String) = navigate(route) {
    popUpTo(graph.findStartDestination().id) { saveState = true }
    launchSingleTop = true
    restoreState = true
}

/** The signed-in user, or null for a guest. Recomposes on sign in / sign out. */
@Composable
fun currentSession(): Session? {
    val session by CulesApp.container.auth.session.collectAsState()
    return session
}

/**
 * Wraps an action that needs a signed-in user (comment, vote, review, attend...).
 * A guest sees "Sign in to continue" with a shortcut to the sign-in screen instead.
 */
@Composable
fun rememberRequireLogin(): (action: () -> Unit) -> Unit {
    val session = currentSession()
    val snackbar = LocalSnackbar.current
    val nav = LocalNav.current
    val scope = rememberCoroutineScope()
    return { action ->
        if (session != null) action()
        else scope.launch {
            snackbar.currentSnackbarData?.dismiss()
            if (snackbar.showSnackbar("Sign in to continue", actionLabel = "Sign in") == SnackbarResult.ActionPerformed) {
                nav.navigate(Routes.SIGN_IN)
            }
        }
    }
}

@Composable
fun CulesNavHost() {
    val nav = rememberNavController()
    val snackbar = remember { SnackbarHostState() }
    val route = nav.currentBackStackEntryAsState().value?.destination?.route.orEmpty()

    CompositionLocalProvider(LocalNav provides nav, LocalSnackbar provides snackbar) {
        Scaffold(
            contentWindowInsets = WindowInsets(0, 0, 0, 0), // each screen's top bar handles the status bar
            snackbarHost = { SnackbarHost(snackbar) },
            bottomBar = { BottomBar(nav.selectedTab(route), nav::onTabClick) },
        ) { inner ->
            NavHost(nav, startDestination = Routes.NEWS, modifier = Modifier.padding(inner).consumeWindowInsets(inner)) {
                composable(Routes.NEWS) { NewsScreen() }
                composable(Routes.MATCHES) { MatchesScreen() }
                composable(Routes.VENUES) { VenuesScreen(matchId = null) }
                composable(Routes.COMMUNITY) { CommunityScreen() }
                composable(Routes.PROFILE) { ProfileScreen() }
                composable(Routes.SIGN_IN) { SignInScreen() }
                composable(Routes.MY_WATCH_PARTIES) { MyWatchPartiesScreen() }
                composable(Routes.MY_REVIEWS) { MyReviewsScreen() }
                composable(Routes.MODERATION) { ModerationScreen() }
                composable(Routes.ADMIN_NEWS) { AdminNewsScreen() }
                composable(Routes.ADMIN_HISTORY) { AdminHistoryScreen() }
                composable(Routes.ADMIN_HIGHLIGHTS) { AdminHighlightsScreen() }
                composable(Routes.ADMIN_VENUES) { AdminVenuesScreen() }
                composable(Routes.ADMIN_STORIES) { AdminStoriesScreen() }
                composable(Routes.ADMIN_POLLS) { AdminPollsScreen() }
                composable(Routes.ADMIN_QUIZ) { AdminQuizScreen() }
                composable(Routes.ADMIN_SYNC) { AdminSyncScreen() }
                composable(Routes.ADMIN_DASHBOARD) { AdminDashboardScreen() }
                composable(Routes.ADMIN_USERS) { AdminUsersScreen() }
                composable(Routes.ADMIN_LOG) { AuditLogScreen(moderation = false) }
                composable(Routes.MODERATION_LOG) { AuditLogScreen(moderation = true) }

                composable("news/{id}") { NewsDetailScreen(it.id()) }
                composable("story/{id}") { StoryScreen(it.id()) }
                composable("match/{id}") { MatchScreen(it.id()) }
                composable("match/{id}/venues") { VenuesScreen(matchId = it.id(), onBack = nav::popBackStack) }
                composable("standings/{id}") { StandingsScreen(it.id()) }
                composable("discussion/{id}") { DiscussionScreen(it.id()) }
                composable(Routes.DAILY_QUIZ) { DailyQuizScreen() }
                composable("venue/{id}") { VenueDetailScreen(it.id()) }
                composable("party/{id}") { WatchPartyScreen(it.id()) }
                composable("player/{id}") { PlayerScreen(it.id()) }
            }
        }
    }
}

/** Bottom bar of the design: always visible, gold pill behind the selected tab. */
@Composable
private fun BottomBar(current: Tab?, onSelect: (tab: Tab, selected: Boolean) -> Unit) {
    HorizontalDivider(color = Line)
    NavigationBar(containerColor = Color.White) {
        TABS.forEach { tab ->
            val selected = tab == current
            NavigationBarItem(
                selected = selected,
                onClick = { onSelect(tab, selected) },
                icon = { Icon(tab.icon, tab.label) },
                label = { Text(tab.label, fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal) },
                colors = NavigationBarItemDefaults.colors(
                    indicatorColor = Gold,
                    selectedIconColor = Ink,
                    selectedTextColor = Ink,
                    unselectedIconColor = Muted,
                    unselectedTextColor = Muted,
                ),
            )
        }
    }
}

private fun NavBackStackEntry.id(): String = requireNotNull(arguments?.getString("id"))
