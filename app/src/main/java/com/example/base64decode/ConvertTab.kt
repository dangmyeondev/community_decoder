package com.example.base64decode

import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.filled.ContentPaste
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.FileOpen
import androidx.compose.material.icons.filled.FormatListBulleted
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.LockOpen
import androidx.compose.material.icons.filled.OpenInBrowser
import androidx.compose.material.icons.filled.QrCode2
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.AssistChip
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ElevatedCard
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.base64decode.ui.AnimatedCopyButton
import com.example.base64decode.ui.AnimatedCopyIconButton
import com.example.base64decode.ui.ChainStepsTimeline
import com.example.base64decode.ui.CopySplitButton
import com.example.base64decode.ui.DecodeSplitButton
import com.example.base64decode.ui.ExpressiveChoiceGroup
import com.example.base64decode.ui.M3Motion
import com.example.base64decode.ui.MdSpacing
import com.example.base64decode.ui.SectionHeader
import com.example.base64decode.ui.StatusChip
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * 변환 탭: 디코딩(0) / 인코딩(1) / 일괄 변환(2) / 자동 해독(3) 통합 모드 전환.
 * - 입력/모드는 rememberSaveable → 회전 시 유지
 * - 4000자 이하 입력은 실시간 자동 디코딩, 초대형 입력은 버튼 클릭으로 디코딩
 * - 파일 읽기는 FileInput(100KB 상한) → 큰 파일 OOM 방지
 */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun ConvertTab(mode: Int, onMode: (Int) -> Unit) {
    Column(
        Modifier.fillMaxWidth().padding(top = MdSpacing.xs),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        ExpressiveChoiceGroup(
            options = listOf("디코딩", "인코딩", "일괄", "자동"),
            icons = listOf(
                Icons.Filled.LockOpen,
                Icons.Filled.Lock,
                Icons.Filled.FormatListBulleted,
                Icons.Filled.AutoAwesome
            ),
            selected = mode.coerceIn(0, 3),
            onSelect = onMode,
            modifier = Modifier.fillMaxWidth()
        )
        AnimatedContent(
            targetState = mode.coerceIn(0, 3),
            label = "convert-mode",
            transitionSpec = {
                val forward = targetState > initialState
                val inOff: (Int) -> Int = { if (forward) it / 6 else -it / 6 }
                val outOff: (Int) -> Int = { if (forward) -it / 6 else it / 6 }
                (slideInHorizontally(tween(M3Motion.EnterMs, easing = M3Motion.EmphasizedDecelerate), inOff) + fadeIn()) togetherWith
                    (slideOutHorizontally(tween(M3Motion.ExitMs, easing = M3Motion.EmphasizedAccelerate), outOff) + fadeOut())
            }
        ) { m ->
            when (m) {
                0 -> DecodeTab()
                1 -> EncodeTab()
                2 -> BatchTab()
                else -> AutoTab()
            }
        }
    }
}

// ── Decode (실시간 + 명시적 저장/대용량 디코딩) ────────────────────────────
@OptIn(ExperimentalMaterial3ExpressiveApi::class, ExperimentalLayoutApi::class)
@Composable
fun DecodeTab() {
    val ctx = LocalContext.current
    val clipboard = LocalClipboardManager.current
    val hapticView = LocalView.current
    val scope = rememberCoroutineScope()
    var input by rememberSaveable { mutableStateOf("") }
    var forceTried by rememberSaveable { mutableStateOf(false) }
    var qrText by remember { mutableStateOf<String?>(null) }

    val isLargeInput = input.length > 4000
    val liveResult = remember(input) {
        if (input.isBlank() || input.length > 4000) null
        else Base64Codec.decodeChain(input)
    }
    val largeResult = remember(input, forceTried) {
        if (isLargeInput && forceTried) Base64Codec.decodeChain(input) else null
    }
    val result = if (isLargeInput) largeResult else liveResult
    val showError = forceTried && input.isNotBlank() && result == null

    val filePicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) {
            val text = FileInput.readText(ctx, uri)
            if (text != null) {
                input = text
                forceTried = text.length > 4000
                Toast.makeText(ctx, "파일 ${text.length}자 읽음", Toast.LENGTH_SHORT).show()
            } else {
                Toast.makeText(ctx, "파일 읽기 실패", Toast.LENGTH_SHORT).show()
            }
        }
    }

    Column(
        Modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState())
            .padding(vertical = MdSpacing.xs),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        ElevatedCard(
            shape = MaterialTheme.shapes.large,
            modifier = Modifier.fillMaxWidth().animateContentSize()
        ) {
            Column(Modifier.padding(MdSpacing.sm), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                SectionHeader(
                    icon = Icons.Filled.LockOpen,
                    title = "Base64 디코딩",
                    subtitle = "이중·삼중 인코딩은 최대 3회까지 자동 연쇄 해독돼요"
                )

                OutlinedTextField(
                    value = input,
                    onValueChange = { input = it; forceTried = false },
                    label = { Text("Base64 입력") },
                    placeholder = { Text("예: SGVsbG8sIFdvcmxkIQ==") },
                    trailingIcon = if (input.isNotEmpty()) {
                        {
                            IconButton(onClick = { input = ""; forceTried = false }) {
                                Icon(Icons.Filled.Clear, contentDescription = "입력 지우기")
                            }
                        }
                    } else null,
                    minLines = 3,
                    maxLines = 6,
                    shape = MaterialTheme.shapes.medium,
                    modifier = Modifier.fillMaxWidth(),
                    textStyle = MaterialTheme.typography.bodyMedium.copy(fontFamily = FontFamily.Monospace)
                )

                DetectBadge(input, result)

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    DecodeSplitButton(
                        primaryLabel = if (result != null) "기록에 저장" else "해독하기",
                        onDecode = {
                            forceTried = true
                            val decoded = result ?: Base64Codec.decodeChain(input)
                            if (decoded != null) {
                                hapticView.performHapticResponse(HapticResponse.CONFIRM)
                                scope.launch {
                                    withContext(Dispatchers.IO) {
                                        HistoryStore.addHistory(ctx, input, decoded.finalText, decoded.rounds)
                                    }
                                    Toast.makeText(ctx, "히스토리에 저장됨", Toast.LENGTH_SHORT).show()
                                }
                            } else {
                                hapticView.performHapticResponse(HapticResponse.REJECT)
                            }
                        },
                        onPaste = {
                            val clip = clipboard.getText()?.text
                            if (!clip.isNullOrBlank()) {
                                input = clip
                                forceTried = false
                                hapticView.performHapticResponse(HapticResponse.CONFIRM)
                            } else {
                                Toast.makeText(ctx, "클립보드가 비어있어요", Toast.LENGTH_SHORT).show()
                            }
                        },
                        onOpenFile = { filePicker.launch(arrayOf("text/*")) },
                        enabled = input.isNotBlank(),
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedButton(
                        onClick = { input = ""; forceTried = false },
                        enabled = input.isNotEmpty(),
                        shapes = ButtonDefaults.shapes()
                    ) { Text("지우기") }
                }

                // 실시간 성공 결과 카드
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
                                Modifier.padding(MdSpacing.sm),
                                verticalArrangement = Arrangement.spacedBy(10.dp)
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
                                        if (r.rounds > 1) "연쇄 해독 성공 ×${r.rounds}" else "해독 성공",
                                        style = MaterialTheme.typography.labelLarge,
                                        color = MaterialTheme.colorScheme.onSecondaryContainer,
                                        modifier = Modifier.weight(1f)
                                    )
                                    StatusChip(
                                        text = "${r.finalText.length}자",
                                        container = MaterialTheme.colorScheme.surface.copy(alpha = 0.55f),
                                        onContainer = MaterialTheme.colorScheme.onSurface
                                    )
                                }

                                if (r.rounds > 1) {
                                    ChainStepsTimeline(
                                        steps = r.steps,
                                        textColor = MaterialTheme.colorScheme.onSecondaryContainer.copy(alpha = 0.85f)
                                    )
                                    HorizontalDivider(
                                        color = MaterialTheme.colorScheme.onSecondaryContainer.copy(alpha = 0.2f)
                                    )
                                }

                                Surface(
                                    color = MaterialTheme.colorScheme.surface.copy(alpha = 0.55f),
                                    shape = MaterialTheme.shapes.small,
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    SelectionContainer {
                                        Text(
                                            r.finalText,
                                            style = MaterialTheme.typography.bodyLarge,
                                            color = MaterialTheme.colorScheme.onSurface,
                                            modifier = Modifier
                                                .padding(12.dp)
                                                .heightIn(max = 220.dp)
                                                .verticalScroll(rememberScrollState())
                                        )
                                    }
                                }

                                if (isUrl) {
                                    FilledTonalButton(
                                        onClick = { openUrlSafely(ctx, r.finalText) },
                                        shapes = ButtonDefaults.shapes(),
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        Icon(Icons.Filled.OpenInBrowser, null, Modifier.size(18.dp))
                                        Spacer(Modifier.width(6.dp))
                                        Text("브라우저에서 열기")
                                    }
                                }

                                CopySplitButton(
                                    onCopy = {
                                        copyTextToClipboard(ctx, r.finalText, "b64")
                                        Toast.makeText(ctx, "복사됨", Toast.LENGTH_SHORT).show()
                                    },
                                    onShare = { shareText(ctx, r.finalText) },
                                    onQr = { qrText = r.finalText },
                                    modifier = Modifier.fillMaxWidth()
                                )
                            }
                        }
                    }
                }

                // 명시적 에러 카드
                AnimatedVisibility(
                    visible = showError,
                    enter = fadeIn() + expandVertically(),
                    exit = fadeOut() + shrinkVertically()
                ) {
                    Card(
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.errorContainer),
                        shape = MaterialTheme.shapes.medium,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            Modifier.padding(12.dp),
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            verticalAlignment = Alignment.Top
                        ) {
                            Icon(
                                Icons.Filled.ErrorOutline,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onErrorContainer,
                                modifier = Modifier.size(20.dp)
                            )
                            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                Text(
                                    "유효한 Base64가 아니에요",
                                    style = MaterialTheme.typography.titleSmall,
                                    color = MaterialTheme.colorScheme.onErrorContainer
                                )
                                Text(
                                    "길이(%4==1 제외), 허용 문자(+ / = · - _), UTF-8 재인코딩 일치 여부를 확인해 주세요.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onErrorContainer
                                )
                            }
                        }
                    }
                }

                // 테스트 칩
                Text(
                    "테스트용 예제",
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
                            forceTried = false
                            hapticView.performHapticResponse(HapticResponse.CONFIRM)
                        },
                        label = { Text("SGVsbG8s… (×1)", fontFamily = FontFamily.Monospace) }
                    )
                    AssistChip(
                        onClick = {
                            input = "U0dWc2JHOHNJRmR2Y214a0lRPT0="
                            forceTried = false
                            hapticView.performHapticResponse(HapticResponse.CONFIRM)
                        },
                        label = { Text("U0dW… (×2)", fontFamily = FontFamily.Monospace) }
                    )
                    AssistChip(
                        onClick = {
                            input = "hello"
                            forceTried = true
                            hapticView.performHapticResponse(HapticResponse.REJECT)
                        },
                        label = { Text("실패 예제", fontFamily = FontFamily.Monospace) }
                    )
                }
            }
        }
        Spacer(Modifier.height(MdSpacing.xs))
    }
    qrText?.let { QrDialog(text = it, onDismiss = { qrText = null }) }
}

// ── Encode (실시간 인코딩) ────────────────────────────────────────────────
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun EncodeTab() {
    val ctx = LocalContext.current
    val clipboard = LocalClipboardManager.current
    val hapticView = LocalView.current
    var input by rememberSaveable { mutableStateOf("") }
    var urlSafe by rememberSaveable { mutableStateOf(false) }
    var qrText by remember { mutableStateOf<String?>(null) }

    val output = remember(input, urlSafe) {
        if (input.isEmpty()) null else Base64Codec.encode(input, urlSafe)
    }

    val filePicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) {
            val text = FileInput.readText(ctx, uri)
            if (text != null) {
                input = text
                Toast.makeText(ctx, "파일 ${text.length}자 읽음", Toast.LENGTH_SHORT).show()
            } else {
                Toast.makeText(ctx, "파일 읽기 실패", Toast.LENGTH_SHORT).show()
            }
        }
    }

    Column(
        Modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState())
            .padding(vertical = MdSpacing.xs),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        ElevatedCard(
            shape = MaterialTheme.shapes.large,
            modifier = Modifier.fillMaxWidth().animateContentSize()
        ) {
            Column(Modifier.padding(MdSpacing.sm), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                SectionHeader(
                    icon = Icons.Filled.Lock,
                    title = "텍스트 → Base64 인코딩",
                    subtitle = "입력하는 즉시 Base64 문자열로 변환돼요",
                    containerColor = MaterialTheme.colorScheme.secondaryContainer,
                    iconTint = MaterialTheme.colorScheme.onSecondaryContainer
                )

                OutlinedTextField(
                    value = input,
                    onValueChange = { input = it },
                    label = { Text("평문 입력") },
                    placeholder = { Text("예: Hello, World!") },
                    trailingIcon = if (input.isNotEmpty()) {
                        {
                            IconButton(onClick = { input = "" }) {
                                Icon(Icons.Filled.Clear, contentDescription = "입력 지우기")
                            }
                        }
                    } else null,
                    minLines = 3,
                    maxLines = 6,
                    shape = MaterialTheme.shapes.medium,
                    modifier = Modifier.fillMaxWidth()
                )

                EncodeBadge(input, urlSafe)

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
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
                        shapes = ButtonDefaults.shapes(),
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(Icons.Filled.ContentPaste, null, Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("붙여넣기", maxLines = 1)
                    }
                    OutlinedButton(
                        onClick = { filePicker.launch(arrayOf("text/*")) },
                        shapes = ButtonDefaults.shapes(),
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(Icons.Filled.FileOpen, null, Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("파일 열기", maxLines = 1)
                    }
                }

                // URL-safe 옵션 타일
                Surface(
                    color = MaterialTheme.colorScheme.surfaceContainerHigh,
                    shape = MaterialTheme.shapes.medium,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 10.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(Modifier.weight(1f)) {
                            Text("URL-safe (-_)", style = MaterialTheme.typography.titleSmall)
                            Text(
                                "+ / 대신 - _ 를 사용해 웹 주소·파일명에 안전해요",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Spacer(Modifier.width(8.dp))
                        Switch(
                            checked = urlSafe,
                            onCheckedChange = {
                                urlSafe = it
                                hapticView.performHapticResponse(
                                    if (it) HapticResponse.TOGGLE_ON else HapticResponse.TOGGLE_OFF
                                )
                            }
                        )
                    }
                }

                AnimatedVisibility(
                    visible = output != null,
                    enter = fadeIn() + expandVertically(),
                    exit = fadeOut() + shrinkVertically()
                ) {
                    output?.let { encoded ->
                        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            Card(
                                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerHigh),
                                shape = MaterialTheme.shapes.medium,
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f)),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                    Text(
                                        if (urlSafe) "ENCODED (URL-SAFE)" else "ENCODED",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.primary
                                    )
                                    SelectionContainer {
                                        Text(
                                            encoded,
                                            fontFamily = FontFamily.Monospace,
                                            style = MaterialTheme.typography.bodyMedium,
                                            modifier = Modifier
                                                .heightIn(max = 200.dp)
                                                .verticalScroll(rememberScrollState())
                                        )
                                    }
                                }
                            }
                            Row(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                AnimatedCopyButton(
                                    onCopy = {
                                        copyTextToClipboard(ctx, encoded, "b64enc")
                                        Toast.makeText(ctx, "복사됨", Toast.LENGTH_SHORT).show()
                                    },
                                    label = "결과 복사",
                                    modifier = Modifier.weight(1f)
                                )
                                FilledTonalIconButton(
                                    onClick = { shareText(ctx, encoded) },
                                    shapes = IconButtonDefaults.shapes(),
                                    modifier = Modifier.size(48.dp)
                                ) {
                                    Icon(Icons.Filled.Share, contentDescription = "공유")
                                }
                                FilledTonalIconButton(
                                    onClick = { qrText = encoded },
                                    shapes = IconButtonDefaults.shapes(),
                                    modifier = Modifier.size(48.dp)
                                ) {
                                    Icon(Icons.Filled.QrCode2, contentDescription = "QR 보기")
                                }
                            }
                        }
                    }
                }

                if (output == null) {
                    Text(
                        "텍스트를 입력하거나 파일을 열면 결과가 바로 표시됩니다.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
        Spacer(Modifier.height(MdSpacing.xs))
    }
    qrText?.let { QrDialog(text = it, onDismiss = { qrText = null }) }
}

// ── 일괄 변환 (줄 단위 최대 50줄) ─────────────────────────────────────────
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun BatchTab() {
    val ctx = LocalContext.current
    val clipboard = LocalClipboardManager.current
    val hapticView = LocalView.current
    var text by rememberSaveable { mutableStateOf("") }
    var decode by rememberSaveable { mutableStateOf(true) }

    val lines = remember(text) { text.lines().filter { it.isNotBlank() }.take(50) }
    val results = remember(lines, decode) {
        lines.map { line ->
            if (decode) Base64Codec.decodeChain(line.trim())?.finalText?.let { it to line }
            else Base64Codec.encode(line, false)?.let { it to line }
        }
    }
    val okCount = results.count { it != null }
    val failCount = lines.size - okCount

    val filePicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) {
            val loaded = FileInput.readText(ctx, uri)
            if (loaded != null) {
                text = loaded
                Toast.makeText(ctx, "파일 읽음", Toast.LENGTH_SHORT).show()
            } else {
                Toast.makeText(ctx, "파일 읽기 실패", Toast.LENGTH_SHORT).show()
            }
        }
    }

    Column(
        Modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState())
            .padding(vertical = MdSpacing.xs),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        ElevatedCard(
            shape = MaterialTheme.shapes.large,
            modifier = Modifier.fillMaxWidth().animateContentSize()
        ) {
            Column(Modifier.padding(MdSpacing.sm), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                SectionHeader(
                    icon = Icons.Filled.FormatListBulleted,
                    title = "줄 단위 일괄 변환",
                    subtitle = "여러 줄을 붙여넣어 최대 50건까지 한 번에 처리해요",
                    containerColor = MaterialTheme.colorScheme.tertiaryContainer,
                    iconTint = MaterialTheme.colorScheme.onTertiaryContainer
                )

                ExpressiveChoiceGroup(
                    options = listOf("일괄 디코딩", "일괄 인코딩"),
                    icons = listOf(Icons.Filled.LockOpen, Icons.Filled.Lock),
                    selected = if (decode) 0 else 1,
                    onSelect = { decode = it == 0 },
                    modifier = Modifier.fillMaxWidth()
                )

                OutlinedTextField(
                    value = text,
                    onValueChange = { text = it },
                    label = { Text(if (decode) "Base64 여러 줄 입력" else "평문 여러 줄 입력") },
                    placeholder = { Text(if (decode) "줄마다 Base64 1건씩 (최대 50줄)" else "줄마다 평문 1건씩 (최대 50줄)") },
                    trailingIcon = if (text.isNotEmpty()) {
                        {
                            IconButton(onClick = { text = "" }) {
                                Icon(Icons.Filled.Clear, contentDescription = "입력 지우기")
                            }
                        }
                    } else null,
                    minLines = 4,
                    maxLines = 8,
                    shape = MaterialTheme.shapes.medium,
                    modifier = Modifier.fillMaxWidth(),
                    textStyle = MaterialTheme.typography.bodyMedium.copy(fontFamily = FontFamily.Monospace)
                )

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilledTonalButton(
                        onClick = {
                            val clip = clipboard.getText()?.text
                            if (!clip.isNullOrBlank()) {
                                text = clip
                                hapticView.performHapticResponse(HapticResponse.CONFIRM)
                            } else {
                                Toast.makeText(ctx, "클립보드가 비어있어요", Toast.LENGTH_SHORT).show()
                            }
                        },
                        shapes = ButtonDefaults.shapes(),
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(Icons.Filled.ContentPaste, null, Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("붙여넣기", maxLines = 1)
                    }
                    OutlinedButton(
                        onClick = { filePicker.launch(arrayOf("text/*")) },
                        shapes = ButtonDefaults.shapes(),
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(Icons.Filled.FileOpen, null, Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("파일 열기", maxLines = 1)
                    }
                }

                if (lines.isNotEmpty()) {
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        StatusChip(
                            text = "성공 ${okCount} / ${lines.size}줄",
                            container = MaterialTheme.colorScheme.secondaryContainer,
                            onContainer = MaterialTheme.colorScheme.onSecondaryContainer
                        )
                        if (failCount > 0) {
                            StatusChip(
                                text = "실패 ${failCount}줄",
                                container = MaterialTheme.colorScheme.errorContainer,
                                onContainer = MaterialTheme.colorScheme.onErrorContainer
                            )
                        }
                    }

                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        results.forEachIndexed { i, r ->
                            val ok = r != null
                            Card(
                                colors = CardDefaults.cardColors(
                                    containerColor = if (ok) MaterialTheme.colorScheme.surfaceContainerHigh
                                    else MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.75f)
                                ),
                                shape = MaterialTheme.shapes.medium,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable(enabled = ok) {
                                        r?.first?.let {
                                            copyTextToClipboard(ctx, it, "b64batch")
                                            Toast.makeText(ctx, "${i + 1}번째 복사됨", Toast.LENGTH_SHORT).show()
                                            hapticView.performHapticResponse(HapticResponse.CONFIRM)
                                        }
                                    }
                            ) {
                                Row(
                                    Modifier.padding(start = 10.dp, end = 4.dp, top = 6.dp, bottom = 6.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Surface(
                                        shape = CircleShape,
                                        color = if (ok) MaterialTheme.colorScheme.primaryContainer
                                        else MaterialTheme.colorScheme.error,
                                        modifier = Modifier.size(24.dp)
                                    ) {
                                        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                                            Text(
                                                "${i + 1}",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = if (ok) MaterialTheme.colorScheme.onPrimaryContainer
                                                else MaterialTheme.colorScheme.onError
                                            )
                                        }
                                    }
                                    Text(
                                        r?.first ?: "변환 실패 · ${lines[i].take(24)}",
                                        fontFamily = FontFamily.Monospace,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = if (ok) MaterialTheme.colorScheme.onSurface
                                        else MaterialTheme.colorScheme.onErrorContainer,
                                        maxLines = 2,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.weight(1f)
                                    )
                                    if (ok) {
                                        AnimatedCopyIconButton(
                                            onCopy = {
                                                copyTextToClipboard(ctx, r!!.first, "b64batch")
                                                Toast.makeText(ctx, "${i + 1}번째 복사됨", Toast.LENGTH_SHORT).show()
                                            },
                                            contentDescription = "${i + 1}번째 복사",
                                            modifier = Modifier.size(40.dp),
                                            iconSize = 16.dp
                                        )
                                    }
                                }
                            }
                        }
                    }

                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        if (okCount > 0) {
                            AnimatedCopyButton(
                                onCopy = {
                                    val all = results.mapNotNull { it?.first }.joinToString("\n")
                                    copyTextToClipboard(ctx, all, "b64batch-all")
                                    Toast.makeText(ctx, "성공 ${okCount}줄 복사됨", Toast.LENGTH_SHORT).show()
                                },
                                label = "성공 ${okCount}줄 모두 복사",
                                modifier = Modifier.weight(1f)
                            )
                        }
                        OutlinedButton(
                            onClick = { text = "" },
                            shapes = ButtonDefaults.shapes()
                        ) { Text("지우기") }
                    }
                } else {
                    Text(
                        "여러 줄을 붙여넣으면 줄마다 결과를 바로 확인할 수 있어요. 항목을 탭하면 개별 복사됩니다.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
        Spacer(Modifier.height(MdSpacing.xs))
    }
}
