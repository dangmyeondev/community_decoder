package com.example.base64decode

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.slideInVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.SwapHoriz
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.LoadingIndicator
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.unit.dp
import com.example.base64decode.ui.M3Motion
import com.example.base64decode.ui.MdSpacing
import kotlinx.coroutines.delay

/**
 * 빠른 M3 Expressive 스플래시: 로고 등장 + 스태거드 타이틀 + Expressive LoadingIndicator.
 * - 850ms 후 자동 진입, 화면 아무 곳이나 탭하면 즉시 건너뛰기 가능.
 * - 전부 render-phase 애니메이션 (relayout 없음).
 */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun SplashScreen(onDone: () -> Unit) {
    var enter by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) {
        enter = true
        delay(850)
        onDone()
    }

    val enterScale by animateFloatAsState(
        targetValue = if (enter) 1f else 0.72f,
        animationSpec = tween(380, easing = M3Motion.EmphasizedDecelerate),
        label = "splash-pop"
    )
    val infinite = rememberInfiniteTransition(label = "splash-bg")
    val orbX by infinite.animateFloat(
        -18f, 22f,
        infiniteRepeatable(tween(3800), RepeatMode.Reverse), label = "orbX"
    )
    val orbY by infinite.animateFloat(
        -12f, 16f,
        infiniteRepeatable(tween(4600), RepeatMode.Reverse), label = "orbY"
    )
    val breathe by infinite.animateFloat(
        1f, 1.035f,
        infiniteRepeatable(tween(1400), RepeatMode.Reverse), label = "breathe"
    )

    Surface(
        color = MaterialTheme.colorScheme.surface,
        modifier = Modifier
            .fillMaxSize()
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = onDone
            )
    ) {
        Box(Modifier.fillMaxSize()) {
            // 배경 tonal orbs (render-phase 이동만)
            Box(
                Modifier
                    .size(240.dp)
                    .alpha(0.32f)
                    .graphicsLayer { translationX = orbX * 2f; translationY = orbY * 2f }
                    .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.16f), CircleShape)
            )
            Box(
                Modifier
                    .align(Alignment.BottomEnd)
                    .size(190.dp)
                    .alpha(0.28f)
                    .graphicsLayer { translationX = -orbX * 1.5f; translationY = -orbY * 1.5f }
                    .background(MaterialTheme.colorScheme.tertiary.copy(alpha = 0.18f), CircleShape)
            )

            Column(
                Modifier.fillMaxSize().padding(horizontal = MdSpacing.md),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center
            ) {
                Surface(
                    shape = RoundedCornerShape(30.dp),
                    color = MaterialTheme.colorScheme.primaryContainer,
                    border = BorderStroke(1.5.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.18f)),
                    tonalElevation = 4.dp,
                    modifier = Modifier
                        .size(104.dp)
                        .graphicsLayer {
                            val s = enterScale * breathe
                            scaleX = s
                            scaleY = s
                        }
                ) {
                    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        Icon(
                            Icons.Filled.SwapHoriz,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onPrimaryContainer,
                            modifier = Modifier.size(52.dp)
                        )
                    }
                }
                Spacer(Modifier.height(MdSpacing.sm))
                AnimatedVisibility(
                    enter,
                    enter = fadeIn(tween(300, delayMillis = 80)) +
                        slideInVertically(tween(300, delayMillis = 80)) { it / 3 }
                ) {
                    Text("BASE64 도구", style = MaterialTheme.typography.headlineMedium)
                }
                Spacer(Modifier.height(4.dp))
                AnimatedVisibility(
                    enter,
                    enter = fadeIn(tween(300, delayMillis = 160)) +
                        slideInVertically(tween(300, delayMillis = 160)) { it / 3 }
                ) {
                    Text(
                        "선택 → ⋮ 메뉴 → 즉시 해독",
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Spacer(Modifier.height(MdSpacing.md))
                AnimatedVisibility(
                    enter,
                    enter = fadeIn(tween(300, delayMillis = 220))
                ) {
                    LoadingIndicator(modifier = Modifier.size(40.dp))
                }
            }
        }
    }
}
