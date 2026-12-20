package com.example.base64decode

import android.content.Intent
import android.widget.Toast
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.BrightnessAuto
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.DarkMode
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.LightMode
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ElevatedCard
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.ListItem
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.unit.dp
import com.example.base64decode.ui.ExpressiveChoiceGroup
import com.example.base64decode.ui.MdSpacing
import com.example.base64decode.ui.SectionHeader
import com.example.base64decode.ui.StatusChip
import com.example.base64decode.ui.ThemeMode
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** 설정 탭: 외관(테마·라이브 팔레트·다이내믹) + 기록 + 백업/자동복사 규칙 + 정보. */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun SettingsTab(
    themeMode: ThemeMode,
    dynamic: Boolean,
    onThemeMode: (ThemeMode) -> Unit,
    onDynamic: (Boolean) -> Unit
) {
    val ctx = LocalContext.current
    val hapticView = LocalView.current
    val scope = rememberCoroutineScope()
    var enabled by remember { mutableStateOf(HistoryStore.isHistoryEnabled(ctx)) }
    var historyCount by remember { mutableIntStateOf(0) }
    var confirmDelete by remember { mutableStateOf(false) }

    LaunchedEffect(Unit) {
        historyCount = withContext(Dispatchers.IO) { HistoryStore.getHistory(ctx).size }
    }

    Column(
        Modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState())
            .padding(vertical = MdSpacing.xs),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // 외관 (테마 선택 + 라이브 팔레트 미리보기 + 다이내믹 컬러 통합)
        ElevatedCard(
            shape = MaterialTheme.shapes.large,
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(Modifier.padding(MdSpacing.sm), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                SectionHeader(
                    icon = Icons.Filled.Palette,
                    title = "외관 및 테마",
                    subtitle = "화면 밝기와 Material You 색상을 설정해요"
                )

                ExpressiveChoiceGroup(
                    options = listOf("시스템", "라이트", "다크"),
                    icons = listOf(Icons.Filled.BrightnessAuto, Icons.Filled.LightMode, Icons.Filled.DarkMode),
                    selected = when (themeMode) {
                        ThemeMode.SYSTEM -> 0
                        ThemeMode.LIGHT -> 1
                        ThemeMode.DARK -> 2
                    },
                    onSelect = {
                        onThemeMode(
                            when (it) {
                                1 -> ThemeMode.LIGHT
                                2 -> ThemeMode.DARK
                                else -> ThemeMode.SYSTEM
                            }
                        )
                    },
                    modifier = Modifier.fillMaxWidth()
                )

                // 현재 적용된 컬러 스킴 라이브 미리보기 스트립
                ThemePaletteStrip(themeMode = themeMode, dynamic = dynamic)

                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f))

                Row(
                    Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(Modifier.weight(1f)) {
                        Text("다이내믹 컬러", style = MaterialTheme.typography.titleSmall)
                        Text(
                            "배경화면·시스템 색상에 자동 맞추기 (Android 12+)",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Spacer(Modifier.width(8.dp))
                    Switch(
                        checked = dynamic,
                        onCheckedChange = {
                            hapticView.performHapticResponse(
                                if (it) HapticResponse.TOGGLE_ON else HapticResponse.TOGGLE_OFF
                            )
                            onDynamic(it)
                        }
                    )
                }
            }
        }

        // 기록
        ElevatedCard(
            shape = MaterialTheme.shapes.large,
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(Modifier.padding(MdSpacing.sm), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                SectionHeader(
                    icon = Icons.Filled.History,
                    title = "해독 기록",
                    subtitle = "팝업에서 해독한 내역 자동 보관",
                    containerColor = MaterialTheme.colorScheme.secondaryContainer,
                    iconTint = MaterialTheme.colorScheme.onSecondaryContainer,
                    trailing = {
                        StatusChip(text = "${historyCount}개")
                    }
                )
                Row(
                    Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(Modifier.weight(1f)) {
                        Text("히스토리 자동 저장", style = MaterialTheme.typography.titleSmall)
                        Text(
                            "끄면 팝업에서 해독해도 기록이 남지 않습니다.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Spacer(Modifier.width(8.dp))
                    Switch(
                        checked = enabled,
                        onCheckedChange = {
                            enabled = it
                            HistoryStore.setHistoryEnabled(ctx, it)
                            hapticView.performHapticResponse(
                                if (it) HapticResponse.TOGGLE_ON else HapticResponse.TOGGLE_OFF
                            )
                            Toast.makeText(ctx, if (it) "히스토리 저장 켬" else "히스토리 저장 끔", Toast.LENGTH_SHORT).show()
                        }
                    )
                }
                OutlinedButton(
                    onClick = { confirmDelete = true },
                    enabled = historyCount > 0,
                    shapes = ButtonDefaults.shapes(),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(if (historyCount > 0) "히스토리 전체 삭제 (${historyCount}개)" else "저장된 히스토리 없음")
                }
            }
        }

        // 백업/복원 + 자동 복사 규칙
        BackupRestoreCard(onRestored = {
            scope.launch {
                historyCount = withContext(Dispatchers.IO) { HistoryStore.getHistory(ctx).size }
            }
        })
        AutoCopyRulesCard()

        // 정보 → About 화면
        Surface(
            onClick = { ctx.startActivity(Intent(ctx, AboutActivity::class.java)) },
            color = MaterialTheme.colorScheme.surfaceContainerLow,
            shape = MaterialTheme.shapes.large,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f)),
            modifier = Modifier.fillMaxWidth()
        ) {
            ListItem(
                headlineContent = { Text("BASE64 도구 정보", style = MaterialTheme.typography.titleSmall) },
                supportingContent = { Text("버전 · 기능 안내 · 오픈소스 라이선스") },
                leadingContent = {
                    Icon(Icons.Filled.Info, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                },
                trailingContent = { Icon(Icons.Filled.ChevronRight, contentDescription = "열기") },
                colors = ListItemDefaults.colors(containerColor = Color.Transparent)
            )
        }
        Spacer(Modifier.height(MdSpacing.xs))
    }

    if (confirmDelete) {
        AlertDialog(
            onDismissRequest = { confirmDelete = false },
            icon = { Icon(Icons.Filled.History, null) },
            title = { Text("히스토리를 모두 삭제할까요?") },
            text = { Text("고정된 항목을 포함한 모든 해독 기록이 지워집니다.") },
            confirmButton = {
                TextButton(onClick = {
                    scope.launch {
                        withContext(Dispatchers.IO) { HistoryStore.clearHistory(ctx) }
                        historyCount = 0
                        confirmDelete = false
                        Toast.makeText(ctx, "히스토리 삭제됨", Toast.LENGTH_SHORT).show()
                    }
                }) { Text("삭제", color = MaterialTheme.colorScheme.error) }
            },
            dismissButton = { TextButton(onClick = { confirmDelete = false }) { Text("취소") } }
        )
    }
}
