package com.example.base64decode

import android.content.Intent
import android.os.Bundle
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.MutableTransitionState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.scaleIn
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Cancel
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.OpenInBrowser
import androidx.compose.material.icons.filled.QrCode2
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.SwapHoriz
import androidx.compose.material3.AssistChip
import androidx.compose.material3.AssistChipDefaults
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ElevatedCard
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.base64decode.ui.AnimatedCopyButton
import com.example.base64decode.ui.AnimatedCopyIconButton
import com.example.base64decode.ui.AppTheme
import com.example.base64decode.ui.ChainStepsTimeline
import com.example.base64decode.ui.M3Motion
import com.example.base64decode.ui.MdSpacing
import com.example.base64decode.ui.PopupShape
import com.example.base64decode.ui.StatusChip
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * M3 Expressive 팝업: 번역 앱처럼 중앙 ElevatedCard 1장 (적응형 너비·24dp·tonal elevation).
 * - 헤더: 상태 아바타 + BASE64 타이틀 + ×N 칩 + 닫기
 * - ENCODED: 원본 + 인라인 복사 / DECODED: 결과 + 복사·공유·QR (+URL이면 브라우저 열기)
 * - 결과 URL이면 하단 주 버튼이 "브라우저 열기"로 바뀜
 * - 등장: fade+scale (emphasized), 바깥 탭 → 종료, 카드 안 탭 → 유지
 */
class DecodeActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setFinishOnTouchOutside(true)
        val original = intent?.getCharSequenceExtra(Intent.EXTRA_PROCESS_TEXT)?.toString().orEmpty()
        val chain = Base64Codec.decodeChain(original)
        val firstRun = savedInstanceState == null
        setContent {
            var matchedRule by remember { mutableStateOf<AutoCopyRule?>(null) }
            LaunchedEffect(Unit) {
                val rule = withContext(Dispatchers.IO) {
                    if (chain != null) {
                        HistoryStore.addHistory(this@DecodeActivity, original, chain.finalText, chain.rounds)
                    }
                    chain?.let { AutoCopyStore.match(this@DecodeActivity, it.finalText) }
                }
                matchedRule = rule
                if (firstRun && rule != null) {
                    copyTextToClipboard(this@DecodeActivity, rule.value, "base64-autocopy")
                    Toast.makeText(
                        this@DecodeActivity,
                        "자동 복사됨 (${rule.pattern})",
                        Toast.LENGTH_SHORT
                    ).show()
                }
            }
            AppTheme(
                themeMode = AppPrefs.getThemeMode(this),
                dynamicColor = AppPrefs.isDynamic(this),
                syncSystemBars = false
            ) {
                DecodePopup(
                    original = original.ifEmpty { "(빈 텍스트)" },
                    chain = chain,
                    matchedRule = matchedRule,
                    onCopy = { text ->
                        copyTextToClipboard(this, text, "base64-decoded")
                        Toast.makeText(this, "복사됨", Toast.LENGTH_SHORT).show()
                    },
                    onClose = { finish() }
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun DecodePopup(
    original: String,
    chain: Base64Codec.ChainResult?,
    matchedRule: AutoCopyRule?,
    onCopy: (String) -> Unit,
    onClose: () -> Unit
) {
    val ok = chain != null
    val ctx = LocalContext.current
    val hapticView = LocalView.current
    var qrText by remember { mutableStateOf<String?>(null) }
    val enter = remember { MutableTransitionState(false).apply { targetState = true } }

    Box(
        Modifier
            .fillMaxSize()
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = onClose
            ),
        contentAlignment = Alignment.Center
    ) {
        AnimatedVisibility(
            visibleState = enter,
            enter = fadeIn(tween(M3Motion.EnterMs, easing = M3Motion.EmphasizedDecelerate)) +
                scaleIn(tween(M3Motion.EnterMs, easing = M3Motion.EmphasizedDecelerate), initialScale = 0.92f)
        ) {
            ElevatedCard(
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 420.dp)
                    .padding(horizontal = 20.dp, vertical = 16.dp)
                    .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) {}
                    .animateContentSize(),
                shape = PopupShape,
                colors = CardDefaults.elevatedCardColors(
                    containerColor = MaterialTheme.colorScheme.surfaceContainerLow
                )
            ) {
                Column(
                    Modifier
                        .verticalScroll(rememberScrollState())
                        .padding(MdSpacing.sm),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    // 헤더: 상태 아바타 + BASE64 + ×N 칩 + 닫기
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Surface(
                            shape = MaterialTheme.shapes.medium,
                            color = if (ok) MaterialTheme.colorScheme.primaryContainer
                            else MaterialTheme.colorScheme.errorContainer,
                            modifier = Modifier.size(42.dp)
                        ) {
                            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                                Icon(
                                    if (ok) Icons.Filled.CheckCircle else Icons.Filled.Cancel,
                                    contentDescription = if (ok) "해독 성공" else "해독 실패",
                                    tint = if (ok) MaterialTheme.colorScheme.onPrimaryContainer
                                    else MaterialTheme.colorScheme.onErrorContainer,
                                    modifier = Modifier.size(22.dp)
                                )
                            }
                        }
                        Spacer(Modifier.width(10.dp))
                        Column(Modifier.weight(1f)) {
                            Text(
                                "BASE64",
                                style = MaterialTheme.typography.titleLarge,
                                modifier = Modifier.semantics { heading() }
                            )
                            Text(
                                if (chain != null && chain.rounds > 1) "연쇄 해독 ${chain.rounds}회 성공"
                                else if (ok) "해독 성공" else "유효한 Base64가 아니에요",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        StatusChip(
                            text = if (chain != null && chain.rounds > 1) "×${chain.rounds}"
                            else if (ok) "×1" else "실패",
                            container = if (ok) MaterialTheme.colorScheme.primaryContainer
                            else MaterialTheme.colorScheme.errorContainer,
                            onContainer = if (ok) MaterialTheme.colorScheme.onPrimaryContainer
                            else MaterialTheme.colorScheme.onErrorContainer
                        )
                        IconButton(onClick = onClose, modifier = Modifier.size(44.dp)) {
                            Icon(Icons.Filled.Close, contentDescription = "닫기", modifier = Modifier.size(20.dp))
                        }
                    }

                    val isResultUrl = chain != null && isHttpUrl(chain.finalText)

                    // ENCODED 섹션
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(
                                "ENCODED",
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold,
                                letterSpacing = 1.sp,
                                color = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.weight(1f)
                            )
                            AnimatedCopyIconButton(
                                onCopy = { onCopy(original) },
                                contentDescription = "원본 복사",
                                modifier = Modifier.size(40.dp),
                                iconSize = 18.dp
                            )
                        }
                        ResultField(
                            text = original,
                            container = MaterialTheme.colorScheme.surfaceContainerHigh,
                            onContainer = MaterialTheme.colorScheme.onSurface,
                            maxH = 96.dp
                        )
                    }

                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f))

                    // DECODED 섹션 + 복사·공유·QR (+URL이면 브라우저 열기)
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(
                                if (chain != null && chain.rounds > 1) "DECODED ×${chain.rounds}" else "DECODED",
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold,
                                letterSpacing = 1.sp,
                                color = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.weight(1f)
                            )
                            if (isResultUrl) {
                                IconButton(
                                    onClick = { openUrlSafely(ctx, chain!!.finalText) },
                                    modifier = Modifier.size(40.dp)
                                ) {
                                    Icon(Icons.Filled.OpenInBrowser, contentDescription = "브라우저에서 열기", modifier = Modifier.size(18.dp))
                                }
                            }
                            if (chain != null) {
                                IconButton(
                                    onClick = { shareText(ctx, chain.finalText) },
                                    modifier = Modifier.size(40.dp)
                                ) {
                                    Icon(Icons.Filled.Share, contentDescription = "결과 공유", modifier = Modifier.size(18.dp))
                                }
                                IconButton(
                                    onClick = { qrText = chain.finalText },
                                    modifier = Modifier.size(40.dp)
                                ) {
                                    Icon(Icons.Filled.QrCode2, contentDescription = "QR 보기", modifier = Modifier.size(18.dp))
                                }
                                AnimatedCopyIconButton(
                                    onCopy = { onCopy(chain.finalText) },
                                    contentDescription = "결과 복사",
                                    modifier = Modifier.size(40.dp),
                                    iconSize = 18.dp
                                )
                            }
                        }

                        if (chain != null && chain.rounds > 1) {
                            ChainStepsTimeline(steps = chain.steps)
                        }

                        if (matchedRule != null) {
                            AssistChip(
                                onClick = {
                                    onCopy(matchedRule.value)
                                    hapticView.performHapticResponse(HapticResponse.CONFIRM)
                                },
                                label = {
                                    Text(
                                        "${matchedRule.pattern} → " +
                                            matchedRule.value.replace("\n", " ").take(20) +
                                            " 자동 복사됨",
                                        maxLines = 1,
                                        softWrap = false,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                },
                                leadingIcon = {
                                    Icon(Icons.Filled.SwapHoriz, contentDescription = null, modifier = Modifier.size(18.dp))
                                },
                                colors = AssistChipDefaults.assistChipColors(
                                    containerColor = MaterialTheme.colorScheme.tertiaryContainer
                                ),
                                modifier = Modifier.fillMaxWidth()
                            )
                        }

                        ResultField(
                            text = chain?.finalText
                                ?: "선택한 텍스트에서 Base64를 찾지 못했어요.\n길이(4의 배수)·문자(+ / = · - _)를 확인하고 다시 선택해주세요.",
                            container = if (ok) MaterialTheme.colorScheme.secondaryContainer
                            else MaterialTheme.colorScheme.errorContainer,
                            onContainer = if (ok) MaterialTheme.colorScheme.onSecondaryContainer
                            else MaterialTheme.colorScheme.onErrorContainer,
                            maxH = 180.dp,
                            border = if (ok) BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.2f)) else null
                        )
                    }

                    // 하단 액션: 닫기 1/3 + 주요 행동 2/3
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedButton(
                            onClick = onClose,
                            shapes = ButtonDefaults.shapes(),
                            modifier = Modifier.weight(1f).heightIn(min = 48.dp)
                        ) {
                            Text("닫기", maxLines = 1, softWrap = false, overflow = TextOverflow.Ellipsis)
                        }
                        if (chain != null) {
                            if (isResultUrl) {
                                Button(
                                    onClick = { openUrlSafely(ctx, chain.finalText) },
                                    shapes = ButtonDefaults.shapes(),
                                    modifier = Modifier.weight(2f).heightIn(min = 48.dp)
                                ) {
                                    Icon(Icons.Filled.OpenInBrowser, null, Modifier.size(18.dp))
                                    Spacer(Modifier.width(6.dp))
                                    Text(
                                        "브라우저 열기",
                                        maxLines = 1,
                                        softWrap = false,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            } else {
                                AnimatedCopyButton(
                                    onCopy = { onCopy(chain.finalText) },
                                    label = "결과 복사",
                                    modifier = Modifier.weight(2f).heightIn(min = 48.dp)
                                )
                            }
                        }
                    }
                }
            }
        }
    }
    qrText?.let { QrDialog(text = it, onDismiss = { qrText = null }) }
}

/** ENCODED/DECODED 통일 텍스트 필드 (모노 + 14dp + 스크롤). */
@Composable
private fun ResultField(
    text: String,
    container: Color,
    onContainer: Color,
    maxH: Dp,
    border: BorderStroke? = null,
    style: TextStyle = MaterialTheme.typography.bodyMedium
) {
    Card(
        shape = MaterialTheme.shapes.medium,
        colors = CardDefaults.cardColors(containerColor = container),
        border = border,
        modifier = Modifier.fillMaxWidth()
    ) {
        SelectionContainer {
            Text(
                text,
                fontFamily = FontFamily.Monospace,
                style = style,
                color = onContainer,
                modifier = Modifier
                    .padding(12.dp)
                    .heightIn(max = maxH)
                    .verticalScroll(rememberScrollState())
            )
        }
    }
}
