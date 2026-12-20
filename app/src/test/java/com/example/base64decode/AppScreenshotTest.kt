package com.example.base64decode

import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performTextReplacement
import android.os.Looper
import com.github.takahirom.roborazzi.captureRoboImage
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.annotation.ConscryptMode
import org.robolectric.annotation.GraphicsMode
import java.io.File
import java.time.Duration

/**
 * 메인 화면 스크린샷 생성 (JVM Robolectric + Roborazzi Native Graphics).
 *
 * 실행:
 *   ./gradlew recordRoborazziDebug   # docs/screenshots 폴더의 PNG 갱신
 *   ./gradlew verifyRoborazziDebug   # 커밋된 스크린샷과 비교
 *
 * 일반 testDebugUnitTest에서는 캡처/비교를 하지 않는다.
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@ConscryptMode(ConscryptMode.Mode.OFF)
@Config(sdk = [35], qualifiers = "w360dp-h800dp-xxhdpi")
class AppScreenshotTest {

    @get:Rule
    val rule = createAndroidComposeRule<MainActivity>()

    private fun repoFile(relative: String): File {
        var dir = File(System.getProperty("user.dir")!!).absoluteFile
        while (dir.parentFile != null && !File(dir, "settings.gradle").isFile) {
            dir = dir.parentFile!!
        }
        return File(dir, relative)
    }

    private fun shot(name: String) {
        rule.waitForIdle()
        rule.mainClock.advanceTimeBy(450)
        rule.waitForIdle()
        val file = repoFile("docs/screenshots/$name.png")
        file.parentFile?.mkdirs()
        rule.onRoot().captureRoboImage(file.absolutePath)
    }

    private fun settle() {
        rule.waitForIdle()
        rule.mainClock.advanceTimeBy(550)
        rule.waitForIdle()
    }

    private fun dismissSplash() {
        // 스플래시는 850ms 뒤 자동으로 닫힌다. Robolectric 메인 루퍼 시간을 진행시킨다.
        // 가이드 탭에는 무한 애니메이션이 있으므로 시계 자동 진행은 끈 상태로 캡처한다.
        rule.mainClock.autoAdvance = false
        shadowOf(Looper.getMainLooper()).idleFor(Duration.ofSeconds(2))
        rule.mainClock.advanceTimeBy(1_000)
    }

    @Test
    fun captureMainScreens() {
        dismissSplash()
        shot("01-guide")

        // 변환 → 디코딩 (샘플 입력)
        rule.onNodeWithText("변환").performClick()
        settle()
        rule.onAllNodes(hasSetTextAction())[0]
            .performTextInput("SGVsbG8sIFdvcmxkISDslYjrhZUg8J+UkA==")
        settle()
        shot("02-convert-decode")

        // 변환 → 인코딩
        rule.onNodeWithText("인코딩").performClick()
        settle()
        rule.onAllNodes(hasSetTextAction())[0]
            .performTextReplacement("Hello, World! 안녕 🔐")
        settle()
        shot("03-convert-encode")

        // 자동 해독 (Base64 예제)
        rule.onNodeWithText("자동").performClick()
        settle()
        rule.onAllNodes(hasSetTextAction())[0]
            .performTextReplacement("SGVsbG8sIFdvcmxkIQ==")
        settle()
        shot("04-auto")

        // 암호화 탭 (암호화/복호화)
        rule.onNodeWithText("암호화").performClick()
        settle()
        shot("05-crypto-encrypt")

        rule.onNodeWithText("복호화").performClick()
        settle()
        shot("06-crypto-decrypt")

        // 히스토리 (샘플 데이터 시드)
        val ctx = rule.activity.applicationContext
        HistoryStore.addHistory(ctx, "SGVsbG8sIFdvcmxkISDslYjrhZUg8J+UkA==", "Hello, World! 안녕 🔐", 1)
        HistoryStore.addHistory(ctx, "NjdtRTY3Q0FJT3VwbE95TG5PeW5nQT09", "비밀 메시지", 2)
        HistoryStore.addHistory(ctx, "aHR0cHM6Ly9leGFtcGxlLmNvbQ==", "https://example.com", 1)
        rule.onNodeWithText("히스토리").performClick()
        var loaded = false
        for (attempt in 0 until 40) {
            rule.mainClock.advanceTimeBy(100)
            shadowOf(Looper.getMainLooper()).idle()
            if (rule.onAllNodesWithText("Hello, World!", substring = true)
                    .fetchSemanticsNodes().isNotEmpty()
            ) {
                loaded = true
                break
            }
            Thread.sleep(50)
        }
        check(loaded) { "히스토리 항목이 로드되지 않았습니다" }
        settle()
        shot("07-history")

        // 설정
        rule.onNodeWithText("설정").performClick()
        settle()
        shot("08-settings")
    }
}
