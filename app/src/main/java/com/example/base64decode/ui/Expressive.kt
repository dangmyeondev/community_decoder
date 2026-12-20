package com.example.base64decode.ui

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.ContentPaste
import androidx.compose.material.icons.filled.FileOpen
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.LockOpen
import androidx.compose.material.icons.filled.QrCode2
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SplitButtonDefaults
import androidx.compose.material3.SplitButtonLayout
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import com.example.base64decode.HapticResponse
import com.example.base64decode.performHapticResponse
import kotlinx.coroutines.delay

/**
 * 활성 thumb가 스프링으로 미끄러지는 M3 Expressive segmented control.
 * - 48dp 터치 타깃, 선택적 아이콘, 탭 시 미세 햅틱 피드백, 개별 InteractionSource.
 */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun ExpressiveChoiceGroup(
    options: List<String>,
    selected: Int,
    onSelect: (Int) -> Unit,
    modifier: Modifier = Modifier,
    icons: List<ImageVector>? = null
) {
    val hapticView = LocalView.current
    BoxWithConstraints(modifier) {
        val count = options.size.coerceAtLeast(1)
        val trackPad = 4.dp
        val barH = 48.dp
        val segW = (maxWidth - trackPad * 2) / count
        val thumbX by animateDpAsState(
            targetValue = trackPad + segW * selected.coerceIn(0, count - 1),
            animationSpec = spring(
                dampingRatio = Spring.DampingRatioNoBouncy,
                stiffness = Spring.StiffnessMedium
            ),
            label = "choice-thumb"
        )
        Box(
            Modifier
                .fillMaxWidth()
                .height(barH)
                .clip(RoundedCornerShape(999.dp))
                .background(
                    MaterialTheme.colorScheme.surfaceContainerHighest,
                    RoundedCornerShape(999.dp)
                )
                .border(
                    width = 1.dp,
                    color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f),
                    shape = RoundedCornerShape(999.dp)
                )
                .selectableGroup()
        ) {
            Box(
                Modifier
                    .offset { IntOffset(thumbX.roundToPx(), trackPad.roundToPx()) }
                    .width(segW)
                    .height(barH - trackPad * 2)
                    .background(
                        MaterialTheme.colorScheme.secondaryContainer,
                        RoundedCornerShape(999.dp)
                    )
            )
            Row(Modifier.fillMaxSize()) {
                options.forEachIndexed { i, label ->
                    val active = selected == i
                    val interaction = remember { MutableInteractionSource() }
                    val labelColor by animateColorAsState(
                        targetValue = if (active) MaterialTheme.colorScheme.onSecondaryContainer
                        else MaterialTheme.colorScheme.onSurfaceVariant,
                        label = "choice-label-$i"
                    )
                    Box(
                        Modifier
                            .weight(1f)
                            .fillMaxHeight()
                            .selectable(
                                selected = active,
                                onClick = {
                                    if (!active) {
                                        hapticView.performHapticResponse(HapticResponse.TOGGLE_ON)
                                        onSelect(i)
                                    }
                                },
                                role = Role.RadioButton,
                                interactionSource = interaction,
                                indication = null
                            ),
                        contentAlignment = Alignment.Center
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(5.dp),
                            modifier = Modifier.padding(horizontal = 6.dp)
                        ) {
                            icons?.getOrNull(i)?.let { icon ->
                                Icon(
                                    icon,
                                    contentDescription = null,
                                    tint = labelColor,
                                    modifier = Modifier.size(16.dp)
                                )
                            }
                            Text(
                                label,
                                color = labelColor,
                                style = MaterialTheme.typography.labelLarge,
                                maxLines = 1,
                                softWrap = false,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            }
        }
    }
}

/**
 * 일관된 카드 섹션 헤더 (아이콘 배지 + 타이틀 + 선택적 부제목/우측 액션).
 */
@Composable
fun SectionHeader(
    icon: ImageVector,
    title: String,
    modifier: Modifier = Modifier,
    subtitle: String? = null,
    containerColor: Color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.65f),
    iconTint: Color = MaterialTheme.colorScheme.onPrimaryContainer,
    trailing: (@Composable () -> Unit)? = null
) {
    Row(
        modifier = modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Surface(
            shape = RoundedCornerShape(12.dp),
            color = containerColor,
            modifier = Modifier.size(36.dp)
        ) {
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Icon(icon, contentDescription = null, tint = iconTint, modifier = Modifier.size(20.dp))
            }
        }
        Column(Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.titleMedium)
            if (subtitle != null) {
                Text(
                    subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
        trailing?.invoke()
    }
}

/**
 * 복사 성공 시 1.4초간 "복사됨 ✓" 모핑 상태를 유지하는 헬퍼.
 */
@Composable
fun rememberCopyFeedback(): Pair<Boolean, () -> Unit> {
    var copied by remember { mutableStateOf(false) }
    var trigger by remember { mutableStateOf(0) }
    LaunchedEffect(trigger) {
        if (trigger > 0) {
            copied = true
            delay(1400)
            copied = false
        }
    }
    return copied to { trigger++ }
}

/**
 * 아이콘+라벨이 복사 → 복사됨 ✓ 로 부드럽게 전환되는 M3 Expressive 복사 버튼.
 */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun AnimatedCopyButton(
    onCopy: () -> Unit,
    modifier: Modifier = Modifier,
    label: String = "복사",
    tonal: Boolean = false
) {
    val hapticView = LocalView.current
    val (copied, triggerCopy) = rememberCopyFeedback()
    val content: @Composable () -> Unit = {
        AnimatedContent(
            targetState = copied,
            transitionSpec = {
                (fadeIn() + scaleIn(initialScale = 0.85f)) togetherWith
                    (fadeOut() + scaleOut(targetScale = 0.85f))
            },
            label = "copy-btn"
        ) { done ->
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    if (done) Icons.Filled.Check else Icons.Filled.ContentCopy,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(Modifier.width(6.dp))
                Text(
                    if (done) "복사됨" else label,
                    maxLines = 1,
                    softWrap = false,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
    val clickAction = {
        onCopy()
        triggerCopy()
        hapticView.performHapticResponse(HapticResponse.CONFIRM)
    }
    if (tonal) {
        FilledTonalButton(
            onClick = clickAction,
            shapes = ButtonDefaults.shapes(),
            modifier = modifier.heightIn(min = 44.dp)
        ) { content() }
    } else {
        Button(
            onClick = clickAction,
            shapes = ButtonDefaults.shapes(),
            modifier = modifier.heightIn(min = 44.dp)
        ) { content() }
    }
}

/**
 * 복사 아이콘이 체크로 부드럽게 전환되는 48dp IconButton.
 */
@Composable
fun AnimatedCopyIconButton(
    onCopy: () -> Unit,
    contentDescription: String,
    modifier: Modifier = Modifier,
    iconSize: androidx.compose.ui.unit.Dp = 20.dp
) {
    val hapticView = LocalView.current
    val (copied, triggerCopy) = rememberCopyFeedback()
    val tint by animateColorAsState(
        targetValue = if (copied) MaterialTheme.colorScheme.primary
        else MaterialTheme.colorScheme.onSurfaceVariant,
        label = "copy-icon-tint"
    )
    IconButton(
        onClick = {
            onCopy()
            triggerCopy()
            hapticView.performHapticResponse(HapticResponse.CONFIRM)
        },
        modifier = modifier.size(48.dp)
    ) {
        AnimatedContent(
            targetState = copied,
            transitionSpec = {
                (fadeIn() + scaleIn(initialScale = 0.7f)) togetherWith
                    (fadeOut() + scaleOut(targetScale = 0.7f))
            },
            label = "copy-icon"
        ) { done ->
            Icon(
                if (done) Icons.Filled.Check else Icons.Filled.ContentCopy,
                contentDescription = if (done) "복사됨" else contentDescription,
                tint = tint,
                modifier = Modifier.size(iconSize)
            )
        }
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun DecodeSplitButton(
    onDecode: () -> Unit,
    onPaste: () -> Unit,
    onOpenFile: () -> Unit,
    enabled: Boolean,
    modifier: Modifier = Modifier,
    primaryLabel: String = "해독하기"
) {
    var expanded by remember { mutableStateOf(false) }
    Box(modifier) {
        SplitButtonLayout(
            leadingButton = {
                SplitButtonDefaults.LeadingButton(
                    onClick = onDecode,
                    enabled = enabled
                ) {
                    Icon(
                        Icons.Filled.LockOpen,
                        modifier = Modifier.size(SplitButtonDefaults.LeadingIconSize),
                        contentDescription = null
                    )
                    Spacer(Modifier.size(ButtonDefaults.IconSpacing))
                    Text(primaryLabel, maxLines = 1, softWrap = false, overflow = TextOverflow.Ellipsis)
                }
            },
            trailingButton = {
                SplitButtonDefaults.TrailingButton(
                    checked = expanded,
                    onCheckedChange = { expanded = it },
                    modifier = Modifier.semantics {
                        stateDescription = if (expanded) "Expanded" else "Collapsed"
                    }
                ) {
                    val rotation by animateFloatAsState(
                        if (expanded) 180f else 0f, label = "split-rotate"
                    )
                    Icon(
                        Icons.Filled.KeyboardArrowDown,
                        contentDescription = if (expanded) "접기" else "붙여넣기·파일 메뉴",
                        modifier = Modifier
                            .size(SplitButtonDefaults.TrailingIconSize)
                            .graphicsLayer { rotationZ = rotation }
                    )
                }
            }
        )
        DropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
            DropdownMenuItem(
                text = { Text("클립보드 붙여넣기") },
                leadingIcon = { Icon(Icons.Filled.ContentPaste, null, Modifier.size(18.dp)) },
                onClick = { onPaste(); expanded = false }
            )
            DropdownMenuItem(
                text = { Text("텍스트 파일 열기") },
                leadingIcon = { Icon(Icons.Filled.FileOpen, null, Modifier.size(18.dp)) },
                onClick = { onOpenFile(); expanded = false }
            )
        }
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun CopySplitButton(
    onCopy: () -> Unit,
    onShare: () -> Unit,
    onQr: () -> Unit,
    modifier: Modifier = Modifier,
    label: String = "복사"
) {
    var expanded by remember { mutableStateOf(false) }
    val hapticView = LocalView.current
    val (copied, triggerCopy) = rememberCopyFeedback()
    Box(modifier) {
        SplitButtonLayout(
            leadingButton = {
                SplitButtonDefaults.LeadingButton(
                    onClick = {
                        onCopy()
                        triggerCopy()
                        hapticView.performHapticResponse(HapticResponse.CONFIRM)
                    }
                ) {
                    AnimatedContent(
                        targetState = copied,
                        transitionSpec = {
                            (fadeIn() + scaleIn(initialScale = 0.85f)) togetherWith
                                (fadeOut() + scaleOut(targetScale = 0.85f))
                        },
                        label = "copy-split"
                    ) { done ->
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                if (done) Icons.Filled.Check else Icons.Filled.ContentCopy,
                                modifier = Modifier.size(SplitButtonDefaults.LeadingIconSize),
                                contentDescription = null
                            )
                            Spacer(Modifier.size(ButtonDefaults.IconSpacing))
                            Text(
                                if (done) "복사됨" else label,
                                maxLines = 1,
                                softWrap = false,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            },
            trailingButton = {
                SplitButtonDefaults.TrailingButton(
                    checked = expanded,
                    onCheckedChange = { expanded = it },
                    modifier = Modifier.semantics {
                        stateDescription = if (expanded) "Expanded" else "Collapsed"
                    }
                ) {
                    val rotation by animateFloatAsState(
                        if (expanded) 180f else 0f, label = "copy-rotate"
                    )
                    Icon(
                        Icons.Filled.KeyboardArrowDown,
                        contentDescription = if (expanded) "접기" else "공유·QR 메뉴",
                        modifier = Modifier
                            .size(SplitButtonDefaults.TrailingIconSize)
                            .graphicsLayer { rotationZ = rotation }
                    )
                }
            }
        )
        DropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
            DropdownMenuItem(
                text = { Text("공유하기") },
                leadingIcon = { Icon(Icons.Filled.Share, null, Modifier.size(18.dp)) },
                onClick = { onShare(); expanded = false }
            )
            DropdownMenuItem(
                text = { Text("QR로 보기") },
                leadingIcon = { Icon(Icons.Filled.QrCode2, null, Modifier.size(18.dp)) },
                onClick = { onQr(); expanded = false }
            )
        }
    }
}

/**
 * 연쇄 해독(×2, ×3) 단계 타임라인.
 */
@Composable
fun ChainStepsTimeline(
    steps: List<String>,
    textColor: Color = MaterialTheme.colorScheme.onSurfaceVariant,
    modifier: Modifier = Modifier
) {
    Column(modifier = modifier, verticalArrangement = Arrangement.spacedBy(6.dp)) {
        steps.forEachIndexed { index, stepText ->
            val isLast = index == steps.lastIndex
            Row(
                verticalAlignment = Alignment.Top,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Surface(
                    shape = CircleShape,
                    color = if (isLast) MaterialTheme.colorScheme.primary
                    else MaterialTheme.colorScheme.tertiaryContainer,
                    modifier = Modifier.size(22.dp)
                ) {
                    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        Text(
                            "${index + 1}",
                            style = MaterialTheme.typography.labelSmall,
                            color = if (isLast) MaterialTheme.colorScheme.onPrimary
                            else MaterialTheme.colorScheme.onTertiaryContainer
                        )
                    }
                }
                SelectionContainer {
                    Text(
                        stepText.replace("\n", " ").take(140) + if (stepText.length > 140) "…" else "",
                        style = MaterialTheme.typography.labelSmall,
                        color = textColor,
                        fontFamily = FontFamily.Monospace,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f).padding(top = 2.dp)
                    )
                }
            }
        }
    }
}

/**
 * 상태 표시 전용 칩 (클릭 없음).
 * AssistChip을 상태 라벨로 쓰면 TalkBack이 버튼으로 읽고 탭하면 무응답이므로,
 * 표시용 컨테이너로 대체한다.
 */
@Composable
fun StatusChip(
    text: String,
    modifier: Modifier = Modifier,
    container: Color = MaterialTheme.colorScheme.surfaceContainerHighest,
    onContainer: Color = MaterialTheme.colorScheme.onSurfaceVariant,
    border: BorderStroke? = null,
    leading: (@Composable () -> Unit)? = null
) {
    Surface(
        shape = RoundedCornerShape(10.dp),
        color = container,
        border = border,
        modifier = modifier.height(30.dp)
    ) {
        Row(
            Modifier.padding(horizontal = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(5.dp)
        ) {
            leading?.invoke()
            Text(
                text,
                style = MaterialTheme.typography.labelMedium,
                color = onContainer,
                maxLines = 1,
                softWrap = false,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}
