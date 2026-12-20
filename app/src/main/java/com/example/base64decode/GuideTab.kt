package com.example.base64decode

import android.widget.Toast
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.filled.ContentPaste
import androidx.compose.material.icons.filled.FormatListBulleted
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.LockOpen
import androidx.compose.material.icons.filled.OpenInBrowser
import androidx.compose.material.icons.filled.QrCode2
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.SwapHoriz
import androidx.compose.material3.AssistChip
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ElevatedCard
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.base64decode.ui.AnimatedCopyIconButton
import com.example.base64decode.ui.ChainStepsTimeline
import com.example.base64decode.ui.MdSpacing
import com.example.base64decode.ui.SectionHeader

/**
 * 홈(안내) 탭: 빠른 작업 바로가기 + 사용법 애니메이션 + 실시간 빠른 해독.
 * - 입력과 동시에 자동 해독 결과를 표시 (예제 칩 탭 시 별도 버튼 클릭 없이 즉시 결과 확인).
 */
@OptIn(ExperimentalMaterial3ExpressiveApi::class, ExperimentalLayoutApi::class)
@Composable
fun GuideTab(onOpenConvert: (Int) -> Unit) {
    val ctx = LocalContext.current
    val clipboard = LocalClipboardManager.current
    val hapticView = LocalView.current
    var input by rememberSaveable { mutableStateOf("") }
    var guideQr by remember { mutableStateOf<String?>(null) }

    val result = remember(input) {
        if (input.isBlank() || input.length > 4000) null
        else Base64Codec.decodeChain(input)
    }

    Column(
        Modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState())
            .padding(vertical = MdSpacing.xs),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // 빠른 작업 바로가기 타일 (디코딩 / 인코딩 / 일괄)
        Row(
            Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            QuickActionTile(
                icon = Icons.Filled.LockOpen,
                title = "디코딩",
                subtitle = "연쇄 ×3",
                container = MaterialTheme.colorScheme.primaryContainer,
                onContainer = MaterialTheme.colorScheme.onPrimaryContainer,
                onClick = { onOpenConvert(0) },
                modifier = Modifier.weight(1f)
            )
            QuickActionTile(
                icon = Icons.Filled.Lock,
                title = "인코딩",
                subtitle = "URL-safe",
                container = MaterialTheme.colorScheme.secondaryContainer,
                onContainer = MaterialTheme.colorScheme.onSecondaryContainer,
                onClick = { onOpenConvert(1) },
                modifier = Modifier.weight(1f)
            )
            QuickActionTile(
                icon = Icons.Filled.FormatListBulleted,
                title = "일괄 변환",
                subtitle = "최대 50줄",
                container = MaterialTheme.colorScheme.tertiaryContainer,
                onContainer = MaterialTheme.colorScheme.onTertiaryContainer,
                onClick = { onOpenConvert(2) },
                modifier = Modifier.weight(1f)
            )
        }

        // 사용법 애니메이션 (예제 스테이지)
        UsageAnimationCard()

        // 빠른 해독 — 실시간 인터랙티브 디코더
        ElevatedCard(
            shape = MaterialTheme.shapes.large,
            modifier = Modifier.fillMaxWidth().animateContentSize()
        ) {
            Column(Modifier.padding(MdSpacing.sm), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                SectionHeader(
                    icon = Icons.Filled.SwapHoriz,
                    title = "빠른 해독 체험",
                    subtitle = "입력하거나 예제를 탭하면 바로 해독돼요",
                    trailing = {
                        FilledTonalButton(
                            onClick = {
                                val clip = clipboard.getText()?.text
                                if (!clip.isNullOrBlank()) {
                                    input = clip
                                    hapticView.performHapticResponse(HapticResponse.CONFIRM)
                                } else {
                                    Toast.makeText(ctx, "클립보드가 비어있어요", Toast.LENGTH_SHORT).show()
                                }
                            },
                            shapes = ButtonDefaults.shapes()
                        ) {
                            Icon(Icons.Filled.ContentPaste, null, Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("붙여넣기", maxLines = 1)
                        }
                    }
                )

                OutlinedTextField(
                    value = input,
                    onValueChange = { input = it },
                    label = { Text("Base64 입력") },
                    placeholder = { Text("예: SGVsbG8sIFdvcmxkIQ==") },
                    trailingIcon = if (input.isNotEmpty()) {
                        {
                            IconButton(onClick = { input = "" }) {
                                Icon(Icons.Filled.Clear, contentDescription = "입력 지우기")
                            }
                        }
                    } else null,
                    singleLine = false,
                    minLines = 2,
                    maxLines = 4,
                    shape = MaterialTheme.shapes.medium,
                    modifier = Modifier.fillMaxWidth(),
                    textStyle = MaterialTheme.typography.bodyMedium.copy(fontFamily = FontFamily.Monospace)
                )

                // 실시간 감지 뱃지
                DetectBadge(input, result)

                // 실시간 결과 카드 (부드럽게 등장)
                AnimatedVisibility(
                    visible = result != null,
                    enter = fadeIn() + expandVertically(),
                    exit = fadeOut() + shrinkVertically()
                ) {
                    result?.let { r ->
                        val isUrl = isHttpUrl(r.finalText)
                        Card(
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.secondaryContainer),
                            shape = MaterialTheme.shapes.medium,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(
                                Modifier.padding(12.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Icon(
                                        Icons.Filled.CheckCircle,
                                        null,
                                        tint = MaterialTheme.colorScheme.onSecondaryContainer,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Spacer(Modifier.width(6.dp))
                                    Text(
                                        if (r.rounds > 1) "연쇄 해독 ×${r.rounds}" else "해독 결과",
                                        style = MaterialTheme.typography.labelLarge,
                                        color = MaterialTheme.colorScheme.onSecondaryContainer,
                                        modifier = Modifier.weight(1f)
                                    )
                                    if (isUrl) {
                                        IconButton(
                                            onClick = { openUrlSafely(ctx, r.finalText) },
                                            modifier = Modifier.size(40.dp)
                                        ) {
                                            Icon(Icons.Filled.OpenInBrowser, contentDescription = "브라우저에서 열기", modifier = Modifier.size(20.dp))
                                        }
                                    }
                                    AnimatedCopyIconButton(
                                        onCopy = {
                                            copyTextToClipboard(ctx, r.finalText, "b64")
                                            Toast.makeText(ctx, "복사됨", Toast.LENGTH_SHORT).show()
                                        },
                                        contentDescription = "결과 복사",
                                        modifier = Modifier.size(40.dp),
                                        iconSize = 18.dp
                                    )
                                    IconButton(
                                        onClick = { shareText(ctx, r.finalText) },
                                        modifier = Modifier.size(40.dp)
                                    ) {
                                        Icon(Icons.Filled.Share, contentDescription = "결과 공유", modifier = Modifier.size(18.dp))
                                    }
                                    IconButton(
                                        onClick = { guideQr = r.finalText },
                                        modifier = Modifier.size(40.dp)
                                    ) {
                                        Icon(Icons.Filled.QrCode2, contentDescription = "QR 보기", modifier = Modifier.size(18.dp))
                                    }
                                }
                                if (r.rounds > 1) {
                                    ChainStepsTimeline(
                                        steps = r.steps,
                                        textColor = MaterialTheme.colorScheme.onSecondaryContainer.copy(alpha = 0.85f)
                                    )
                                    HorizontalDivider(
                                        color = MaterialTheme.colorScheme.onSecondaryContainer.copy(alpha = 0.18f)
                                    )
                                }
                                SelectionContainer {
                                    Text(
                                        r.finalText,
                                        style = MaterialTheme.typography.bodyLarge,
                                        color = MaterialTheme.colorScheme.onSecondaryContainer,
                                        modifier = Modifier.heightIn(max = 180.dp).verticalScroll(rememberScrollState())
                                    )
                                }
                            }
                        }
                    }
                }

                // 테스트용 원탭 예제 칩
                Text(
                    "원탭 예제",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    AssistChip(
                        onClick = {
                            input = "SGVsbG8sIFdvcmxkIQ=="
                            hapticView.performHapticResponse(HapticResponse.CONFIRM)
                        },
                        label = { Text("Hello (×1)", fontFamily = FontFamily.Monospace) }
                    )
                    AssistChip(
                        onClick = {
                            input = "U0dWc2JHOHNJRmR2Y214a0lRPT0="
                            hapticView.performHapticResponse(HapticResponse.CONFIRM)
                        },
                        label = { Text("이중 연쇄 (×2)", fontFamily = FontFamily.Monospace) }
                    )
                    AssistChip(
                        onClick = {
                            input = "aHR0cHM6Ly9kZXZlbG9wZXIuYW5kcm9pZC5jb20="
                            hapticView.performHapticResponse(HapticResponse.CONFIRM)
                        },
                        label = { Text("URL 예제", fontFamily = FontFamily.Monospace) }
                    )
                }
            }
        }
        Spacer(Modifier.height(MdSpacing.xs))
    }
    guideQr?.let { QrDialog(text = it, onDismiss = { guideQr = null }) }
}

@Composable
private fun QuickActionTile(
    icon: ImageVector,
    title: String,
    subtitle: String,
    container: Color,
    onContainer: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        onClick = onClick,
        color = container,
        shape = RoundedCornerShape(18.dp),
        border = BorderStroke(1.dp, onContainer.copy(alpha = 0.08f)),
        modifier = modifier
    ) {
        Column(
            Modifier.padding(horizontal = 12.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Surface(
                shape = RoundedCornerShape(10.dp),
                color = onContainer.copy(alpha = 0.12f),
                modifier = Modifier.size(32.dp)
            ) {
                Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    Icon(icon, contentDescription = null, tint = onContainer, modifier = Modifier.size(18.dp))
                }
            }
            Column {
                Text(
                    title,
                    style = MaterialTheme.typography.titleSmall,
                    color = onContainer,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    subtitle,
                    style = MaterialTheme.typography.labelSmall,
                    color = onContainer.copy(alpha = 0.78f),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}
