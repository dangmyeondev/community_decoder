package com.example.base64decode

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animate
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.ContentCut
import androidx.compose.material.icons.filled.LockOpen
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.TouchApp
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.FilledTonalIconToggleButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.scale
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.dp
import com.example.base64decode.ui.ExpressiveChoiceGroup
import com.example.base64decode.ui.M3Motion
import com.example.base64decode.ui.MdSpacing
import com.example.base64decode.ui.SectionHeader
import com.example.base64decode.ui.StatusChip

private data class UsageStep(val title: String, val desc: String)

/**
 * 사용법 예제 스테이지 (M3 Expressive).
 * - 1단계: 실제 안드로이드 텍스트 선택 — sweep 하이라이트 + 물방울 핸들(Canvas) + 롱프레스 리플
 * - 2단계: 네이티브 플로팅 툴바 + 오버플로 메뉴, “BASE64 Tools” 행 탭 리플 루프
 * - 3단계: 실제 팝업 미니판 — 스크림 위 다이얼로그 등장(페이드+스케일 220ms) + 복사 펄스
 * - 방향성 슬라이드 전환 + 자동재생 프로그레스 바 + toggleable 재생 버튼
 */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun UsageAnimationCard() {
    val hapticView = LocalView.current
    val steps = remember {
        listOf(
            UsageStep("1 · 길게 눌러 선택", "크롬·메시지 등에서 Base64 문자열을 길게 눌러 드래그 선택"),
            UsageStep("2 · BASE64 Tools 탭", "플로팅 툴바 ⋮ 메뉴에 뜬 “BASE64 Tools”를 탭"),
            UsageStep("3 · 팝업에서 복사", "원본 + 결과 확인 → 복사 버튼, ×2·×3은 연쇄 해독")
        )
    }
    var step by remember { mutableIntStateOf(0) }
    var playing by remember { mutableStateOf(true) }
    var progress by remember { mutableFloatStateOf(0f) }

    LaunchedEffect(step, playing) {
        if (!playing) { progress = 0f; return@LaunchedEffect }
        progress = 0f
        animate(0f, 1f, animationSpec = tween(2900)) { v, _ -> progress = v }
        step = (step + 1) % steps.size
    }

    Card(
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
        shape = MaterialTheme.shapes.large,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f)),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(Modifier.padding(MdSpacing.sm), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            SectionHeader(
                icon = Icons.Filled.AutoAwesome,
                title = "사용법 한눈에 보기",
                subtitle = "다른 앱에서 바로 해독하는 3단계",
                trailing = {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        StatusChip(text = "${step + 1} / ${steps.size}")
                        FilledTonalIconToggleButton(
                            checked = playing,
                            onCheckedChange = {
                                playing = it
                                hapticView.performHapticResponse(
                                    if (it) HapticResponse.TOGGLE_ON else HapticResponse.TOGGLE_OFF
                                )
                            },
                            shapes = IconButtonDefaults.toggleableShapes()
                        ) {
                            Icon(
                                if (playing) Icons.Filled.Pause else Icons.Filled.PlayArrow,
                                contentDescription = if (playing) "자동재생 정지" else "자동재생 시작",
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    }
                }
            )

            // 일러스트 스테이지 — tonal container
            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerHigh),
                shape = RoundedCornerShape(18.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Box(
                    Modifier.fillMaxWidth().height(198.dp).padding(MdSpacing.sm),
                    contentAlignment = Alignment.Center
                ) {
                    AnimatedContent(
                        targetState = step,
                        label = "usage-stage",
                        transitionSpec = {
                            val forward = targetState > initialState || (initialState == steps.lastIndex && targetState == 0)
                            val inOff: (Int) -> Int = { if (forward) it / 3 else -it / 3 }
                            val outOff: (Int) -> Int = { if (forward) -it / 3 else it / 3 }
                            (slideInHorizontally(tween(M3Motion.EnterMs, easing = M3Motion.EmphasizedDecelerate), inOff) + fadeIn()) togetherWith
                                (slideOutHorizontally(tween(M3Motion.ExitMs, easing = M3Motion.EmphasizedAccelerate), outOff) + fadeOut())
                        }
                    ) { s ->
                        when (s) {
                            0 -> NativeSelectIllustration()
                            1 -> NativeToolbarIllustration()
                            else -> NativePopupIllustration()
                        }
                    }
                }
            }

            // 자동재생 프로그레스 (상태 격리: 바만 리컴포즈)
            StageProgress(progress = { progress })

            AnimatedContent(
                targetState = step,
                label = "usage-text",
                transitionSpec = {
                    (fadeIn(tween(240))) togetherWith (fadeOut(tween(140)))
                }
            ) { s ->
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(steps[s].title, style = MaterialTheme.typography.titleSmall)
                    Text(
                        steps[s].desc,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            ExpressiveChoiceGroup(
                options = listOf("1 선택", "2 툴바", "3 복사"),
                selected = step,
                onSelect = { step = it; playing = false },
                modifier = Modifier.fillMaxWidth()
            )
        }
    }
}

/** 자동재생 프로그레스 바 — progress 상태 읽기 격리용 (부모 리컴포즈 방지). */
@Composable
private fun StageProgress(progress: () -> Float) {
    LinearProgressIndicator(
        progress = progress,
        modifier = Modifier.fillMaxWidth().height(5.dp),
        strokeCap = StrokeCap.Round,
        trackColor = MaterialTheme.colorScheme.surfaceContainerHighest
    )
}

// ── 네이티브 재현 일러스트 3종 (전부 render-phase 애니메이션: relayout 없음) ──

/** 안드로이드 물방울 선택 핸들 (좌·우 동일, 아래를 향함). */
@Composable
private fun HandleDrop(color: Color, modifier: Modifier = Modifier) {
    Canvas(modifier.size(16.dp, 26.dp)) {
        val w = size.width
        val r = w / 2f
        drawCircle(color = color, radius = r, center = Offset(w / 2f, r + 2f))
        drawPath(
            Path().apply {
                moveTo(1.5f, r + 2f)
                lineTo(w - 1.5f, r + 2f)
                lineTo(w / 2f, size.height)
                close()
            },
            color = color
        )
    }
}

@Composable
private fun NativeSelectIllustration() {
    val infinite = rememberInfiniteTransition(label = "sel")
    val sweep by infinite.animateFloat(
        0.3f, 1f,
        infiniteRepeatable(tween(1500, easing = M3Motion.EmphasizedDecelerate), RepeatMode.Restart),
        label = "sweep"
    )
    val ripple by infinite.animateFloat(
        0.25f, 1f,
        infiniteRepeatable(tween(1600), RepeatMode.Restart),
        label = "ripple"
    )
    val selColor = MaterialTheme.colorScheme.primary
    val lineColor = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.28f)

    Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Card(
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
            shape = RoundedCornerShape(12.dp),
            modifier = Modifier.fillMaxWidth(0.96f)
        ) {
            BoxWithConstraints(Modifier.padding(horizontal = 12.dp, vertical = 10.dp)) {
                val w = maxWidth
                val density = LocalDensity.current
                val wPx = remember(w, density) { with(density) { w.toPx() } }
                val gripPx = remember(density) { with(density) { 10.dp.toPx() } }
                val trackPx = wPx * 0.32f
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Box(Modifier.fillMaxWidth(0.9f).height(8.dp).background(lineColor, RoundedCornerShape(4.dp)))
                    Box(Modifier.fillMaxWidth()) {
                        Text(
                            "SGVsbG8sIFdvcmxkIQ==",
                            fontFamily = FontFamily.Monospace,
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Box(
                            Modifier.fillMaxWidth().height(20.dp)
                                .graphicsLayer {
                                    scaleX = sweep
                                    transformOrigin = TransformOrigin(0f, 0.5f)
                                }
                                .background(selColor.copy(alpha = 0.28f), RoundedCornerShape(4.dp))
                        )
                        Box(
                            Modifier.align(Alignment.CenterStart).size(26.dp)
                                .graphicsLayer {
                                    scaleX = ripple
                                    scaleY = ripple
                                    alpha = (1.25f - ripple).coerceIn(0f, 1f)
                                    translationX = trackPx * ripple
                                }
                                .background(selColor.copy(alpha = 0.25f), CircleShape)
                        )
                    }
                    Box(Modifier.fillMaxWidth(0.65f).height(8.dp).background(lineColor, RoundedCornerShape(4.dp)))
                }
                HandleDrop(selColor, Modifier.offset(x = (-6).dp, y = 26.dp))
                HandleDrop(
                    selColor,
                    Modifier.offset(y = 26.dp)
                        .graphicsLayer { translationX = wPx * sweep - gripPx }
                )
            }
        }
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            Icon(Icons.Filled.TouchApp, null, tint = selColor, modifier = Modifier.size(18.dp))
            Text(
                "길게 눌러 드래그 — 네이티브 선택 핸들",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
private fun NativeToolbarIllustration() {
    val infinite = rememberInfiniteTransition(label = "tool")
    val ripple by infinite.animateFloat(
        0.3f, 1f,
        infiniteRepeatable(tween(1400, easing = M3Motion.EmphasizedDecelerate), RepeatMode.Restart),
        label = "ripple"
    )
    val press by infinite.animateFloat(
        1f, 0.96f,
        infiniteRepeatable(tween(700), RepeatMode.Reverse),
        label = "press"
    )
    val barColor = MaterialTheme.colorScheme.inverseSurface
    val onBar = MaterialTheme.colorScheme.inverseOnSurface

    Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Surface(
            shape = RoundedCornerShape(999.dp),
            color = barColor,
            shadowElevation = 6.dp
        ) {
            Row(Modifier.padding(horizontal = 8.dp, vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Filled.ContentCut, null, tint = onBar, modifier = Modifier.size(20.dp).padding(2.dp))
                Icon(Icons.Filled.ContentCopy, null, tint = onBar, modifier = Modifier.size(20.dp).padding(2.dp))
                Icon(Icons.Filled.Share, null, tint = onBar, modifier = Modifier.size(20.dp).padding(2.dp))
                Box(
                    Modifier.size(28.dp).background(onBar.copy(alpha = 0.22f), CircleShape),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(Icons.Filled.MoreVert, null, tint = onBar, modifier = Modifier.size(20.dp))
                }
            }
        }
        Box(contentAlignment = Alignment.Center) {
            Box(
                Modifier.size(116.dp)
                    .graphicsLayer {
                        scaleX = ripple
                        scaleY = ripple
                        alpha = (1.15f - ripple).coerceIn(0f, 1f)
                    }
                    .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.25f), CircleShape)
            )
            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerHighest),
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.fillMaxWidth(0.74f).scale(press)
            ) {
                Column(Modifier.padding(vertical = 4.dp)) {
                    Text(
                        "번역",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 7.dp)
                    )
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                    Row(
                        Modifier.background(MaterialTheme.colorScheme.primaryContainer)
                            .padding(horizontal = 14.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(Icons.Filled.LockOpen, null, tint = MaterialTheme.colorScheme.onPrimaryContainer, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text(
                            "BASE64 Tools",
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.onPrimaryContainer,
                            modifier = Modifier.weight(1f)
                        )
                        Icon(Icons.Filled.TouchApp, null, tint = MaterialTheme.colorScheme.onPrimaryContainer, modifier = Modifier.size(18.dp))
                    }
                }
            }
        }
        Text(
            "⋮ 메뉴 → BASE64 Tools 탭 한 번",
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

@Composable
private fun NativePopupIllustration() {
    var shown by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) { shown = true }
    val cardScale by animateFloatAsState(
        if (shown) 1f else 0.88f,
        animationSpec = tween(220, easing = M3Motion.EmphasizedDecelerate),
        label = "dlg"
    )
    val cardAlpha by animateFloatAsState(if (shown) 1f else 0f, animationSpec = tween(180), label = "dlgA")
    val infinite = rememberInfiniteTransition(label = "copy")
    val pulse by infinite.animateFloat(1f, 1.12f, infiniteRepeatable(tween(800), RepeatMode.Reverse), label = "pulse")

    Box(
        Modifier.fillMaxWidth(0.96f).alpha(cardAlpha).scale(cardScale)
            .background(Color.Black.copy(alpha = 0.42f), RoundedCornerShape(16.dp))
            .padding(10.dp),
        contentAlignment = Alignment.Center
    ) {
        Card(
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerHigh),
            shape = RoundedCornerShape(24.dp),
            modifier = Modifier.fillMaxWidth(0.86f)
        ) {
            Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Surface(shape = CircleShape, color = MaterialTheme.colorScheme.primaryContainer, modifier = Modifier.size(28.dp)) {
                        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                            Icon(Icons.Filled.CheckCircle, null, tint = MaterialTheme.colorScheme.onPrimaryContainer, modifier = Modifier.size(16.dp))
                        }
                    }
                    Spacer(Modifier.width(8.dp))
                    Text("BASE64 Tools", style = MaterialTheme.typography.titleSmall, modifier = Modifier.weight(1f))
                    Text("×1", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
                }
                Card(
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.secondaryContainer),
                    shape = RoundedCornerShape(12.dp)
                ) {
                    Text(
                        "Hello, World!",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSecondaryContainer,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp)
                    )
                }
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.End, modifier = Modifier.fillMaxWidth()) {
                    Surface(shape = CircleShape, color = MaterialTheme.colorScheme.primary, modifier = Modifier.size(36.dp).scale(pulse)) {
                        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                            Icon(Icons.Filled.ContentCopy, null, tint = MaterialTheme.colorScheme.onPrimary, modifier = Modifier.size(18.dp))
                        }
                    }
                }
            }
        }
    }
}
