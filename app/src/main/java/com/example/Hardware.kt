package com.example

import android.content.Context
import android.content.Intent
import android.hardware.camera2.CameraCharacteristics
import android.hardware.camera2.CameraManager
import android.media.AudioManager
import android.provider.MediaStore
import kotlin.math.roundToInt

@Volatile
var lastVolumeSecurityException: Boolean = false
  private set

fun toggleTorch(context: Context, isOn: Boolean): Boolean {
  return try {
    val cameraManager =
      context.getSystemService(Context.CAMERA_SERVICE) as? CameraManager ?: return false
    val torchCameraId =
      cameraManager.cameraIdList.firstOrNull { id ->
        val characteristics = cameraManager.getCameraCharacteristics(id)
        characteristics.get(CameraCharacteristics.FLASH_INFO_AVAILABLE) == true
      } ?: return false

    cameraManager.setTorchMode(torchCameraId, isOn)
    true
  } catch (_: Exception) {
    false
  }
}

fun adjustVolume(context: Context, level: Int): Boolean {
  lastVolumeSecurityException = false
  return try {
    val audioManager =
      context.getSystemService(Context.AUDIO_SERVICE) as? AudioManager ?: return false
    val clampedPercent = level.coerceIn(0, 100)
    val maxVolume = audioManager.getStreamMaxVolume(AudioManager.STREAM_MUSIC)
    val targetVolume = ((clampedPercent / 100f) * maxVolume).roundToInt().coerceIn(0, maxVolume)
    audioManager.setStreamVolume(
      AudioManager.STREAM_MUSIC,
      targetVolume,
      AudioManager.FLAG_SHOW_UI,
    )
    true
  } catch (_: SecurityException) {
    lastVolumeSecurityException = true
    false
  } catch (_: Exception) {
    false
  }
}

fun takePhoto(context: Context): Boolean {
  return try {
    val intent =
      Intent(MediaStore.ACTION_IMAGE_CAPTURE).apply {
        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
      }
    if (intent.resolveActivity(context.packageManager) != null) {
      context.startActivity(intent)
      true
    } else {
      false
    }
  } catch (_: Exception) {
    false
  }
}
