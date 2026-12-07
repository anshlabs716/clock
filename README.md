<!--suppress CheckImageSize -->
# <img width="24" height="24" alt="image" src="/fastlane/metadata/android/en-US/images/icon.png" /> Clock

**A clean, simple clock based on AOSP Clock.**
Customizable, privacy-first, and open source — alarms, timer, stopwatch, world clock, widgets and Quick Settings tiles.

This is the **Ansh Labs** fork of [BlackyHawky/Clock](https://github.com/BlackyHawky/Clock) (which is itself based on the AOSP DeskClock), published as `com.anshlabs.clock`. The codebase is being migrated from Java to Kotlin while preserving every feature, the existing architecture, and the XML + ViewBinding UI.

# 📑 Table of Contents

- [Download](#-download)
- [Features](#-features)
- [Build](#-build)
- [Common Issues](#-common-issues)
- [Contributing](#-contributing)
- [License](#-license)
- [Screenshots](#-screenshots)
- [Credits](#-credits)

# 📥 Download

[<img src="/images/badge_github.png" alt="Get it on GitHub" height="80">](https://github.com/anshlabs716/Clock/releases)
[<img src="/images/badge_obtainium.png" alt="Get it on Obtainium" height="80">](https://apps.obtainium.imranr.dev/redirect?r=obtainium://add/https://github.com/anshlabs716/Clock/releases)

> [!NOTE]
> **Build variants:**
> - **Release:** stable versions, recommended for everyday use.
> - **Nightly:** experimental builds with the latest changes.
> - **Debug:** developer builds with extra logging (GitHub only).
>
> All variants install side by side without conflict (`com.anshlabs.clock`, `.nightly`, `.debug`), and alongside the upstream app.

# ✨ Features

### • ⏰ **Advanced alarms**

* Set alarms to a specific date
* To dismiss/snooze alarms:
  * Flip or shake your device
  * Use power or volume buttons to snooze/stop
  * Solve math problems
* Swipe to delete, duplicate, or customize alarms
* Custom titles, backgrounds, and ringtones (including random playback)

### • 🎨 **Customization**
  * Light, dark, or system theme
  * AMOLED mode for deep blacks
  * Digital or analog clock styles
  * Customizable interface, screensaver, and widgets
  * Dynamic colors for Android 12+

### • 🌍 **World clock**
  * Display home time when abroad
  * View time in multiple cities worldwide

### • ⏱️ **Timer & stopwatch**
  * Built-in timer and stopwatch
  * Share stopwatch results with contacts

### • ⚙️ **Extra features**
  * Quick settings tiles (Android 7+)
  * Backup & restore (except custom ringtones)
  * Material Design UI
  * Support for [Direct Boot](https://developer.android.com/privacy-and-security/direct-boot)
  * Alarm support on some Snapdragon devices when powered off
  * Reproducible release builds

> [!NOTE]
> Some extra features may not work on certain devices:
> - **Direct Boot support**: see the upstream discussion [here](https://github.com/BlackyHawky/Clock/issues/396).
> - **Power-off alarm on Snapdragon devices**: may fail even if the _"com.qualcomm.qti.poweroffalarm"_ system app is present. See the upstream discussion [here](https://github.com/BlackyHawky/Clock/issues/88).

# 🔨 Build

```
JDK 21, Android SDK Platform 37.0, build-tools 36.0.0
./gradlew :app:assembleRelease
```

Release builds are signed with a local `keystore.jks` / `keystore.properties` (not committed) and are minified with R8.

# 🐞 Common Issues

* Device-specific issues may occur due to limited testing.
* On Android 14+ with HyperOS, the _"Full screen notification"_ permission may be revoked.
* MIUI users may face problems due to aggressive battery optimizations — disable them for Clock before opening an issue.
* For ZTE devices, go to: _Settings_ → _Battery_ → _Apps AI-control_ → _Clock_ → set _Auto-start_, _Secondary Launch_, and _Background running_ to _**"Allowed"**_ so alarms trigger correctly.

# 🤝 Contributing

Issues and pull requests are welcome at [anshlabs716/Clock](https://github.com/anshlabs716/Clock).

# 📜 License

[![License: GPL v3](https://img.shields.io/badge/License-GPLv3-blue.svg)](LICENSE)

Clock is licensed under **GNU General Public License v3.0 (GPLv3)**.
This strong copyleft license requires that any modifications or larger works using Clock must also be distributed under the same license, with complete source code available.

See the [LICENSE](LICENSE) file for full details.

> [!NOTE]
> Since Clock is based on **AOSP Clock**, which is licensed under **Apache License 2.0**, an additional [Apache 2.0](LICENSE-Apache-2.0) license file is provided in this repository.

# 📷 Screenshots

<details>
<summary><b>Click here to see screenshots</b></summary>
<br>
 <img src="/fastlane/metadata/android/en-US/images/phoneScreenshots/01.jpg" alt="Screenshot 01" width="200" />
 <img src="/fastlane/metadata/android/en-US/images/phoneScreenshots/02.jpg" alt="Screenshot 02" width="200" />
 <img src="/fastlane/metadata/android/en-US/images/phoneScreenshots/03.jpg" alt="Screenshot 03" width="200" />
 <img src="/fastlane/metadata/android/en-US/images/phoneScreenshots/04.jpg" alt="Screenshot 04" width="200" />
 <img src="/fastlane/metadata/android/en-US/images/phoneScreenshots/05.jpg" alt="Screenshot 05" width="200" />
 <img src="/fastlane/metadata/android/en-US/images/phoneScreenshots/06.jpg" alt="Screenshot 06" width="200" />
 <img src="/fastlane/metadata/android/en-US/images/phoneScreenshots/07.jpg" alt="Screenshot 07" width="200" />
 <img src="/fastlane/metadata/android/en-US/images/phoneScreenshots/08.jpg" alt="Screenshot 08" width="200" />
 <img src="/fastlane/metadata/android/en-US/images/phoneScreenshots/09.jpg" alt="Screenshot 09" width="200" />
 <img src="/fastlane/metadata/android/en-US/images/phoneScreenshots/10.jpg" alt="Screenshot 10" width="200" />
 <img src="/fastlane/metadata/android/en-US/images/phoneScreenshots/11.jpg" alt="Screenshot 11" width="200" />
 <img src="/fastlane/metadata/android/en-US/images/phoneScreenshots/12.jpg" alt="Screenshot 12" width="200" />
 <img src="/fastlane/metadata/android/en-US/images/phoneScreenshots/13.jpg" alt="Screenshot 13" width="200" />
 <img src="/fastlane/metadata/android/en-US/images/phoneScreenshots/14.jpg" alt="Screenshot 14" width="200" />
</details>

# 🏅 Credits

* 🖼️ **App icon** inspired by [LineageOS DeskClock](https://github.com/LineageOS/android_packages_apps_DeskClock), modified by [BlackyHawky](https://github.com/BlackyHawky)
* 💻 Code references and inspiration from:
    * [BlackyHawky/Clock](https://github.com/BlackyHawky/Clock) — the direct upstream of this fork
    * [LineageOS](https://github.com/LineageOS/android_packages_apps_DeskClock)
    * [crDroid Android](https://github.com/crdroidandroid/android_packages_apps_DeskClock)
    * [AOSP DeskClock](https://android.googlesource.com/platform/packages/apps/DeskClock/)
* 🌍 Translations by the upstream community via [Weblate](https://translate.codeberg.org/projects/clock/)
* 🤝 Thanks to all upstream [contributors](https://github.com/BlackyHawky/Clock/graphs/contributors) and to [BlackyHawky](https://github.com/BlackyHawky) for maintaining the original project
