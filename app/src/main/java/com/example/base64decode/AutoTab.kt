package com.example.base64decode

import android.widget.Toast
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.filled.ContentPaste
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.LockOpen
import androidx.compose.material.icons.filled.OpenInBrowser
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.VpnKey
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
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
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
import com.example.base64decode.ui.ChainStepsTimeline
import com.example.base64decode.ui.MdSpacing
import com.example.base64decode.ui.SectionHeader
import com.example.base64decode.ui.StatusChip
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.delay
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext

/**
 * 자동 해독 탭.
 *
 * 입력을 Base64 / Secure Encoder 암호화 토큰으로 자동 판별한다.
 * - 암호화 토큰이고 저장된 키가 있으면 키들을 차례로 대입해 자동 복호화한다.
 * - 키로 풀리지 않거나 키가 없으면, 결과가 말이 되는 경우 Base64 해석으로 되돌아간다.
 * - Argon2id 시도는 Dispatchers.Default에서 실행하고, 입력이 바뀌면 취소한다.
 */
@OptIn(ExperimentalMaterial3ExpressiveApi::class, ExperimentalLayoutApi::class)
@Composable
fun AutoTab() {
    val ctx = LocalContext.current
    val clipboard = LocalClipboardManager.current
    val hapticView = LocalView.current
    val savedKeys = rememberSavedKeysState()

    var input by rememberSaveable { mutableStateOf("") }
    var preferredKeyId by remember { mutableStateOf<String?>(null) }
    var retry by remember { mutableIntStateOf(0) }

    var hit by remember { mutableStateOf<KeyAttemptSuccess?>(null) }
    var attemptError by remember { mutableStateOf<String?>(null) }
    var attempted by remember { mutableStateOf(false) }
    var running by remember { mutableStateOf(false) }
    var progressDone by remember { mutableIntStateOf(0) }
    var progressTotal by remember { mutableIntStateOf(0) }
    var progressLabel by remember { mutableStateOf("") }
    val attemptMutex = remember { Mutex() }

    val isLargeInput = input.length > 4000
    val tokenInfo = remember(input) { SecureTokenCrypto.inspectToken(input) }
    val base64Result = remember(input, isLargeInput) {
        if (input.isBlank() || isLargeInput) null else Base64Codec.decodeChain(input)
    }

    LaunchedEffect(input, savedKeys.keys, retry) {
        hit = null
        attemptError = null
        attempted = false
        running = false
        progressDone = 0
        progressTotal = 0
        progressLabel = ""
        if (tokenInfo == null || savedKeys.keys.isEmpty() || isLargeInput) return@LaunchedEffect
        delay(700)
        attemptMutex.withLock {
            currentCoroutineContext().ensureActive()
            running = true
            try {
                val keys = savedKeys.keys
                val result = withContext(Dispatchers.Default) {
                    KeyBruteforce.tryKeys(input, keys, preferredKeyId) { done, total, label ->
                        progressDone = done
                        progressTotal = total
                        progressLabel = label
                    }
                }
                hit = result
                attempted = true
            } catch (e: CancellationException) {
                throw e
            } catch (e: SecureTokenCrypto.CryptoException) {
                attemptError = if (e.isMemoryError) {
                    "Argon2id 메모리를 할당하지 못했어요. 호환이 필요하면 암호화 탭에서 호환 프로필을 확인하세요."
                } else {
                    e.message ?: "복호화에 실패했어요."
                }
                attempted = true
            } finally {
                running = false
            }
        }
    }

    val token = tokenInfo
    val showCryptoResult = hit != null
    val showBase64Result = base64Result != null && !showCryptoResult && !running &&
        (token == null || attempted || savedKeys.keys.isEmpty())
    val showLockedHint = token != null && !isLargeInput && !running && !showCryptoResult &&
        !showBase64Result && (attempted || savedKeys.keys.isEmpty() || attemptError != null)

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
                    icon = Icons.Filled.AutoAwesome,
                    title = "자동 해독",
                    subtitle = "Base64와 암호화 토큰을 알아서 구분하고, 저장된 키로 먼저 시도해요"
                )

                OutlinedTextField(
                    value = input,
                    onValueChange = { input = it },
                    label = { Text("Base64 또는 암호화 토큰") },
                    placeholder = { Text("붙여넣으면 형식을 자동으로 판별해요") },
                    trailingIcon = {
                        Row {
                            IconButton(onClick = {
                                val clip = clipboard.getText()?.text
                                if (!clip.isNullOrBlank()) {
                                    input = clip
                                    hapticView.performHapticResponse(HapticResponse.CONFIRM)
                                } else {
                                    Toast.makeText(ctx, "클립보드가 비어있어요", Toast.LENGTH_SHORT).show()
                                }
                            }) {
                                Icon(Icons.Filled.ContentPaste, contentDescription = "붙여넣기")
                            }
                            if (input.isNotEmpty()) {
                                IconButton(onClick = { input = "" }) {
                                    Icon(Icons.Filled.Clear, contentDescription = "입력 지우기")
                                }
                            }
                        }
                    },
                    minLines = 4,
                    maxLines = 8,
                    shape = MaterialTheme.shapes.medium,
                    modifier = Modifier.fillMaxWidth(),
                    textStyle = MaterialTheme.typography.bodySmall.copy(fontFamily = FontFamily.Monospace)
                )

                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    if (token != null) {
                        StatusChip(
                            text = "암호화 토큰 · ${token.profile.label}",
                            container = MaterialTheme.colorScheme.tertiaryContainer,
                            onContainer = MaterialTheme.colorScheme.onTertiaryContainer
                        )
                    }
                    if (base64Result != null) {
                        StatusChip(
                            text = if (base64Result.rounds > 1) "Base64 · ×${base64Result.rounds}" else "Base64",
                            container = MaterialTheme.colorScheme.secondaryContainer,
                            onContainer = MaterialTheme.colorScheme.onSecondaryContainer
                        )
                    }
                    if (input.isNotBlank() && token == null && base64Result == null && !isLargeInput) {
                        StatusChip(
                            text = "형식 미확인",
                            container = MaterialTheme.colorScheme.errorContainer,
                            onContainer = MaterialTheme.colorScheme.onErrorContainer
                        )
                    }
                }

                SavedKeysSection(
                    state = savedKeys,
                    onSelect = { key ->
                        preferredKeyId = key.id
                        retry++
                    }
                )

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilledTonalButton(
                        onClick = { retry++ },
                        enabled = !running && token != null && savedKeys.keys.isNotEmpty() && !isLargeInput,
                        shapes = ButtonDefaults.shapes(),
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(Icons.Filled.VpnKey, null, Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("저장된 키로 다시 시도", maxLines = 1)
                    }
                    OutlinedButton(
                        onClick = { input = "" },
                        enabled = input.isNotEmpty(),
                        shapes = ButtonDefaults.shapes()
                    ) { Text("지우기") }
                }

                if (isLargeInput) {
                    Text(
                        "4,000자 초과 입력은 자동 분석하지 않아요. 암호화 탭에서 직접 복호화하거나 일괄 변환을 사용하세요.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                } else if (running) {
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(
                            "저장된 키 ${progressDone.coerceAtMost(progressTotal)}/${progressTotal} 시도 중" +
                                if (progressLabel.isNotEmpty()) " · ${progressLabel}" else "",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        LinearProgressIndicator(
                            progress = {
                                if (progressTotal == 0) 0f
                                else (progressDone.toFloat() / progressTotal).coerceIn(0f, 1f)
                            },
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                }

                AnimatedVisibility(
                    visible = showCryptoResult,
                    enter = fadeIn() + expandVertically(),
                    exit = fadeOut() + shrinkVertically()
                ) {
                    hit?.let { success ->
                        CryptoAutoResultCard(
                            success = success,
                            onCopy = {
                                copyTextToClipboard(ctx, success.result.plaintext, "decrypted-text")
                                Toast.makeText(ctx, "복사됨", Toast.LENGTH_SHORT).show()
                            },
                            onShare = { shareText(ctx, success.result.plaintext) }
                        )
                    }
                }

                AnimatedVisibility(
                    visible = showBase64Result,
                    enter = fadeIn() + expandVertically(),
                    exit = fadeOut() + shrinkVertically()
                ) {
                    base64Result?.let { b64 ->
                        Base64AutoResultCard(
                            result = b64,
                            note = when {
                                token != null && savedKeys.keys.isEmpty() ->
                                    "저장된 키가 없어 Base64로 해석했어요. 키를 저장하면 암호화 토큰도 자동으로 시도해요."
                                token != null && attempted ->
                                    "저장된 키와 일치하지 않아 Base64로 해석했어요."
                                else -> null
                            },
                            onCopy = {
                                copyTextToClipboard(ctx, b64.finalText, "b64")
                                Toast.makeText(ctx, "복사됨", Toast.LENGTH_SHORT).show()
                            },
                            onShare = { shareText(ctx, b64.finalText) },
                            onOpenUrl = if (isHttpUrl(b64.finalText)) {
                                { openUrlSafely(ctx, b64.finalText) }
                            } else null
                        )
                    }
                }

                AnimatedVisibility(
                    visible = showLockedHint,
                    enter = fadeIn() + expandVertically(),
                    exit = fadeOut() + shrinkVertically()
                ) {
                    HintCard(
                        title = if (attempted) "저장된 키로 풀리지 않았어요" else "암호화 토큰으로 보여요",
                        body = when {
                            attemptError != null -> attemptError!!
                            savedKeys.keys.isEmpty() ->
                                "저장된 키가 없어요. 암호화 탭이나 아래 '관리'에서 키를 저장하면 자동으로 시도해요."
                            attempted ->
                                "저장된 키 ${savedKeys.keys.size}개를 모두 시도했지만 복호화되지 않았어요. 키가 다르거나 토큰이 손상되었을 수 있어요."
                            else ->
                                "잠시 후 저장된 키로 자동 시도해요."
                        }
                    )
                }

                AnimatedVisibility(
                    visible = input.isNotBlank() && token == null && base64Result == null && !isLargeInput,
                    enter = fadeIn() + expandVertically(),
                    exit = fadeOut() + shrinkVertically()
                ) {
                    HintCard(
                        title = "해독할 수 없는 입력이에요",
                        body = "Base64(일반/URL-safe) 또는 Secure Encoder 암호화 토큰을 붙여넣어 주세요."
                    )
                }

                Text(
                    "테스트용 예제",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                AssistChip(
                    onClick = { input = "SGVsbG8sIFdvcmxkIQ==" },
                    label = { Text("SGVsbG8s… (Base64)", fontFamily = FontFamily.Monospace) }
                )
            }
        }
    }
}

@Composable
private fun CryptoAutoResultCard(
    success: KeyAttemptSuccess,
    onCopy: () -> Unit,
    onShare: () -> Unit
) {
    Card(
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.secondaryContainer),
        shape = MaterialTheme.shapes.medium,
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(Modifier.padding(MdSpacing.sm), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    Icons.Filled.CheckCircle,
                    null,
                    tint = MaterialTheme.colorScheme.onSecondaryContainer,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(Modifier.width(6.dp))
                Text(
                    "암호화 토큰 자동 복호화",
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSecondaryContainer,
                    modifier = Modifier.weight(1f)
                )
                StatusChip(
                    text = success.result.profile.label,
                    container = MaterialTheme.colorScheme.surface.copy(alpha = 0.55f),
                    onContainer = MaterialTheme.colorScheme.onSurface
                )
            }
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                StatusChip(
                    text = "키: ${success.key.label}",
                    container = MaterialTheme.colorScheme.surface.copy(alpha = 0.55f),
                    onContainer = MaterialTheme.colorScheme.onSurface
                )
                StatusChip(
                    text = "${success.result.plaintext.length}자",
                    container = MaterialTheme.colorScheme.surface.copy(alpha = 0.55f),
                    onContainer = MaterialTheme.colorScheme.onSurface
                )
            }
            Surface(
                color = MaterialTheme.colorScheme.surface.copy(alpha = 0.55f),
                shape = MaterialTheme.shapes.small,
                modifier = Modifier.fillMaxWidth()
            ) {
                SelectionContainer {
                    Text(
                        success.result.plaintext,
                        style = MaterialTheme.typography.bodyLarge,
                        color = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier
                            .padding(12.dp)
                            .heightIn(max = 220.dp)
                            .verticalScroll(rememberScrollState())
                    )
                }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FilledTonalButton(
                    onClick = onCopy,
                    shapes = ButtonDefaults.shapes(),
                    modifier = Modifier.weight(1f)
                ) { Text("복사") }
                FilledTonalIconButton(
                    onClick = onShare,
                    shapes = IconButtonDefaults.shapes(),
                    modifier = Modifier.size(48.dp)
                ) { Icon(Icons.Filled.Share, contentDescription = "공유") }
            }
        }
    }
}

@Composable
private fun Base64AutoResultCard(
    result: Base64Codec.ChainResult,
    note: String?,
    onCopy: () -> Unit,
    onShare: () -> Unit,
    onOpenUrl: (() -> Unit)?
) {
    Card(
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerHigh),
        shape = MaterialTheme.shapes.medium,
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(Modifier.padding(MdSpacing.sm), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Filled.LockOpen, null, Modifier.size(18.dp))
                Spacer(Modifier.width(6.dp))
                Text(
                    if (result.rounds > 1) "Base64 연쇄 해독 ×${result.rounds}" else "Base64 해독",
                    style = MaterialTheme.typography.labelLarge,
                    modifier = Modifier.weight(1f)
                )
                StatusChip(
                    text = "${result.finalText.length}자",
                    container = MaterialTheme.colorScheme.secondaryContainer,
                    onContainer = MaterialTheme.colorScheme.onSecondaryContainer
                )
            }
            note?.let {
                Text(
                    it,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            if (result.rounds > 1) {
                ChainStepsTimeline(steps = result.steps)
                HorizontalDivider()
            }
            Surface(
                color = MaterialTheme.colorScheme.surface,
                shape = MaterialTheme.shapes.small,
                modifier = Modifier.fillMaxWidth()
            ) {
                SelectionContainer {
                    Text(
                        result.finalText,
                        style = MaterialTheme.typography.bodyLarge,
                        modifier = Modifier
                            .padding(12.dp)
                            .heightIn(max = 220.dp)
                            .verticalScroll(rememberScrollState())
                    )
                }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FilledTonalButton(
                    onClick = onCopy,
                    shapes = ButtonDefaults.shapes(),
                    modifier = Modifier.weight(1f)
                ) { Text("복사") }
                FilledTonalIconButton(
                    onClick = onShare,
                    shapes = IconButtonDefaults.shapes(),
                    modifier = Modifier.size(48.dp)
                ) { Icon(Icons.Filled.Share, contentDescription = "공유") }
                if (onOpenUrl != null) {
                    FilledTonalIconButton(
                        onClick = onOpenUrl,
                        shapes = IconButtonDefaults.shapes(),
                        modifier = Modifier.size(48.dp)
                    ) { Icon(Icons.Filled.OpenInBrowser, contentDescription = "브라우저에서 열기") }
                }
            }
        }
    }
}

@Composable
private fun HintCard(title: String, body: String) {
    Card(
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerHigh),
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
                null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(20.dp)
            )
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(title, style = MaterialTheme.typography.titleSmall)
                Text(
                    body,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 6,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}
