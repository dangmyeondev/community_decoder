package com.example.base64decode

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Description
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ElevatedCard
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ListItem
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.LoadingIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.base64decode.ui.AppTheme
import com.example.base64decode.ui.MdSpacing
import com.example.base64decode.ui.SectionHeader
import com.example.base64decode.ui.StatusChip
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

private data class OssLib(
    val name: String,
    val desc: String,
    val copyright: String,
    val licenseLabel: String = "Apache 2.0",
    val licenseAsset: String = "apache-2.0.txt"
)

private val OSS_LIBS = listOf(
    OssLib(
        "Jetpack Compose",
        "UI · Foundation · Material3 · Icons",
        "© The Android Open Source Project"
    ),
    OssLib(
        "Activity Compose · Lifecycle",
        "activity-compose · lifecycle-runtime-compose",
        "© The Android Open Source Project"
    ),
    OssLib(
        "ZXing core",
        "QR 코드 생성 (pure-Java)",
        "© ZXing authors"
    ),
    OssLib(
        "Lazysodium (Android)",
        "libsodium Android 바인딩",
        "© Terl Tech Ltd",
        "MPL 2.0",
        "mpl-2.0.txt"
    ),
    OssLib(
        "libsodium",
        "Argon2id · XChaCha20-Poly1305",
        "© Frank Denis and contributors",
        "ISC",
        "isc-libsodium.txt"
    ),
    OssLib(
        "JNA",
        "Java Native Access",
        "© Timothy Wall and contributors",
        "Apache 2.0 / LGPL 2.1",
        "apache-2.0.txt"
    ),
    OssLib(
        "Material 3 Expressive Catalog",
        "디자인 참고용 (앱에 미포함)",
        "© 2025 Cavin Macwan"
    )
)

private fun versionName(ctx: Context): String = try {
    val pm = ctx.packageManager
    val pi = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
        pm.getPackageInfo(ctx.packageName, PackageManager.PackageInfoFlags.of(0))
    } else {
        @Suppress("DEPRECATION")
        pm.getPackageInfo(ctx.packageName, 0)
    }
    pi.versionName ?: ""
} catch (_: Exception) { "" }

private fun copyToClipboard(context: Context, label: String, text: String) {
    val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
    clipboard.setPrimaryClip(ClipData.newPlainText(label, text))
    Toast.makeText(context, "라이선스 전문을 복사했어요", Toast.LENGTH_SHORT).show()
}

/** 설정 → 정보 탭에서 여는 About 화면 (버전 + 기능 + 오픈소스 라이선스). */
class AboutActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            AppTheme(
                themeMode = AppPrefs.getThemeMode(this),
                dynamicColor = AppPrefs.isDynamic(this)
            ) {
                AboutScreen(onBack = { finish() })
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun AboutScreen(onBack: () -> Unit) {
    val ctx = LocalContext.current
    var selectedLicense by remember { mutableStateOf<OssLib?>(null) }
    var licenseText by remember { mutableStateOf<String?>(null) }
    var licenseLoadFailed by remember { mutableStateOf(false) }

    BackHandler(enabled = selectedLicense != null) { selectedLicense = null }

    LaunchedEffect(selectedLicense) {
        if (selectedLicense == null) return@LaunchedEffect
        licenseText = null
        licenseLoadFailed = false
        val loaded = withContext(Dispatchers.IO) {
            runCatching {
                ctx.applicationContext.assets.open(selectedLicense!!.licenseAsset)
                    .bufferedReader(Charsets.UTF_8)
                    .use { it.readText() }
            }
        }
        loaded.onSuccess { licenseText = it }
        loaded.onFailure { error ->
            if (error is CancellationException) throw error
            licenseLoadFailed = true
        }
    }

    selectedLicense?.let { license ->
        LicenseScreen(
            license = license,
            licenseText = licenseText,
            loadFailed = licenseLoadFailed,
            onBack = { selectedLicense = null }
        )
        return
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("정보") },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "뒤로")
                    }
                }
            )
        }
    ) { pad ->
        Box(
            modifier = Modifier.fillMaxSize().padding(pad),
            contentAlignment = Alignment.TopCenter
        ) {
            Column(
                Modifier
                    .fillMaxWidth()
                    .widthIn(max = 840.dp)
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = MdSpacing.sm, vertical = MdSpacing.xs),
                verticalArrangement = Arrangement.spacedBy(12.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                // 앱 헤더
                ElevatedCard(
                    shape = MaterialTheme.shapes.large,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        Modifier.fillMaxWidth().padding(MdSpacing.md),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Image(
                            painterResource(id = R.drawable.ic_launcher_foreground),
                            contentDescription = "앱 아이콘",
                            modifier = Modifier.size(76.dp).clip(RoundedCornerShape(22.dp))
                        )
                        Text("BASE64 도구", style = MaterialTheme.typography.headlineSmall)
                        StatusChip(
                            text = "v${versionName(ctx)} · 100% 오프라인",
                            container = MaterialTheme.colorScheme.primaryContainer,
                            onContainer = MaterialTheme.colorScheme.onPrimaryContainer
                        )
                        Text(
                            "아무 앱에서 텍스트 선택 → BASE64 Tools → 번역 팝업처럼 즉시 해독합니다.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            textAlign = TextAlign.Center
                        )
                    }
                }

                // 주요 기능
                Card(
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f)),
                    shape = MaterialTheme.shapes.large,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(Modifier.padding(MdSpacing.sm), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        SectionHeader(
                            icon = Icons.Filled.AutoAwesome,
                            title = "주요 기능",
                            containerColor = MaterialTheme.colorScheme.secondaryContainer,
                            iconTint = MaterialTheme.colorScheme.onSecondaryContainer
                        )
                        AboutBullet("엄격 판별 + 이중·삼중 자동 연쇄 해독 (최대 ×3)")
                        AboutBullet("실시간 디코딩·인코딩·줄 단위 일괄 변환 (최대 50줄)")
                        AboutBullet("Argon2id + XChaCha20-Poly1305 오프라인 암호화·복호화")
                        AboutBullet("Base64/암호화 토큰 자동 판별 · 저장된 키 순차 시도")
                        AboutBullet("히스토리 보관, 핀 고정, 필터·검색·정렬 및 JSON 백업")
                        AboutBullet("URL 패턴 자동 복사 규칙 · QR 생성 · 공유 · 위젯 · 퀵타일")
                    }
                }

                // 오픈소스 라이선스
                ElevatedCard(
                    shape = MaterialTheme.shapes.large,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(Modifier.padding(MdSpacing.sm), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        SectionHeader(
                            icon = Icons.Filled.Description,
                            title = "오픈소스 라이선스",
                            subtitle = "항목을 탭하면 전문이 표시됩니다"
                        )
                        OSS_LIBS.forEach { lib ->
                            LicenseListItem(
                                lib = lib,
                                onClick = {
                                    licenseText = null
                                    licenseLoadFailed = false
                                    selectedLicense = lib
                                }
                            )
                        }
                    }
                }
                Spacer(Modifier.height(8.dp))
            }
        }
    }
}

@Composable
private fun LicenseListItem(lib: OssLib, onClick: () -> Unit) {
    Card(
        onClick = onClick,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerHigh),
        shape = MaterialTheme.shapes.medium,
        modifier = Modifier.fillMaxWidth()
    ) {
        ListItem(
            headlineContent = { Text(lib.name, style = MaterialTheme.typography.titleSmall) },
            supportingContent = {
                Text(
                    "${lib.desc} · ${lib.copyright}",
                    style = MaterialTheme.typography.bodySmall
                )
            },
            leadingContent = {
                Icon(
                    Icons.Filled.Description,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary
                )
            },
            trailingContent = {
                Text(
                    lib.licenseLabel,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.primary,
                    fontWeight = FontWeight.Bold
                )
            },
            colors = ListItemDefaults.colors(containerColor = Color.Transparent)
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun LicenseScreen(
    license: OssLib,
    licenseText: String?,
    loadFailed: Boolean,
    onBack: () -> Unit
) {
    val ctx = LocalContext.current
    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text("오픈소스 라이선스")
                        Text(
                            license.name,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "라이선스 목록으로")
                    }
                },
                actions = {
                    licenseText?.let { text ->
                        IconButton(onClick = { copyToClipboard(ctx, license.licenseLabel, text) }) {
                            Icon(Icons.Filled.ContentCopy, contentDescription = "라이선스 전문 복사")
                        }
                    }
                }
            )
        }
    ) { pad ->
        Box(
            modifier = Modifier.fillMaxSize().padding(pad),
            contentAlignment = Alignment.TopCenter
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 840.dp)
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = MdSpacing.sm, vertical = MdSpacing.xs),
                verticalArrangement = Arrangement.spacedBy(MdSpacing.sm)
            ) {
                Card(
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.secondaryContainer),
                    shape = MaterialTheme.shapes.medium,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(Modifier.padding(MdSpacing.sm), verticalArrangement = Arrangement.spacedBy(MdSpacing.xxs)) {
                        Text(license.licenseLabel, style = MaterialTheme.typography.titleMedium)
                        Text(
                            "${license.name} · ${license.copyright}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSecondaryContainer
                        )
                    }
                }
                when {
                    licenseText != null -> {
                        SelectionContainer {
                            Text(
                                licenseText,
                                fontFamily = FontFamily.Monospace,
                                style = MaterialTheme.typography.bodySmall,
                                modifier = Modifier.fillMaxWidth()
                            )
                        }
                    }
                    loadFailed -> {
                        Card(
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.errorContainer),
                            shape = MaterialTheme.shapes.medium,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                "라이선스 전문을 불러오지 못했어요. 앱을 다시 시작한 뒤 다시 시도해 주세요.",
                                color = MaterialTheme.colorScheme.onErrorContainer,
                                style = MaterialTheme.typography.bodyMedium,
                                modifier = Modifier.padding(MdSpacing.sm)
                            )
                        }
                    }
                    else -> {
                        Row(
                            Modifier.fillMaxWidth().padding(MdSpacing.md),
                            horizontalArrangement = Arrangement.Center,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            LoadingIndicator(modifier = Modifier.size(32.dp))
                            Spacer(Modifier.width(10.dp))
                            Text(
                                "라이선스 전문을 불러오는 중…",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
                Spacer(Modifier.height(MdSpacing.sm))
            }
        }
    }
}

@Composable
private fun AboutBullet(text: String) {
    Row(
        verticalAlignment = Alignment.Top,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Icon(
            Icons.Filled.CheckCircle,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.primary,
            modifier = Modifier.padding(top = 2.dp).size(16.dp)
        )
        Text(text, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
    }
}
