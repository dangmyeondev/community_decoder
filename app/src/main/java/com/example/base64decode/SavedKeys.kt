package com.example.base64decode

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
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.VpnKey
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.AssistChip
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * 저장된 키 목록을 화면에서 읽고 관리하는 상태 홀더.
 * 실제 저장은 [SavedKeyStore]가 Android Keystore로 암호화해 처리한다.
 */
@Stable
class SavedKeysState internal constructor(
    private val ctx: android.content.Context,
    private val scope: CoroutineScope
) {
    var keys by mutableStateOf<List<SavedKey>>(emptyList())
        private set
    var available by mutableStateOf(true)
        private set
    var loading by mutableStateOf(true)
        private set
    var busy by mutableStateOf(false)
        private set
    var error by mutableStateOf<String?>(null)
        private set

    suspend fun refresh() {
        loading = true
        val snapshot = withContext(Dispatchers.IO) { SavedKeyStore.load(ctx) }
        apply(snapshot)
        loading = false
    }

    fun add(label: String, secret: String, onAdded: () -> Unit = {}) {
        if (busy || secret.isEmpty()) return
        busy = true
        scope.launch {
            val snapshot = withContext(Dispatchers.IO) { SavedKeyStore.add(ctx, label, secret) }
            apply(snapshot)
            busy = false
            if (snapshot.error == null) onAdded()
        }
    }

    fun delete(id: String) {
        if (busy) return
        busy = true
        scope.launch {
            val snapshot = withContext(Dispatchers.IO) { SavedKeyStore.delete(ctx, id) }
            apply(snapshot)
            busy = false
        }
    }

    fun reset() {
        if (busy) return
        busy = true
        scope.launch {
            val snapshot = withContext(Dispatchers.IO) { SavedKeyStore.reset(ctx) }
            apply(snapshot)
            busy = false
        }
    }

    private fun apply(snapshot: SavedKeysSnapshot) {
        keys = snapshot.keys
        available = snapshot.available
        error = snapshot.error
    }
}

@Composable
fun rememberSavedKeysState(): SavedKeysState {
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    val state = remember(ctx) { SavedKeysState(ctx.applicationContext, scope) }
    LaunchedEffect(state) { state.refresh() }
    return state
}

/**
 * 저장된 키 칩 + 관리 대화상자.
 * [onSelect]는 칩을 눌렀을 때 그 키를 우선 사용해 보라는 의미로 전달된다.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SavedKeysSection(
    state: SavedKeysState,
    onSelect: (SavedKey) -> Unit,
    modifier: Modifier = Modifier
) {
    var showDialog by remember { mutableStateOf(false) }
    var confirmReset by remember { mutableStateOf(false) }

    Column(modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(
                Icons.Filled.VpnKey,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(18.dp)
            )
            Spacer(Modifier.width(6.dp))
            Text(
                "저장된 키",
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(Modifier.width(6.dp))
            Text(
                "${state.keys.size}",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.primary
            )
            Spacer(Modifier.weight(1f))
            TextButton(onClick = { showDialog = true }) { Text("관리") }
        }

        when {
            state.loading -> Text(
                "키 목록을 불러오는 중…",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            state.error != null -> {
                Text(
                    state.error!!,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.error
                )
                TextButton(onClick = { confirmReset = true }) { Text("저장소 초기화") }
            }
            state.keys.isEmpty() -> Text(
                "키를 저장하면 암호화 토큰을 자동으로 풀어볼 수 있어요.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            else -> FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                state.keys.forEach { key ->
                    AssistChip(
                        onClick = { onSelect(key) },
                        leadingIcon = {
                            Icon(Icons.Filled.VpnKey, null, Modifier.size(16.dp))
                        },
                        label = {
                            Text(
                                key.label,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    )
                }
            }
        }
    }

    if (showDialog) {
        SavedKeysDialog(state = state, onDismiss = { showDialog = false })
    }
    if (confirmReset) {
        AlertDialog(
            onDismissRequest = { confirmReset = false },
            title = { Text("저장된 키를 초기화할까요?") },
            text = {
                Text("읽을 수 없는 키 데이터를 지웁니다. 이 작업은 되돌릴 수 없어요.")
            },
            confirmButton = {
                TextButton(onClick = {
                    confirmReset = false
                    state.reset()
                }) { Text("초기화") }
            },
            dismissButton = {
                TextButton(onClick = { confirmReset = false }) { Text("취소") }
            }
        )
    }
}

@Composable
private fun SavedKeysDialog(state: SavedKeysState, onDismiss: () -> Unit) {
    var label by remember { mutableStateOf("") }
    var secret by remember { mutableStateOf("") }
    var secretVisible by remember { mutableStateOf(false) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("저장된 키 관리") },
        text = {
            Column(
                Modifier
                    .heightIn(max = 430.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                if (state.keys.isEmpty()) {
                    Text(
                        "저장된 키가 없어요.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                } else {
                    state.keys.forEach { key ->
                        Row(
                            Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                Icons.Filled.VpnKey,
                                null,
                                Modifier.size(16.dp),
                                tint = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Spacer(Modifier.width(8.dp))
                            Text(
                                key.label,
                                style = MaterialTheme.typography.bodyMedium,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f)
                            )
                            IconButton(
                                onClick = { state.delete(key.id) },
                                enabled = !state.busy
                            ) {
                                Icon(Icons.Filled.Delete, contentDescription = "${key.label} 삭제")
                            }
                        }
                    }
                }

                HorizontalDivider()

                OutlinedTextField(
                    value = label,
                    onValueChange = { label = it },
                    label = { Text("이름 (선택)") },
                    placeholder = { Text("예: 업무용, 개인용") },
                    singleLine = true,
                    enabled = !state.busy,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = secret,
                    onValueChange = { secret = it },
                    label = { Text("비밀번호") },
                    singleLine = true,
                    enabled = !state.busy,
                    visualTransformation = if (secretVisible) {
                        VisualTransformation.None
                    } else {
                        PasswordVisualTransformation()
                    },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                    trailingIcon = {
                        IconButton(onClick = { secretVisible = !secretVisible }) {
                            Icon(
                                if (secretVisible) Icons.Filled.VisibilityOff else Icons.Filled.Visibility,
                                contentDescription = if (secretVisible) "비밀번호 숨기기" else "비밀번호 표시"
                            )
                        }
                    },
                    modifier = Modifier.fillMaxWidth()
                )
                Text(
                    "키는 이 기기의 Android Keystore로 암호화되어 저장되며, 백업·내보내기되지 않아요.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                state.error?.let {
                    Text(
                        it,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error
                    )
                }
            }
        },
        confirmButton = {
            FilledTonalButton(
                onClick = {
                    state.add(label, secret) {
                        label = ""
                        secret = ""
                        secretVisible = false
                    }
                },
                enabled = !state.busy && secret.isNotEmpty()
            ) {
                Text(if (state.busy) "저장 중…" else "키 저장")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("닫기") }
        }
    )
}
