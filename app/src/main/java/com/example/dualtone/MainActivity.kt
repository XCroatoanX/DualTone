package com.example.dualtone

import android.Manifest
import android.annotation.SuppressLint
import android.app.role.RoleManager
import android.content.Intent
import android.content.pm.PackageManager
import android.media.AudioAttributes
import android.media.Ringtone
import android.media.RingtoneManager
import android.net.Uri
import android.os.Bundle
import android.provider.Settings
import android.telephony.SubscriptionManager
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.core.content.ContextCompat
import androidx.core.content.IntentCompat
import androidx.core.net.toUri
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.lifecycleScope
import com.example.dualtone.data.RingtoneRepository
import com.example.dualtone.data.RingtoneSelection
import com.example.dualtone.data.SetupStatus
import com.example.dualtone.data.SimSlotInfo
import com.example.dualtone.telecom.PerSimRingtoneApplier
import com.example.dualtone.telecom.SimResolver
import com.example.dualtone.ui.DualToneScreen
import com.example.dualtone.ui.DualToneUiState
import com.example.dualtone.ui.theme.DualToneTheme
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {

    private var activePreviewRingtone: Ringtone? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        splashScreen.setOnExitAnimationListener { splashScreenView ->
            splashScreenView.animate()
                .alpha(0f)
                .setDuration(220L)
                .withEndAction { splashScreenView.remove() }
                .start()
        }

        val repository = RingtoneRepository.getInstance(applicationContext)

        setContent {
            DualToneTheme {
                val context = LocalContext.current
                val lifecycleOwner = LocalLifecycleOwner.current
                val scope = rememberCoroutineScope()
                val snackbarHostState = remember { SnackbarHostState() }

                val selections by repository.selections.collectAsState()
                val lastRoutedSummary by repository.lastRoutedSummary.collectAsState()

                var refreshTick by remember { mutableIntStateOf(0) }
                var pendingSlotIndex by remember { mutableIntStateOf(0) }
                var previewingSlotIndex by remember { mutableStateOf<Int?>(null) }

                val setupStatus = remember(refreshTick) {
                    readSetupStatus()
                }
                val simSlots = remember(selections, refreshTick, setupStatus.hasPhonePermission) {
                    SimResolver.buildSimSlots(context, selections)
                }
                val systemDefaultTitle = remember(refreshTick, selections) {
                    repository.getBaselineDefaultRingtoneTitle()
                }

                fun stopPreview() {
                    activePreviewRingtone?.stop()
                    activePreviewRingtone = null
                    previewingSlotIndex = null
                }

                fun syncSimRingtones() {
                    lifecycleOwner.lifecycleScope.launch(Dispatchers.IO) {
                        PerSimRingtoneApplier.sync(applicationContext)
                    }
                }

                fun refreshState() {
                    refreshTick++
                    syncSimRingtones()
                }

                // Refresh permissions & SIMs when returning from Settings or permission dialogs.
                DisposableEffect(lifecycleOwner) {
                    val observer = LifecycleEventObserver { _, event ->
                        if (event == Lifecycle.Event.ON_RESUME) {
                            refreshState()
                        } else if (event == Lifecycle.Event.ON_STOP) {
                            stopPreview()
                        }
                    }
                    lifecycleOwner.lifecycle.addObserver(observer)
                    onDispose {
                        lifecycleOwner.lifecycle.removeObserver(observer)
                        stopPreview()
                    }
                }

                // Listen for live SIM/eSIM changes while active.
                DisposableEffect(setupStatus.hasPhonePermission) {
                    val subscriptionManager =
                        context.getSystemService(SubscriptionManager::class.java)
                    val listener = object : SubscriptionManager.OnSubscriptionsChangedListener() {
                        override fun onSubscriptionsChanged() {
                            refreshState()
                        }
                    }
                    if (subscriptionManager != null && setupStatus.hasPhonePermission) {
                        @SuppressLint("MissingPermission")
                        runCatching {
                            subscriptionManager.addOnSubscriptionsChangedListener(
                                context.mainExecutor,
                                listener,
                            )
                        }
                    }
                    onDispose {
                        subscriptionManager?.removeOnSubscriptionsChangedListener(listener)
                    }
                }

                // Native Ringtone Picker launcher.
                val ringtonePickerLauncher = rememberLauncherForActivityResult(
                    contract = ActivityResultContracts.StartActivityForResult(),
                ) { result ->
                    if (result.resultCode == RESULT_OK) {
                        val pickedUri = result.data?.let { data ->
                            IntentCompat.getParcelableExtra(
                                data,
                                RingtoneManager.EXTRA_RINGTONE_PICKED_URI,
                                Uri::class.java,
                            )
                        }
                        if (pickedUri != null && pickedUri.scheme == "content") {
                            try {
                                contentResolver.takePersistableUriPermission(
                                    pickedUri,
                                    Intent.FLAG_GRANT_READ_URI_PERMISSION,
                                )
                            } catch (_: SecurityException) {
                                // Ignored for non-persistable provider URIs
                            }
                        }
                        val defaultSymbolicUri =
                            RingtoneManager.getDefaultUri(RingtoneManager.TYPE_RINGTONE)

                        val newSelection = when (pickedUri) {
                            null -> RingtoneSelection.Silent
                            defaultSymbolicUri -> RingtoneSelection.SystemDefault
                            else -> RingtoneSelection.Custom(
                                uriString = pickedUri.toString(),
                                title = repository.resolveRingtoneTitle(pickedUri),
                            )
                        }

                        repository.saveSelection(pendingSlotIndex, newSelection)
                        syncSimRingtones()
                        scope.launch {
                            snackbarHostState.showSnackbar(
                                getString(R.string.ringtone_saved_toast, pendingSlotIndex + 1),
                            )
                        }
                    }
                }

                val roleLauncher = rememberLauncherForActivityResult(
                    contract = ActivityResultContracts.StartActivityForResult(),
                ) {
                    refreshState()
                }

                val writeSettingsLauncher = rememberLauncherForActivityResult(
                    contract = ActivityResultContracts.StartActivityForResult(),
                ) {
                    refreshState()
                }

                val permissionLauncher = rememberLauncherForActivityResult(
                    contract = ActivityResultContracts.RequestPermission(),
                ) {
                    refreshState()
                }

                fun launchRingtonePicker(slot: SimSlotInfo) {
                    stopPreview()
                    pendingSlotIndex = slot.slotIndex
                    val existingUri = when (val selection = slot.selection) {
                        RingtoneSelection.SystemDefault -> RingtoneManager.getActualDefaultRingtoneUri(
                            context,
                            RingtoneManager.TYPE_RINGTONE,
                        )

                        RingtoneSelection.Silent -> null
                        is RingtoneSelection.Custom -> selection.uriString.toUri()
                    }
                    val intent = Intent(RingtoneManager.ACTION_RINGTONE_PICKER).apply {
                        putExtra(RingtoneManager.EXTRA_RINGTONE_TYPE, RingtoneManager.TYPE_RINGTONE)
                        putExtra(
                            RingtoneManager.EXTRA_RINGTONE_TITLE,
                            getString(R.string.ringtone_picker_title, slot.slotIndex + 1),
                        )
                        putExtra(RingtoneManager.EXTRA_RINGTONE_SHOW_DEFAULT, true)
                        putExtra(RingtoneManager.EXTRA_RINGTONE_SHOW_SILENT, true)
                        putExtra(
                            RingtoneManager.EXTRA_RINGTONE_DEFAULT_URI,
                            RingtoneManager.getDefaultUri(RingtoneManager.TYPE_RINGTONE),
                        )
                        putExtra(RingtoneManager.EXTRA_RINGTONE_EXISTING_URI, existingUri)
                    }
                    ringtonePickerLauncher.launch(intent)
                }

                fun togglePreview(slot: SimSlotInfo) {
                    if (previewingSlotIndex == slot.slotIndex) {
                        stopPreview()
                        return
                    }
                    stopPreview()
                    val uri = when (val selection = slot.selection) {
                        RingtoneSelection.Silent -> null
                        RingtoneSelection.SystemDefault -> RingtoneManager.getActualDefaultRingtoneUri(
                            context,
                            RingtoneManager.TYPE_RINGTONE,
                        )

                        is RingtoneSelection.Custom -> selection.uriString.toUri()
                    } ?: return

                    val ringtone = RingtoneManager.getRingtone(context, uri) ?: return
                    ringtone.audioAttributes = AudioAttributes.Builder()
                        .setUsage(AudioAttributes.USAGE_NOTIFICATION_RINGTONE)
                        .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                        .build()
                    ringtone.play()
                    activePreviewRingtone = ringtone
                    previewingSlotIndex = slot.slotIndex
                }

                DualToneScreen(
                    uiState = DualToneUiState(
                        simSlots = simSlots,
                        setupStatus = setupStatus,
                        systemDefaultTitle = systemDefaultTitle,
                        previewingSlotIndex = previewingSlotIndex,
                        lastRoutedSummary = lastRoutedSummary,
                    ),
                    snackbarHostState = snackbarHostState,
                    onChangeRingtone = ::launchRingtonePicker,
                    onResetRingtone = { slot ->
                        if (previewingSlotIndex == slot.slotIndex) {
                            stopPreview()
                        }
                        repository.saveSelection(slot.slotIndex, RingtoneSelection.SystemDefault)
                        syncSimRingtones()
                    },
                    onTogglePreview = ::togglePreview,
                    onRequestCallScreeningRole = {
                        val roleManager = getSystemService(RoleManager::class.java)
                        if (roleManager != null &&
                            roleManager.isRoleAvailable(RoleManager.ROLE_CALL_SCREENING)
                        ) {
                            roleLauncher.launch(
                                roleManager.createRequestRoleIntent(RoleManager.ROLE_CALL_SCREENING),
                            )
                        }
                    },
                    onRequestWriteSettings = {
                        val intent = Intent(
                            Settings.ACTION_MANAGE_WRITE_SETTINGS,
                            "package:$packageName".toUri(),
                        )
                        writeSettingsLauncher.launch(intent)
                    },
                    onRequestPhonePermission = {
                        permissionLauncher.launch(Manifest.permission.READ_PHONE_STATE)
                    },
                    onRequestContactsPermission = {
                        permissionLauncher.launch(Manifest.permission.READ_CONTACTS)
                    },
                )
            }
        }
    }

    private fun readSetupStatus(): SetupStatus {
        val roleManager = getSystemService(RoleManager::class.java)
        val hasRole = roleManager?.isRoleHeld(RoleManager.ROLE_CALL_SCREENING) == true
        val canWrite = Settings.System.canWrite(this)
        val hasPhone = ContextCompat.checkSelfPermission(
            this,
            Manifest.permission.READ_PHONE_STATE,
        ) == PackageManager.PERMISSION_GRANTED
        val hasContacts = ContextCompat.checkSelfPermission(
            this,
            Manifest.permission.READ_CONTACTS,
        ) == PackageManager.PERMISSION_GRANTED

        return SetupStatus(
            hasCallScreeningRole = hasRole,
            canWriteSettings = canWrite,
            hasPhonePermission = hasPhone,
            hasContactsPermission = hasContacts,
        )
    }
}
