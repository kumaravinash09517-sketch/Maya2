package com.example

import android.app.Application
import android.content.Intent
import android.os.Bundle
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import java.util.Locale
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

enum class MayaStatus(val labelHi: String) {
  READY("Maya तैयार है"),
  LISTENING("सुन रहा हूँ..."),
  THINKING("सोच रहा हूँ..."),
}

enum class StepStatus {
  PENDING,
  RUNNING,
  DONE,
  FAILED,
}

data class ChatMessage(
  val id: Long,
  val text: String,
  val isUser: Boolean,
  val isError: Boolean = false,
)

data class TaskStep(
  val id: Int,
  val action: String,
  val target: String,
  val status: StepStatus = StepStatus.PENDING,
  val errorReason: String? = null,
)

class MayaViewModel(application: Application) : AndroidViewModel(application) {

  private val geminiHelper = GeminiHelper()
  private var messageIdCounter = 0L

  private val _messages =
    MutableStateFlow(
      listOf(
        ChatMessage(
          id = nextMessageId(),
          text = "नमस्ते! मैं Maya हूँ। आप हिंदी या English में बोलकर या लिखकर मुझसे काम करवा सकते हैं।",
          isUser = false,
        )
      )
    )
  val messages: StateFlow<List<ChatMessage>> = _messages.asStateFlow()

  private val _steps = MutableStateFlow<List<TaskStep>>(emptyList())
  val steps: StateFlow<List<TaskStep>> = _steps.asStateFlow()

  private val _mayaStatus = MutableStateFlow(MayaStatus.READY)
  val mayaStatus: StateFlow<MayaStatus> = _mayaStatus.asStateFlow()

  private val _isRunningPlan = MutableStateFlow(false)
  val isRunningPlan: StateFlow<Boolean> = _isRunningPlan.asStateFlow()

  private val _waitingForNextStep = MutableStateFlow(false)
  val waitingForNextStep: StateFlow<Boolean> = _waitingForNextStep.asStateFlow()

  private val _isAutoMode = MutableStateFlow(false)
  val isAutoMode: StateFlow<Boolean> = _isAutoMode.asStateFlow()

  private val _isListening = MutableStateFlow(false)
  val isListening: StateFlow<Boolean> = _isListening.asStateFlow()

  private val _isSpeaking = MutableStateFlow(false)
  val isSpeaking: StateFlow<Boolean> = _isSpeaking.asStateFlow()

  private val _voiceLanguageTag = MutableStateFlow("hi-IN")
  val voiceLanguageTag: StateFlow<String> = _voiceLanguageTag.asStateFlow()

  private val _showDndPolicyDialog = MutableStateFlow(false)
  val showDndPolicyDialog: StateFlow<Boolean> = _showDndPolicyDialog.asStateFlow()

  private var executionJob: Job? = null
  private var nextStepDeferred: CompletableDeferred<Unit>? = null

  private var speechRecognizer: SpeechRecognizer? = null
  private var textToSpeech: TextToSpeech? = null
  private var ttsReady = false

  init {
    initTextToSpeech()
  }

  private fun nextMessageId(): Long {
    messageIdCounter += 1L
    return messageIdCounter
  }

  private fun initTextToSpeech() {
    val context = getApplication<Application>()
    textToSpeech =
      TextToSpeech(context) { status ->
        if (status == TextToSpeech.SUCCESS) {
          val tts = textToSpeech ?: return@TextToSpeech
          val hindiResult = tts.setLanguage(Locale.forLanguageTag("hi-IN"))
          if (
            hindiResult == TextToSpeech.LANG_MISSING_DATA ||
              hindiResult == TextToSpeech.LANG_NOT_SUPPORTED
          ) {
            tts.setLanguage(Locale.US)
          }
          tts.setOnUtteranceProgressListener(
            object : UtteranceProgressListener() {
              override fun onStart(utteranceId: String?) {
                _isSpeaking.value = true
              }

              override fun onDone(utteranceId: String?) {
                _isSpeaking.value = false
              }

              @Deprecated("Deprecated in Java")
              override fun onError(utteranceId: String?) {
                _isSpeaking.value = false
              }
            }
          )
          ttsReady = true
        }
      }
  }

  fun toggleVoiceLanguage() {
    _voiceLanguageTag.value = if (_voiceLanguageTag.value == "hi-IN") "en-US" else "hi-IN"
  }

  fun sendUserMessage(rawInput: String) {
    val input = rawInput.trim()
    if (input.isEmpty() || _mayaStatus.value == MayaStatus.THINKING) return

    appendMessage(text = input, isUser = true)
    _mayaStatus.value = MayaStatus.THINKING

    viewModelScope.launch {
      val result = geminiHelper.sendMessage(input)
      result.fold(
        onSuccess = { aiResponse ->
          appendMessage(text = aiResponse.reply, isUser = false)
          if (aiResponse.steps.isNotEmpty()) {
            stopPlan(silent = true)
            _steps.value =
              aiResponse.steps.mapIndexed { index, step ->
                TaskStep(
                  id = index + 1,
                  action = step.action,
                  target = step.target,
                  status = StepStatus.PENDING,
                )
              }
          }
        },
        onFailure = { error ->
          appendMessage(
            text = "माफ़ कीजिए, Gemini से कनेक्ट नहीं हो पाया: ${error.localizedMessage ?: "अज्ञात त्रुटि"}",
            isUser = false,
            isError = true,
          )
        },
      )
      _mayaStatus.value = MayaStatus.READY
    }
  }

  fun startOrStopVoiceRecognition() {
    if (_isListening.value) {
      stopVoiceRecognition()
      return
    }

    val context = getApplication<Application>()
    if (!SpeechRecognizer.isRecognitionAvailable(context)) {
      appendMessage(
        text = "इस डिवाइस पर स्पीच रिकॉग्निशन सेवा उपलब्ध नहीं है। कृपया Google ऐप या वॉइस इनपुट जांचें।",
        isUser = false,
        isError = true,
      )
      return
    }

    viewModelScope.launch(Dispatchers.Main) {
      try {
        speechRecognizer?.destroy()
        val recognizer = SpeechRecognizer.createSpeechRecognizer(context)
        speechRecognizer = recognizer

        recognizer.setRecognitionListener(
          object : RecognitionListener {
            override fun onReadyForSpeech(params: Bundle?) {
              _isListening.value = true
              _mayaStatus.value = MayaStatus.LISTENING
            }

            override fun onBeginningOfSpeech() {
              _isListening.value = true
              _mayaStatus.value = MayaStatus.LISTENING
            }

            override fun onRmsChanged(rmsdB: Float) {}

            override fun onBufferReceived(buffer: ByteArray?) {}

            override fun onEndOfSpeech() {
              _isListening.value = false
              if (_mayaStatus.value == MayaStatus.LISTENING) {
                _mayaStatus.value = MayaStatus.READY
              }
            }

            override fun onError(error: Int) {
              _isListening.value = false
              _mayaStatus.value = MayaStatus.READY
              val errorMessage =
                when (error) {
                  SpeechRecognizer.ERROR_AUDIO -> "माइक्रोफ़ोन ऑडियो रिकॉर्ड करने में समस्या हुई।"
                  SpeechRecognizer.ERROR_INSUFFICIENT_PERMISSIONS ->
                    "माइक्रोफ़ोन की अनुमति नहीं मिली है।"
                  SpeechRecognizer.ERROR_NETWORK,
                  SpeechRecognizer.ERROR_NETWORK_TIMEOUT ->
                    "वॉइस पहचान के लिए इंटरनेट कनेक्शन की आवश्यकता है।"
                  SpeechRecognizer.ERROR_NO_MATCH,
                  SpeechRecognizer.ERROR_SPEECH_TIMEOUT ->
                    "आवाज़ साफ़ नहीं सुनाई दी। कृपया फिर से बोलें।"
                  else -> "वॉइस इनपुट विफल रहा (त्रुटि कोड: $error)।"
                }
              appendMessage(text = errorMessage, isUser = false, isError = true)
            }

            override fun onResults(results: Bundle?) {
              _isListening.value = false
              _mayaStatus.value = MayaStatus.READY
              val matches = results?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
              val spokenText = matches?.firstOrNull()?.trim().orEmpty()
              if (spokenText.isNotEmpty()) {
                sendUserMessage(spokenText)
              } else {
                appendMessage(
                  text = "कोई शब्द पहचाना नहीं जा सका। कृपया फिर प्रयास करें।",
                  isUser = false,
                  isError = true,
                )
              }
            }

            override fun onPartialResults(partialResults: Bundle?) {}

            override fun onEvent(eventType: Int, params: Bundle?) {}
          }
        )

        val selectedLang = _voiceLanguageTag.value
        val intent =
          Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
            putExtra(
              RecognizerIntent.EXTRA_LANGUAGE_MODEL,
              RecognizerIntent.LANGUAGE_MODEL_FREE_FORM,
            )
            putExtra(RecognizerIntent.EXTRA_LANGUAGE, selectedLang)
            putExtra(RecognizerIntent.EXTRA_LANGUAGE_PREFERENCE, selectedLang)
            putStringArrayListExtra(
              RecognizerIntent.EXTRA_SUPPORTED_LANGUAGES,
              arrayListOf("hi-IN", "en-US"),
            )
            putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 1)
          }

        _isListening.value = true
        _mayaStatus.value = MayaStatus.LISTENING
        recognizer.startListening(intent)
      } catch (e: Exception) {
        _isListening.value = false
        _mayaStatus.value = MayaStatus.READY
        appendMessage(
          text = "वॉइस रिकॉग्निशन शुरू नहीं हो सका: ${e.localizedMessage ?: "अज्ञात त्रुटि"}",
          isUser = false,
          isError = true,
        )
      }
    }
  }

  private fun stopVoiceRecognition() {
    viewModelScope.launch(Dispatchers.Main) {
      try {
        speechRecognizer?.stopListening()
      } catch (_: Exception) {
        // Ignore stop errors
      }
      _isListening.value = false
      if (_mayaStatus.value == MayaStatus.LISTENING) {
        _mayaStatus.value = MayaStatus.READY
      }
    }
  }

  fun speakLastReply() {
    val lastAiMessage = _messages.value.lastOrNull { !it.isUser }?.text ?: return
    val tts = textToSpeech ?: return
    if (!ttsReady) return

    if (_isSpeaking.value) {
      tts.stop()
      _isSpeaking.value = false
      return
    }

    val isMostlyEnglish = lastAiMessage.count { it in '\u0900'..'\u097F' } == 0
    val targetLocale =
      if (isMostlyEnglish) {
        Locale.US
      } else {
        Locale.forLanguageTag("hi-IN")
      }
    val langStatus = tts.setLanguage(targetLocale)
    if (
      langStatus == TextToSpeech.LANG_MISSING_DATA ||
        langStatus == TextToSpeech.LANG_NOT_SUPPORTED
    ) {
      tts.setLanguage(Locale.US)
    }

    tts.speak(lastAiMessage, TextToSpeech.QUEUE_FLUSH, null, "maya_reply_${System.currentTimeMillis()}")
  }

  fun setAutoMode(enabled: Boolean) {
    _isAutoMode.value = enabled
  }

  fun startPlan() {
    val currentSteps = _steps.value
    if (currentSteps.isEmpty() || _isRunningPlan.value) return

    executionJob?.cancel()
    _steps.update { list ->
      list.map { it.copy(status = StepStatus.PENDING, errorReason = null) }
    }
    _isRunningPlan.value = true
    _waitingForNextStep.value = false

    executionJob =
      viewModelScope.launch {
        val total = _steps.value.size
        for (index in 0 until total) {
          if (index > 0) {
            if (_isAutoMode.value) {
              delay(3_000L)
            } else {
              val deferred = CompletableDeferred<Unit>()
              nextStepDeferred = deferred
              _waitingForNextStep.value = true
              deferred.await()
              nextStepDeferred = null
              _waitingForNextStep.value = false
            }
          }

          val step = _steps.value.getOrNull(index) ?: break
          updateStepStatus(index, StepStatus.RUNNING)

          val failureReason = executeStep(step)
          if (failureReason != null) {
            updateStepStatus(index, StepStatus.FAILED, failureReason)
            _isRunningPlan.value = false
            _waitingForNextStep.value = false
            appendMessage(
              text = "Step ${step.id}: ${step.action} विफल रहा। कारण: $failureReason",
              isUser = false,
              isError = true,
            )
            return@launch
          }

          updateStepStatus(index, StepStatus.DONE)
        }

        _isRunningPlan.value = false
        _waitingForNextStep.value = false
        appendMessage(text = "सभी कार्य सफलतापूर्वक पूरे हो गए!", isUser = false)
      }
  }

  fun nextStep() {
    nextStepDeferred?.complete(Unit)
  }

  fun stopPlan(silent: Boolean = false) {
    executionJob?.cancel()
    executionJob = null
    nextStepDeferred?.cancel()
    nextStepDeferred = null
    _isRunningPlan.value = false
    _waitingForNextStep.value = false
    _steps.update { list ->
      list.map { step ->
        if (step.status == StepStatus.RUNNING) {
          step.copy(status = StepStatus.PENDING)
        } else {
          step
        }
      }
    }
    if (!silent) {
      appendMessage(text = "कार्य योजना रोक दी गई है।", isUser = false)
    }
  }

  fun dismissDndPolicyDialog() {
    _showDndPolicyDialog.value = false
  }

  private suspend fun executeStep(step: TaskStep): String? {
    val context = getApplication<Application>()
    return when (step.action.uppercase()) {
      "OPEN_APP" -> {
        val service = MayaAccessibilityService.instance
          ?: return "Maya Automation Accessibility Service चालू नहीं है। कृपया Settings > Accessibility > Maya Automation में जाकर इसे चालू करें।"
        if (step.target.isBlank()) return "ऐप पैकेज नाम खाली है।"
        val ok = service.openApp(step.target)
        if (ok) null else "ऐप '${step.target}' खुल नहीं सका या समय समाप्त हो गया।"
      }

      "CLICK_TEXT" -> {
        val service = MayaAccessibilityService.instance
          ?: return "Maya Automation Accessibility Service चालू नहीं है। कृपया इसे Settings में जाकर चालू करें।"
        if (step.target.isBlank()) return "क्लिक करने के लिए टेक्स्ट खाली है।"
        val ok = service.performClickByText(step.target)
        if (ok) null else "स्क्रीन पर '${step.target}' बटन या टेक्स्ट नहीं मिला।"
      }

      "TYPE_TEXT" -> {
        val service = MayaAccessibilityService.instance
          ?: return "Maya Automation Accessibility Service चालू नहीं है। कृपया इसे Settings में जाकर चालू करें।"
        val ok = service.typeTextInFocusedField(step.target)
        if (ok) null else "कोई सक्रिय इनपुट फ़ील्ड नहीं मिला जहाँ टेक्स्ट टाइप किया जा सके।"
      }

      "WAIT" -> {
        val millis = parseDelayMillis(step.target)
          ?: return "अमान्य प्रतीक्षा समय: '${step.target}'।"
        delay(millis)
        null
      }

      "TOGGLE_TORCH" -> {
        val isOn = parseTorchTarget(step.target)
        val ok = toggleTorch(context, isOn)
        if (ok) null else "फ़्लैशलाइट चालू/बंद नहीं हो सकी (कैमरा फ़्लैश उपलब्ध नहीं या व्यस्त है)।"
      }

      "SET_VOLUME" -> {
        val level = parseVolumeLevel(step.target)
          ?: return "अमान्य वॉल्यूम स्तर: '${step.target}' (0 से 100 के बीच होना चाहिए)।"
        val ok = adjustVolume(context, level)
        if (ok) {
          null
        } else {
          if (lastVolumeSecurityException) {
            _showDndPolicyDialog.value = true
            "Do Not Disturb नीति अनुमति के बिना वॉल्यूम नहीं बदला जा सका।"
          } else {
            "वॉइस/मीडिया वॉल्यूम बदला नहीं जा सका।"
          }
        }
      }

      "TAKE_PHOTO" -> {
        val ok = takePhoto(context)
        if (ok) null else "कैमरा ऐप खोलने में समस्या हुई।"
      }

      else -> "अज्ञात एक्शन '${step.action}'।"
    }
  }

  private fun parseDelayMillis(target: String): Long? {
    val clean = target.trim().lowercase()
    val numeric = clean.removeSuffix("ms").removeSuffix("s").trim().toLongOrNull() ?: return null
    val millis =
      if (clean.endsWith("s") && !clean.endsWith("ms")) {
        numeric * 1000L
      } else {
        numeric
      }
    return millis.coerceIn(0L, 60_000L)
  }

  private fun parseTorchTarget(target: String): Boolean {
    val clean = target.trim().lowercase()
    return clean in setOf("on", "true", "1", "enable", "start", "चालू", "ऑन")
  }

  private fun parseVolumeLevel(target: String): Int? {
    val clean = target.trim().removeSuffix("%").trim()
    return clean.toIntOrNull()?.coerceIn(0, 100)
  }

  private fun updateStepStatus(index: Int, status: StepStatus, errorReason: String? = null) {
    _steps.update { current ->
      current.mapIndexed { i, item ->
        if (i == index) {
          item.copy(status = status, errorReason = errorReason)
        } else {
          item
        }
      }
    }
  }

  private fun appendMessage(text: String, isUser: Boolean, isError: Boolean = false) {
    _messages.update { current ->
      current + ChatMessage(id = nextMessageId(), text = text, isUser = isUser, isError = isError)
    }
  }

  override fun onCleared() {
    executionJob?.cancel()
    nextStepDeferred?.cancel()
    try {
      speechRecognizer?.destroy()
    } catch (_: Exception) {
      // Ignore cleanup errors
    }
    speechRecognizer = null

    try {
      textToSpeech?.stop()
      textToSpeech?.shutdown()
    } catch (_: Exception) {
      // Ignore cleanup errors
    }
    textToSpeech = null
    super.onCleared()
  }
}
