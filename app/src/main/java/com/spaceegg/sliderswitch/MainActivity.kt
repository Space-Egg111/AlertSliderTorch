package com.spaceegg.sliderswitch

import android.app.Activity
import android.content.Context
import android.hardware.camera2.CameraCharacteristics
import android.hardware.camera2.CameraManager
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.provider.Settings
import android.text.Editable
import android.text.TextWatcher
import android.widget.Button
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import android.widget.Toast

class MainActivity : Activity() {

    private val handler = Handler(Looper.getMainLooper())
    private var testGen = 0

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        val pad = (24 * resources.displayMetrics.density).toInt()
        val gap = (12 * resources.displayMetrics.density).toInt()

        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(pad, pad, pad, pad)
        }

        val title = TextView(this).apply {
            text = "Alert Slider Flashlight"
            textSize = 22f
        }

        val guide = TextView(this).apply {
            text = "Top: Steady Torch ON\nMiddle: Torch OFF\nBottom: Custom Morse Code Loop"
            textSize = 14f
            setPadding(0, gap, 0, gap * 2)
        }

        val currentMsg = Settings.Global.getString(contentResolver, "alert_slider_morse_msg")
            ?.takeIf { it.isNotBlank() } ?: "SOS"

        val input = EditText(this).apply {
            hint = "Enter message (e.g. SOS, HELP, HELLO)"
            setText(currentMsg)
            setSingleLine(true)
        }

        val preview = TextView(this).apply {
            text = "Morse: ${MorseCodec.toPreview(currentMsg)}"
            textSize = 16f
            setPadding(0, gap, 0, gap * 2)
        }

        input.addTextChangedListener(object : TextWatcher {
            override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) {}
            override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) {
                preview.text = "Morse: ${MorseCodec.toPreview(s?.toString().orEmpty())}"
            }
            override fun afterTextChanged(s: Editable?) {}
        })

        val saveBtn = Button(this).apply {
            text = "Save Message for Bottom Position"
            setOnClickListener {
                val msg = input.text.toString().trim().ifEmpty { "SOS" }
                input.setText(msg)
                saveGlobalMessage(msg)
            }
        }

        val resetBtn = Button(this).apply {
            text = "Reset to SOS"
            setOnClickListener {
                input.setText("SOS")
                saveGlobalMessage("SOS")
            }
        }

        val testBtn = Button(this).apply {
            text = "Preview Flash Now"
            setOnClickListener {
                val msg = input.text.toString().trim().ifEmpty { "SOS" }
                startPreview(msg)
            }
        }

        val stopBtn = Button(this).apply {
            text = "Stop Preview"
            setOnClickListener {
                stopPreview()
            }
        }

        root.addView(title)
        root.addView(guide)
        root.addView(input)
        root.addView(preview)
        root.addView(saveBtn)
        root.addView(resetBtn)
        root.addView(testBtn)
        root.addView(stopBtn)

        setContentView(ScrollView(this).apply { addView(root) })
    }

    private fun saveGlobalMessage(msg: String) {
        val saved = runCatching {
            Settings.Global.putString(contentResolver, "alert_slider_morse_msg", msg)
        }.getOrDefault(false)

        if (!saved) {
            val safe = msg.replace("\"", "")
            runCatching {
                Runtime.getRuntime().exec(arrayOf("su", "-c", "settings put global alert_slider_morse_msg \"$safe\"")).waitFor()
            }
        }
        Toast.makeText(this, "Saved: $msg", Toast.LENGTH_SHORT).show()
    }

    private fun startPreview(msg: String) {
        val gen = ++testGen
        handler.removeCallbacksAndMessages(null)
        val pattern = MorseCodec.buildTimings(msg)

        fun step(idx: Int) {
            if (gen != testGen) return
            val (on, delayMs) = pattern[idx]
            setTorch(on)
            if (idx + 1 < pattern.size) {
                handler.postDelayed({ step(idx + 1) }, delayMs)
            } else {
                setTorch(false)
            }
        }
        step(0)
    }

    private fun stopPreview() {
        testGen++
        handler.removeCallbacksAndMessages(null)
        setTorch(false)
    }

    private fun setTorch(enabled: Boolean) {
        runCatching {
            val cm = getSystemService(Context.CAMERA_SERVICE) as CameraManager
            val id = cm.cameraIdList.firstOrNull {
                val c = cm.getCameraCharacteristics(it)
                c.get(CameraCharacteristics.LENS_FACING) == CameraCharacteristics.LENS_FACING_BACK &&
                    c.get(CameraCharacteristics.FLASH_INFO_AVAILABLE) == true
            } ?: return
            cm.setTorchMode(id, enabled)
        }
    }

    override fun onDestroy() {
        stopPreview()
        super.onDestroy()
    }
}
