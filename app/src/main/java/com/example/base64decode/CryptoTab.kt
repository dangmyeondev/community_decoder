package com.example.base64decode

import android.widget.Toast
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
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.filled.ContentPaste
import androidx.compose.material.icons.filled.EnhancedEncryption
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.LockOpen
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Speed
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material.icons.filled.VpnKey
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ElevatedCard
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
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
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import com.example.base64decode.ui.AnimatedCopyButton
import com.example.base64decode.ui.ExpressiveChoiceGroup
import com.example.base64decode.ui.M3Motion
import com.example.base64decode.ui.MdSpacing
import com.example.base64decode.ui.SectionHeader
import com.example.base64decode.ui.StatusChip
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * 암호화 탭: Secure Encoder와 호환되는 Argon2id + XChaCha20-Poly1305 텍스트 암호화/복호화.
 * - 비밀번호·평문·복호화 결과는 저장하지 않으며 히스토리에도 남기지 않는다.
 * - Argon2id는 64 MiB(표준) / 19 MiB(호환) 메모리를 사용하므로 Dispatchers.Default에서 실행한다.
 */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun CryptoTab() {
    var mode by rememberSaveable { mutableIntStateOf(0) }
    Column(
        Modifier.fillMaxWidth().padding(top = MdSpacing.xs),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        ExpressiveChoiceGroup(
            options = listOf("암호화", "복호화"),
            icons = listOf(Icons.Filled.Lock, Icons.Filled.LockOpen),
            selected = mode.coerceIn(0, 1),
            onSelect = { mode = it },
            modifier = Modifier.fillMaxWidth()
        )
        AnimatedContent(
            targetState = mode.coerceIn(0, 1),
            label = "crypto-mode",
            transitionSpec = {
                val forward = targetState > initialState
                val inOff: (Int) -> Int = { if (forward) it / 6 else -it / 6 }
                val outOff: (Int) -> Int = { if (forward) -it / 6 else it / 6 }
                (slideInHorizontally(
                    tween(M3Motion.EnterMs, easing = M3Motion.EmphasizedDecelerate),
                    inOff
                ) + fadeIn()) togetherWith
                    (slideOutHorizontally(
                        tween(M3Motion.ExitMs, easing = M3Motion.EmphasizedAccelerate),
                        outOff
                    ) + fadeOut())
            }
        ) { m ->
            if (m == 0) EncryptPanel() else DecryptPanel()
        }
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class, ExperimentalLayoutApi::class)
@Composable
private fun EncryptPanel() {
    val ctx = LocalContext.current
    val clipboard = LocalClipboardManager.current
    val hapticView = LocalView.current
    val scope = rememberCoroutineScope()

    var plaintext by remember { mutableStateOf("") }
    var password by remember { mutableStateOf("") }
    var passwordVisible by remember { mutableStateOf(false) }
    var profileIndex by rememberSaveable { mutableIntStateOf(0) }
    var result by remember { mutableStateOf<SecureTokenCrypto.EncryptResult?>(null) }
    var error by remember { mutableStateOf<String?>(null) }
    var busy by remember { mutableStateOf(false) }
    var showCompatDialog by remember { mutableStateOf(false) }

    val plaintextBytes = remember(plaintext) { plaintext.toByteArray(Charsets.UTF_8).size }
    val tooLarge = plaintextBytes > SecureTokenCrypto.MAX_PLAINTEXT_BYTES
    val profile = if (profileIndex == 0) {
        SecureTokenCrypto.Profile.STANDARD
    } else {
        SecureTokenCrypto.Profile.COMPATIBILITY
    }

    fun startEncrypt(useProfile: SecureTokenCrypto.Profile = profile) {
        if (busy) return
        error = null
        result = null
        if (plaintext.isEmpty()) {
            error = "암호화할 텍스트를 입력해 주세요."
            hapticView.performHapticResponse(HapticResponse.REJECT)
            return
        }
        if (password.isEmpty()) {
            error = "비밀번호를 입력해 주세요."
            hapticView.performHapticResponse(HapticResponse.REJECT)
            return
        }
        if (plaintext.toByteArray(Charsets.UTF_8).size > SecureTokenCrypto.MAX_PLAINTEXT_BYTES) {
            error = "텍스트가 1 MB(UTF-8) 제한을 초과했어요."
            hapticView.performHapticResponse(HapticResponse.REJECT)
            return
        }
        busy = true
        val textToEncrypt = plaintext
        val pass = password
        scope.launch {
            val outcome = withContext(Dispatchers.Default) {
                runCatching { SecureTokenCrypto.encrypt(textToEncrypt, pass, useProfile) }
            }
            busy = false
            outcome.onSuccess { r ->
                result = r
                hapticView.performHapticResponse(HapticResponse.CONFIRM)
                Toast.makeText(ctx, "암호화 완료", Toast.LENGTH_SHORT).show()
            }.onFailure { t ->
                if (t is CancellationException) throw t
                hapticView.performHapticResponse(HapticResponse.REJECT)
                val ce = t as? SecureTokenCrypto.CryptoException
                error = ce?.message ?: "암호화에 실패했어요."
                if (ce?.isMemoryError == true && useProfile == SecureTokenCrypto.Profile.STANDARD) {
                    showCompatDialog = true
                }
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
                    icon = Icons.Filled.EnhancedEncryption,
                    title = "텍스트 암호화",
                    subtitle = "Argon2id + XChaCha20-Poly1305 · 100% 기기 내 처리"
                )

                OutlinedTextField(
                    value = plaintext,
                    onValueChange = {
                        plaintext = it
                        result = null
                        error = null
                    },
                    enabled = !busy,
                    label = { Text("평문") },
                    placeholder = { Text("암호화할 텍스트를 입력하세요") },
                    supportingText = { Text("$plaintextBytes / 1,000,000 bytes") },
                    isError = tooLarge,
                    trailingIcon = {
                        Row {
                            IconButton(
                                onClick = {
                                    val clip = clipboard.getText()?.text
                                    if (!clip.isNullOrBlank()) {
                                        plaintext = clip
                                        result = null
                                        error = null
                                        hapticView.performHapticResponse(HapticResponse.CONFIRM)
                                    } else {
                                        Toast.makeText(ctx, "클립보드가 비어있어요", Toast.LENGTH_SHORT).show()
                                    }
                                },
                                enabled = !busy
                            ) {
                                Icon(Icons.Filled.ContentPaste, contentDescription = "붙여넣기")
                            }
                            if (plaintext.isNotEmpty()) {
                                IconButton(
                                    onClick = {
                                        plaintext = ""
                                        result = null
                                        error = null
                                    },
                                    enabled = !busy
                                ) {
                                    Icon(Icons.Filled.Clear, contentDescription = "평문 지우기")
                                }
                            }
                        }
                    },
                    minLines = 4,
                    maxLines = 8,
                    shape = MaterialTheme.shapes.medium,
                    modifier = Modifier.fillMaxWidth()
                )

                OutlinedTextField(
                    value = password,
                    onValueChange = {
                        password = it
                        result = null
                        error = null
                    },
                    enabled = !busy,
                    label = { Text("비밀번호") },
                    placeholder = { Text("암호화에 사용할 비밀번호") },
                    singleLine = true,
                    visualTransformation = if (passwordVisible) {
                        VisualTransformation.None
                    } else {
                        PasswordVisualTransformation()
                    },
                    keyboardOptions = KeyboardOptions(
                        keyboardType = KeyboardType.Password,
                        imeAction = ImeAction.Done
                    ),
                    keyboardActions = KeyboardActions(onDone = { startEncrypt() }),
                    trailingIcon = {
                        IconButton(
                            onClick = { passwordVisible = !passwordVisible },
                            enabled = !busy
                        ) {
                            Icon(
                                if (passwordVisible) Icons.Filled.VisibilityOff else Icons.Filled.Visibility,
                                contentDescription = if (passwordVisible) "비밀번호 숨기기" else "비밀번호 표시"
                            )
                        }
                    },
                    shape = MaterialTheme.shapes.medium,
                    modifier = Modifier.fillMaxWidth()
                )

                Text(
                    "보안 프로필",
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                ExpressiveChoiceGroup(
                    options = listOf("표준 · 64 MiB", "호환 · 19 MiB"),
                    icons = listOf(Icons.Filled.Security, Icons.Filled.Speed),
                    selected = profileIndex,
                    onSelect = {
                        profileIndex = it
                        result = null
                        error = null
                    },
                    modifier = Modifier.fillMaxWidth()
                )
                Text(
                    "표준은 64 MiB Argon2id로 비밀번호 추측 공격에 더 강해요. 메모리가 부족한 기기에서는 호환(19 MiB)을 선택하세요.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(
                        onClick = { startEncrypt() },
                        enabled = !busy && plaintext.isNotEmpty() && password.isNotEmpty() && !tooLarge,
                        shapes = ButtonDefaults.shapes(),
                        modifier = Modifier.weight(1f)
                    ) {
                        if (busy) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(18.dp),
                                strokeWidth = 2.dp,
                                color = MaterialTheme.colorScheme.onPrimary
                            )
                            Spacer(Modifier.width(8.dp))
                        }
                        Text(if (busy) "암호화 중…" else "암호화")
                    }
                    OutlinedButton(
                        onClick = {
                            plaintext = ""
                            password = ""
                            passwordVisible = false
                            result = null
                            error = null
                        },
                        enabled = !busy,
                        shapes = ButtonDefaults.shapes()
                    ) { Text("지우기") }
                }

                CryptoResultCard(
                    visible = result != null,
                    title = "암호화 완료",
                    icon = Icons.Filled.CheckCircle,
                    profileLabel = result?.profile?.label,
                    body = result?.shareToken,
                    mono = true,
                    stats = result?.let { r ->
                        listOf("평문 ${r.plaintextBytes} bytes", "토큰 ${r.shareToken.length}자")
                    }.orEmpty(),
                    footer = "공유용 토큰은 일부 영문자(a·c·e·o·p·x·y)를 키릴 유사문자로 바꿔 링크 스캐너를 피해요. 복호화할 때 자동으로 원래 문자로 되돌려요.",
                    onCopy = { token ->
                        copyTextToClipboard(ctx, token, "encrypted-token")
                        Toast.makeText(ctx, "복사됨", Toast.LENGTH_SHORT).show()
                    },
                    onShare = { token -> shareText(ctx, token) }
                )

                CryptoErrorCard(error)
            }
        }
    }

    if (showCompatDialog) {
        AlertDialog(
            onDismissRequest = { showCompatDialog = false },
            icon = { Icon(Icons.Filled.ErrorOutline, contentDescription = null) },
            title = { Text("메모리 할당 실패") },
            text = {
                Text(
                    "이 기기는 표준 프로필(64 MiB Argon2id) 메모리를 할당하지 못했어요.\n\n" +
                        "호환 프로필(19 MiB)로 다시 시도할까요? 호환 프로필은 비밀번호 추측 공격에 조금 덜 강해요."
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    showCompatDialog = false
                    profileIndex = 1
                    startEncrypt(SecureTokenCrypto.Profile.COMPATIBILITY)
                }) { Text("호환 모드로 시도") }
            },
            dismissButton = {
                TextButton(onClick = { showCompatDialog = false }) { Text("취소") }
            }
        )
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun DecryptPanel() {
    val ctx = LocalContext.current
    val clipboard = LocalClipboardManager.current
    val hapticView = LocalView.current
    val scope = rememberCoroutineScope()

    var token by remember { mutableStateOf("") }
    var password by remember { mutableStateOf("") }
    var passwordVisible by remember { mutableStateOf(false) }
    var result by remember { mutableStateOf<SecureTokenCrypto.DecryptResult?>(null) }
    var matchedKeyLabel by remember { mutableStateOf<String?>(null) }
    var error by remember { mutableStateOf<String?>(null) }
    var busy by remember { mutableStateOf(false) }
    var progressDone by remember { mutableIntStateOf(0) }
    var progressTotal by remember { mutableIntStateOf(0) }
    var progressLabel by remember { mutableStateOf("") }
    val savedKeys = rememberSavedKeysState()

    fun startDecrypt(useSavedKeys: Boolean = false) {
        if (busy) return
        error = null
        result = null
        matchedKeyLabel = null
        progressDone = 0
        progressTotal = 0
        progressLabel = ""
        if (token.isBlank()) {
            error = "복호화할 토큰을 입력해 주세요."
            hapticView.performHapticResponse(HapticResponse.REJECT)
            return
        }
        val keys = savedKeys.keys.distinctBy { it.secret }
        if (useSavedKeys) {
            if (keys.isEmpty()) {
                error = "저장된 키가 없어요."
                hapticView.performHapticResponse(HapticResponse.REJECT)
                return
            }
        } else if (password.isEmpty()) {
            error = "비밀번호를 입력해 주세요."
            hapticView.performHapticResponse(HapticResponse.REJECT)
            return
        }
        busy = true
        val tokenToDecrypt = token
        val pass = password
        scope.launch {
            if (useSavedKeys) {
                progressTotal = keys.size
                val outcome = withContext(Dispatchers.Default) {
                    runCatching {
                        KeyBruteforce.tryKeys(tokenToDecrypt, keys) { done, total, label ->
                            progressDone = done
                            progressTotal = total
                            progressLabel = label
                        }
                    }
                }
                busy = false
                outcome.onSuccess { hit ->
                    if (hit != null) {
                        result = hit.result
                        matchedKeyLabel = hit.key.label
                        hapticView.performHapticResponse(HapticResponse.CONFIRM)
                        Toast.makeText(ctx, "복호화 완료 · ${hit.key.label}", Toast.LENGTH_SHORT).show()
                    } else {
                        hapticView.performHapticResponse(HapticResponse.REJECT)
                        error = "저장된 키 ${keys.size}개로 복호화하지 못했어요. 키가 다르거나 토큰이 손상되었을 수 있어요."
                    }
                }.onFailure { t ->
                    if (t is CancellationException) throw t
                    hapticView.performHapticResponse(HapticResponse.REJECT)
                    val ce = t as? SecureTokenCrypto.CryptoException
                    error = when {
                        ce == null -> "복호화에 실패했어요."
                        ce.isMemoryError ->
                            "복호화에 필요한 Argon2id 메모리를 할당하지 못했어요. 토큰이 표준 프로필(64 MiB)로 암호화되었을 수 있어요."
                        else -> ce.message ?: "복호화에 실패했어요."
                    }
                }
            } else {
                val outcome = withContext(Dispatchers.Default) {
                    runCatching { SecureTokenCrypto.decrypt(tokenToDecrypt, pass) }
                }
                busy = false
                outcome.onSuccess { r ->
                    result = r
                    hapticView.performHapticResponse(HapticResponse.CONFIRM)
                    Toast.makeText(ctx, "복호화 완료", Toast.LENGTH_SHORT).show()
                }.onFailure { t ->
                    if (t is CancellationException) throw t
                    hapticView.performHapticResponse(HapticResponse.REJECT)
                    val ce = t as? SecureTokenCrypto.CryptoException
                    error = when {
                        ce == null -> "복호화에 실패했어요."
                        ce.isMemoryError ->
                            "복호화에 필요한 Argon2id 메모리를 할당하지 못했어요. 토큰이 표준 프로필(64 MiB)로 암호화되었을 수 있어요."
                        else -> ce.message ?: "복호화에 실패했어요."
                    }
                }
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
                    title = "토큰 복호화",
                    subtitle = "Secure Encoder 토큰과 호환 · 유사문자 자동 정규화"
                )

                OutlinedTextField(
                    value = token,
                    onValueChange = {
                        token = it
                        result = null
                        error = null
                    },
                    enabled = !busy,
                    label = { Text("암호화된 토큰") },
                    placeholder = { Text("Secure Encoder 토큰을 붙여넣으세요") },
                    trailingIcon = {
                        Row {
                            IconButton(
                                onClick = {
                                    val clip = clipboard.getText()?.text
                                    if (!clip.isNullOrBlank()) {
                                        token = clip
                                        result = null
                                        error = null
                                        hapticView.performHapticResponse(HapticResponse.CONFIRM)
                                    } else {
                                        Toast.makeText(ctx, "클립보드가 비어있어요", Toast.LENGTH_SHORT).show()
                                    }
                                },
                                enabled = !busy
                            ) {
                                Icon(Icons.Filled.ContentPaste, contentDescription = "붙여넣기")
                            }
                            if (token.isNotEmpty()) {
                                IconButton(
                                    onClick = {
                                        token = ""
                                        result = null
                                        error = null
                                    },
                                    enabled = !busy
                                ) {
                                    Icon(Icons.Filled.Clear, contentDescription = "토큰 지우기")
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

                OutlinedTextField(
                    value = password,
                    onValueChange = {
                        password = it
                        result = null
                        error = null
                    },
                    enabled = !busy,
                    label = { Text("비밀번호") },
                    placeholder = { Text("암호화할 때 사용한 비밀번호") },
                    singleLine = true,
                    visualTransformation = if (passwordVisible) {
                        VisualTransformation.None
                    } else {
                        PasswordVisualTransformation()
                    },
                    keyboardOptions = KeyboardOptions(
                        keyboardType = KeyboardType.Password,
                        imeAction = ImeAction.Done
                    ),
                    keyboardActions = KeyboardActions(onDone = { startDecrypt() }),
                    trailingIcon = {
                        IconButton(
                            onClick = { passwordVisible = !passwordVisible },
                            enabled = !busy
                        ) {
                            Icon(
                                if (passwordVisible) Icons.Filled.VisibilityOff else Icons.Filled.Visibility,
                                contentDescription = if (passwordVisible) "비밀번호 숨기기" else "비밀번호 표시"
                            )
                        }
                    },
                    shape = MaterialTheme.shapes.medium,
                    modifier = Modifier.fillMaxWidth()
                )

                SavedKeysSection(
                    state = savedKeys,
                    onSelect = { key ->
                        password = key.secret
                        result = null
                        error = null
                    }
                )
                if (savedKeys.keys.isNotEmpty()) {
                    Text(
                        "비밀번호를 비우면 저장된 키 ${savedKeys.keys.size}개를 차례로 시도해요.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    val useSavedKeys = password.isEmpty() && savedKeys.keys.isNotEmpty()
                    Button(
                        onClick = { startDecrypt(useSavedKeys = useSavedKeys) },
                        enabled = !busy && token.isNotBlank() &&
                            (password.isNotEmpty() || savedKeys.keys.isNotEmpty()),
                        shapes = ButtonDefaults.shapes(),
                        modifier = Modifier.weight(1f)
                    ) {
                        if (busy) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(18.dp),
                                strokeWidth = 2.dp,
                                color = MaterialTheme.colorScheme.onPrimary
                            )
                            Spacer(Modifier.width(8.dp))
                        }
                        Text(
                            if (busy) "복호화 중…"
                            else if (useSavedKeys) "저장된 키로 시도"
                            else "복호화"
                        )
                    }
                    OutlinedButton(
                        onClick = {
                            token = ""
                            password = ""
                            passwordVisible = false
                            result = null
                            error = null
                        },
                        enabled = !busy,
                        shapes = ButtonDefaults.shapes()
                    ) { Text("지우기") }
                }

                if (busy && progressTotal > 0) {
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(
                            "저장된 키 ${progressDone.coerceAtMost(progressTotal)}/${progressTotal} 시도 중" +
                                if (progressLabel.isNotEmpty()) " · ${progressLabel}" else "",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        LinearProgressIndicator(
                            progress = {
                                (progressDone.toFloat() / progressTotal).coerceIn(0f, 1f)
                            },
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                }

                CryptoResultCard(
                    visible = result != null,
                    title = "복호화 완료",
                    icon = Icons.Filled.LockOpen,
                    profileLabel = result?.profile?.label,
                    body = result?.plaintext,
                    mono = false,
                    stats = result?.let {
                        listOfNotNull("${it.plaintext.length}자", matchedKeyLabel?.let { label -> "키: $label" })
                    }.orEmpty(),
                    footer = null,
                    onCopy = { text ->
                        copyTextToClipboard(ctx, text, "decrypted-text")
                        Toast.makeText(ctx, "복사됨", Toast.LENGTH_SHORT).show()
                    },
                    onShare = { text -> shareText(ctx, text) }
                )

                CryptoErrorCard(error)
            }
        }
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class, ExperimentalLayoutApi::class)
@Composable
private fun CryptoResultCard(
    visible: Boolean,
    title: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    profileLabel: String?,
    body: String?,
    mono: Boolean,
    stats: List<String>,
    footer: String?,
    onCopy: (String) -> Unit,
    onShare: (String) -> Unit
) {
    AnimatedVisibility(
        visible = visible && body != null,
        enter = fadeIn() + expandVertically(),
        exit = fadeOut() + shrinkVertically()
    ) {
        val text = body.orEmpty()
        Card(
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.secondaryContainer),
            shape = MaterialTheme.shapes.medium,
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(Modifier.padding(MdSpacing.sm), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        icon,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSecondaryContainer,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(Modifier.width(6.dp))
                    Text(
                        title,
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.onSecondaryContainer,
                        modifier = Modifier.weight(1f)
                    )
                    profileLabel?.let {
                        StatusChip(
                            text = it,
                            container = MaterialTheme.colorScheme.surface.copy(alpha = 0.55f),
                            onContainer = MaterialTheme.colorScheme.onSurface
                        )
                    }
                }

                if (stats.isNotEmpty()) {
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        stats.forEach { stat ->
                            StatusChip(
                                text = stat,
                                container = MaterialTheme.colorScheme.surface.copy(alpha = 0.55f),
                                onContainer = MaterialTheme.colorScheme.onSurface
                            )
                        }
                    }
                }

                Surface(
                    color = MaterialTheme.colorScheme.surface.copy(alpha = 0.55f),
                    shape = MaterialTheme.shapes.small,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    SelectionContainer {
                        Text(
                            text,
                            style = if (mono) {
                                MaterialTheme.typography.bodySmall.copy(fontFamily = FontFamily.Monospace)
                            } else {
                                MaterialTheme.typography.bodyLarge
                            },
                            color = MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier
                                .padding(12.dp)
                                .heightIn(max = 200.dp)
                                .verticalScroll(rememberScrollState())
                        )
                    }
                }

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    AnimatedCopyButton(
                        onCopy = { onCopy(text) },
                        tonal = true,
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedButton(
                        onClick = { onShare(text) },
                        shapes = ButtonDefaults.shapes(),
                        modifier = Modifier.heightIn(min = 44.dp)
                    ) {
                        Icon(Icons.Filled.Share, null, Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("공유")
                    }
                }

                if (footer != null) {
                    Text(
                        footer,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSecondaryContainer.copy(alpha = 0.85f)
                    )
                }
                Text(
                    "비밀번호와 평문은 저장·전송되지 않으며, 비밀번호를 잃으면 복구할 수 없어요.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSecondaryContainer.copy(alpha = 0.85f)
                )
            }
        }
    }
}

@Composable
private fun CryptoErrorCard(error: String?) {
    AnimatedVisibility(
        visible = error != null,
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
                Text(
                    error.orEmpty(),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onErrorContainer
                )
            }
        }
    }
}
