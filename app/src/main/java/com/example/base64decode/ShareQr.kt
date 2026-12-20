package com.example.base64decode

import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Color as AndroidColor
import android.widget.Toast
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.QrCode2
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.LoadingIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.base64decode.ui.MdSpacing
import com.example.base64decode.ui.StatusChip
import com.google.zxing.BarcodeFormat
import com.google.zxing.qrcode.QRCodeWriter
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** 텍스트 공유 시트 (chooser). */
fun shareText(ctx: Context, text: String, title: String = "공유하기") {
    val intent = Intent(Intent.ACTION_SEND).apply {
        type = "text/plain"
        putExtra(Intent.EXTRA_TEXT, text)
    }
    ctx.startActivity(Intent.createChooser(intent, title))
}

/** QR 렌더링 (zxing core, 512px). 실패하면 null. 픽셀은 IntArray 한 번에 넘긴다. */
private fun renderQr(text: String, px: Int = 512): Bitmap? = try {
    val matrix = QRCodeWriter().encode(text, BarcodeFormat.QR_CODE, px, px)
    val bmp = Bitmap.createBitmap(px, px, Bitmap.Config.RGB_565)
    val pixels = IntArray(px * px)
    for (y in 0 until px) {
        val row = y * px
        for (x in 0 until px) {
            pixels[row + x] = if (matrix[x, y]) AndroidColor.BLACK else AndroidColor.WHITE
        }
    }
    bmp.setPixels(pixels, 0, px, 0, 0, px, px)
    bmp
} catch (_: Exception) { null }

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun QrDialog(text: String, onDismiss: () -> Unit) {
    val ctx = LocalContext.current
    val hapticView = LocalView.current
    val maxQrChars = 1_000
    val canRender = text.length <= maxQrChars
    val bmp by produceState<Bitmap?>(initialValue = null, text, canRender) {
        value = if (canRender) withContext(Dispatchers.IO) { renderQr(text) } else null
    }
    AlertDialog(
        onDismissRequest = onDismiss,
        icon = { Icon(Icons.Filled.QrCode2, contentDescription = null) },
        title = { Text("QR 코드") },
        text = {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(MdSpacing.xs),
                modifier = Modifier.fillMaxWidth()
            ) {
                if (!canRender) {
                    Surface(
                        color = MaterialTheme.colorScheme.errorContainer,
                        shape = MaterialTheme.shapes.medium,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            "QR 코드는 최대 ${maxQrChars}자까지 생성할 수 있어요.\n현재 ${text.length}자이므로 복사나 공유를 이용해 주세요.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onErrorContainer,
                            modifier = Modifier.padding(MdSpacing.sm)
                        )
                    }
                } else {
                    val bm = bmp
                    // 다크모드에서도 스캔 인식률을 보장하기 위한 밝은 Quiet Zone 프레임
                    Surface(
                        color = Color.White,
                        shape = RoundedCornerShape(20.dp),
                        tonalElevation = 2.dp
                    ) {
                        Box(
                            Modifier.size(236.dp).padding(12.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            if (bm != null) {
                                Image(
                                    bm.asImageBitmap(),
                                    contentDescription = "결과 QR",
                                    modifier = Modifier.size(212.dp)
                                )
                            } else {
                                Column(
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    LoadingIndicator()
                                    Text(
                                        "QR 생성 중…",
                                        style = MaterialTheme.typography.labelMedium,
                                        color = Color(0xFF49454F)
                                    )
                                }
                            }
                        }
                    }
                    StatusChip(text = "${text.length}자 · 카메라로 스캔")
                }
                Surface(
                    color = MaterialTheme.colorScheme.surfaceContainerHigh,
                    shape = MaterialTheme.shapes.small,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    SelectionContainer {
                        Text(
                            text.take(160) + if (text.length > 160) "…" else "",
                            fontFamily = FontFamily.Monospace,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 3,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.padding(10.dp)
                        )
                    }
                }
            }
        },
        dismissButton = {
            Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                TextButton(onClick = {
                    copyTextToClipboard(ctx, text, "b64-qr")
                    Toast.makeText(ctx, "복사됨", Toast.LENGTH_SHORT).show()
                    hapticView.performHapticResponse(HapticResponse.CONFIRM)
                }) {
                    Icon(Icons.Filled.ContentCopy, null, Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("복사")
                }
                TextButton(onClick = { shareText(ctx, text) }) {
                    Icon(Icons.Filled.Share, null, Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("공유")
                }
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text("닫기") } }
    )
}
