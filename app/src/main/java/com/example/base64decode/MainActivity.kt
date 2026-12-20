package com.example.base64decode

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.EnhancedEncryption
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.SwapHoriz
import androidx.compose.material.icons.outlined.EnhancedEncryption
import androidx.compose.material.icons.outlined.History
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.SwapHoriz
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.unit.dp
import com.example.base64decode.ui.AppTheme
import com.example.base64decode.ui.M3Motion
import com.example.base64decode.ui.MdSpacing
import com.example.base64decode.ui.ThemeMode

/**
 * M3 Expressive 메인: 적응형 내비게이션(compact=하단바 / medium+=레일) + 4탭.
 * - 탭별 컨텍스트 TopAppBar + 선택/미선택 Filled/Outlined 아이콘 분리
 * - 방향성 있는 탭 전환 애니메이션 + 뒤로가기 시 홈 복귀
 */
class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            val ctx = LocalContext.current
            var themeMode by rememberSaveable { mutableStateOf(AppPrefs.getThemeMode(ctx)) }
            var dynamic by rememberSaveable { mutableStateOf(AppPrefs.isDynamic(ctx)) }
            var splash by rememberSaveable { mutableStateOf(true) }
            AppTheme(themeMode = themeMode, dynamicColor = dynamic) {
                AnimatedContent(
                    targetState = splash,
                    label = "splash",
                    transitionSpec = {
                        (fadeIn(tween(260)) + scaleIn(tween(300, easing = M3Motion.EmphasizedDecelerate), initialScale = 0.96f)) togetherWith
                            fadeOut(tween(180))
                    }
                ) { s ->
                    if (s) {
                        SplashScreen { splash = false }
                    } else {
                        MainScreen(
                            themeMode = themeMode,
                            dynamic = dynamic,
                            onThemeMode = { themeMode = it; AppPrefs.setThemeMode(ctx, it) },
                            onDynamic = { dynamic = it; AppPrefs.setDynamic(ctx, it) }
                        )
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun MainScreen(
    themeMode: ThemeMode,
    dynamic: Boolean,
    onThemeMode: (ThemeMode) -> Unit,
    onDynamic: (Boolean) -> Unit
) {
    val hapticView = LocalView.current
    var tab by rememberSaveable { mutableIntStateOf(0) }
    var convertMode by rememberSaveable { mutableIntStateOf(0) } // 0=디코딩, 1=인코딩, 2=일괄, 3=자동

    val labels = listOf("홈", "변환", "암호화", "히스토리", "설정")
    val filledIcons = listOf(Icons.Filled.Home, Icons.Filled.SwapHoriz, Icons.Filled.EnhancedEncryption, Icons.Filled.History, Icons.Filled.Settings)
    val outlinedIcons = listOf(Icons.Outlined.Home, Icons.Outlined.SwapHoriz, Icons.Outlined.EnhancedEncryption, Icons.Outlined.History, Icons.Outlined.Settings)
    val titles = listOf("BASE64 도구", "변환", "암호화", "히스토리", "설정")
    val subtitles = listOf(
        "선택 → ⋮ 메뉴 → 즉시 해독",
        "디코딩 · 인코딩 · 일괄 · 자동 해독",
        "Argon2id + XChaCha20 · 100% 오프라인",
        "자동 저장된 해독 기록 관리",
        "테마 · 자동 복사 규칙 · 백업"
    )

    // 다른 탭에서 뒤로가기 시 홈 탭으로 복귀 (히스토리 검색 활성화 시 HistoryTab의 BackHandler가 우선)
    BackHandler(enabled = tab != 0) { tab = 0 }

    fun selectTab(index: Int) {
        if (tab != index) {
            hapticView.performHapticResponse(HapticResponse.TOGGLE_ON)
            tab = index
        }
    }

    BoxWithConstraints(Modifier.fillMaxSize()) {
        val wide = maxWidth >= 600.dp
        Scaffold(
            topBar = {
                TopAppBar(
                    colors = TopAppBarDefaults.topAppBarColors(
                        containerColor = MaterialTheme.colorScheme.surface
                    ),
                    title = {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = MaterialTheme.colorScheme.primaryContainer,
                                modifier = Modifier.size(36.dp)
                            ) {
                                Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                                    Icon(
                                        filledIcons[tab],
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.onPrimaryContainer,
                                        modifier = Modifier.size(20.dp)
                                    )
                                }
                            }
                            AnimatedContent(
                                targetState = tab,
                                transitionSpec = { fadeIn(tween(200)) togetherWith fadeOut(tween(140)) },
                                label = "topbar-title"
                            ) { t ->
                                Column(horizontalAlignment = Alignment.Start) {
                                    Text(titles[t], style = MaterialTheme.typography.titleLarge)
                                    Text(
                                        subtitles[t],
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }
                    }
                )
            },
            bottomBar = {
                if (!wide) {
                    NavigationBar(containerColor = MaterialTheme.colorScheme.surfaceContainerLow) {
                        labels.forEachIndexed { i, l ->
                            val selected = tab == i
                            NavigationBarItem(
                                selected = selected,
                                onClick = { selectTab(i) },
                                icon = {
                                    Icon(
                                        if (selected) filledIcons[i] else outlinedIcons[i],
                                        contentDescription = l
                                    )
                                },
                                label = { Text(l) }
                            )
                        }
                    }
                }
            }
        ) { pad ->
            Row(Modifier.fillMaxSize().padding(pad)) {
                if (wide) {
                    NavigationRail(
                        containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
                        header = {
                            FilledTonalIconButton(onClick = { selectTab(0) }) {
                                Icon(Icons.Filled.SwapHoriz, contentDescription = "홈")
                            }
                        }
                    ) {
                        labels.forEachIndexed { i, l ->
                            val selected = tab == i
                            NavigationRailItem(
                                selected = selected,
                                onClick = { selectTab(i) },
                                icon = {
                                    Icon(
                                        if (selected) filledIcons[i] else outlinedIcons[i],
                                        contentDescription = l
                                    )
                                },
                                label = { Text(l) }
                            )
                        }
                    }
                }
                Box(
                    Modifier.weight(1f).fillMaxSize(),
                    contentAlignment = Alignment.TopCenter
                ) {
                    Column(
                        Modifier
                            .widthIn(max = 840.dp)
                            .fillMaxSize()
                            .padding(horizontal = MdSpacing.sm)
                    ) {
                        AnimatedContent(
                            targetState = tab,
                            label = "tab",
                            transitionSpec = {
                                val forward = targetState > initialState
                                val inOffset: (Int) -> Int = { if (forward) it / 8 else -it / 8 }
                                val outOffset: (Int) -> Int = { if (forward) -it / 8 else it / 8 }
                                (slideInHorizontally(
                                    tween(M3Motion.EnterMs, easing = M3Motion.EmphasizedDecelerate),
                                    initialOffsetX = inOffset
                                ) + fadeIn(tween(240))) togetherWith
                                    (slideOutHorizontally(
                                        tween(M3Motion.ExitMs, easing = M3Motion.EmphasizedAccelerate),
                                        targetOffsetX = outOffset
                                    ) + fadeOut(tween(150)))
                            }
                        ) { t ->
                            when (t) {
                                0 -> GuideTab(
                                    onOpenConvert = { mode ->
                                        convertMode = mode
                                        tab = 1
                                    }
                                )
                                1 -> ConvertTab(
                                    mode = convertMode,
                                    onMode = { convertMode = it }
                                )
                                2 -> CryptoTab()
                                3 -> HistoryTab(
                                    onOpenDecode = {
                                        convertMode = 0
                                        tab = 1
                                    }
                                )
                                else -> SettingsTab(
                                    themeMode = themeMode,
                                    dynamic = dynamic,
                                    onThemeMode = onThemeMode,
                                    onDynamic = onDynamic
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
