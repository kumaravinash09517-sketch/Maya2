package com.example

import android.Manifest
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import android.text.TextUtils
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.core.app.ActivityCompat
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.ui.ChatScreen
import com.example.ui.theme.MayaTheme

class MainActivity : ComponentActivity() {
  override fun onCreate(savedInstanceState: Bundle?) {
    super.onCreate(savedInstanceState)
    enableEdgeToEdge()

    setContent {
      MayaTheme {
        val viewModel: MayaViewModel = viewModel()
        val lifecycleOwner = LocalLifecycleOwner.current

        var micRequestedOnce by rememberSaveable { mutableStateOf(false) }
        var cameraRequestedOnce by rememberSaveable { mutableStateOf(false) }
        var notifRequestedOnce by rememberSaveable { mutableStateOf(false) }

        var permissionState by remember {
          mutableStateOf(
            readPermissionState(
              context = this,
              activity = this,
              micRequestedOnce = micRequestedOnce,
              cameraRequestedOnce = cameraRequestedOnce,
              notifRequestedOnce = notifRequestedOnce,
            )
          )
        }

        var hasEnteredChat by rememberSaveable {
          mutableStateOf(permissionState.requiredPermissionsGranted)
        }

        fun refreshPermissions() {
          permissionState =
            readPermissionState(
              context = this,
              activity = this,
              micRequestedOnce = micRequestedOnce,
              cameraRequestedOnce = cameraRequestedOnce,
              notifRequestedOnce = notifRequestedOnce,
            )
        }

        val micLauncher =
          rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) {
            micRequestedOnce = true
            refreshPermissions()
          }

        val cameraLauncher =
          rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) {
            cameraRequestedOnce = true
            refreshPermissions()
          }

        val notifLauncher =
          rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) {
            notifRequestedOnce = true
            refreshPermissions()
          }

        DisposableEffect(lifecycleOwner) {
          val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
              refreshPermissions()
            }
          }
          lifecycleOwner.lifecycle.addObserver(observer)
          onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
        }

        val messages by viewModel.messages.collectAsStateWithLifecycle()
        val steps by viewModel.steps.collectAsStateWithLifecycle()
        val mayaStatus by viewModel.mayaStatus.collectAsStateWithLifecycle()
        val isRunningPlan by viewModel.isRunningPlan.collectAsStateWithLifecycle()
        val waitingForNextStep by viewModel.waitingForNextStep.collectAsStateWithLifecycle()
        val isAutoMode by viewModel.isAutoMode.collectAsStateWithLifecycle()
        val isListening by viewModel.isListening.collectAsStateWithLifecycle()
        val isSpeaking by viewModel.isSpeaking.collectAsStateWithLifecycle()
        val voiceLanguageTag by viewModel.voiceLanguageTag.collectAsStateWithLifecycle()
        val showDndPolicyDialog by viewModel.showDndPolicyDialog.collectAsStateWithLifecycle()

        if (!hasEnteredChat || !permissionState.requiredPermissionsGranted) {
          PermissionScreen(
            statusState = permissionState,
            onRequestMicrophone = { micLauncher.launch(Manifest.permission.RECORD_AUDIO) },
            onRequestCamera = { cameraLauncher.launch(Manifest.permission.CAMERA) },
            onRequestNotifications = {
              if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                notifLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
              }
            },
            onOpenAppSettings = { openAppSettings() },
            onOpenAccessibilitySettings = { openAccessibilitySettings() },
            onContinueToChat = {
              if (permissionState.requiredPermissionsGranted) {
                hasEnteredChat = true
              }
            },
          )
        } else {
          ChatScreen(
            messages = messages,
            steps = steps,
            mayaStatus = mayaStatus,
            isRunningPlan = isRunningPlan,
            waitingForNextStep = waitingForNextStep,
            isAutoMode = isAutoMode,
            isListening = isListening,
            isSpeaking = isSpeaking,
            voiceLanguageTag = voiceLanguageTag,
            isAccessibilityEnabled = permissionState.accessibilityEnabled,
            showDndPolicyDialog = showDndPolicyDialog,
            onSendMessage = viewModel::sendUserMessage,
            onMicClick = viewModel::startOrStopVoiceRecognition,
            onSpeakLastReply = viewModel::speakLastReply,
            onToggleVoiceLanguage = viewModel::toggleVoiceLanguage,
            onStartPlan = viewModel::startPlan,
            onNextStep = viewModel::nextStep,
            onStopPlan = { viewModel.stopPlan(silent = false) },
            onAutoModeChange = viewModel::setAutoMode,
            onOpenAccessibilitySettings = { openAccessibilitySettings() },
            onOpenDndPolicySettings = { openDndPolicySettings() },
            onDismissDndPolicyDialog = viewModel::dismissDndPolicyDialog,
          )
        }
      }
    }
  }

  private fun openAppSettings() {
    val intent =
      Intent(
        Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
        Uri.fromParts("package", packageName, null),
      )
    startActivity(intent)
  }

  private fun openAccessibilitySettings() {
    val intent = Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS)
    startActivity(intent)
  }

  private fun openDndPolicySettings() {
    val intent = Intent(Settings.ACTION_NOTIFICATION_POLICY_ACCESS_SETTINGS)
    startActivity(intent)
  }

  private fun readPermissionState(
    context: Context,
    activity: ComponentActivity,
    micRequestedOnce: Boolean,
    cameraRequestedOnce: Boolean,
    notifRequestedOnce: Boolean,
  ): PermissionStatusState {
    val micGranted =
      ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) ==
        PackageManager.PERMISSION_GRANTED
    val cameraGranted =
      ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) ==
        PackageManager.PERMISSION_GRANTED

    val showNotif = Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU
    val notifGranted =
      if (showNotif) {
        ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) ==
          PackageManager.PERMISSION_GRANTED
      } else {
        true
      }

    val micPermDenied =
      !micGranted &&
        micRequestedOnce &&
        !ActivityCompat.shouldShowRequestPermissionRationale(
          activity,
          Manifest.permission.RECORD_AUDIO,
        )
    val cameraPermDenied =
      !cameraGranted &&
        cameraRequestedOnce &&
        !ActivityCompat.shouldShowRequestPermissionRationale(
          activity,
          Manifest.permission.CAMERA,
        )
    val notifPermDenied =
      showNotif &&
        !notifGranted &&
        notifRequestedOnce &&
        !ActivityCompat.shouldShowRequestPermissionRationale(
          activity,
          Manifest.permission.POST_NOTIFICATIONS,
        )

    return PermissionStatusState(
      microphoneGranted = micGranted,
      cameraGranted = cameraGranted,
      notificationsGranted = notifGranted,
      showNotificationsCard = showNotif,
      accessibilityEnabled = isAccessibilityServiceEnabled(context),
      microphonePermanentlyDenied = micPermDenied,
      cameraPermanentlyDenied = cameraPermDenied,
      notificationsPermanentlyDenied = notifPermDenied,
    )
  }

  private fun isAccessibilityServiceEnabled(context: Context): Boolean {
    if (MayaAccessibilityService.instance != null) return true
    val expectedComponent = ComponentName(context, MayaAccessibilityService::class.java)
    val enabledServices =
      Settings.Secure.getString(
        context.contentResolver,
        Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES,
      ) ?: return false

    val splitter = TextUtils.SimpleStringSplitter(':')
    splitter.setString(enabledServices)
    while (splitter.hasNext()) {
      val componentNameString = splitter.next()
      val enabledComponent = ComponentName.unflattenFromString(componentNameString)
      if (enabledComponent == expectedComponent) {
        return true
      }
    }
    return false
  }
}
