package com.example.base64decode

import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Backup
import androidx.compose.material.icons.filled.Restore
import androidx.compose.material.icons.filled.SaveAlt
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ElevatedCard
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.example.base64decode.ui.MdSpacing
import com.example.base64decode.ui.SectionHeader
import com.example.base64decode.ui.StatusChip
import com.example.base64decode.ui.ThemeMode
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import org.json.JSONArray
import org.json.JSONObject

/**
 * 현재 적용 중인 컬러 스킴의 라이브 팔레트 미리보기 스트립.
 * - 테마 모드·다이내믹 컬러 전환 시 각 스와치가 부드럽게 보간된다.
 */
@Composable
fun ThemePaletteStrip(
    themeMode: ThemeMode,
    dynamic: Boolean
) {
    val primary by animateColorAsState(MaterialTheme.colorScheme.primary, label = "sw-p")
    val secondary by animateColorAsState(MaterialTheme.colorScheme.secondary, label = "sw-s")
    val tertiary by animateColorAsState(MaterialTheme.colorScheme.tertiary, label = "sw-t")
    val surfaceHigh by animateColorAsState(MaterialTheme.colorScheme.surfaceContainerHighest, label = "sw-bg")

    val modeLabel = when (themeMode) {
        ThemeMode.SYSTEM -> "시스템 자동"
        ThemeMode.LIGHT -> "라이트"
        ThemeMode.DARK -> "다크"
    }

    Surface(
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
        shape = MaterialTheme.shapes.medium,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f)),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column(Modifier.weight(1f)) {
                Text(
                    "현재 팔레트 · $modeLabel",
                    style = MaterialTheme.typography.labelLarge
                )
                Text(
                    if (dynamic) "Material You 다이내믹 색상 활성" else "기본 M3 Expressive 퍼플 스킴",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                listOf(primary, secondary, tertiary, surfaceHigh).forEach { color ->
                    Box(
                        Modifier
                            .size(22.dp)
                            .clip(CircleShape)
                            .background(color)
                            .border(1.dp, MaterialTheme.colorScheme.outlineVariant, CircleShape)
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun BackupRestoreCard(onRestored: () -> Unit = {}) {
    val ctx = LocalContext.current
    var lastMsg by remember { mutableStateOf<String?>(null) }
    val stamp = remember { SimpleDateFormat("yyyyMMdd-HHmm", Locale.getDefault()).format(Date()) }

    val exportLauncher = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/json")) { uri ->
        if (uri != null) {
            try {
                val root = JSONObject()
                root.put("v", 2)
                root.put("history", JSONArray(HistoryStore.exportJson(ctx)))
                root.put("rules", JSONArray(AutoCopyStore.exportRulesJson(ctx)))
                ctx.contentResolver.openOutputStream(uri)?.use { it.write(root.toString().toByteArray()) }
                lastMsg = "백업 저장됨 (기록+규칙)"
            } catch (_: Exception) { lastMsg = "백업 실패" }
            Toast.makeText(ctx, lastMsg, Toast.LENGTH_SHORT).show()
        }
    }
    val importLauncher = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) {
            try {
                val json = ctx.contentResolver.openInputStream(uri)?.use { it.readBytes().decodeToString() }.orEmpty()
                var historyPart = json
                var rulesPart: String? = null
                try {
                    val root = JSONObject(json)
                    if (root.has("history") || root.has("rules")) {
                        historyPart = root.optJSONArray("history")?.toString() ?: "[]"
                        rulesPart = root.optJSONArray("rules")?.toString()
                    }
                } catch (_: Exception) { /* 레거시 배열로 처리 */ }
                val n = HistoryStore.importJson(ctx, historyPart)
                val r = if (rulesPart != null) AutoCopyStore.importRulesJson(ctx, rulesPart) else 0
                lastMsg = if (n > 0 || r > 0) "기록 ${n}개 · 규칙 ${r}개 가져옴" else "가져올 항목 없음"
                if (n > 0) onRestored()
            } catch (_: Exception) { lastMsg = "복원 실패" }
            Toast.makeText(ctx, lastMsg, Toast.LENGTH_SHORT).show()
        }
    }

    ElevatedCard(
        shape = MaterialTheme.shapes.large,
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(Modifier.padding(MdSpacing.sm), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            SectionHeader(
                icon = Icons.Filled.SaveAlt,
                title = "백업 / 복원",
                subtitle = "히스토리와 자동 복사 규칙을 JSON으로 보관해요",
                containerColor = MaterialTheme.colorScheme.tertiaryContainer,
                iconTint = MaterialTheme.colorScheme.onTertiaryContainer
            )
            lastMsg?.let { msg ->
                StatusChip(
                    text = msg,
                    container = MaterialTheme.colorScheme.secondaryContainer,
                    onContainer = MaterialTheme.colorScheme.onSecondaryContainer
                )
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FilledTonalButton(
                    onClick = { exportLauncher.launch("base64-history-${stamp}.json") },
                    shapes = ButtonDefaults.shapes(),
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(Icons.Filled.Backup, null, Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("내보내기")
                }
                OutlinedButton(
                    onClick = { importLauncher.launch(arrayOf("application/json")) },
                    shapes = ButtonDefaults.shapes(),
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(Icons.Filled.Restore, null, Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("가져오기")
                }
            }
        }
    }
}
