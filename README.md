# AlertSliderTorch

An Xposed/LSPosed module that repurposes the hardware Alert Slider (via LineageOS `KeyHandler`) to control the rear flashlight — including a looping custom Morse code message.

## Features

| Slider Position | Action |
| :--- | :--- |
| **Top** (`0`, `1`) | Rear flashlight **ON** (steady) |
| **Middle** (`2`) | Rear flashlight **OFF** |
| **Bottom** (`3`) | Loops a custom **Morse code** message (defaults to `SOS`) |

- **Companion App UI**:
  - Enter any message (`A–Z`, `0–9`, spaces) with live Morse code preview.
  - Save the message to `Settings.Global` (`alert_slider_morse_msg`) with automatic root (`su`) fallback if `WRITE_SECURE_SETTINGS` is not granted.
  - Reset to `SOS` with one tap.
  - Preview/stop the Morse flash sequence directly in the app.

## How It Works

1. Hooks `android.app.ContextImpl.sendBroadcast(Intent)` inside the Android System Framework (`android` scope) using [YukiHookAPI](https://github.com/HighCapable/YukiHookAPI).
2. Filters broadcasts originating from `org.lineageos.settings.device.KeyHandler` and reads the `position` integer extra.
3. Controls the rear camera torch via `CameraManager.setTorchMode`.
4. Encodes the configured message in `MorseCodec` with a `180 ms` base unit:
   - Dot (`.`): 1 unit (`180 ms`)
   - Dash (`-`): 3 units (`540 ms`)
   - Gap between symbols: 1 unit
   - Gap between characters: 3 units
   - Gap between words: 7 units
   - Pause before repeating: 10 units

## Requirements

- Android 12+ (`minSdk 31`, `targetSdk 35`)
- A device with a physical Alert Slider running a ROM that dispatches slider changes through `org.lineageos.settings.device.KeyHandler`
- An Xposed framework (e.g., **LSPosed**) with `xposedminversion >= 93`
- Either root access (`su`) or `WRITE_SECURE_SETTINGS` granted via ADB to save custom messages from the app:
  ```bash
  adb shell pm grant com.spaceegg.sliderswitch android.permission.WRITE_SECURE_SETTINGS
  ```

> **Tested on:** OnePlus 13 running LineageOS.

## Installation

1. Download the APK from the [Releases](../../releases) page and install it.
2. Open **LSPosed Manager** and enable **Alert Slider Flashlight**.
3. Ensure the module scope includes **System Framework** (`android`).
4. Reboot the device.
5. *(Optional)* Open **Alert Slider Flashlight** to set a custom Morse message for the bottom slider position.

## Building

Open the project in Android Studio or build with a local Gradle installation (Java 17, Android SDK 35):

```bash
gradle assembleDebug
```

The built APK will be written to `app/build/outputs/apk/debug/app-debug.apk`.
