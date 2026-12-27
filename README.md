# Safari for Android

A browser for Android that recreates the look and feel of Safari on iOS 27.3, built with Kotlin, Jetpack Compose and Android WebView.

**Made by [GadgetCue](https://github.com/gadgetcue).**

> **Unofficial project.** It is not made by, endorsed by or affiliated with Apple. "Safari", "iOS" and "iCloud" are trademarks of Apple Inc. The icons and symbols here are drawn for this project.

[**Download Safari 0.17.0 (APK)**](releases/Safari-0.17.0.apk?raw=true) · [Change log](CHANGELOG.md)

The package is `com.safari.browser`. It installs as a separate app from earlier builds, so their data does not carry over.

SHA-256: `178c42fe56f3a1227706a8b25cd0b2016f7b24322be82d91d58345080b46e9f6`

![Light mode](docs/screenshots/mockup-light.png)
![Dark mode](docs/screenshots/mockup-dark.png)
![Customising the menu, Start Page and passwords](docs/screenshots/mockup-customize.png)

*About the screenshots: they are rendered by the app's own interface code in a test environment, placed in the iPhone frame from the GadgetCue website. They were not captured on a phone, so live blur, web pages and site icons do not appear.*

## Features

- Floating toolbar that shrinks to a small capsule as you scroll, with bottom and top layouts
- Liquid glass bars and frosted pop-ups (blur needs Android 12 or later, the edge bend Android 13)
- A choice of glass styles: Liquid, Frosted and Glasmio (Android 12 or later)
- Page menu with submenus that you can customise, and long-press menus for tabs and the address bar
- Tab overview, Tab Groups and Private Browsing with a biometric lock
- Pull to refresh, and a share sheet with Send As (PDF or Web Archive)
- Start Page with Favorites, Recently Viewed, Reading List, wallpapers and any solid colour, plus 50 original online wallpapers downloaded on demand
- Home Screen widgets for Search, Favorites, Reading List and the Privacy Report
- Passwords: save, fill and suggest strong passwords, encrypted on the device with an Android Keystore key
- Ad and tracker blocker using EasyList, EasyPrivacy, uBlock Origin and Brave lists
- Promoted posts removed on Reddit, X and other social sites
- Back and Forward history that is still there after the app is closed
- Downloads over several connections, with pause and resume, speed and time left, and Copy Link
- Reader, Listen to Page, Find on Page and page zoom
- A full screen video player styled after Safari, with Picture in Picture, Google Cast and volume up to 200%
- A VPN for the browser alone, using a WireGuard file, for example from a free Proton VPN account
- Backup and restore to one file, with an optional password
- Add to Home Screen web apps, voice search, light and dark mode, alternative app icons

## Known limits

- Builds are not yet fully tested on real phones.
- Passwords stay on one device. There is no sync and no import.
- iCloud features need Apple's services and are not available.

## Build

Android SDK 37.1, JDK 21 and Gradle 9.6:

```
gradle testDebugUnitTest
gradle assembleDebug
```

## Credits

**[GadgetCue](https://github.com/gadgetcue)** (@gadgetcue): creator of Safari for Android, who leads its design and testing.

Built with these projects:

- [LiquidDroid](https://github.com/NiladriHazra/LiquidDroid) by Niladri Hazra (Apache 2.0)
- [Glasmio](https://github.com/NEORUAA/Glasmio) by NEORUAA (Apache 2.0), with its renderer based on [AndroidLiquidGlass](https://github.com/Kyant0/AndroidLiquidGlass) by Kyant
- [Liquid Glass UI](https://github.com/bilalgursen/liquid-glass) and [Liquid Glass](https://github.com/unzoid/liquid-glass) (MIT), see [notices](THIRD_PARTY_NOTICES.md)
- [EasyList and EasyPrivacy](https://easylist.to)
- [uBlock Origin filter lists](https://github.com/uBlockOrigin/uAssets)
- [Brave ad-block lists](https://github.com/brave/adblock-lists)
- [WireGuard for Android tunnel library](https://git.zx2c4.com/wireguard-android) (Apache 2.0). WireGuard is a registered trademark of Jason A. Donenfeld
- [ZXing](https://github.com/zxing/zxing)
- AndroidX and Jetpack Compose, Kotlin

Each keeps its own license.

## About

Safari for Android is a personal project by **GadgetCue**. Feedback and bug reports are welcome in [Issues](https://github.com/gadgetcue/safari-for-android/issues).
