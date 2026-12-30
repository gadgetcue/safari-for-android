# Third-party notices

The glass edge (`ui/components/GlassOptics.kt`) and the tab bar, switch and menu motion
(`LiquidMotion.kt`, `LiquidTabs.kt`, `IosToggleSwitch`, `liquidPopup`) are ported or adapted from
the projects below. All are under the MIT License.

- [Liquid Glass UI](https://github.com/bilalgursen/liquid-glass), Copyright (c) 2026 Bilal Abdullah Gürşen
- [Liquid Glass](https://github.com/unzoid/liquid-glass) (tab bar motion), Copyright (c) 2026 Glass HQ,
  Copyright (c) 2026 unzoid, Copyright (c) 2026 ktiays (UiUi), Copyright (c) 2025-2026 ktiays (IPR),
  Copyright (c) 2024-Present ktiays (Respring)
- [Glass HQ liquid-glass](https://github.com/Glass-HQ/liquid-glass) (menu springs)
- Glisse (the bezel bend, as used by Liquid Glass UI)

## yt-dlp and FFmpeg (downloaded by the app, not part of it)

The first time you download from a web page, the app fetches [yt-dlp](https://github.com/yt-dlp/yt-dlp) (Unlicense)
from its releases, and Python, QuickJS and [FFmpeg](https://ffmpeg.org) as packaged by
[youtubedl-android](https://github.com/yausername/youtubedl-android) (GPL-3.0) from Maven Central. They keep their
own licences and run as separate programs.

## WireGuard

The VPN uses `com.wireguard.android:tunnel` from
[WireGuard for Android](https://git.zx2c4.com/wireguard-android), Copyright WireGuard LLC, Apache License 2.0
([licenses/LiquidDroid-LICENSE](licenses/LiquidDroid-LICENSE) has the licence text). Its `wireguard-go`
engine is MIT licensed. WireGuard is a registered trademark of Jason A. Donenfeld.

## LiquidDroid

The page capture behind the toolbars (`app/src/main/java/dev/liquiddroid/portable/RuneBackdrop.kt`)
is from [LiquidDroid](https://github.com/NiladriHazra/LiquidDroid), Apache License 2.0
([licenses/LiquidDroid-LICENSE](licenses/LiquidDroid-LICENSE)), with the changes noted in the file.

## Glasmio

The "Glasmio" glass style uses `glasmio-ui`, `glasmio-glass` and `glasmio-core` 0.1.7 from
[Glasmio](https://github.com/NEORUAA/Glasmio), Copyright 2026 NEORUAA, Apache License 2.0
([licenses/Glasmio-LICENSE](licenses/Glasmio-LICENSE)). Its renderer is adapted from
[AndroidLiquidGlass](https://github.com/Kyant0/AndroidLiquidGlass) by Kyant (Apache 2.0), and it uses
Kyant's [Shapes](https://github.com/Kyant0/Shapes) (Apache 2.0). `glasmio-icons`, which holds Apple's
SF Symbols, is not included, and the Apple artwork in `glasmio-ui` is left out of the APK.

## Filter lists and libraries

- [EasyList and EasyPrivacy](https://easylist.to), by The EasyList authors, under GPL 3.0 or CC BY-SA 3.0
- [uBlock Origin filter lists](https://github.com/uBlockOrigin/uAssets), GPL 3.0
- [Brave ad-block lists](https://github.com/brave/adblock-lists), MPL 2.0
- [ZXing](https://github.com/zxing/zxing), Apache License 2.0
- AndroidX, Jetpack Compose and Kotlin, Apache License 2.0

## MIT License

Permission is hereby granted, free of charge, to any person obtaining a copy
of this software and associated documentation files (the "Software"), to deal
in the Software without restriction, including without limitation the rights
to use, copy, modify, merge, publish, distribute, sublicense, and/or sell
copies of the Software, and to permit persons to whom the Software is
furnished to do so, subject to the following conditions:

The above copyright notice and this permission notice shall be included in all
copies or substantial portions of the Software.

THE SOFTWARE IS PROVIDED "AS IS", WITHOUT WARRANTY OF ANY KIND, EXPRESS OR
IMPLIED, INCLUDING BUT NOT LIMITED TO THE WARRANTIES OF MERCHANTABILITY,
FITNESS FOR A PARTICULAR PURPOSE AND NONINFRINGEMENT. IN NO EVENT SHALL THE
AUTHORS OR COPYRIGHT HOLDERS BE LIABLE FOR ANY CLAIM, DAMAGES OR OTHER
LIABILITY, WHETHER IN AN ACTION OF CONTRACT, TORT OR OTHERWISE, ARISING FROM,
OUT OF OR IN CONNECTION WITH THE SOFTWARE OR THE USE OR OTHER DEALINGS IN THE
SOFTWARE.

## Fluent Emoji (profile pictures)

The animal pictures in `app/src/main/res/drawable-nodpi/avatar_*.webp` are from
Microsoft's Fluent Emoji (https://github.com/microsoft/fluentui-emoji), taken from
the `@lobehub/fluent-emoji-3d` 1.1.0 package.

MIT License

Copyright (c) Microsoft Corporation.

Permission is hereby granted, free of charge, to any person obtaining a copy
of this software and associated documentation files (the "Software"), to deal
in the Software without restriction, including without limitation the rights
to use, copy, modify, merge, publish, distribute, sublicense, and/or sell
copies of the Software, and to permit persons to whom the Software is
furnished to do so, subject to the following conditions:

The above copyright notice and this permission notice shall be included in all
copies or substantial portions of the Software.

THE SOFTWARE IS PROVIDED "AS IS", WITHOUT WARRANTY OF ANY KIND, EXPRESS OR
IMPLIED, INCLUDING BUT NOT LIMITED TO THE WARRANTIES OF MERCHANTABILITY,
FITNESS FOR A PARTICULAR PURPOSE AND NONINFRINGEMENT. IN NO EVENT SHALL THE
AUTHORS OR COPYRIGHT HOLDERS BE LIABLE FOR ANY CLAIM, DAMAGES OR OTHER
LIABILITY, WHETHER IN AN ACTION OF CONTRACT, TORT OR OTHERWISE, ARISING FROM,
OUT OF OR IN CONNECTION WITH THE SOFTWARE OR THE USE OR OTHER DEALINGS IN THE
SOFTWARE.
