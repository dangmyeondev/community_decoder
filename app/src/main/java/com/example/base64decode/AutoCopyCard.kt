package com.example.base64decode

import android.widget.Toast
import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.SwapHoriz
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ElevatedCard
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.base64decode.ui.MdSpacing
import com.example.base64decode.ui.SectionHeader
import com.example.base64decode.ui.StatusChip

/**
 * 자동 복사 규칙 설정 카드.
 * - 마스터 스위치 + 규칙 목록 (탭=편집, 스위치=개별 ON/OFF, 휴지통=삭제)
 * - 추가/편집 다이얼로그: 패턴·값 + 테스트 문구로 실시간 매칭 미리보기
 */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun AutoCopyRulesCard() {
    val ctx = LocalContext.current
    val hapticView = LocalView.current
    var tick by remember { mutableIntStateOf(0) }
    var master by remember(tick) { mutableStateOf(AutoCopyStore.isMasterEnabled(ctx)) }
    val rules = remember(tick) { AutoCopyStore.getRules(ctx) }
    var editing by remember { mutableStateOf<AutoCopyRule?>(null) }
    var adding by remember { mutableStateOf(false) }

    ElevatedCard(
        shape = MaterialTheme.shapes.large,
        modifier = Modifier.fillMaxWidth().animateContentSize()
    ) {
        Column(Modifier.padding(MdSpacing.sm), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            SectionHeader(
                icon = Icons.Filled.SwapHoriz,
                title = "자동 복사 규칙",
                subtitle = if (rules.isEmpty()) "팝업 디코딩 결과 매칭 시 프리셋 값 복사" else "${rules.size}개 규칙 등록됨",
                trailing = {
                    Switch(
                        checked = master,
                        onCheckedChange = {
                            master = it
                            AutoCopyStore.setMasterEnabled(ctx, it)
                            tick++
                            hapticView.performHapticResponse(
                                if (it) HapticResponse.TOGGLE_ON else HapticResponse.TOGGLE_OFF
                            )
                            Toast.makeText(ctx, if (it) "자동 복사 켬" else "자동 복사 끔", Toast.LENGTH_SHORT).show()
                        }
                    )
                }
            )

            // 보안 주의 배너 (은은한 톤)
            Surface(
                color = MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.45f),
                shape = MaterialTheme.shapes.small,
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        Icons.Filled.Info,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onErrorContainer,
                        modifier = Modifier.size(16.dp)
                    )
                    Text(
                        "값은 기기에 평문 저장됩니다. ID 등 저민감 값만 사용하세요 (비밀번호·토큰 금지).",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onErrorContainer
                    )
                }
            }

            if (rules.isEmpty()) {
                Surface(
                    color = MaterialTheme.colorScheme.surfaceContainerHigh,
                    shape = MaterialTheme.shapes.medium,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        "아직 규칙이 없어요 — 예: naver.com 포함 시 아이디 자동 복사",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(12.dp)
                    )
                }
            } else {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    rules.forEach { r ->
                        val active = master && r.enabled
                        Card(
                            colors = CardDefaults.cardColors(
                                containerColor = MaterialTheme.colorScheme.surfaceContainerHigh
                            ),
                            border = BorderStroke(
                                1.dp,
                                if (active) MaterialTheme.colorScheme.primary.copy(alpha = 0.25f)
                                else MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f)
                            ),
                            shape = MaterialTheme.shapes.medium,
                            modifier = Modifier
                                .fillMaxWidth()
                                .alpha(if (active) 1f else 0.6f)
                                .clickable { editing = r }
                        ) {
                            Row(
                                Modifier.fillMaxWidth().padding(start = 12.dp, end = 4.dp, top = 8.dp, bottom = 8.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                    Text(
                                        r.pattern,
                                        fontFamily = FontFamily.Monospace,
                                        style = MaterialTheme.typography.bodyMedium,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        "→ " + r.value.replace("\n", " ").take(40),
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                                Switch(
                                    checked = r.enabled,
                                    onCheckedChange = {
                                        AutoCopyStore.setRuleEnabled(ctx, r.id, it)
                                        tick++
                                        hapticView.performHapticResponse(
                                            if (it) HapticResponse.TOGGLE_ON else HapticResponse.TOGGLE_OFF
                                        )
                                    }
                                )
                                IconButton(onClick = {
                                    AutoCopyStore.deleteRule(ctx, r.id)
                                    tick++
                                    hapticView.performHapticResponse(HapticResponse.REJECT)
                                    Toast.makeText(ctx, "규칙 삭제됨", Toast.LENGTH_SHORT).show()
                                }) {
                                    Icon(Icons.Filled.Delete, contentDescription = "규칙 삭제")
                                }
                            }
                        }
                    }
                }
            }

            FilledTonalButton(
                onClick = { adding = true },
                shapes = ButtonDefaults.shapes(),
                modifier = Modifier.fillMaxWidth()
            ) {
                Icon(Icons.Filled.Add, null, Modifier.size(18.dp))
                Spacer(Modifier.width(6.dp))
                Text("규칙 추가")
            }
        }
    }

    if (adding || editing != null) {
        RuleEditDialog(
            initial = editing,
            onDismiss = { adding = false; editing = null },
            onSave = { pattern, value ->
                val ok = if (editing != null) {
                    AutoCopyStore.updateRule(ctx, editing!!.copy(pattern = pattern, value = value))
                } else {
                    AutoCopyStore.addRule(ctx, pattern, value) != null
                }
                if (ok) {
                    hapticView.performHapticResponse(HapticResponse.CONFIRM)
                    Toast.makeText(ctx, "규칙 저장됨", Toast.LENGTH_SHORT).show()
                    adding = false; editing = null; tick++
                } else {
                    hapticView.performHapticResponse(HapticResponse.REJECT)
                    Toast.makeText(ctx, "저장 실패 — 빈값·중복 패턴을 확인하세요", Toast.LENGTH_LONG).show()
                }
            }
        )
    }
}

@Composable
private fun RuleEditDialog(
    initial: AutoCopyRule?,
    onDismiss: () -> Unit,
    onSave: (String, String) -> Unit
) {
    var pattern by remember(initial) { mutableStateOf(initial?.pattern.orEmpty()) }
    var value by remember(initial) { mutableStateOf(initial?.value.orEmpty()) }
    var test by remember { mutableStateOf("") }
    val hit = test.isNotBlank() && pattern.isNotBlank() &&
        test.lowercase().contains(pattern.trim().lowercase())

    AlertDialog(
        onDismissRequest = onDismiss,
        icon = { Icon(Icons.Filled.SwapHoriz, null) },
        title = { Text(if (initial == null) "자동 복사 규칙 추가" else "자동 복사 규칙 편집") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = pattern,
                    onValueChange = { pattern = it },
                    label = { Text("패턴 (포함 매칭)") },
                    placeholder = { Text("예: naver.com") },
                    singleLine = true,
                    shape = MaterialTheme.shapes.small,
                    modifier = Modifier.fillMaxWidth(),
                    textStyle = MaterialTheme.typography.bodyMedium.copy(fontFamily = FontFamily.Monospace)
                )
                OutlinedTextField(
                    value = value,
                    onValueChange = { value = it },
                    label = { Text("자동 복사할 값") },
                    placeholder = { Text("예: 내 아이디") },
                    singleLine = true,
                    shape = MaterialTheme.shapes.small,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = test,
                    onValueChange = { test = it },
                    label = { Text("테스트 문구 (선택)") },
                    placeholder = { Text("예: https://www.naver.com/abc") },
                    singleLine = true,
                    shape = MaterialTheme.shapes.small,
                    modifier = Modifier.fillMaxWidth(),
                    textStyle = MaterialTheme.typography.bodySmall.copy(fontFamily = FontFamily.Monospace)
                )
                if (test.isNotBlank() && pattern.isNotBlank()) {
                    StatusChip(
                        text = if (hit) "패턴 일치 — 값이 자동 복사돼요" else "패턴 불일치",
                        container = if (hit) MaterialTheme.colorScheme.secondaryContainer
                        else MaterialTheme.colorScheme.errorContainer,
                        onContainer = if (hit) MaterialTheme.colorScheme.onSecondaryContainer
                        else MaterialTheme.colorScheme.onErrorContainer,
                        leading = if (hit) {
                            {
                                Icon(
                                    Icons.Filled.CheckCircle, null, Modifier.size(15.dp),
                                    tint = MaterialTheme.colorScheme.onSecondaryContainer
                                )
                            }
                        } else null
                    )
                } else {
                    Text(
                        "테스트 문구를 입력하면 매칭 여부를 바로 확인할 수 있어요.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        },
        confirmButton = {
            TextButton(
                onClick = { onSave(pattern, value) },
                enabled = pattern.isNotBlank() && value.isNotBlank()
            ) { Text("저장") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("취소") } }
    )
}
