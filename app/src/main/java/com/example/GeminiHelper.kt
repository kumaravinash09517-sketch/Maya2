package com.example

import com.google.ai.client.generativeai.GenerativeModel
import com.google.ai.client.generativeai.type.Content
import com.google.ai.client.generativeai.type.content
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject

data class AutomationStep(
  val action: String,
  val target: String,
)

data class MayaAiResponse(
  val reply: String,
  val steps: List<AutomationStep>,
)

class GeminiHelper {

  private val conversationHistory = mutableListOf<Content>()
  private val maxTurns = 20

  private fun createModel(modelName: String): GenerativeModel {
    return GenerativeModel(
      modelName = modelName,
      apiKey = Config.GEMINI_API_KEY,
      systemInstruction = content { text(Config.SYSTEM_INSTRUCTION) },
    )
  }

  suspend fun sendMessage(userMessage: String): Result<MayaAiResponse> =
    withContext(Dispatchers.IO) {
      val prompt = buildStructuredPrompt(userMessage)

      val firstAttempt = callModel(Config.PRIMARY_MODEL, prompt)
      val rawText =
        firstAttempt.getOrElse { primaryError ->
          val fallbackAttempt = callModel(Config.FALLBACK_MODEL, prompt)
          fallbackAttempt.getOrElse { fallbackError ->
            val reason =
              fallbackError.localizedMessage
                ?: primaryError.localizedMessage
                ?: "Unknown network or API error"
            return@withContext Result.failure(IllegalStateException(reason))
          }
        }

      recordTurn(userMessage, rawText)
      Result.success(parseResponse(rawText))
    }

  private suspend fun callModel(modelName: String, prompt: String): Result<String> {
    return try {
      val model = createModel(modelName)
      val chat = model.startChat(history = conversationHistory.toList())
      val response = chat.sendMessage(prompt)
      val text = response.text?.trim()
      if (text.isNullOrEmpty()) {
        Result.failure(IllegalStateException("Gemini returned an empty response."))
      } else {
        Result.success(text)
      }
    } catch (e: Exception) {
      Result.failure(e)
    }
  }

  private fun buildStructuredPrompt(userMessage: String): String {
    return """
      User message: "$userMessage"

      Respond with a JSON object only, shaped exactly as:
      {"reply": "<short answer in the user's language>", "steps": [{"action": "...", "target": "..."}]}

      Allowed actions: OPEN_APP, CLICK_TEXT, TYPE_TEXT, WAIT, TOGGLE_TORCH, SET_VOLUME, TAKE_PHOTO.
      If the user is only chatting or asking a question that needs no device/app automation, return an empty "steps" array.
      Do not include any extra text outside the JSON object.
    """
      .trimIndent()
  }

  private fun recordTurn(userMessage: String, modelResponse: String) {
    conversationHistory.add(content(role = "user") { text(userMessage) })
    conversationHistory.add(content(role = "model") { text(modelResponse) })

    val maxItems = maxTurns * 2
    while (conversationHistory.size > maxItems) {
      conversationHistory.removeAt(0)
    }
  }

  private fun parseResponse(rawText: String): MayaAiResponse {
    val cleaned = stripMarkdownCodeFences(rawText)
    return try {
      val json = JSONObject(cleaned)
      val reply = json.optString("reply", "").ifBlank { rawText }
      val stepsArray = json.optJSONArray("steps")
      val parsedSteps = mutableListOf<AutomationStep>()

      if (stepsArray != null) {
        for (i in 0 until stepsArray.length()) {
          val item = stepsArray.optJSONObject(i) ?: continue
          val action = item.optString("action", "").trim().uppercase()
          val target = item.optString("target", "").trim()
          if (action.isNotEmpty()) {
            parsedSteps.add(AutomationStep(action = action, target = target))
          }
        }
      }

      MayaAiResponse(reply = reply, steps = parsedSteps)
    } catch (_: Exception) {
      MayaAiResponse(reply = rawText.trim(), steps = emptyList())
    }
  }

  private fun stripMarkdownCodeFences(text: String): String {
    var trimmed = text.trim()
    if (trimmed.startsWith("```")) {
      val firstNewline = trimmed.indexOf('\n')
      trimmed =
        if (firstNewline != -1) {
          trimmed.substring(firstNewline + 1)
        } else {
          trimmed.removePrefix("```json").removePrefix("```")
        }
    }
    if (trimmed.endsWith("```")) {
      trimmed = trimmed.substring(0, trimmed.length - 3)
    }
    return trimmed.trim()
  }
}
