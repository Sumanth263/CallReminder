# CallReminder — Native Android Automatic SMS Reply App

**CallReminder** is a native Android application built with **Kotlin** and **Jetpack Compose (Material 3)**. It allows users to schedule automatic, instant SMS replies to incoming phone callers during designated time windows and recurring weekdays.

---

## 🌟 Key Features

1. **Scheduled Auto-Replies**: Set custom start and end times (e.g., 9:00 AM – 12:00 PM).
2. **Overnight Schedules**: Full support for schedules that cross midnight (e.g., 10:00 PM – 7:00 AM).
3. **Instant Trigger on Incoming Ring**: Fires immediately when an incoming call is detected—regardless of whether you answer, reject, or miss the call.
4. **Recurring Weekdays**: Configurable active days (Monday through Sunday) with quick presets (*Weekdays*, *Everyday*).
5. **Multiple Concurrent Rules**: Create distinct rules for different activities (e.g., *Work Meetings*, *Driving*, *Night Rest*).
6. **Zero Backend / 100% Local**: No cloud telephony APIs (like Twilio). SMS messages are dispatched directly through your device's cellular SIM card.
7. **Jetpack DataStore Storage**: Persistent local storage using Preferences DataStore with Kotlinx Serialization.
8. **Dual SIM Support**: Detects multi-SIM devices and lets users select their preferred SIM card (Default, SIM 1, or SIM 2) globally or per rule.
9. **Private / Unknown Number Filtering**: Safely ignores anonymous, restricted, or hidden caller IDs to prevent failed SMS dispatches.
10. **Broadcast Deduplication**: Built-in 5-second deduplication prevents duplicate SMS dispatches when OEMs fire rapid multiple `EXTRA_STATE_RINGING` broadcasts for a single call.
11. **Activity History Log**: Chronological audit trail showing caller number, timestamp, matching rule, SMS sent, and delivery status.
12. **Light & Dark Theme**: Fully compliant with Material 3 styling and dynamic color support.

---

## 🏗️ Architecture & Technology Stack

- **UI**: Jetpack Compose, Material 3, Navigation, ViewModels with Kotlin Coroutines & `StateFlow`.
- **Telephony & Broadcasts**:
  - `PhoneCallReceiver`: Listens for `android.intent.action.PHONE_STATE` (`TelephonyManager.EXTRA_STATE_RINGING`).
  - `CallMonitorService`: Persistent foreground service (`specialUse` type on Android 14+) to keep monitoring active against OEM battery killers.
  - `SmsManager`: Direct cellular SMS dispatch supporting single and multipart SMS with delivery callbacks.
  - `SubscriptionManager`: Multi-SIM slot detection and subId resolution.
- **Data Persistence**: AndroidX Preferences DataStore + Kotlinx Serialization (`ReminderSchedule`, `CallActivityLog`, `AppSettings`).
- **Target SDK**: Android 14 (API 34), Min SDK: Android 8.0 (API 26).

---

## 📱 Testing on a Physical Android Device

### Prerequisites
1. Enable **Developer Options** on your physical Android phone:
   - Go to **Settings** > **About Phone**.
   - Tap **Build Number** 7 times until you see *"You are now a developer!"*.
2. Enable **USB Debugging**:
   - Go to **Settings** > **System / Additional Settings** > **Developer Options**.
   - Enable **USB Debugging**.
   - *(Optional on Xiaomi/MIUI/HyperOS)*: Enable **USB Debugging (Security settings)** to permit installing apps via ADB.
3. Connect your phone to your computer via USB cable (or connect via Wireless Debugging `adb pair` / `adb connect`).

### 1. Verify Device Connection
In PowerShell:
```powershell
& "C:\Users\Praveen\AppData\Local\Android\Sdk\platform-tools\adb.exe" devices
```
You should see your device listed (e.g., `XXXXXXXX device`).

### 2. Install the Pre-Built APK
Run:
```powershell
& "C:\Users\Praveen\AppData\Local\Android\Sdk\platform-tools\adb.exe" install -r "C:\Users\Praveen\phonecall\app\build\outputs\apk\debug\app-debug.apk"
```

### 3. Grant Required Permissions via ADB (or in App UI)
You can tap **"Grant Required Permissions"** directly on the app's dashboard, or grant them instantly via ADB:
```powershell
$adb = "C:\Users\Praveen\AppData\Local\Android\Sdk\platform-tools\adb.exe"
& $adb shell pm grant com.callreminder.app android.permission.READ_PHONE_STATE
& $adb shell pm grant com.callreminder.app android.permission.READ_CALL_LOG
& $adb shell pm grant com.callreminder.app android.permission.SEND_SMS
& $adb shell pm grant com.callreminder.app android.permission.POST_NOTIFICATIONS
```

### 4. Test the Real Call & Auto-Reply
1. Ensure your physical phone has an active SIM card with SMS balance.
2. Open **CallReminder** on your phone.
3. Ensure the top **"Call Auto-Reply Service"** switch is **ON**.
4. Check that your current time falls within one of the schedules (or tap **"+"** to create a schedule matching your current hour/minute).
5. From another phone (or a friend's phone), call your mobile number.
6. Observe:
   - Within 1–2 seconds of the incoming ring, CallReminder detects the caller ID.
   - The configured SMS is immediately dispatched to the caller.
   - An alert notification is shown on your device: *"Auto-Replied to +1234567890: 'In a meeting...'"*.
   - The event is logged in the **History** tab.

---

## ⚠️ Android Version Restrictions & Google Play SMS Policies

### 1. Android OS Version Restrictions
- **Android 9 (API 28)**: In API 28, Google restricted `TelephonyManager.EXTRA_INCOMING_NUMBER`. Apps can no longer read incoming numbers with just `READ_PHONE_STATE`. CallReminder specifically declares and requests `READ_CALL_LOG` at runtime so incoming caller numbers are reliably received.
- **Android 10 – 12 (API 29–31)**: Background execution was strictly locked down. Static BroadcastReceivers cannot launch UI activities. Telephony callbacks transitioned from `PhoneStateListener` to `TelephonyCallback`.
- **Android 13 (API 33)**: Notification display requires runtime `POST_NOTIFICATIONS`. CallReminder prompts for this to keep you informed of sent replies.
- **Android 14+ (API 34/35)**: Foreground services must declare a specific `foregroundServiceType`. CallReminder declares `specialUse` with an explicit manifest property justifying continuous call monitoring for automated SMS replies.

### 2. Google Play Store SMS & Call Log Policy
- **Play Store Restriction**: Google Play categorizes `SEND_SMS` and `READ_CALL_LOG` as **High-Risk Sensitive Permissions**. Google policy strictly restricts these permissions to apps that serve as the user's **Default SMS Handler** or **Default Phone / Dialer App**. General utility apps that attempt to publish with `SEND_SMS` are typically rejected during Play Store review unless granted an enterprise exemption.
- **Sideloading / Direct APK Distribution**: When distributed directly (via GitHub Releases, F-Droid, or internal sideloading), the native Android operating system directly allows the user to grant runtime permissions, giving you 100% native access without Google Play restrictions.

### 3. OEM Battery Optimization (Crucial for 24/7 reliability)
Device manufacturers (Samsung, Xiaomi/MIUI, OnePlus, Huawei) have custom aggressive task killers. To guarantee CallReminder is never put to sleep:
1. Long press the **CallReminder** app icon > tap **App Info** (ℹ️).
2. Tap **Battery** > Select **"Unrestricted"** (or disable "Battery Saver").
3. On Xiaomi/MIUI/HyperOS, enable **Autostart**.

---

## 🔨 Building the APK from Source

To compile and build the APK manually:

```powershell
$env:JAVA_HOME = "C:\Users\Praveen\jdk17"
cd C:\Users\Praveen\phonecall

# Run unit tests
.\gradlew.bat test

# Build debug APK
.\gradlew.bat assembleDebug
```

The compiled APK will be generated at:
`C:\Users\Praveen\phonecall\app\build\outputs\apk\debug\app-debug.apk`
