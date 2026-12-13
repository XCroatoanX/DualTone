package com.example.dualtone

import android.graphics.Bitmap
import android.graphics.Canvas
import androidx.compose.material3.SnackbarHostState
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onRoot
import androidx.core.content.ContextCompat
import androidx.test.platform.app.InstrumentationRegistry
import com.example.dualtone.data.RingtoneSelection
import com.example.dualtone.data.SetupStatus
import com.example.dualtone.data.SimSlotInfo
import com.example.dualtone.ui.DualToneScreen
import com.example.dualtone.ui.DualToneUiState
import com.example.dualtone.ui.theme.DualToneTheme
import org.junit.Rule
import org.junit.Test
import java.io.File
import java.io.FileOutputStream

/**
 * Developer utility that renders the logo and light/dark screenshots used by the README.
 *
 * Images are written to the app's external files directory under `readme/`; pull them with
 * `adb pull /sdcard/Android/data/com.example.dualtone/files/readme` while the app is installed.
 */
class ReadmeAssetsTest {

    @get:Rule
    val composeRule = createComposeRule()

    private val demoState = DualToneUiState(
        simSlots = listOf(
            SimSlotInfo(
                slotIndex = 0,
                subscriptionId = 1,
                displayName = "Personal",
                carrierName = "Google Fi",
                isEmbedded = false,
                isActive = true,
                selection = RingtoneSelection.Custom(
                    uriString = "content://media/internal/audio/media/1",
                    title = "Flute Phone",
                ),
            ),
            SimSlotInfo(
                slotIndex = 1,
                subscriptionId = 4,
                displayName = "Work",
                carrierName = "T-Mobile",
                isEmbedded = true,
                isActive = true,
                selection = RingtoneSelection.Custom(
                    uriString = "content://media/internal/audio/media/2",
                    title = "Sapphire",
                ),
            ),
        ),
        setupStatus = SetupStatus(
            hasCallScreeningRole = true,
            canWriteSettings = true,
            hasPhonePermission = true,
            hasContactsPermission = true,
        ),
        systemDefaultTitle = "Flute Phone",
        previewingSlotIndex = null,
        lastRoutedSummary = "SIM 2 • Sapphire (21:30)",
    )

    @Test
    fun captureLogo() {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val drawable = ContextCompat.getDrawable(context, R.drawable.ic_splash_logo)!!
        val size = 512
        val bitmap = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
        drawable.setBounds(0, 0, size, size)
        drawable.draw(Canvas(bitmap))
        save(bitmap, "logo.png")
    }

    @Test
    fun captureLight() {
        composeRule.setContent {
            DualToneTheme(darkTheme = false, dynamicColor = true) {
                DualToneScreen(
                    uiState = demoState,
                    snackbarHostState = SnackbarHostState(),
                    onChangeRingtone = {},
                    onResetRingtone = {},
                    onTogglePreview = {},
                    onRequestCallScreeningRole = {},
                    onRequestWriteSettings = {},
                    onRequestPhonePermission = {},
                    onRequestContactsPermission = {},
                )
            }
        }
        composeRule.waitForIdle()
        save(
            composeRule.onRoot().captureToImage().asAndroidBitmap(),
            "screenshot-light.png",
        )
    }

    @Test
    fun captureDark() {
        composeRule.setContent {
            DualToneTheme(darkTheme = true, dynamicColor = true) {
                DualToneScreen(
                    uiState = demoState,
                    snackbarHostState = SnackbarHostState(),
                    onChangeRingtone = {},
                    onResetRingtone = {},
                    onTogglePreview = {},
                    onRequestCallScreeningRole = {},
                    onRequestWriteSettings = {},
                    onRequestPhonePermission = {},
                    onRequestContactsPermission = {},
                )
            }
        }
        composeRule.waitForIdle()
        save(
            composeRule.onRoot().captureToImage().asAndroidBitmap(),
            "screenshot-dark.png",
        )
    }

    private fun save(bitmap: Bitmap, name: String) {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val dir = File(context.getExternalFilesDir(null), "readme").apply { mkdirs() }
        FileOutputStream(File(dir, name)).use { out ->
            bitmap.compress(Bitmap.CompressFormat.PNG, 100, out)
        }
    }
}
