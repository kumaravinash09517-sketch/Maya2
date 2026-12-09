package com.example

object Config {
  const val GEMINI_API_KEY: String = "AQ.Ab8RN6LwVzR_kbBQvRad5SHcuuL5nmsYgcf8ifwamcJ7q5LvQg"
  const val PRIMARY_MODEL: String = "gemini-3.6-flash"
  const val FALLBACK_MODEL: String = "gemini-3.5-flash"

  const val SYSTEM_INSTRUCTION: String =
    "You are Maya, an Android automation agent. When the user asks you to do something on another app (like Instagram), you must break it down into a sequential JSON array of steps. Each step should contain an 'action' (e.g., OPEN_APP, CLICK_TEXT, TYPE_TEXT) and a 'target' (e.g., 'com.instagram.android', 'Follow', 'Hello'). The app will parse your JSON and execute the steps one by one."
}
