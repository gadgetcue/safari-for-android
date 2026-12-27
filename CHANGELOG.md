# Change log

## 0.15.0

**Backup & Restore** (Settings, above About)
- Back up settings, tabs, tab groups, bookmarks, Reading List, history, web apps, extensions, wallpapers, widget settings and app icon to one file
- Add a password to seal the file and include saved passwords and the VPN file
- Restore on this or another phone; web apps can be added back to the Home Screen from the same screen

- Start Page background can be any solid colour, picked on a colour wheel, with a ready-made grey matching the dark pop-up cards: Customize Start Page > Background Image.
- The selection on the Start Page and tab group switchers becomes a clear lens while held, bending and colour-splitting what is under its ends. Start Page sections cross-fade instead of sliding.
- Fixed a crash when a message appeared while a sheet was open, such as after making a tab group from Manage Tab Groups.
- Sheets are Safari's grey in dark mode, without a grabber bar.
- No outlines on tab cards, the selected tab, sheets, alerts or pop-up menus.
- The page menu now grows out of the address bar with motion measured from the iPhone recording.
- A Settings button at the bottom of the Start Page, under Edit.
- Customize Menu and Customize Start Page scroll under a blurred title bar.
- Holding a tab lifts it less, one tab on its own has no Close rows, and the overview opens without a bounce, as measured from the iPhone recording.
- Recently Viewed on the Start Page now shows the sites you visited, taken from history, so pages stay there after their tab is closed. Switching the section off and on brings back hidden topics.

**Settings**
- Settings are regrouped in the order Safari uses: Search, General, Tabs, Appearance & Liquid Glass, App Icon, Widgets, Privacy & Security, VPN, Content Blockers, Settings for Websites, Advanced and About

- Fixed a crash when making a new tab group from a tab card in the tab overview.

Pull to refresh and the page menu now move like Safari on iPhone.

**Video player**
- Every control now has the same Liquid Glass and blur as the toolbar and menus, over the moving video. It follows your Liquid Glass slider and glass style
- A cast button next to Picture in Picture lists the TVs with Google Cast on your network; tap one and it plays the video. YouTube plays in the TV's YouTube app and a site's direct video files play in the TV's player. For other sites, Screen Mirroring is in the same list. AirPlay itself is Apple-only

- Volume goes past 100% up to 200%, as in VLC. The extra is marked in orange. It works in Safari on YouTube and on a site's own videos; where a video can't be boosted the bar stops at 100%
- Playback Speed now opens and closes as Safari's does, frame by frame from a screen recording: the button lights up, lifts off as a drop of glass, rounds out into the menu and pours back the same way
- Picture in Picture from the player keeps just the video in the small window when the site drops full screen, and the video resumes after casting

**Web apps**
- Videos in Home Screen web apps now open in the same full-screen player, with Picture in Picture and casting

**Shield**
- A Shield switch near the top of the page menu turns ad and tracker blocking off for just that website, remembers it and reloads the page
- Off now covers everything the blocker does there, including the YouTube ad script, link cleaning and Home Screen web apps

**Reload button**
- The circle now runs into the arrowhead instead of stopping short of it

**Page menu**
- The menu now leaves the address bar as a round drop, lifts and spreads with springs matched to Safari's frame by frame, and pours back the same way
- The page is no longer dimmed behind it

**Share sheet**
- Laid out like Safari's: the page with Options, your apps, then Copy, Add to Bookmarks, Add to Reading List and View More
- Send As: Automatic, PDF or Web Archive
- Add to Favorites, Find on Page, Add to Home Screen, Print and more under View More

**Add Bookmark**
- Safari's layout, with a Location list that unfolds, favorites for each tab group and New Folder

**Start page and search**
- Hold a Recently Viewed card to open its pages in another tab group or hide it
- Suggestions look like Safari's: what you typed first, then one list of bookmarks, history and open tabs

**Tab overview**
- A single tab is shown large and centred
- Copy Link in a tab's menu

**Menus**
- The hard ring round pop-up menus is gone; they have the toolbar buttons' soft edge
- Holding a tab lifts its card over a dimmed overview while the menu grows out of it

**Voice search**
- One failure no longer stops Safari trying its own voice screen ever after
- On a phone with no speech service it now says so, and takes you to Speech Recognition and Synthesis by Google in the Play Store

**Pull to refresh**
- Pull down at the top of a page and the page follows your finger with a rubber band
- A spinner fills in above it, one spoke at a time
- When it is full the phone ticks and the page reloads, without waiting for you to let go
- The page rests under the turning spinner until it has loaded, then springs back
- Letting go early springs the page back without reloading

## 0.14.3

- Fixed the speckled grain on frosted widgets. The glass is now smooth
- Not yet checked on a phone

## 0.14.2

Frosted glass for the Home Screen widgets, drawn with the browser's own Liquid Glass code.

**Frosted widget glass** (Android 13 or later)
- Widgets are frosted by default, with the same blur and edge lens as the browser's glass
- **Settings > Widgets > Choose Wallpaper Picture**: pick the picture you use as wallpaper, and the widgets blur and bend it. Set whether each widget sits at the top, middle or bottom
- Without a picture, the glass takes the colours of your wallpaper
- Frosted or Clear, under **Settings > Widgets > Widget Glass**

**Search bars**
- The search bars are true pills at every widget size

**Good to know**
- Android does not show a widget what is behind it, so the glass is a picture: it does not follow Home Screen page swipes, and it lines up with your wallpaper only roughly
- The search bar and round buttons inside a widget have a painted glass edge, not the live lens
- Checked in simulated previews and tests, not yet on a phone

## 0.14.1

The Home Screen widgets now look like Liquid Glass.

- Each widget is a see-through pane, so your wallpaper shows through it
- A bright rim lit from above, a soft glow just inside the edge and a sheen across the pane
- The search field, round buttons and Favorites tiles have the same glass edge
- Light and dark versions

**Good to know**
- Android does not let a widget see the wallpaper, so the glass cannot blur or bend it. Those effects are painted
- Checked in rendered previews, not yet on a phone

## 0.14.0

Picture in Picture is now easy to reach, and the video player is rebuilt to look and move like Safari's.

**Picture in Picture**
- The page menu has a new **Picture in Picture** row: it takes the video on the page straight into a small floating window
- A video that is playing with sound, full screen or inside the page as on YouTube, now floats by itself when you go to the Home Screen. Turn this off with **Settings > General > Start PiP Automatically**
- The small window matches the shape of the video
- Closing the small window pauses the video

**A new video player, matched to Safari on iOS 27.3**
- New layout: close and Picture in Picture at the top left, a volume slider at the top right, speed above the scrubber
- Glass buttons light up and stretch when pressed, and play and pause morph into each other
- Playback Speed pours out of its button as a drop of glass
- While scrubbing, everything but the scrubber fades away
- The screen turns to suit the video, so the rotate button is gone
- Fixed the 10 second rewind and forward icons: the arrowheads now sit on the ends of their circles
- The Picture in Picture window has skip back, play and skip forward

**Good to know**
- On Android the window floats over the Home Screen and other apps, not over Safari itself
- A video embedded from another site can only use Picture in Picture from the full screen player
- The glass in the player is drawn over the video and does not bend it
- This release has been built and unit-tested, but not yet tried on a phone

## 0.13.1

**YouTube and similar sites**
- The site's own bottom bar now follows the toolbar, as in Safari on iOS: it glides down as the toolbar shrinks on scroll and back up when it returns
- The strip under the site's bar now takes the bar's colour

**Scrolling**
- A slow scroll now shrinks and expands the toolbar, not only a quick swipe

## 0.13.0

This release adds Home Screen widgets in the style of iOS.

**Widgets**
- **Search**: a search field with voice search, plus New Tab, Private, Reading List and Bookmarks. It shrinks to a small square or a single bar
- **Favorites**: your favourite sites as tiles, from 2 by 1 up to 4 by 4 as you resize it
- **Reading List**: your saved pages, as many as fit
- **Privacy Report**: how many trackers were blocked in the last 7 days
- All four follow light and dark mode

To add one, touch and hold the Home Screen, choose Widgets and pick Safari.

**Good to know**
- Widgets update when you leave the browser
- A Favorites tile shows a letter until the Start Page has loaded that site's icon
- The widgets have been checked in rendered screenshots and tests, but not yet on a phone

## 0.12.0

This release adds a VPN to the browser.

**VPN**
- Settings has a new VPN group: add a WireGuard file, then turn the VPN on and off with one switch
- A free [Proton VPN](https://protonvpn.com) account can make such a file. Any other WireGuard file for all web traffic works too
- Only this browser goes through the VPN. Other apps are not affected
- "Connected" shows only after the server has answered
- If the VPN was left on, pages wait for it when the browser opens
- The file is kept encrypted on the phone and is left out of backups

**Good to know**
- The VPN has been built and unit-tested, but not yet tried against a real server on a phone
- Proton is a separate company with its own account, limits and terms. This project is not affiliated with it
- Android allows one VPN at a time, so turning this on disconnects another VPN
- Background checks, such as Notify Me, do not use the VPN while the browser is closed
- The download is bigger because it includes WireGuard. The VPN is for ARM phones only

## 0.10.3

A bug-fix release from a review of the whole app.

**Crash**
- Deleting a tab group could crash the app

**Privacy and security**
- Private tabs no longer appear in address bar suggestions during normal browsing, or normal tabs during private browsing
- Clear History also removes recent searches and recently closed tabs
- "Open in app" links from web pages can now only open screens meant for browsing, and work on Android 11 and later

**Tabs**
- Moving the current tab to another group takes you with it, and a private tab moved to a group loads as a normal page
- Closing or switching tabs no longer leaves the previous page's colour, Reader view or Find bar behind
- Close Tabs automatically also works when every tab has expired

**Back and dialogs**
- Back on the Start Page leaves the app
- Back closes full-screen video
- Page messages say OK. Allow is only used for permission requests

**Pages and addresses**
- Reader shows the article's pictures
- File upload buttons that list extensions such as .pdf now open a usable picker
- Router and home network addresses are no longer forced to https
- A homepage typed without https:// now loads
- Reopening the app no longer repeats the last link opened from another app

**History and reports**
- "Today" in Clear History starts at midnight
- History dates are correct across New Year
- Ad blocking paused on one site such as a .co.nz no longer pauses on all of them
- The Privacy Report counts all websites and domains
- Long link menus scroll on small screens

**Good to know**
- These fixes pass the tests and the build but have not been checked on a phone

## 0.10.2

**Flicker fixed, Liquid Glass kept**
- Web pages no longer flash blank under the glass. The page now renders into its own layer before the toolbars blur it
- The blur stays on while you scroll, instead of switching to a plain fill
- The page is no longer resized when the toolbar shrinks or expands

**Back**
- A link opened with Open in New Tab now goes back to the page it came from

**Full screen pages**
- Web pages run full screen underneath the toolbars, as in Safari on iOS, so the glass has the page behind it
- Only app-like pages with their own bottom bar, such as YouTube, end above the toolbars so their controls stay tappable

**Good to know**
- The flicker fix was checked on a OnePlus 7T with Liquid and Glasmio glass

## 0.10.1

This release updates the About section in Settings.

- New YouTube and Instagram rows that open GadgetCue's pages in a new tab
- The Credits row is gone from the app. Credits remain in the README

## 0.10.0

This release adds Glasmio as a third glass style.

**Glasmio glass**
- Settings now offers Liquid, Frosted and Glasmio under Glass Style
- Glasmio is drawn by the [Glasmio](https://github.com/NEORUAA/Glasmio) library (Apache 2.0): stronger colour, a light frost, edge bending with colour fringes and its own rim light
- It appears over web pages. The Start Page and Reader look the same in every style
- Pages end above the toolbars, so the bending shows mostly in menus and sheets over a page. On the toolbars you mainly see the rim light
- Android 13 or later shows all of it, Android 12 shows the frost only, and older versions do not offer it
- Glasmio's icon pack, which holds Apple's SF Symbols, is left out

**Under the hood**
- Build tools upgraded: Android Gradle plugin 9.4.1, Kotlin 2.4.21, Jetpack Compose 2026.09, compile SDK 37.1. The app still runs on Android 8 and later

**Good to know**
- The upgrade touches the whole app. Tested with automated tests, not yet on a real phone. 0.9.9 stays available on the Releases page

## 0.9.9

This release fixes four problems with everyday browsing.

**Scrolling without flicker**
- While a page moves, the toolbars stop sampling it and show a translucent fill. The glass returns when the page rests
- The web view is no longer forced into its own hardware layer
- In the top layout, the toolbar no longer flips back and forth when the page is resized

**Back goes to the previous page**
- A tab opened by a link now goes back to the page that opened it, instead of the Start Page
- Each tab keeps its Back and Forward history after Safari is closed (private tabs are never saved, and Clear History removes it)
- Sites that change page without reloading now update the Back button and the address
- Moving between Google and other sites no longer reloads the page you are leaving

**Searches load what you asked for**
- A page that was still loading can no longer come back over a new search
- Go searches what you typed. A site you visited before is still offered as Top Hit, to tap

**Site controls stay visible**
- Pages now end above the toolbars, so a site's own bottom bar, tabs and video player buttons can be tapped
- Pages also move up for the keyboard
- The page no longer shows through the glass underneath the toolbars

**Good to know**
- Tested with automated tests, not yet on a real phone

## 0.9.8

This release replaces the way Safari downloads files. Safari now runs downloads itself instead of handing them to Android's download manager.

**Faster downloads**
- Large files are split into up to four parts that download at the same time, when the server supports byte ranges
- Servers without byte ranges get a normal single download, with no setting to change
- If a server allows fewer connections than Safari asks for, the remaining ones carry on with the rest of the file
- A dropped connection is retried automatically. After repeated failures a resumable download is paused, not lost
- If the file changes on the server halfway through, it starts again instead of mixing the old and new versions

**Pause and resume**
- Pause, resume and cancel from the downloads list or the notification
- A paused download keeps what it already has, including after Safari is closed
- Pause appears only when the server supports it

**Progress**
- Current speed, amount downloaded, total size and estimated time left, in the list and in the notification
- Safari asks for notification permission on your first download (Android 13 or later)

**Copy Link**
- A button on each download that has a web address, and in its long-press menu, to copy the source link

**Fixed**
- Files being saved as `.bin`: the name and extension now come from the server's `Content-Disposition` header, the web address or the file type
- Files that a page creates itself (`blob:` links) keep the name the page gave them

**Good to know**
- Downloads need enough free space for two copies of the file for a moment while it is moved to Downloads
- Android 15 and later limit background downloading to a few hours a day. Downloads that can resume are paused when the limit is reached
- Tested with automated tests and a simulated Android device, not yet on a real phone

## 0.9.7

**Liquid Glass**
- The web page under the toolbars is now captured with LiquidDroid's portable glass, which replaces the previous glass library
- Stronger bend at the glass edge, with a slight colour split (Android 13 or later, frosted glass off)

**Motion**
- Start Page tabs and segmented controls: the selection lifts into a lens you can drag, and the bar stretches when pulled
- Switches swell while they cross and can be flicked
- Menus spring open, width first, then height

**Changed**
- On Android 8 to 11 the bars are tinted, without blur

## 0.9.4
- Round glass buttons keep their full circle

## 0.9.3
- Sign-in pop-up windows work
- iOS toolbar rim and Tabs button
- The scroll bar follows touch only
- MIT license

## 0.9.2
- Solid sheets (no blur), neutral blurred pop-ups
- Single new tab animation, quicker tab closing
- Text no longer bounces on touch
- New refresh icon, thicker bar glass

## 0.9.1
- Package name is now com.safari.browser (installs as a separate app)

## 0.9
- Long-press tab menu, Organise Tabs, updated ••• menu
- Search Tabs at the bottom, new and close tab animations
- Start Page previews on tab cards

## 0.8
- Light and dark app icon, redrawn symbols, password manager
- Fixes for menu text, scroll bar and voice search

## 0.7
- Long-press menus, tab groups, page menu with submenus, Customize Menu
- Start Page customizing, Recently Viewed, smaller scroll bar, Favorites, web app status bar

## 0.6
- Stronger ad blocking, video controls, icon colors
- Web pages follow dark mode, pop-up shape fix

## 0.5
- Blur on bars, downloads, voice search, search bar functions
- Favorites editing, web apps with site icons, page-colored toolbar, new toast

## 0.4
- Swipeable tab groups, Private page, filter menu, select and arrange tabs

## 0.3
- Blur only on pop-ups, expanding Favorites, wallpapers, CAPTCHA and Tabs card fixes

## 0.2
- Renamed to Safari, Liquid or Frosted glass, topic groups, Resume Browsing, Highlights, Extensions

## 0.1
- Ad blocking, tab animations, new switches, scroll bar, pull to reload, home screen crash fix
