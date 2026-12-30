![Safari for Android](docs/screenshots/mockup-hero.png)

# Safari for Android

A browser for Android that recreates the look, feel and motion of Safari on iOS 27.3: floating Liquid Glass bars, the tab overview, the Start Page and the page menu, with an ad blocker, a downloader, a video player and a VPN built in. It is written in Kotlin with Jetpack Compose and runs on Android WebView.

**Made by [GadgetCue](https://github.com/gadgetcue).**

> **Unofficial project.** It is not made by, endorsed by or affiliated with Apple. "Safari", "iOS" and "iCloud" are trademarks of Apple Inc. The icons and symbols here are drawn for this project.

## Support the project

If you like it, please **subscribe to GadgetCue on YouTube** and follow on Instagram. It is the easiest way to show support.

[![Subscribe on YouTube](docs/screenshots/btn-youtube.png)](https://www.youtube.com/@gadgetcue?sub_confirmation=1) [![Follow on Instagram](docs/screenshots/btn-instagram.png)](https://www.instagram.com/gadgetcue/)

## Download

[**Download Safari 0.22.0 (APK)**](releases/Safari-0.22.0.apk?raw=true) · [All releases](https://github.com/gadgetcue/safari-for-android/releases) · [Change log](CHANGELOG.md)

- Android 8.0 or newer, about 7.7 MB, free and no account needed
- Open the APK on your phone and allow your browser or file manager to install unknown apps when Android asks
- The package is `com.safari.browser`. It installs as a separate app from builds older than 0.9.1, so their data does not carry over

SHA-256: `bbd1d443a54921d905f5e0973e26f9a090bc01ab1177d5c3fb72e17e9a785ba8`

## Screenshots

![Online wallpapers, Customize Start Page and Customize Menu](docs/screenshots/mockup-personal.png)
![Page menu, downloads and Settings](docs/screenshots/mockup-tools.png)
![Dark mode: page menu, tab overview and passwords](docs/screenshots/mockup-dark.png)

*The screens are rendered by the app's own interface code in a test environment with sample data, then placed in the GadgetCue iPhone frame. They were not captured on a phone, so live blur, web pages and site icons do not appear.*

## Features

### Look and motion
- Floating toolbar that shrinks to a small capsule as you scroll, with compact, bottom and top layouts
- In landscape, Safari's layouts from iPhone and iPad: your choice of Compact, Bottom, Top or Vertical tabs, a sidebar, and tabs that shrink into their cards
- Three glass styles: Liquid, Frosted and Glasmio. Blur needs Android 12 or later, and the edge bend Android 13
- Welcome screens on first launch, and profile pictures
- Page menu that grows out of the address bar, clear glass lens on switchers, lifting tab cards and pull to refresh
- The status bar takes the colour of the website, and menus are Liquid Glass
- Light and dark mode, and alternative app icons

### Start Page
- Favorites, Recently Viewed, Reading List, Privacy Report and suggestions, in the order you like
- Online wallpaper search (Wallhaven and Wikimedia Commons), your own photo or any solid colour

### Tabs and browsing
- Tab overview, Tab Groups and Private Browsing with a biometric lock
- Page menu with submenus that you can customise, and long-press menus for tabs and the address bar
- Back and Forward history that is still there after the app is closed
- Bookmarks with folders, Reading List and history
- Reader, Listen to Page, Find on Page, page zoom and desktop website mode
- Share sheet with Send As (PDF or Web Archive)
- Add to Home Screen web apps and voice search
- Settings laid out like Safari on iPad, including Default Browser, a separate search engine for Private Browsing, Quick Website Search and a Favorites Bar
- Profiles, each with its own tabs, favorites, history and website data (needs a current Android System WebView)
- Per-website settings for page zoom, desktop site, Reader, dark mode, camera, microphone and location
- Import and export of bookmarks, history and passwords

### Privacy and security
- Ad and tracker blocker using EasyList, EasyPrivacy, uBlock Origin and Brave lists, with a Shield switch for each website
- Promoted posts removed on Reddit, X and other social sites
- Adverts in the Spotify web player silenced and skipped
- A VPN for the browser alone, using a WireGuard file, for example from a free Proton VPN account
- Passwords saved, filled and generated, encrypted on the device with an Android Keystore key
- AutoFill for contact details and cards (security codes are never saved)

### Media and files
- YouTube video and MP3 downloads, and a Download button on pages with media (the tools are fetched on first use; 64-bit phones only)
- Full screen video player styled after Safari, with Picture in Picture, Google Cast, playback speed and volume up to 200%
- Video and music keep playing in the background, from websites and web apps, with media controls in the notification
- Downloads over several connections, with pause and resume, speed, time left and Copy Link
- Licensed (DRM) video and music playback through Android's Widevine

### Android TV, keyboard and mouse
- Installs on Android TV and Google TV and appears on the home screen with its own banner
- The remote drives a pointer: OK clicks, holding OK is a long press, and pushing past the top or bottom edge scrolls. Menu swaps the pointer for a focus highlight
- With a video full screen, OK plays and pauses and left and right skip 10 seconds
- Desktop shortcuts (Ctrl or ⌘ with T, W, L, R, F, Tab and more), right-click menus, middle-click to open a link behind, and Ctrl with the wheel to zoom

### Widgets and backup
- Liquid Glass Home Screen widgets for Search, Favorites, Reading List and the Privacy Report
- Back up everything to one file, with an optional password, and restore it on this or another phone

## Known limits

- Builds are not yet fully tested on real phones
- There is no sync: passwords, tabs and history stay on one device unless you export them
- Hide IP Address from trackers works by blocking trackers. Hiding your address from websites needs the VPN
- iCloud features need Apple's services and are not available

## Build

Android SDK 37.1, JDK 21 and Gradle 9.6:

```
gradle testDebugUnitTest
gradle assembleDebug
```

## Credits

**[GadgetCue](https://github.com/gadgetcue)** (@gadgetcue): creator of Safari for Android, who leads its design and testing.

[YouTube](https://www.youtube.com/@gadgetcue) · [Instagram](https://www.instagram.com/gadgetcue/)

Open-source components keep their own licences, listed in [third-party notices](THIRD_PARTY_NOTICES.md).

## Feedback

Bug reports and ideas are welcome in [Issues](https://github.com/gadgetcue/safari-for-android/issues). If the app is useful to you, [subscribe on YouTube](https://www.youtube.com/@gadgetcue?sub_confirmation=1).
