package com.spaceegg.sliderswitch

import android.content.Context
import android.content.Intent
import android.hardware.camera2.CameraCharacteristics
import android.hardware.camera2.CameraManager
import android.os.Handler
import android.os.Looper
import android.provider.Settings
import com.highcapable.yukihookapi.annotation.xposed.InjectYukiHookWithXposed
import com.highcapable.yukihookapi.hook.factory.configs
import com.highcapable.yukihookapi.hook.factory.encase
import com.highcapable.yukihookapi.hook.factory.method
import com.highcapable.yukihookapi.hook.log.YLog
import com.highcapable.yukihookapi.hook.type.android.IntentClass
import com.highcapable.yukihookapi.hook.xposed.proxy.IYukiHookXposedInit

@InjectYukiHookWithXposed
object HookEntry : IYukiHookXposedInit {

    private val mainHandler by lazy { Handler(Looper.getMainLooper()) }
    private var lastPos = -1
    private var morseGeneration = 0

    override fun onInit() = configs {
        debugTag = "AlertSliderTorch"
        isDebug = true
    }

    override fun onHook() = encase {
        loadSystem {
            "android.app.ContextImpl".toClass().method {
                name = "sendBroadcast"
                param(IntentClass)
            }.hook {
                before {
                    val intent = args(0).cast<Intent>() ?: return@before
                    val fromKeyHandler = Thread.currentThread().stackTrace.any {
                        it.className == "org.lineageos.settings.device.KeyHandler"
                    }
                    if (!fromKeyHandler) return@before

                    val pos = intent.getIntExtra("position", -1)
                    if (pos == -1 || pos == lastPos) return@before
                    lastPos = pos

                    val context = instance as? Context ?: return@before
                    YLog.info("Alert Slider position -> $pos")

                    when (pos) {
                        0, 1 -> { // Top: Steady ON
                            stopMorse()
                            setRearTorch(context, true)
                        }
                        2 -> { // Middle: OFF
                            stopMorse()
                            setRearTorch(context, false)
                        }
                        3 -> { // Bottom: Custom Morse Message Loop
                            val msg = runCatching {
                                Settings.Global.getString(context.contentResolver, "alert_slider_morse_msg")
                            }.getOrNull()?.takeIf { it.isNotBlank() } ?: "SOS"
                            YLog.info("Alert Slider flashing Morse -> $msg")
                            startMorse(context, msg)
                        }
                    }
                }
            }
        }
    }

    private fun startMorse(context: Context, message: String) {
        val gen = ++morseGeneration
        mainHandler.removeCallbacksAndMessages(null)
        val pattern = MorseCodec.buildTimings(message)

        fun runStep(index: Int) {
            if (gen != morseGeneration) return
            val (on, delayMs) = pattern[index]
            setRearTorch(context, on)
            val nextIndex = (index + 1) % pattern.size
            mainHandler.postDelayed({ runStep(nextIndex) }, delayMs)
        }

        runStep(0)
    }

    private fun stopMorse() {
        morseGeneration++
        mainHandler.removeCallbacksAndMessages(null)
    }

    private fun setRearTorch(context: Context, enabled: Boolean) {
        runCatching {
            val camManager = context.getSystemService(Context.CAMERA_SERVICE) as CameraManager
            val rearId = camManager.cameraIdList.firstOrNull { id ->
                val chars = camManager.getCameraCharacteristics(id)
                chars.get(CameraCharacteristics.LENS_FACING) == CameraCharacteristics.LENS_FACING_BACK &&
                    chars.get(CameraCharacteristics.FLASH_INFO_AVAILABLE) == true
            } ?: return
            camManager.setTorchMode(rearId, enabled)
        }
    }
}
