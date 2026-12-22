package com.example.cal_cap

import android.graphics.Color
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import com.example.cal_cap.ui.CalendarScreen
import com.example.cal_cap.ui.CameraScreen
import com.example.cal_cap.ui.HomeScreen
import com.example.cal_cap.ui.ProfileScreen
import com.example.cal_cap.ui.ResultScreen
import com.example.cal_cap.ui.StatsScreen
import com.example.cal_cap.ui.theme.Cal_capTheme

class MainActivity : ComponentActivity() {
    private val vm: AppViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val bar = SystemBarStyle.light(Color.TRANSPARENT, Color.TRANSPARENT)
        enableEdgeToEdge(bar, bar)
        setContent { Cal_capTheme { App(vm) } }
    }
}

private data class Tab(val screen: Screen, val label: String, val icon: Int)

private val tabs = listOf(
    Tab(Screen.HOME, "홈", R.drawable.ic_home),
    Tab(Screen.CALENDAR, "달력", R.drawable.ic_calendar),
    Tab(Screen.CAMERA, "촬영", R.drawable.ic_camera),
    Tab(Screen.STATS, "통계", R.drawable.ic_stats),
    Tab(Screen.SETTINGS, "설정", R.drawable.ic_person),
)

@Composable
private fun App(vm: AppViewModel) {
    val profile = vm.profile
    // 처음 실행이면 정보 입력부터, 결과 화면에서는 아래 메뉴를 숨긴다.
    val showTabs = profile != null && vm.screen != Screen.RESULT

    val snackbar = remember { SnackbarHostState() }
    LaunchedEffect(vm.notice) {
        val n = vm.notice ?: return@LaunchedEffect
        val result = snackbar.showSnackbar(
            n.text,
            actionLabel = if (n.deleted != null) "실행 취소" else null,
            duration = if (n.deleted != null) SnackbarDuration.Long else SnackbarDuration.Short,
        )
        vm.noticeDone(n, undo = result == SnackbarResult.ActionPerformed)
    }

    Scaffold(
        snackbarHost = { SnackbarHost(snackbar) },
        bottomBar = {
            if (showTabs) NavigationBar {
                tabs.forEach { tab ->
                    NavigationBarItem(
                        selected = vm.screen == tab.screen,
                        onClick = {
                            if (tab.screen == Screen.CAMERA) vm.openCamera() else vm.screen = tab.screen
                        },
                        icon = { Icon(painterResource(tab.icon), contentDescription = null) },
                        label = { Text(tab.label) },
                    )
                }
            }
        }
    ) { padding ->
        Box(Modifier.fillMaxSize().padding(padding).consumeWindowInsets(padding).imePadding()) {
            if (profile == null) {
                ProfileScreen(null, vm::saveProfile)
                return@Box
            }
            BackHandler(enabled = vm.screen != Screen.HOME) {
                if (vm.screen == Screen.RESULT) vm.cancelDraft() else vm.screen = Screen.HOME
            }
            when (vm.screen) {
                Screen.HOME -> HomeScreen(vm, profile)
                Screen.CALENDAR -> CalendarScreen(vm, profile.goal)
                Screen.CAMERA -> CameraScreen(vm)
                Screen.STATS -> StatsScreen(vm, profile.goal)
                Screen.SETTINGS -> ProfileScreen(profile, vm::saveProfile)
                Screen.RESULT -> vm.draft?.let { ResultScreen(vm, it) }
            }
        }
    }
}
