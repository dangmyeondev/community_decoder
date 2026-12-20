package com.example.base64decode

import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.DeleteSweep
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Inbox
import androidx.compose.material.icons.filled.LockOpen
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.OpenInBrowser
import androidx.compose.material.icons.filled.PushPin
import androidx.compose.material.icons.filled.QrCode2
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.SearchOff
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Sort
import androidx.compose.material.icons.outlined.PushPin
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.AssistChip
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilledTonalIconToggleButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.LinearWavyProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Surface
import androidx.compose.material3.SwipeToDismissBox
import androidx.compose.material3.SwipeToDismissBoxValue
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberSwipeToDismissBoxState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.base64decode.ui.AnimatedCopyButton
import com.example.base64decode.ui.MdSpacing
import com.example.base64decode.ui.StatusChip
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * 히스토리 탭: 검색 + 필터 칩(전체/핀/연쇄 ×2+) + 정렬 + 스와이프 삭제(Undo) + 빈상태 CTA.
 * - 목록 로드는 DB I/O → 백그라운드, 틱(변경 알림) 시 재로드
 * - 검색어/정렬/필터는 rememberSaveable → 회전 시 유지
 */
@OptIn(ExperimentalMaterial3Api::class, ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun HistoryTab(onOpenDecode: () -> Unit = {}) {
    val ctx = LocalContext.current
    val hapticView = LocalView.current
    var tick by remember { mutableIntStateOf(0) }
    var items by remember { mutableStateOf<List<HistoryEntry>>(emptyList()) }
    var enabled by remember { mutableStateOf(true) }
    var loading by remember { mutableStateOf(true) }
    var query by rememberSaveable { mutableStateOf("") }
    var filterMode by rememberSaveable { mutableIntStateOf(0) } // 0=전체, 1=핀 고정, 2=연쇄 ×2+
    var sortMode by rememberSaveable { mutableIntStateOf(0) } // 0=최신순 1=오래된순 2=가나다순 3=×N 높은순
    var sortOpen by remember { mutableStateOf(false) }
    var menuOpen by remember { mutableStateOf(false) }
    var confirmDelete by remember { mutableStateOf(false) }
    var qrText by remember { mutableStateOf<String?>(null) }
    val snack = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    val fmt = remember { SimpleDateFormat("MM-dd HH:mm", Locale.getDefault()) }
    val sortLabels = listOf("최신순", "오래된순", "결과 가나다", "×N 높은순")

    LaunchedEffect(tick) {
        val (list, histEnabled) = withContext(Dispatchers.IO) {
            HistoryStore.getHistory(ctx) to HistoryStore.isHistoryEnabled(ctx)
        }
        items = list
        enabled = histEnabled
        loading = false
    }

    // Predictive back: 검색어 또는 필터가 활성화돼 있으면 먼저 초기화
    BackHandler(enabled = query.isNotEmpty() || filterMode != 0) {
        query = ""
        filterMode = 0
    }

    val pinnedCount = remember(items) { items.count { it.pinned } }
    val chainCount = remember(items) { items.count { it.rounds > 1 } }

    fun sortRest(list: List<HistoryEntry>): List<HistoryEntry> = when (sortMode) {
        1 -> list.sortedBy { it.time }
        2 -> list.sortedBy { it.decoded.lowercase() }
        3 -> list.sortedByDescending { it.rounds }
        else -> list.sortedByDescending { it.time }
    }

    val filtered = remember(items, query, filterMode, sortMode) {
        items.filter { e ->
            val matchFilter = when (filterMode) {
                1 -> e.pinned
                2 -> e.rounds > 1
                else -> true
            }
            val matchQuery = query.isBlank() ||
                e.decoded.contains(query, true) ||
                e.original.contains(query, true)
            matchFilter && matchQuery
        }.let { list ->
            sortRest(list.filter { it.pinned }) + sortRest(list.filter { !it.pinned })
        }
    }

    fun deleteWithUndo(e: HistoryEntry) {
        hapticView.performHapticResponse(HapticResponse.REJECT)
        scope.launch {
            val deleted = withContext(Dispatchers.IO) { HistoryStore.deleteEntry(ctx, e.id) }
            if (deleted != null) {
                tick++
                val res = snack.showSnackbar("기록을 삭제했어요", actionLabel = "되돌리기", withDismissAction = true)
                if (res == SnackbarResult.ActionPerformed) {
                    withContext(Dispatchers.IO) { HistoryStore.restoreEntry(ctx, deleted) }
                    tick++
                }
            }
        }
    }

    Box(Modifier.fillMaxSize()) {
        Column(
            Modifier.fillMaxSize().padding(top = MdSpacing.xs),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            if (!enabled) {
                Card(
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.tertiaryContainer),
                    shape = MaterialTheme.shapes.medium,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        "히스토리 저장이 꺼져 있어요 — 설정에서 켜면 팝업 해독 기록이 자동으로 쌓입니다.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onTertiaryContainer,
                        modifier = Modifier.padding(12.dp)
                    )
                }
            }

            // M3 pill 검색창
            OutlinedTextField(
                value = query,
                onValueChange = { query = it },
                leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null) },
                trailingIcon = if (query.isNotEmpty()) {
                    {
                        IconButton(onClick = { query = "" }) {
                            Icon(Icons.Filled.Clear, contentDescription = "검색어 지우기")
                        }
                    }
                } else null,
                placeholder = { Text("기록 검색 (원본·해독 결과)") },
                singleLine = true,
                shape = MaterialTheme.shapes.extraLarge,
                modifier = Modifier.fillMaxWidth()
            )

            // 필터 칩 + 정렬/일괄 삭제 메뉴
            Row(
                Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Row(
                    Modifier.weight(1f).horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    FilterChip(
                        selected = filterMode == 0,
                        onClick = {
                            filterMode = 0
                            hapticView.performHapticResponse(HapticResponse.TOGGLE_ON)
                        },
                        label = { Text("전체 ${items.size}") }
                    )
                    FilterChip(
                        selected = filterMode == 1,
                        onClick = {
                            filterMode = if (filterMode == 1) 0 else 1
                            hapticView.performHapticResponse(HapticResponse.TOGGLE_ON)
                        },
                        leadingIcon = { Icon(Icons.Filled.PushPin, null, Modifier.size(16.dp)) },
                        label = { Text("핀 $pinnedCount") }
                    )
                    FilterChip(
                        selected = filterMode == 2,
                        onClick = {
                            filterMode = if (filterMode == 2) 0 else 2
                            hapticView.performHapticResponse(HapticResponse.TOGGLE_ON)
                        },
                        leadingIcon = { Icon(Icons.Filled.AutoAwesome, null, Modifier.size(16.dp)) },
                        label = { Text("연쇄 $chainCount") }
                    )
                }

                Box {
                    AssistChip(
                        onClick = { sortOpen = true },
                        leadingIcon = { Icon(Icons.Filled.Sort, null, Modifier.size(16.dp)) },
                        label = { Text(sortLabels[sortMode], maxLines = 1) }
                    )
                    DropdownMenu(expanded = sortOpen, onDismissRequest = { sortOpen = false }) {
                        sortLabels.forEachIndexed { i, l ->
                            DropdownMenuItem(
                                text = { Text((if (i == sortMode) "✓ " else "   ") + l) },
                                onClick = { sortMode = i; sortOpen = false }
                            )
                        }
                    }
                }

                if (items.isNotEmpty()) {
                    Box {
                        IconButton(onClick = { menuOpen = true }, modifier = Modifier.size(40.dp)) {
                            Icon(Icons.Filled.MoreVert, contentDescription = "히스토리 관리 메뉴")
                        }
                        DropdownMenu(expanded = menuOpen, onDismissRequest = { menuOpen = false }) {
                            DropdownMenuItem(
                                text = { Text("핀 제외하고 삭제") },
                                leadingIcon = { Icon(Icons.Filled.DeleteSweep, null, Modifier.size(18.dp)) },
                                enabled = items.any { !it.pinned },
                                onClick = {
                                    menuOpen = false
                                    scope.launch {
                                        withContext(Dispatchers.IO) { HistoryStore.clearHistory(ctx, keepPinned = true) }
                                        tick++
                                        Toast.makeText(ctx, "핀 제외하고 삭제됨", Toast.LENGTH_SHORT).show()
                                    }
                                }
                            )
                            DropdownMenuItem(
                                text = { Text("전체 삭제", color = MaterialTheme.colorScheme.error) },
                                leadingIcon = {
                                    Icon(
                                        Icons.Filled.Delete,
                                        null,
                                        Modifier.size(18.dp),
                                        tint = MaterialTheme.colorScheme.error
                                    )
                                },
                                onClick = {
                                    menuOpen = false
                                    confirmDelete = true
                                }
                            )
                        }
                    }
                }
            }

            if (loading) {
                LinearWavyProgressIndicator(Modifier.fillMaxWidth())
            } else if (filtered.isEmpty()) {
                // Expressive 빈 상태 (일러스트 + 문구 + 다음 행동 CTA)
                Box(
                    Modifier.weight(1f).fillMaxWidth(),
                    contentAlignment = Alignment.Center
                ) {
                    Card(
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
                        shape = MaterialTheme.shapes.large,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            Modifier.fillMaxWidth().padding(MdSpacing.md),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Surface(
                                shape = MaterialTheme.shapes.large,
                                color = MaterialTheme.colorScheme.secondaryContainer,
                                modifier = Modifier.size(64.dp)
                            ) {
                                Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                                    Icon(
                                        if (items.isEmpty()) Icons.Filled.Inbox else Icons.Filled.SearchOff,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.onSecondaryContainer,
                                        modifier = Modifier.size(30.dp)
                                    )
                                }
                            }
                            Text(
                                if (items.isEmpty()) "아직 해독 기록이 없어요" else "조건에 맞는 기록이 없어요",
                                style = MaterialTheme.typography.titleMedium
                            )
                            Text(
                                if (items.isEmpty()) "다른 앱에서 Base64 텍스트를 선택 → BASE64 Tools를 탭하거나 변환 탭에서 해독해보세요."
                                else "검색어나 필터 조건을 변경해 보세요.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                textAlign = TextAlign.Center
                            )
                            Spacer(Modifier.height(2.dp))
                            if (items.isEmpty()) {
                                FilledTonalButton(
                                    onClick = onOpenDecode,
                                    shapes = ButtonDefaults.shapes()
                                ) {
                                    Icon(Icons.Filled.LockOpen, null, Modifier.size(18.dp))
                                    Spacer(Modifier.width(6.dp))
                                    Text("변환 탭에서 해독해보기")
                                }
                            } else {
                                FilledTonalButton(
                                    onClick = { query = ""; filterMode = 0 },
                                    shapes = ButtonDefaults.shapes()
                                ) {
                                    Text("검색·필터 초기화")
                                }
                            }
                        }
                    }
                }
            } else {
                LazyColumn(
                    Modifier.weight(1f).fillMaxWidth(),
                    contentPadding = PaddingValues(bottom = 16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    items(filtered, key = { it.id }) { e ->
                        val boxState = rememberSwipeToDismissBoxState()
                        var consumed by remember(e.id) { mutableStateOf(false) }
                        LaunchedEffect(boxState.currentValue) {
                            val v = boxState.currentValue
                            if (!consumed && (v == SwipeToDismissBoxValue.StartToEnd || v == SwipeToDismissBoxValue.EndToStart)) {
                                consumed = true
                                deleteWithUndo(e)
                            }
                        }
                        SwipeToDismissBox(
                            state = boxState,
                            enableDismissFromStartToEnd = true,
                            enableDismissFromEndToStart = true,
                            modifier = Modifier.animateItem(),
                            backgroundContent = {
                                val dir = boxState.dismissDirection
                                if (dir == SwipeToDismissBoxValue.StartToEnd || dir == SwipeToDismissBoxValue.EndToStart) {
                                    Card(
                                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.errorContainer),
                                        shape = MaterialTheme.shapes.large,
                                        modifier = Modifier.fillMaxSize()
                                    ) {
                                        Box(
                                            Modifier.fillMaxSize().padding(horizontal = MdSpacing.md),
                                            contentAlignment = if (dir == SwipeToDismissBoxValue.StartToEnd) Alignment.CenterStart else Alignment.CenterEnd
                                        ) {
                                            Row(
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                                            ) {
                                                Icon(Icons.Filled.Delete, contentDescription = "삭제", tint = MaterialTheme.colorScheme.onErrorContainer)
                                                Text(
                                                    "삭제",
                                                    style = MaterialTheme.typography.labelLarge,
                                                    color = MaterialTheme.colorScheme.onErrorContainer
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        ) {
                            HistoryCard(
                                e = e,
                                fmt = fmt,
                                onCopy = {
                                    copyTextToClipboard(ctx, e.decoded, "b64")
                                    Toast.makeText(ctx, "복사됨", Toast.LENGTH_SHORT).show()
                                },
                                onOpenUrl = { openUrlSafely(ctx, e.decoded) },
                                onShare = { shareText(ctx, e.decoded) },
                                onQr = { qrText = e.decoded },
                                onTogglePin = {
                                    val nextPin = !e.pinned
                                    hapticView.performHapticResponse(
                                        if (nextPin) HapticResponse.TOGGLE_ON else HapticResponse.TOGGLE_OFF
                                    )
                                    scope.launch {
                                        withContext(Dispatchers.IO) { HistoryStore.setPinned(ctx, e.id, nextPin) }
                                        tick++
                                        Toast.makeText(ctx, if (nextPin) "상단 고정됨" else "고정 해제됨", Toast.LENGTH_SHORT).show()
                                    }
                                }
                            )
                        }
                    }
                }
            }
        }
        SnackbarHost(
            hostState = snack,
            modifier = Modifier.align(Alignment.BottomCenter).padding(MdSpacing.xs)
        )
    }

    if (confirmDelete) {
        AlertDialog(
            onDismissRequest = { confirmDelete = false },
            icon = { Icon(Icons.Filled.History, null) },
            title = { Text("히스토리를 모두 삭제할까요?") },
            text = { Text("고정된 항목을 포함한 모든 해독 기록이 지워지며 되돌릴 수 없습니다.") },
            confirmButton = {
                TextButton(onClick = {
                    scope.launch {
                        withContext(Dispatchers.IO) { HistoryStore.clearHistory(ctx) }
                        tick++
                        confirmDelete = false
                        Toast.makeText(ctx, "히스토리 전체 삭제됨", Toast.LENGTH_SHORT).show()
                    }
                }) { Text("삭제", color = MaterialTheme.colorScheme.error) }
            },
            dismissButton = { TextButton(onClick = { confirmDelete = false }) { Text("취소") } }
        )
    }
    qrText?.let { QrDialog(text = it, onDismiss = { qrText = null }) }
}

// ── History card (M3 Expressive) ──────────────────────────────────────────
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun HistoryCard(
    e: HistoryEntry,
    fmt: SimpleDateFormat,
    onCopy: () -> Unit,
    onOpenUrl: () -> Unit,
    onShare: () -> Unit,
    onQr: () -> Unit,
    onTogglePin: () -> Unit
) {
    val hapticView = LocalView.current
    var expanded by rememberSaveable(e.id) { mutableStateOf(false) }
    val long = e.decoded.length > 110
    val isUrl = remember(e.decoded) { isHttpUrl(e.decoded) }

    Card(
        colors = CardDefaults.cardColors(
            containerColor = if (e.pinned) MaterialTheme.colorScheme.surfaceContainerHigh
            else MaterialTheme.colorScheme.surfaceContainerLow
        ),
        border = if (e.pinned) BorderStroke(1.2.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.42f))
        else BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f)),
        shape = MaterialTheme.shapes.large,
        modifier = Modifier
            .fillMaxWidth()
            .animateContentSize()
            .clickable(onClickLabel = "결과 복사") {
                onCopy()
                hapticView.performHapticResponse(HapticResponse.CONFIRM)
            }
    ) {
        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            // 헤더: 핀 토글 + ×N 칩 + 시간
            Row(verticalAlignment = Alignment.CenterVertically) {
                FilledTonalIconToggleButton(
                    checked = e.pinned,
                    onCheckedChange = { onTogglePin() },
                    shapes = IconButtonDefaults.toggleableShapes(),
                    modifier = Modifier.size(40.dp)
                ) {
                    Icon(
                        if (e.pinned) Icons.Filled.PushPin else Icons.Outlined.PushPin,
                        contentDescription = if (e.pinned) "고정 해제" else "상단 고정",
                        modifier = Modifier.size(18.dp)
                    )
                }
                Spacer(Modifier.width(8.dp))
                StatusChip(
                    text = if (e.rounds > 1) "×${e.rounds} 연쇄" else "×1",
                    container = if (e.rounds > 1) MaterialTheme.colorScheme.primaryContainer
                    else MaterialTheme.colorScheme.surfaceContainerHighest,
                    onContainer = if (e.rounds > 1) MaterialTheme.colorScheme.onPrimaryContainer
                    else MaterialTheme.colorScheme.onSurfaceVariant
                )
                if (isUrl) {
                    Spacer(Modifier.width(6.dp))
                    StatusChip(
                        text = "URL",
                        container = MaterialTheme.colorScheme.tertiaryContainer,
                        onContainer = MaterialTheme.colorScheme.onTertiaryContainer
                    )
                }
                Spacer(Modifier.weight(1f))
                Text(
                    fmt.format(Date(e.time)),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            // 해독 결과 본문
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    "DECODED",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.primary
                )
                SelectionContainer {
                    Text(
                        e.decoded,
                        style = MaterialTheme.typography.bodyLarge,
                        maxLines = if (expanded) 12 else 3,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                if (long) {
                    TextButton(
                        onClick = { expanded = !expanded },
                        contentPadding = PaddingValues(horizontal = 4.dp, vertical = 0.dp)
                    ) {
                        Text(if (expanded) "접기" else "더보기")
                    }
                }
            }

            // 원본 Base64 컨테이너
            Surface(
                color = MaterialTheme.colorScheme.surfaceContainerHighest.copy(alpha = 0.7f),
                shape = MaterialTheme.shapes.small,
                modifier = Modifier.fillMaxWidth()
            ) {
                SelectionContainer {
                    Text(
                        e.original.replace("\n", " "),
                        fontFamily = FontFamily.Monospace,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = if (expanded) 6 else 2,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.padding(10.dp)
                    )
                }
            }

            // 액션 행
            Row(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                AnimatedCopyButton(
                    onCopy = onCopy,
                    label = "복사",
                    tonal = true,
                    modifier = Modifier.weight(1f)
                )
                if (isUrl) {
                    IconButton(onClick = onOpenUrl, modifier = Modifier.size(44.dp)) {
                        Icon(Icons.Filled.OpenInBrowser, contentDescription = "브라우저에서 열기", modifier = Modifier.size(20.dp))
                    }
                }
                IconButton(onClick = onShare, modifier = Modifier.size(44.dp)) {
                    Icon(Icons.Filled.Share, contentDescription = "결과 공유", modifier = Modifier.size(20.dp))
                }
                IconButton(onClick = onQr, modifier = Modifier.size(44.dp)) {
                    Icon(Icons.Filled.QrCode2, contentDescription = "QR 보기", modifier = Modifier.size(20.dp))
                }
            }
        }
    }
}
