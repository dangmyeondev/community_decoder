package com.example.base64decode

import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import com.github.takahirom.roborazzi.captureRoboImage
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.ConscryptMode
import org.robolectric.annotation.GraphicsMode
import java.io.File

/** 정보(About) + 오픈소스 라이선스 화면 스크린샷. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@ConscryptMode(ConscryptMode.Mode.OFF)
@Config(sdk = [35], qualifiers = "w360dp-h800dp-xxhdpi")
class AboutScreenshotTest {

    @get:Rule
    val rule = createAndroidComposeRule<AboutActivity>()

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

    @Test
    fun captureAboutAndLicense() {
        shot("09-about")

        rule.onNodeWithText("Jetpack Compose").performScrollTo().performClick()
        rule.waitUntil(timeoutMillis = 5_000) {
            rule.onAllNodesWithText("Apache License", substring = true)
                .fetchSemanticsNodes().isNotEmpty()
        }
        shot("10-license")
    }
}
