package com.avshishi.app.ui

import android.content.Intent
import android.os.Bundle
import android.os.SystemClock
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Chat
import androidx.compose.material.icons.filled.Checklist
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Psychology
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.dp
import androidx.fragment.app.FragmentActivity
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavHostController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.avshishi.app.AppContainer
import com.avshishi.app.AvshishiApp
import com.avshishi.app.security.AppLock
import com.avshishi.app.ui.admin.AdminHomeScreen
import com.avshishi.app.ui.admin.AdminRoutes
import com.avshishi.app.ui.admin.AdminViewModel
import com.avshishi.app.ui.admin.AuditScreen
import com.avshishi.app.ui.admin.ModelsScreen
import com.avshishi.app.ui.admin.PrivacyScreen
import com.avshishi.app.ui.admin.SecurityScreen
import com.avshishi.app.ui.admin.VoiceScreen
import com.avshishi.app.ui.chat.ChatScreen
import com.avshishi.app.ui.chat.ChatViewModel
import com.avshishi.app.ui.memory.MemoryScreen
import com.avshishi.app.ui.memory.MemoryViewModel
import com.avshishi.app.ui.onboarding.OnboardingScreen
import com.avshishi.app.ui.tasks.TasksScreen
import com.avshishi.app.ui.tasks.TasksViewModel
import com.avshishi.app.ui.theme.AvColors
import com.avshishi.app.ui.theme.AvshishiTheme
import com.avshishi.app.voice.WakeWordService
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

class MainActivity : FragmentActivity() {
    /** > 0 when the tile, the shortcut or the assist gesture asked to start listening; reset once handled. */
    private var listenRequest by mutableIntStateOf(0)
    private var requestedTab by mutableStateOf<String?>(null)
    private var unlocked by mutableStateOf(false)
    private var authInProgress = false
    private var backgroundSince = 0L

    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)
        val c = (application as AvshishiApp).container()
        unlocked = savedInstanceState?.getBoolean(KEY_UNLOCKED) ?: false
        if (savedInstanceState == null) handleIntent(intent)

        setContent {
            AvshishiTheme {
                val settings by c.settings.collectAsStateWithLifecycle()
                val s = settings
                val admin: AdminViewModel = viewModel { AdminViewModel(c) }
                when {
                    s == null -> Splash()
                    s.appLockEnabled && !unlocked && AppLock.available(this) -> Locked { authenticate() }
                    !s.onboardingDone -> OnboardingScreen(admin) {
                        admin.update("ההגדרה הראשונית הושלמה") { it.copy(onboardingDone = true) }
                    }
                    else -> AppNav(c, admin)
                }
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        handleIntent(intent)
    }

    private fun handleIntent(i: Intent?) {
        if (i?.action == ACTION_LISTEN || i?.action == Intent.ACTION_ASSIST) listenRequest++
        i?.getStringExtra(EXTRA_TAB)?.let { requestedTab = it }
    }

    override fun onStart() {
        super.onStart()
        if (backgroundSince > 0 && SystemClock.elapsedRealtime() - backgroundSince > LOCK_AFTER_MS) unlocked = false
        backgroundSince = 0
        // Android lets an app open the microphone in the background only if it started while the app
        // was on screen: this is where the wake word (re)starts, e.g. after a restart of the phone.
        val c = (application as AvshishiApp).container()
        lifecycleScope.launch {
            val s = c.settings.filterNotNull().first()
            if (s.wakeWordEnabled && lifecycle.currentState.isAtLeast(Lifecycle.State.STARTED)) WakeWordService.start(this@MainActivity)
        }
    }

    override fun onStop() {
        super.onStop()
        if (!isChangingConfigurations) backgroundSince = SystemClock.elapsedRealtime()
    }

    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)
        outState.putBoolean(KEY_UNLOCKED, unlocked)
    }

    private fun authenticate() {
        if (authInProgress) return
        authInProgress = true
        AppLock.prompt(
            this,
            onSuccess = { authInProgress = false; unlocked = true },
            onFail = { authInProgress = false },
        )
    }

    @Composable
    private fun AppNav(c: AppContainer, admin: AdminViewModel) {
        val chat: ChatViewModel = viewModel { ChatViewModel(c) }
        val tasks: TasksViewModel = viewModel { TasksViewModel(c) }
        val memory: MemoryViewModel = viewModel { MemoryViewModel(c) }
        val nav = rememberNavController()
        val entry by nav.currentBackStackEntryAsState()
        val route = entry?.destination?.route

        LaunchedEffect(listenRequest) { if (listenRequest > 0 && route != Tab.CHAT.route) nav.goToTab(Tab.CHAT) }
        LaunchedEffect(requestedTab) {
            Tab.entries.firstOrNull { it.route == requestedTab }?.let { nav.goToTab(it) }
            requestedTab = null
        }

        Scaffold(
            containerColor = AvColors.Background,
            bottomBar = {
                NavigationBar(containerColor = AvColors.Surface) {
                    Tab.entries.forEach { tab ->
                        val selected = route == tab.route || (tab == Tab.ADMIN && route?.startsWith("admin/") == true)
                        NavigationBarItem(
                            selected = selected,
                            onClick = { nav.goToTab(tab) },
                            icon = { Icon(tab.icon, contentDescription = null) },
                            label = { Text(tab.label) },
                            colors = NavigationBarItemDefaults.colors(
                                selectedIconColor = AvColors.Background,
                                indicatorColor = AvColors.Accent,
                                unselectedIconColor = AvColors.TextDim,
                                unselectedTextColor = AvColors.TextDim,
                                selectedTextColor = AvColors.Accent,
                            ),
                        )
                    }
                }
            },
        ) { padding ->
            NavHost(nav, startDestination = Tab.CHAT.route, modifier = Modifier.padding(bottom = padding.calculateBottomPadding())) {
                composable(Tab.CHAT.route) {
                    ChatScreen(chat, listenRequest, onListenConsumed = { listenRequest = 0 }, onOpenModels = { nav.navigate(AdminRoutes.MODELS) })
                }
                composable(Tab.TASKS.route) { TasksScreen(tasks) }
                composable(Tab.MEMORY.route) { MemoryScreen(memory) }
                composable(Tab.ADMIN.route) { AdminHomeScreen(admin) { nav.navigate(it) } }
                composable(AdminRoutes.MODELS) { ModelsScreen(admin) { nav.popBackStack() } }
                composable(AdminRoutes.VOICE) { VoiceScreen(admin) { nav.popBackStack() } }
                composable(AdminRoutes.PRIVACY) { PrivacyScreen(admin) { nav.popBackStack() } }
                composable(AdminRoutes.AUDIT) { AuditScreen(admin) { nav.popBackStack() } }
                composable(AdminRoutes.SECURITY) { SecurityScreen(admin) { nav.popBackStack() } }
            }
        }
    }

    private fun NavHostController.goToTab(tab: Tab) = navigate(tab.route) {
        popUpTo(graph.findStartDestination().id) { saveState = true }
        launchSingleTop = true
        restoreState = true
    }

    private enum class Tab(val route: String, val label: String, val icon: ImageVector) {
        CHAT("chat", "שיחה", Icons.AutoMirrored.Filled.Chat),
        TASKS("tasks", "משימות", Icons.Filled.Checklist),
        MEMORY("memory", "זיכרון", Icons.Filled.Psychology),
        ADMIN("admin", "ניהול", Icons.Filled.Tune),
    }

    companion object {
        const val ACTION_LISTEN = "com.avshishi.assistant.LISTEN"
        const val EXTRA_TAB = "tab"
        private const val KEY_UNLOCKED = "unlocked"
        private const val LOCK_AFTER_MS = 2 * 60 * 1000L
    }
}

@Composable
private fun Splash() {
    Surface(color = AvColors.Background, modifier = Modifier.fillMaxSize()) {
        Box(contentAlignment = Alignment.Center) { CircularProgressIndicator(color = AvColors.Accent) }
    }
}

@Composable
private fun Locked(onUnlock: () -> Unit) {
    LaunchedEffect(Unit) { onUnlock() }
    Surface(color = AvColors.Background, modifier = Modifier.fillMaxSize()) {
        Column(
            Modifier.fillMaxSize(),
            verticalArrangement = Arrangement.spacedBy(16.dp, Alignment.CenterVertically),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Icon(Icons.Filled.Lock, contentDescription = null, tint = AvColors.Accent)
            Text("אבשישי נעול", style = MaterialTheme.typography.titleLarge)
            Button(onClick = onUnlock) { Text("פתח") }
        }
    }
}
