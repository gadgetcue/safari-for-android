# Safari for Android

A browser for Android that recreates the look and feel of Safari on iOS 27.3, built with Kotlin, Jetpack Compose and Android WebView.

**Made by [GadgetCue](https://github.com/gadgetcue).**

> **Unofficial project.** It is not made by, endorsed by or affiliated with Apple. "Safari", "iOS" and "iCloud" are trademarks of Apple Inc. The icons and symbols here are drawn for this project.

[**Download Safari 0.9.4 (APK)**](releases/Safari-0.9.4.apk?raw=true)

The package is `com.safari.browser`. It installs as a separate app from earlier builds, so their data does not carry over.

SHA-256: `01f6c0ddd99b2983f123279c0314d1f49373a0a140b4aed96ba94f9e6fe24349`

![Light mode](docs/screenshots/mockup-light.png)
![Dark mode](docs/screenshots/mockup-dark.png)
![Customising the menu, Start Page and passwords](docs/screenshots/mockup-customize.png)

*About the screenshots: they are rendered by the app's own interface code in a test environment, placed in the iPhone frame from the GadgetCue website. They were not captured on a phone, so live blur, web pages and site icons do not appear.*

## Features

- Floating toolbar that shrinks to a small capsule as you scroll, with bottom and top layouts
- Liquid glass bars and frosted pop-ups (blur needs Android 12 or later)
- Page menu with submenus that you can customise, and long-press menus for tabs and the address bar
- Tab overview, Tab Groups and Private Browsing with a biometric lock
- Start Page with Favorites, Recently Viewed, Reading List and wallpapers
- Passwords: save, fill and suggest strong passwords, encrypted on the device with an Android Keystore key
- Ad and tracker blocker using EasyList, EasyPrivacy, uBlock Origin and Brave lists
- Reader, Listen to Page, Find on Page, page zoom, downloads and video controls
- Add to Home Screen web apps, voice search, light and dark mode, alternative app icons

## Known limits

- Builds are not yet fully tested on real phones.
- Passwords stay on one device. There is no sync and no import.
- iCloud features need Apple's services and are not available.

## Build

Android SDK 35 and JDK 17:

```
gradle testDebugUnitTest
gradle assembleDebug
```

## Credits

- [Liquid-Glass-Android](https://github.com/QWEA0/Liquid-Glass-Android) by QWEA0 (MIT)
- [EasyList and EasyPrivacy](https://easylist.to)
- [uBlock Origin filter lists](https://github.com/uBlockOrigin/uAssets)
- [Brave ad-block lists](https://github.com/brave/adblock-lists)
- [ZXing](https://github.com/zxing/zxing)
- [Anthropic Java SDK](https://github.com/anthropics/anthropic-sdk-java)
- AndroidX and Jetpack Compose, Kotlin

Each keeps its own license.

## About

Safari for Android is a personal project by **GadgetCue**. Feedback and bug reports are welcome in [Issues](https://github.com/gadgetcue/safari-for-android/issues).
