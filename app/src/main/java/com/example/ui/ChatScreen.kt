package com.example.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.AccessibilityNew
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Error
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.SkipNext
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material.icons.filled.Sync
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.AccessibilitySetupDialog
import com.example.ChatMessage
import com.example.MayaStatus
import com.example.StepStatus
import com.example.TaskStep
import com.example.ui.theme.AiBubbleFill
import com.example.ui.theme.BackgroundBottom
import com.example.ui.theme.BackgroundTop
import com.example.ui.theme.GlassBorderSubtle
import com.example.ui.theme.GlassCardFill
import com.example.ui.theme.GlassFill
import com.example.ui.theme.ListeningRedEnd
import com.example.ui.theme.ListeningRedStart
import com.example.ui.theme.NeonBlue
import com.example.ui.theme.NeonPurple
import com.example.ui.theme.StatusError
import com.example.ui.theme.StatusRunning
import com.example.ui.theme.StatusSuccess
import com.example.ui.theme.StatusWarning
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import com.example.ui.theme.UserBubbleEnd
import com.example.ui.theme.UserBubbleStart

@Composable
fun ChatScreen(
  messages: List<ChatMessage>,
  steps: List<TaskStep>,
  mayaStatus: MayaStatus,
  isRunningPlan: Boolean,
  waitingForNextStep: Boolean,
  isAutoMode: Boolean,
  isListening: Boolean,
  isSpeaking: Boolean,
  voiceLanguageTag: String,
  isAccessibilityEnabled: Boolean,
  showDndPolicyDialog: Boolean,
  onSendMessage: (String) -> Unit,
  onMicClick: () -> Unit,
  onSpeakLastReply: () -> Unit,
  onToggleVoiceLanguage: () -> Unit,
  onStartPlan: () -> Unit,
  onNextStep: () -> Unit,
  onStopPlan: () -> Unit,
  onAutoModeChange: (Boolean) -> Unit,
  onOpenAccessibilitySettings: () -> Unit,
  onOpenDndPolicySettings: () -> Unit,
  onDismissDndPolicyDialog: () -> Unit,
) {
  var inputText by rememberSaveable { mutableStateOf("") }
  var showAccessibilityGuideDialog by remember { mutableStateOf(false) }
  val listState = rememberLazyListState()

  LaunchedEffect(messages.size) {
    if (messages.isNotEmpty()) {
      listState.animateScrollToItem(messages.lastIndex)
    }
  }

  Box(
    modifier =
      Modifier.fillMaxSize()
        .background(Brush.verticalGradient(listOf(BackgroundTop, BackgroundBottom)))
        .statusBarsPadding()
        .navigationBarsPadding()
        .imePadding()
  ) {
    Column(
      modifier = Modifier.fillMaxSize().widthIn(max = 640.dp).align(Alignment.Center),
    ) {
      if (!isAccessibilityEnabled) {
        AccessibilityWarningBanner(
          onEnableClick = { showAccessibilityGuideDialog = true },
        )
      }

      MayaAvatarHeader(
        status = mayaStatus,
        voiceLanguageTag = voiceLanguageTag,
        onToggleVoiceLanguage = onToggleVoiceLanguage,
      )

      LazyColumn(
        state = listState,
        modifier = Modifier.weight(1f).fillMaxWidth(),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
      ) {
        items(items = messages, key = { it.id }) { message ->
          ChatBubble(message = message)
        }
      }

      AnimatedVisibility(visible = steps.isNotEmpty()) {
        TaskPlanCard(
          steps = steps,
          isRunningPlan = isRunningPlan,
          waitingForNextStep = waitingForNextStep,
          isAutoMode = isAutoMode,
          onStart = onStartPlan,
          onNext = onNextStep,
          onStop = onStopPlan,
          onAutoModeChange = onAutoModeChange,
        )
      }

      ChatInputBar(
        text = inputText,
        onTextChange = { inputText = it },
        isListening = isListening,
        isSpeaking = isSpeaking,
        onSendClick = {
          if (inputText.isNotBlank()) {
            onSendMessage(inputText)
            inputText = ""
          }
        },
        onMicClick = onMicClick,
        onSpeakClick = onSpeakLastReply,
      )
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

  if (showDndPolicyDialog) {
    DndPolicyAccessDialog(
      onDismiss = onDismissDndPolicyDialog,
      onOpenSettings = {
        onDismissDndPolicyDialog()
        onOpenDndPolicySettings()
      },
    )
  }
}

@Composable
private fun AccessibilityWarningBanner(onEnableClick: () -> Unit) {
  Surface(
    modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 6.dp),
    shape = RoundedCornerShape(14.dp),
    color = StatusWarning.copy(alpha = 0.16f),
    border = BorderStroke(1.dp, StatusWarning.copy(alpha = 0.6f)),
  ) {
    Row(
      modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
      verticalAlignment = Alignment.CenterVertically,
    ) {
      Icon(
        imageVector = Icons.Filled.AccessibilityNew,
        contentDescription = "Accessibility required",
        tint = StatusWarning,
        modifier = Modifier.size(20.dp),
      )
      Spacer(modifier = Modifier.width(8.dp))
      Text(
        text = "ऐप ऑटोमेशन के लिए Maya Accessibility चालू करें",
        style = MaterialTheme.typography.labelLarge,
        color = TextPrimary,
        modifier = Modifier.weight(1f),
      )
      TextButton(
        onClick = onEnableClick,
        modifier = Modifier.testTag("banner_enable_accessibility_button"),
      ) {
        Text(
          text = "चालू करें",
          color = StatusWarning,
          fontWeight = FontWeight.Bold,
        )
      }
    }
  }
}

@Composable
private fun MayaAvatarHeader(
  status: MayaStatus,
  voiceLanguageTag: String,
  onToggleVoiceLanguage: () -> Unit,
) {
  val infiniteTransition = rememberInfiniteTransition(label = "maya_glow")
  val glowScale by
    infiniteTransition.animateFloat(
      initialValue = 0.88f,
      targetValue = 1.15f,
      animationSpec =
        infiniteRepeatable(
          animation = tween(durationMillis = 2200, easing = FastOutSlowInEasing),
          repeatMode = RepeatMode.Reverse,
        ),
      label = "glow_scale",
    )
  val glowAlpha by
    infiniteTransition.animateFloat(
      initialValue = 0.45f,
      targetValue = 0.85f,
      animationSpec =
        infiniteRepeatable(
          animation = tween(durationMillis = 2200, easing = FastOutSlowInEasing),
          repeatMode = RepeatMode.Reverse,
        ),
      label = "glow_alpha",
    )

  Column(
    modifier = Modifier.fillMaxWidth().padding(top = 10.dp, bottom = 6.dp),
    horizontalAlignment = Alignment.CenterHorizontally,
  ) {
    Box(
      modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp),
      contentAlignment = Alignment.Center,
    ) {
      OutlinedButton(
        onClick = onToggleVoiceLanguage,
        modifier = Modifier.align(Alignment.TopEnd).testTag("voice_language_toggle"),
        shape = RoundedCornerShape(12.dp),
        border = BorderStroke(1.dp, GlassBorderSubtle),
        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
      ) {
        Text(
          text = if (voiceLanguageTag == "hi-IN") "Voice: HI" else "Voice: EN",
          style = MaterialTheme.typography.labelSmall,
          color = TextPrimary,
        )
      }

      Box(
        modifier = Modifier.size(164.dp),
        contentAlignment = Alignment.Center,
      ) {
        Canvas(
          modifier = Modifier.size((150 * glowScale).dp).blur(26.dp),
        ) {
          drawCircle(
            brush =
              Brush.radialGradient(
                colors =
                  listOf(
                    NeonPurple.copy(alpha = glowAlpha),
                    NeonBlue.copy(alpha = glowAlpha * 0.65f),
                    Color.Transparent,
                  )
              )
          )
        }

        Box(
          modifier =
            Modifier.size(130.dp)
              .clip(RoundedCornerShape(30.dp))
              .background(GlassFill)
              .border(
                width = 1.dp,
                brush = Brush.linearGradient(listOf(NeonPurple, NeonBlue)),
                shape = RoundedCornerShape(30.dp),
              ),
          contentAlignment = Alignment.Center,
        ) {
          Text(
            text = "M",
            style =
              TextStyle(
                fontSize = 56.sp,
                fontWeight = FontWeight.ExtraBold,
                brush = Brush.linearGradient(listOf(NeonPurple, NeonBlue)),
              ),
          )
        }
      }
    }

    Text(
      text = status.labelHi,
      style = MaterialTheme.typography.titleMedium,
      color =
        when (status) {
          MayaStatus.READY -> TextPrimary
          MayaStatus.LISTENING -> ListeningRedStart
          MayaStatus.THINKING -> NeonBlue
        },
      modifier = Modifier.testTag("maya_status_text"),
    )
  }
}

@Composable
private fun ChatBubble(message: ChatMessage) {
  Row(
    modifier = Modifier.fillMaxWidth(),
    horizontalArrangement = if (message.isUser) Arrangement.End else Arrangement.Start,
  ) {
    val bubbleShape =
      if (message.isUser) {
        RoundedCornerShape(topStart = 18.dp, topEnd = 4.dp, bottomStart = 18.dp, bottomEnd = 18.dp)
      } else {
        RoundedCornerShape(topStart = 4.dp, topEnd = 18.dp, bottomStart = 18.dp, bottomEnd = 18.dp)
      }

    val backgroundModifier =
      when {
        message.isUser ->
          Modifier.background(
            brush = Brush.linearGradient(listOf(UserBubbleStart, UserBubbleEnd)),
            shape = bubbleShape,
          )
        message.isError ->
          Modifier.background(
            color = StatusError.copy(alpha = 0.2f),
            shape = bubbleShape,
          )
            .border(1.dp, StatusError.copy(alpha = 0.65f), bubbleShape)
        else ->
          Modifier.background(color = AiBubbleFill, shape = bubbleShape)
            .border(1.dp, GlassBorderSubtle, bubbleShape)
      }

    Box(
      modifier =
        Modifier.widthIn(max = 310.dp)
          .then(backgroundModifier)
          .padding(horizontal = 14.dp, vertical = 10.dp),
    ) {
      Text(
        text = message.text,
        style = MaterialTheme.typography.bodyLarge,
        color = TextPrimary,
      )
    }
  }
}

@Composable
private fun TaskPlanCard(
  steps: List<TaskStep>,
  isRunningPlan: Boolean,
  waitingForNextStep: Boolean,
  isAutoMode: Boolean,
  onStart: () -> Unit,
  onNext: () -> Unit,
  onStop: () -> Unit,
  onAutoModeChange: (Boolean) -> Unit,
) {
  Surface(
    modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 6.dp),
    shape = RoundedCornerShape(20.dp),
    color = GlassCardFill,
    border = BorderStroke(1.dp, Brush.linearGradient(listOf(NeonPurple, NeonBlue))),
  ) {
    Column(
      modifier = Modifier.padding(14.dp),
      verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
      Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
      ) {
        Text(
          text = "Task Plan (${steps.size})",
          style = MaterialTheme.typography.titleMedium,
          color = TextPrimary,
        )

        Row(verticalAlignment = Alignment.CenterVertically) {
          Text(
            text = "Auto (3 सेकंड)",
            style = MaterialTheme.typography.labelLarge,
            color = TextSecondary,
          )
          Spacer(modifier = Modifier.width(8.dp))
          Switch(
            checked = isAutoMode,
            onCheckedChange = onAutoModeChange,
            modifier = Modifier.testTag("auto_mode_switch"),
            colors =
              SwitchDefaults.colors(
                checkedThumbColor = TextPrimary,
                checkedTrackColor = NeonPurple,
                uncheckedThumbColor = TextSecondary,
                uncheckedTrackColor = GlassFill,
              ),
          )
        }
      }

      if (isAutoMode) {
        Row(
          modifier =
            Modifier.fillMaxWidth()
              .background(StatusWarning.copy(alpha = 0.14f), RoundedCornerShape(10.dp))
              .padding(horizontal = 10.dp, vertical = 6.dp),
          verticalAlignment = Alignment.CenterVertically,
        ) {
          Icon(
            imageVector = Icons.Filled.Warning,
            contentDescription = "Auto mode warning",
            tint = StatusWarning,
            modifier = Modifier.size(16.dp),
          )
          Spacer(modifier = Modifier.width(6.dp))
          Text(
            text = "सावधानी: Auto मोड चालू है, प्रत्येक चरण 3 सेकंड बाद अपने आप चलेगा।",
            style = MaterialTheme.typography.labelSmall,
            color = StatusWarning,
          )
        }
      }

      steps.forEach { step ->
        TaskStepRow(step = step)
      }

      Row(
        modifier = Modifier.fillMaxWidth().padding(top = 4.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
      ) {
        if (!isRunningPlan) {
          Button(
            onClick = onStart,
            modifier = Modifier.weight(1f).height(48.dp).testTag("task_start_button"),
            shape = RoundedCornerShape(12.dp),
            colors = ButtonDefaults.buttonColors(containerColor = NeonBlue),
          ) {
            Icon(Icons.Filled.PlayArrow, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(modifier = Modifier.width(6.dp))
            Text("Start")
          }
        } else {
          if (waitingForNextStep || !isAutoMode) {
            Button(
              onClick = onNext,
              enabled = waitingForNextStep,
              modifier = Modifier.weight(1f).height(48.dp).testTag("task_next_button"),
              shape = RoundedCornerShape(12.dp),
              colors = ButtonDefaults.buttonColors(containerColor = NeonPurple),
            ) {
              Icon(Icons.Filled.SkipNext, contentDescription = null, modifier = Modifier.size(18.dp))
              Spacer(modifier = Modifier.width(6.dp))
              Text("Next")
            }
          }

          Button(
            onClick = onStop,
            modifier = Modifier.weight(1f).height(48.dp).testTag("task_stop_button"),
            shape = RoundedCornerShape(12.dp),
            colors = ButtonDefaults.buttonColors(containerColor = StatusError),
          ) {
            Icon(Icons.Filled.Stop, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(modifier = Modifier.width(6.dp))
            Text("Stop")
          }
        }
      }
    }
  }
}

@Composable
private fun TaskStepRow(step: TaskStep) {
  val (icon, tint) =
    when (step.status) {
      StepStatus.PENDING -> Icons.Filled.Schedule to TextSecondary
      StepStatus.RUNNING -> Icons.Filled.Sync to StatusRunning
      StepStatus.DONE -> Icons.Filled.CheckCircle to StatusSuccess
      StepStatus.FAILED -> Icons.Filled.Error to StatusError
    }

  Row(
    modifier =
      Modifier.fillMaxWidth()
        .background(Color.Black.copy(alpha = 0.22f), RoundedCornerShape(12.dp))
        .padding(horizontal = 10.dp, vertical = 8.dp),
    verticalAlignment = Alignment.CenterVertically,
  ) {
    Icon(
      imageVector = icon,
      contentDescription = step.status.name,
      tint = tint,
      modifier = Modifier.size(20.dp),
    )
    Spacer(modifier = Modifier.width(10.dp))
    Column(modifier = Modifier.weight(1f)) {
      Text(
        text = "Step ${step.id}: ${step.action}",
        style = MaterialTheme.typography.labelLarge,
        color = TextPrimary,
      )
      if (step.target.isNotBlank()) {
        Text(
          text = step.target,
          style = MaterialTheme.typography.labelSmall,
          color = TextSecondary,
        )
      }
      if (!step.errorReason.isNullOrBlank()) {
        Text(
          text = step.errorReason,
          style = MaterialTheme.typography.labelSmall,
          color = StatusError,
        )
      }
    }
  }
}

@Composable
private fun ChatInputBar(
  text: String,
  onTextChange: (String) -> Unit,
  isListening: Boolean,
  isSpeaking: Boolean,
  onSendClick: () -> Unit,
  onMicClick: () -> Unit,
  onSpeakClick: () -> Unit,
) {
  Row(
    modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 10.dp),
    verticalAlignment = Alignment.CenterVertically,
    horizontalArrangement = Arrangement.spacedBy(8.dp),
  ) {
    OutlinedTextField(
      value = text,
      onValueChange = onTextChange,
      placeholder = {
        Text(
          text = "Maya से बात करें...",
          color = TextSecondary,
          style = MaterialTheme.typography.bodyMedium,
        )
      },
      singleLine = true,
      keyboardOptions = KeyboardOptions(imeAction = ImeAction.Send),
      keyboardActions = KeyboardActions(onSend = { onSendClick() }),
      modifier = Modifier.weight(1f).testTag("chat_input_field"),
      shape = RoundedCornerShape(24.dp),
      colors =
        OutlinedTextFieldDefaults.colors(
          focusedContainerColor = GlassCardFill,
          unfocusedContainerColor = GlassFill,
          focusedBorderColor = NeonBlue,
          unfocusedBorderColor = GlassBorderSubtle,
          focusedTextColor = TextPrimary,
          unfocusedTextColor = TextPrimary,
          cursorColor = NeonPurple,
        ),
    )

    IconButton(
      onClick = onSpeakClick,
      modifier =
        Modifier.size(48.dp)
          .background(
            color = if (isSpeaking) NeonBlue.copy(alpha = 0.35f) else GlassCardFill,
            shape = CircleShape,
          )
          .testTag("speak_reply_button"),
    ) {
      Icon(
        imageVector = Icons.AutoMirrored.Filled.VolumeUp,
        contentDescription = "अंतिम उत्तर सुनें",
        tint = if (isSpeaking) NeonBlue else TextPrimary,
      )
    }

    IconButton(
      onClick = onMicClick,
      modifier =
        Modifier.size(54.dp)
          .background(
            brush =
              if (isListening) {
                Brush.linearGradient(listOf(ListeningRedStart, ListeningRedEnd))
              } else {
                Brush.linearGradient(listOf(NeonPurple, NeonBlue))
              },
            shape = CircleShape,
          )
          .testTag("mic_button"),
    ) {
      Icon(
        imageVector = Icons.Filled.Mic,
        contentDescription = if (isListening) "सुनना बंद करें" else "बोलकर निर्देश दें",
        tint = Color.White,
        modifier = Modifier.size(26.dp),
      )
    }

    IconButton(
      onClick = onSendClick,
      modifier =
        Modifier.size(48.dp)
          .background(
            color = if (text.isNotBlank()) NeonPurple else GlassCardFill,
            shape = CircleShape,
          )
          .testTag("send_button"),
    ) {
      Icon(
        imageVector = Icons.AutoMirrored.Filled.Send,
        contentDescription = "संदेश भेजें",
        tint = if (text.isNotBlank()) Color.White else TextSecondary,
      )
    }
  }
}

@Composable
private fun DndPolicyAccessDialog(
  onDismiss: () -> Unit,
  onOpenSettings: () -> Unit,
) {
  AlertDialog(
    onDismissRequest = onDismiss,
    containerColor = BackgroundBottom,
    title = {
      Text(
        text = "Do Not Disturb नीति अनुमति",
        style = MaterialTheme.typography.titleMedium,
        color = TextPrimary,
      )
    },
    text = {
      Text(
        text =
          "इस डिवाइस पर वॉल्यूम बदलने के लिए Do Not Disturb (DND) नीति एक्सेस की आवश्यकता है। कृपया अगली स्क्रीन पर Maya को अनुमति दें।",
        style = MaterialTheme.typography.bodyMedium,
        color = TextSecondary,
      )
    },
    confirmButton = {
      Button(
        onClick = onOpenSettings,
        modifier = Modifier.testTag("dnd_dialog_open_settings"),
        colors = ButtonDefaults.buttonColors(containerColor = NeonPurple),
      ) {
        Text("Settings खोलें", color = TextPrimary)
      }
    },
    dismissButton = {
      TextButton(
        onClick = onDismiss,
        modifier = Modifier.testTag("dnd_dialog_cancel"),
      ) {
        Text("रद्द करें", color = TextSecondary)
      }
    },
  )
}
