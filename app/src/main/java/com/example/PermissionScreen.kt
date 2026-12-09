package com.example

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccessibilityNew
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.outlined.RadioButtonUnchecked
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.ui.theme.BackgroundBottom
import com.example.ui.theme.BackgroundTop
import com.example.ui.theme.GlassBorderSubtle
import com.example.ui.theme.GlassCardFill
import com.example.ui.theme.NeonBlue
import com.example.ui.theme.NeonPurple
import com.example.ui.theme.StatusSuccess
import com.example.ui.theme.StatusWarning
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary

data class PermissionStatusState(
  val microphoneGranted: Boolean,
  val cameraGranted: Boolean,
  val notificationsGranted: Boolean,
  val showNotificationsCard: Boolean,
  val accessibilityEnabled: Boolean,
  val microphonePermanentlyDenied: Boolean,
  val cameraPermanentlyDenied: Boolean,
  val notificationsPermanentlyDenied: Boolean,
) {
  val requiredPermissionsGranted: Boolean
    get() = microphoneGranted && cameraGranted
}

@Composable
fun PermissionScreen(
  statusState: PermissionStatusState,
  onRequestMicrophone: () -> Unit,
  onRequestCamera: () -> Unit,
  onRequestNotifications: () -> Unit,
  onOpenAppSettings: () -> Unit,
  onOpenAccessibilitySettings: () -> Unit,
  onContinueToChat: () -> Unit,
) {
  var showAccessibilityGuideDialog by remember { mutableStateOf(false) }

  Box(
    modifier =
      Modifier.fillMaxSize()
        .background(Brush.verticalGradient(listOf(BackgroundTop, BackgroundBottom)))
        .windowInsetsPadding(WindowInsets.safeDrawing)
  ) {
    Column(
      modifier =
        Modifier.fillMaxSize()
          .widthIn(max = 600.dp)
          .align(Alignment.Center)
          .verticalScroll(rememberScrollState())
          .padding(horizontal = 20.dp, vertical = 24.dp),
      verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
      Text(
        text = "Permissions",
        style = MaterialTheme.typography.headlineMedium,
        color = TextPrimary,
      )
      Text(
        text = "Maya को आपकी आवाज़ सुनने, डिवाइस टूल चलाने और ऐप्स ऑटोमेट करने के लिए नीचे दी गई अनुमतियों की आवश्यकता है।",
        style = MaterialTheme.typography.bodyMedium,
        color = TextSecondary,
      )

      Spacer(modifier = Modifier.height(4.dp))

      PermissionCard(
        icon = Icons.Filled.Mic,
        title = "Microphone",
        reason = "Maya needs this to hear your voice commands.",
        granted = statusState.microphoneGranted,
        permanentlyDenied = statusState.microphonePermanentlyDenied,
        buttonTestTag = "allow_microphone_button",
        settingsTestTag = "settings_microphone_button",
        onAllowClick = onRequestMicrophone,
        onOpenSettingsClick = onOpenAppSettings,
      )

      PermissionCard(
        icon = Icons.Filled.CameraAlt,
        title = "Camera",
        reason = "Maya needs this to take photos and turn on the flashlight.",
        granted = statusState.cameraGranted,
        permanentlyDenied = statusState.cameraPermanentlyDenied,
        buttonTestTag = "allow_camera_button",
        settingsTestTag = "settings_camera_button",
        onAllowClick = onRequestCamera,
        onOpenSettingsClick = onOpenAppSettings,
      )

      if (statusState.showNotificationsCard) {
        PermissionCard(
          icon = Icons.Filled.Notifications,
          title = "Notifications",
          reason = "Maya uses this to show task progress.",
          granted = statusState.notificationsGranted,
          permanentlyDenied = statusState.notificationsPermanentlyDenied,
          buttonTestTag = "allow_notifications_button",
          settingsTestTag = "settings_notifications_button",
          onAllowClick = onRequestNotifications,
          onOpenSettingsClick = onOpenAppSettings,
        )
      }

      PermissionCard(
        icon = Icons.Filled.AccessibilityNew,
        title = "Accessibility Service",
        reason = "Maya needs this to open apps and tap buttons for you.",
        granted = statusState.accessibilityEnabled,
        permanentlyDenied = false,
        buttonTestTag = "allow_accessibility_button",
        settingsTestTag = "settings_accessibility_button",
        onAllowClick = { showAccessibilityGuideDialog = true },
        onOpenSettingsClick = { showAccessibilityGuideDialog = true },
      )

      Spacer(modifier = Modifier.height(8.dp))

      Button(
        onClick = onContinueToChat,
        enabled = statusState.requiredPermissionsGranted,
        modifier =
          Modifier.fillMaxWidth()
            .height(52.dp)
            .testTag("continue_to_chat_button"),
        shape = RoundedCornerShape(16.dp),
        colors =
          ButtonDefaults.buttonColors(
            containerColor = NeonPurple,
            contentColor = TextPrimary,
            disabledContainerColor = GlassCardFill,
            disabledContentColor = TextSecondary,
          ),
      ) {
        Text(
          text =
            if (statusState.requiredPermissionsGranted) {
              if (statusState.accessibilityEnabled) "Maya के साथ शुरू करें" else "आगे बढ़ें (Accessibility बाद में)"
            } else {
              "आगे बढ़ने के लिए Microphone और Camera की अनुमति दें"
            },
          style = MaterialTheme.typography.labelLarge,
        )
      }
    }
  }

  if (showAccessibilityGuideDialog) {
    AccessibilitySetupDialog(
      onDismiss = { showAccessibilityGuideDialog = false },
      onOpenSettings = {
        showAccessibilityGuideDialog = false
        onOpenAccessibilitySettings()
      },
    )
  }
}

@Composable
private fun PermissionCard(
  icon: ImageVector,
  title: String,
  reason: String,
  granted: Boolean,
  permanentlyDenied: Boolean,
  buttonTestTag: String,
  settingsTestTag: String,
  onAllowClick: () -> Unit,
  onOpenSettingsClick: () -> Unit,
) {
  Surface(
    modifier = Modifier.fillMaxWidth(),
    shape = RoundedCornerShape(20.dp),
    color = GlassCardFill,
    border =
      BorderStroke(
        width = 1.dp,
        brush =
          if (granted) {
            Brush.linearGradient(listOf(StatusSuccess, StatusSuccess.copy(alpha = 0.5f)))
          } else {
            Brush.linearGradient(listOf(GlassBorderSubtle, NeonBlue.copy(alpha = 0.4f)))
          },
      ),
  ) {
    Column(
      modifier = Modifier.padding(16.dp),
      verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
      Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
      ) {
        Box(
          modifier =
            Modifier.size(44.dp)
              .background(
                brush = Brush.linearGradient(listOf(NeonPurple.copy(alpha = 0.35f), NeonBlue.copy(alpha = 0.35f))),
                shape = CircleShape,
              ),
          contentAlignment = Alignment.Center,
        ) {
          Icon(
            imageVector = icon,
            contentDescription = title,
            tint = TextPrimary,
            modifier = Modifier.size(22.dp),
          )
        }

        Spacer(modifier = Modifier.width(12.dp))

        Column(modifier = Modifier.weight(1f)) {
          Text(
            text = title,
            style = MaterialTheme.typography.titleMedium,
            color = TextPrimary,
          )
          Spacer(modifier = Modifier.height(2.dp))
          Text(
            text = reason,
            style = MaterialTheme.typography.bodyMedium,
            color = TextSecondary,
          )
        }

        Spacer(modifier = Modifier.width(8.dp))

        Icon(
          imageVector =
            if (granted) Icons.Filled.CheckCircle else Icons.Outlined.RadioButtonUnchecked,
          contentDescription = if (granted) "$title granted" else "$title not granted",
          tint = if (granted) StatusSuccess else StatusWarning,
          modifier = Modifier.size(26.dp),
        )
      }

      if (!granted) {
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.End,
          verticalAlignment = Alignment.CenterVertically,
        ) {
          if (permanentlyDenied) {
            OutlinedButton(
              onClick = onOpenSettingsClick,
              modifier = Modifier.height(48.dp).testTag(settingsTestTag),
              shape = RoundedCornerShape(12.dp),
              border = BorderStroke(1.dp, NeonBlue),
              contentPadding = PaddingValues(horizontal = 16.dp),
            ) {
              Text(
                text = "Open App Settings",
                color = TextPrimary,
                style = MaterialTheme.typography.labelLarge,
              )
            }
          } else {
            Button(
              onClick = onAllowClick,
              modifier = Modifier.height(48.dp).testTag(buttonTestTag),
              shape = RoundedCornerShape(12.dp),
              colors =
                ButtonDefaults.buttonColors(
                  containerColor = NeonBlue,
                  contentColor = Color.White,
                ),
              contentPadding = PaddingValues(horizontal = 20.dp),
            ) {
              Text(
                text = "Allow",
                fontWeight = FontWeight.SemiBold,
              )
            }
          }
        }
      }
    }
  }
}

@Composable
fun AccessibilitySetupDialog(
  onDismiss: () -> Unit,
  onOpenSettings: () -> Unit,
) {
  AlertDialog(
    onDismissRequest = onDismiss,
    containerColor = BackgroundBottom,
    title = {
      Text(
        text = "Maya Automation चालू करें",
        style = MaterialTheme.typography.titleMedium,
        color = TextPrimary,
      )
    },
    text = {
      Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(
          text = "अन्य ऐप्स खोलने और बटन दबाने के लिए Accessibility अनुमति आवश्यक है।",
          style = MaterialTheme.typography.bodyMedium,
          color = TextSecondary,
        )
        Text(
          text =
            "अगली स्क्रीन पर ये कदम अपनाएं:\n" +
              "1. Settings > Accessibility खोलें\n" +
              "2. 'Installed apps' या सूची में 'Maya Automation' चुनें\n" +
              "3. स्विच को ON करें और Allow दबाएं",
          style = MaterialTheme.typography.bodyLarge,
          color = TextPrimary,
        )
      }
    },
    confirmButton = {
      Button(
        onClick = onOpenSettings,
        modifier = Modifier.testTag("accessibility_dialog_open_settings"),
        colors = ButtonDefaults.buttonColors(containerColor = NeonPurple),
      ) {
        Text("Settings खोलें", color = TextPrimary)
      }
    },
    dismissButton = {
      TextButton(
        onClick = onDismiss,
        modifier = Modifier.testTag("accessibility_dialog_cancel"),
      ) {
        Text("बाद में", color = TextSecondary)
      }
    },
  )
}
