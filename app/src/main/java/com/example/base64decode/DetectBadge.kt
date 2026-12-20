package com.example.base64decode

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.HourglassEmpty
import androidx.compose.material.icons.filled.Link
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.example.base64decode.ui.StatusChip

/**
 * 실시간 Base64 감지 뱃지.
 * - 입력 중 유효성 + ×N 미리보기 + URL 감지 여부 표시 (4000자 초과 입력은 검사 생략 → UI 끊김 방지)
 * - decodeChain 은 호출부에서 이미 계산한 결과를 받는다 (매 키스트로크 이중 디코딩 방지)
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun DetectBadge(input: String, chain: Base64Codec.ChainResult?, modifier: Modifier = Modifier) {
    if (input.isBlank()) return
    val stateKey = when {
        input.length > 4000 -> "long"
        chain != null -> "valid-${chain.rounds}-${isHttpUrl(chain.finalText)}"
        else -> "invalid"
    }
    AnimatedContent(
        targetState = stateKey,
        transitionSpec = { fadeIn() togetherWith fadeOut() },
        label = "detect-badge",
        modifier = modifier
    ) { key ->
        when {
            key == "long" -> {
                StatusChip(
                    text = "입력 김 (${input.length}자) — 해독 버튼으로 확인",
                    leading = {
                        Icon(
                            Icons.Filled.HourglassEmpty, null, Modifier.size(15.dp),
                            tint = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                )
            }
            chain != null -> {
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    StatusChip(
                        text = if (chain.rounds > 1) "유효 Base64 · 연쇄 ×${chain.rounds}"
                        else "유효 Base64 · ${chain.finalText.length}자",
                        container = MaterialTheme.colorScheme.secondaryContainer,
                        onContainer = MaterialTheme.colorScheme.onSecondaryContainer,
                        leading = {
                            Icon(
                                Icons.Filled.CheckCircle, null, Modifier.size(15.dp),
                                tint = MaterialTheme.colorScheme.onSecondaryContainer
                            )
                        }
                    )
                    if (isHttpUrl(chain.finalText)) {
                        StatusChip(
                            text = "URL 감지",
                            container = MaterialTheme.colorScheme.tertiaryContainer,
                            onContainer = MaterialTheme.colorScheme.onTertiaryContainer,
                            leading = {
                                Icon(
                                    Icons.Filled.Link, null, Modifier.size(15.dp),
                                    tint = MaterialTheme.colorScheme.onTertiaryContainer
                                )
                            }
                        )
                    }
                }
            }
            else -> {
                val clean = remember(input) { input.replace("\\s".toRegex(), "") }
                StatusChip(
                    text = if (clean.length % 4 == 1) "길이 ${clean.length} — 유효하지 않은 Base64 길이"
                    else "유효한 Base64 형식이 아님",
                    container = MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.65f),
                    onContainer = MaterialTheme.colorScheme.onErrorContainer,
                    leading = {
                        Icon(
                            Icons.Filled.Warning, null, Modifier.size(15.dp),
                            tint = MaterialTheme.colorScheme.onErrorContainer
                        )
                    }
                )
            }
        }
    }
}

/** 인코딩용 상태 칩: 글자수 + UTF-8 바이트 + 예상 출력 길이. */
@Composable
fun EncodeBadge(input: String, urlSafe: Boolean, modifier: Modifier = Modifier) {
    if (input.isEmpty()) return
    val bytes = remember(input) { input.toByteArray(Charsets.UTF_8).size }
    val est = ((bytes + 2) / 3) * 4
    StatusChip(
        text = "${input.length}자 (${bytes}B) → Base64 ${est}자" + if (urlSafe) " · URL-safe" else "",
        modifier = modifier,
        container = MaterialTheme.colorScheme.secondaryContainer,
        onContainer = MaterialTheme.colorScheme.onSecondaryContainer,
        leading = {
            Icon(
                Icons.Filled.CheckCircle, null, Modifier.size(15.dp),
                tint = MaterialTheme.colorScheme.onSecondaryContainer
            )
        }
    )
}
