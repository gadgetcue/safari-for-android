# Bug audit

Base: branch `interactions` (2a5f8b5, build 142).

Functions: 1233 total, 1233 checked (1201 ok, 24 bug, 8 unsure), 0 unchecked.

A "bug" mark stays after the fix; the note says what was fixed. Line numbers are those at the time of rendering.

## Baseline (before any change)

`gradle testDebugUnitTest assembleRelease` passed. 108 unit tests, 0 failures. `gradle lintDebug` already failed: 3 errors (all `RestrictedApi` on `MainActivity.dispatchKeyEvent`, a known false positive) and 209 warnings. The audit changes none of those counts.
## Noticed but left alone

Each needs a confirmation this audit could not get, or a decision about how the feature should work.

- Going back to the Start Page leaves the hidden page running; it can still play sound and change the tab's address.
- A page that fails to load is still added to History.
- Downloads started in a private tab stay in the Downloads list.
- The file picker for web pages always allows choosing several files.
- Saved data from a newer version with an unknown setting value would not load in an older one (only matters on downgrade).
- The tracker count is not updated atomically, so it can undercount slightly.
- A `@@...$document` filter exception only turns off cosmetic hiding, not network blocking.
- A backup silently leaves out passwords if the password store cannot be read.
- Clearing History does not clear the last closed tab or stored touch icons.
- A web app can double-destroy its page after the page process crashes, and can answer a second permission request with the first one's result.
- A widget tile's letter can show half an emoji.
- A late video state callback after leaving a video could leave stale Picture in Picture settings (video code, owned by another thread).

## Running the app (step 4)

The app was started in Robolectric (simulated Android 12) and every tappable control it found was tapped: each sheet, the Settings page scrolled to its end, the tab overview, address bar, Start Page segments, private mode, find on page, in a phone-sized window, and the main screens again in a wide tablet window. About 790 taps, no crashes and no error logs. The harness was temporary and is not committed.

Not covered: anything that needs a real web page or device (page loading, video, Picture in Picture, casting, downloads, VPN, widgets, fingerprint lock, voice search), long presses, swipes and sliders, items inside menus that a tap opens, and how things look. Nothing was run on a phone.

## Bugs fixed

### Data loss and privacy

1. `engine/SafariController.kt:1594`. Auto-close listed expired private tabs under Recently Closed, which is saved. Fix: filtered private tabs out. Confirmed: traced in the code.
2. `ui/components/Wallpapers.kt:63`. Old photo wallpaper was deleted before the new one was written. Fix: write first, delete after. Confirmed: traced in the code.
3. `engine/SafariWebViewManager.kt:773`. A site opened past a certificate warning showed as secure later. Fix: remember the host and keep showing it as not secure. Confirmed: traced in the code.

### Broken features

4. `engine/SafariScripts.kt:76`. Cookie banner blocking: newlines inside a JS string broke the whole script. Fix: strip newlines. Confirmed: unit test, node --check.
5. `engine/SafariScripts.kt:326`. Error page never appeared: an escaped ${ left Kotlin text in the script. Fix: unescaped it. Confirmed: unit test, node --check.
6. `engine/SafariScripts.kt:135`. YouTube ad skipping never ran: backslashes doubled in the host pattern. Fix: single backslashes. Confirmed: unit test, node.
7. `engine/ContentBlocker.kt:180`. Your own blocklist was skipped for requests to the same site. Fix: checked before the first-party exit. Confirmed: unit test.
8. `engine/FilterEngine.kt:78`. Filter lists loaded rules meant for other browsers. Fix: complete list of conditions to skip. Confirmed: unit test.
9. `engine/SafariWebViewManager.kt:1353`. data: downloads always failed. Fix: save them directly. Confirmed: traced in the code.
10. `engine/SafariWebViewManager.kt:1151`. Back carried Desktop Website to other sites. Fix: desktop mode is looked up per site. Confirmed: traced in the code.
11. `engine/SafariController.kt:1127`. Request Desktop Website leaked to other sites in the tab. Fix: same. Confirmed: traced in the code.
12. `util/BrowserUtils.kt:31`. Bookmark or homepage typed as host:port got no https://. Fix: recognise host:port. Confirmed: unit test.
13. `engine/SafariController.kt:457`. Undo close restored into a deleted group and left the entry in Recently Closed. Fix: use the current group, remove the entry. Confirmed: traced in the code.
14. `engine/SafariController.kt:715`. Page summary could show another page's answer. Fix: drop stale answers. Confirmed: traced in the code.
15. `engine/SafariController.kt:905`. Reader and Listen to Page applied to a page you had left. Fix: compare the address. Confirmed: traced in the code.
16. `WebAppActivity.kt:359`. Two permission questions in a web app left Back dead. Fix: one Back handler per question. Confirmed: traced in the code.
17. `ui/SafariBrowserApp.kt:899`. Bookmarks/History on the address screen opened your homepage. Fix: open the Start Page. Confirmed: traced in the code.
18. `ui/sheets/PasswordsUi.kt:118`. A password site typed as http://x.com was saved as "http:". Fix: proper host parsing. Confirmed: unit test.
19. `ui/components/VoiceSearch.kt:188`. Mic button did nothing after the permission was refused. Fix: asks again. Confirmed: traced in the code.

### Minor

20. `engine/LocalDownload.kt:53`. A failed download left an empty file. Fix: delete it. Confirmed: traced in the code.
21. `engine/TvCast.kt:176`. A failed cast connection left its socket open. Fix: close it. Confirmed: traced in the code.
22. `util/TabTopicCategorizer.kt:13`. dropbox.com, xbox.com and others were grouped as Social. Fix: match x.com exactly. Confirmed: unit test.
23. `util/QuickAnswer.kt:50`. "1 mm to km" showed 0 km. Fix: keep small results. Confirmed: unit test.
24. `ui/components/SafariAddressChrome.kt:261`. Address bar swipe followed the previous layout after a layout change. Fix: restart the gesture with the layout. Confirmed: traced in the code.


## Files

### app/src/main/assets/social_shield.js — file read

- `js:on` (line 12): ok
- `js:xPromoted` (line 27): ok
- `js:prune` (line 71): ok
- `js:clean` (line 94): ok
- `js:markedAsAd` (line 180): ok
- `js:scan` (line 192): ok

### app/src/main/assets/spotify_shield.js — file read

- `js:adPlaying` (line 17): ok
- `js:restore` (line 30): ok
- `js:check` (line 38): ok
- `js:watch` (line 55): ok
- `js:add` (line 78): ok

### app/src/main/java/android/print/PagePdf.java — file read

- `PagePdf` (line 14): ok
- `write` (line 16): ok
- `onLayoutFinished` (line 25): ok
- `onWriteFinished` (line 32): ok
- `onWriteFailed` (line 38): ok
- `onLayoutFailed` (line 49): ok
- `close` (line 55): ok

### app/src/main/java/com/ios/safari/MainActivity.kt — file read

- `grantedAmong` (line 99): ok
- `requestSystemPermissions` (line 103): ok
- `dispatchKeyEvent` (line 115): ok
- `dispatchGenericMotionEvent` (line 118): ok
- `onProvideKeyboardShortcuts` (line 122): ok
- `dispatchTouchEvent` (line 129): ok
- `onCreate` (line 137): ok
- `onNewIntent` (line 199): ok
- `handleIncomingIntent` (line 204): ok
- `launchFilePicker` (line 239): ok
- `launchVoiceSearch` (line 257): ok
- `promptBiometricUnlock` (line 269): ok
- `onAuthenticationSucceeded` (line 283): ok
- `onAuthenticationError` (line 287): ok
- `onAuthenticationFailed` (line 291): ok
- `shareExternally` (line 304): ok
- `openExternalBrowser` (line 313): ok
- `pinWebsiteShortcut` (line 321): ok
- `downloadUri` (line 338): ok
- `openDownloadedFile` (line 346): ok
- `shareDownloadedFile` (line 363): ok
- `showDownloadsFolder` (line 381): ok
- `onResume` (line 386): ok
- `onPause` (line 392): ok
- `onUserLeaveHint` (line 397): ok
- `onPictureInPictureModeChanged` (line 402): ok
- `onStop` (line 407): ok
- `onDestroy` (line 416): ok

### app/src/main/java/com/ios/safari/VideoHost.kt — file read

- `command` (line 69): ok
- `create` (line 71): ok
- `destroy` (line 73): ok
- `enter` (line 75): ok
- `setZoomed` (line 131): ok
- `handleOnBackPressed` (line 139): ok
- `floatPageVideo` (line 146): ok
- `fullscreenByTap` (line 159): ok
- `run` (line 178): ok
- `setInlineVideo` (line 188): ok
- `onResume` (line 194): ok
- `onPause` (line 207): ok
- `sendToTv` (line 215): ok
- `cast` (line 232): ok
- `float` (line 248): ok
- `floatsOnLeaving` (line 260): ok
- `params` (line 265): ok
- `action` (line 294): ok
- `updateParams` (line 302): ok
- `onVideoState` (line 306): ok
- `onReceive` (line 327): ok
- `onUserLeaveHint` (line 340): ok
- `fill` (line 353): ok
- `run` (line 374): ok
- `liftPage` (line 384): ok
- `unfill` (line 393): ok
- `onPictureInPictureModeChanged` (line 409): ok
- `onPageLeftFullscreen` (line 427): ok
- `exit` (line 436): ok

Left unchanged: the Picture in Picture thread is working on this file.

### app/src/main/java/com/ios/safari/WebAppActivity.kt — file read

- `onCreate` (line 91): ok
- `onRenderProcessGone` (line 171): unsure — the WebView is destroyed again in onDestroy
- `onReceivedError` (line 182): ok
- `onPageCommitVisible` (line 186): ok
- `onPageFinished` (line 188): ok
- `onPageStarted` (line 199): ok
- `shouldInterceptRequest` (line 203): ok
- `shouldOverrideUrlLoading` (line 219): ok
- `onShowCustomView` (line 243): ok
- `onHideCustomView` (line 247): ok
- `onReceivedTitle` (line 249): ok
- `onShowFileChooser` (line 253): ok
- `onGeolocationPermissionsShowPrompt` (line 272): ok
- `onPermissionRequest` (line 281): ok
- `saveBlob` (line 299): ok
- `handleOnBackPressed` (line 326): ok
- `granted` (line 341): ok
- `withPermissions` (line 345): unsure — a second request while Android's prompt is up is answered by the wrong result
- `confirm` (line 355): bug — two permission questions at once leave Back dead
- `answer` (line 360): ok
- `save` (line 383): ok
- `openAppLink` (line 389): ok
- `hideNavigationBar` (line 406): ok
- `onWindowFocusChanged` (line 414): ok
- `tapCentre` (line 420): ok
- `onResume` (line 430): ok
- `onPause` (line 435): ok
- `onUserLeaveHint` (line 440): ok
- `onPictureInPictureModeChanged` (line 445): ok
- `matchBars` (line 454): ok
- `paintBars` (line 460): ok
- `applyDarkening` (line 477): ok
- `isDark` (line 486): ok
- `applyWebTheme` (line 492): ok
- `onConfigurationChanged` (line 497): ok
- `onSaveInstanceState` (line 505): ok
- `onDestroy` (line 510): ok
- `js:solid` (line 537): ok
- `parseCssColor` (line 560): ok
- `sameSite` (line 573): ok

### app/src/main/java/com/ios/safari/data/BackupFile.kt — file read

- `isSealed` (line 70): ok
- `write` (line 73): ok
- `add` (line 78): ok
- `read` (line 94): ok
- `readUpTo` (line 131): ok
- `cipher` (line 142): ok
- `restoredState` (line 151): ok
- `mergedPasswords` (line 158): ok

### app/src/main/java/com/ios/safari/data/DownloadRecords.kt (no functions) — file read


### app/src/main/java/com/ios/safari/data/PasswordVault.kt — file read

- `site` (line 29): ok
- `hostOf` (line 32): ok
- `forHost` (line 41): ok
- `save` (line 43): ok
- `strongPassword` (line 50): ok
- `read` (line 68): ok
- `write` (line 74): ok

### app/src/main/java/com/ios/safari/data/SafariModels.kt — file read

- `orderedSections` (line 167): ok
- `appliesTo` (line 237): ok
- `injectionJs` (line 243): ok

### app/src/main/java/com/ios/safari/data/SafariStore.kt — file read

- `load` (line 30): ok
- `save` (line 47): ok
- `flush` (line 55): ok
- `replace` (line 62): ok
- `close` (line 68): ok
- `write` (line 73): ok
- `ensureMinimumState` (line 94): ok
- `createDefaultState` (line 120): ok
- `withoutPrivateTabs` (line 140): ok
- `defaultFolders` (line 148): ok
- `defaultBookmarks` (line 153): ok
- `defaultReadingList` (line 166): ok
- `filterHistoryAfterRemoval` (line 181): ok

### app/src/main/java/com/ios/safari/data/SealedFile.kt — file read

- `key` (line 14): ok
- `read` (line 31): ok
- `write` (line 38): ok
- `delete` (line 47): ok

### app/src/main/java/com/ios/safari/data/SiteIcons.kt — file read

- `folder` (line 16): ok
- `save` (line 18): ok
- `load` (line 29): ok
- `clear` (line 38): ok

### app/src/main/java/com/ios/safari/data/TouchIcons.kt — file read

- `get` (line 16): ok
- `file` (line 18): ok
- `load` (line 21): ok

### app/src/main/java/com/ios/safari/data/WebAppIcon.kt — file read

- `bytes` (line 20): ok
- `attribute` (line 41): ok
- `largest` (line 45): ok
- `candidates` (line 49): ok
- `absolute` (line 51): ok
- `linked` (line 53): ok
- `fetch` (line 75): ok
- `tile` (line 91): ok

### app/src/main/java/com/ios/safari/engine/BackgroundPlay.kt — file read

- `onWindowVisibilityChanged` (line 33): ok
- `reveal` (line 38): ok
- `conceal` (line 43): ok
- `listen` (line 51): ok
- `destroy` (line 53): ok
- `dispatchWindowVisibilityChanged` (line 62): ok
- `reveal` (line 66): ok
- `onAttachedToWindow` (line 70): ok
- `onDetachedFromWindow` (line 75): ok
- `current` (line 96): ok
- `isPlaying` (line 108): ok
- `watch` (line 110): ok
- `heard` (line 120): ok
- `release` (line 145): ok
- `command` (line 152): ok
- `forget` (line 163): ok
- `run` (line 170): ok
- `changed` (line 176): ok
- `started` (line 191): ok
- `js:audible` (line 204): ok
- `js:send` (line 205): ok
- `js:watch` (line 212): ok

### app/src/main/java/com/ios/safari/engine/BackupManager.kt — file read

- `prefs` (line 28): ok
- `pinned` (line 33): ok
- `webAppsToAdd` (line 46): ok
- `keepWebApps` (line 55): ok
- `collect` (line 60): ok
- `finishRestore` (line 88): ok
- `afterRestore` (line 119): ok

### app/src/main/java/com/ios/safari/engine/BottomBarScripts.kt — file read

- `liftBars` (line 11): ok
- `js:solid` (line 38): ok
- `endSpace` (line 55): ok

### app/src/main/java/com/ios/safari/engine/CastProtocol.kt — file read

- `encode` (line 17): ok
- `decode` (line 30): ok
- `number` (line 32): ok
- `write` (line 56): ok
- `read` (line 63): ok
- `varint` (line 73): ok
- `text` (line 82): ok
- `of` (line 105): ok
- `youTubeId` (line 118): ok

### app/src/main/java/com/ios/safari/engine/ContentBlocker.kt — file read

- `load` (line 23): ok
- `read` (line 28): ok
- `extractRootDomain` (line 132): ok
- `inspectRequest` (line 147): bug — custom block list does not win over first-party
- `matchTracker` (line 211): ok
- `findMatch` (line 214): ok
- `extractHost` (line 225): ok

### app/src/main/java/com/ios/safari/engine/DownloadHub.kt — file read

- `add` (line 42): ok
- `run` (line 73): ok
- `attach` (line 94): ok
- `addListener` (line 110): ok
- `removeListener` (line 112): ok
- `changed` (line 114): ok
- `snapshot` (line 120): ok
- `takeSettled` (line 124): ok
- `progressOf` (line 126): ok
- `start` (line 143): ok
- `pause` (line 154): ok
- `resume` (line 168): ok
- `remove` (line 185): ok
- `forget` (line 199): ok
- `launch` (line 209): ok
- `finish` (line 244): ok
- `publish` (line 296): ok
- `recordsFolder` (line 333): ok
- `recordFile` (line 335): ok
- `partFile` (line 337): ok
- `save` (line 340): ok
- `wakeService` (line 349): ok
- `refreshService` (line 354): ok
- `merge` (line 359): ok

### app/src/main/java/com/ios/safari/engine/DownloadNames.kt — file read

- `extensionOf` (line 45): ok
- `mimeFor` (line 49): ok
- `resolve` (line 56): ok
- `withExtension` (line 67): ok
- `sanitize` (line 78): ok
- `fromDisposition` (line 87): ok
- `decode` (line 102): ok
- `fromQuery` (line 106): ok
- `fromPath` (line 120): ok

### app/src/main/java/com/ios/safari/engine/DownloadService.kt — file read

- `onBind` (line 29): ok
- `onCreate` (line 31): ok
- `onStartCommand` (line 41): ok
- `enterForeground` (line 58): ok
- `update` (line 69): ok
- `notificationFor` (line 97): ok
- `builder` (line 127): ok
- `action` (line 141): ok
- `holdAwake` (line 148): ok
- `onTimeout` (line 160): ok
- `onDestroy` (line 166): ok
- `manager` (line 185): ok
- `notificationId` (line 187): ok
- `refresh` (line 189): ok
- `clearNotification` (line 193): ok
- `release` (line 203): ok

### app/src/main/java/com/ios/safari/engine/DownloadTracker.kt — file read

- `query` (line 21): ok
- `cancel` (line 52): ok
- `statusName` (line 61): ok
- `merge` (line 69): ok

### app/src/main/java/com/ios/safari/engine/ExtensionWriter.kt — file read

- `keyFile` (line 25): ok
- `apiKey` (line 27): ok
- `setApiKey` (line 29): ok
- `write` (line 40): ok
- `requestBody` (line 46): ok
- `readReply` (line 61): ok
- `errorMessage` (line 77): ok
- `send` (line 83): ok
- `parse` (line 124): ok

### app/src/main/java/com/ios/safari/engine/FilterEngine.kt — file read

- `add` (line 29): ok
- `plainHost` (line 39): ok
- `bestToken` (line 47): ok
- `load` (line 83): bug — rules meant for other browsers are loaded
- `parseCosmetic` (line 108): ok
- `isSimple` (line 137): ok
- `parseNetwork` (line 140): ok
- `match` (line 210): ok
- `find` (line 216): ok
- `ok` (line 220): ok
- `matches` (line 243): ok
- `glob` (line 258): ok
- `cosmeticsOff` (line 278): ok
- `pageSelectors` (line 281): ok
- `genericMatches` (line 290): ok
- `allowedOn` (line 296): ok
- `chain` (line 299): ok
- `isSubdomain` (line 302): ok
- `bit` (line 306): ok
- `guessType` (line 317): ok

### app/src/main/java/com/ios/safari/engine/FilterUpdater.kt — file read

- `file` (line 24): ok
- `fresh` (line 27): ok
- `update` (line 33): ok

### app/src/main/java/com/ios/safari/engine/LocalDownload.kt — file read

- `parseDataUrl` (line 19): ok
- `fileName` (line 35): ok
- `save` (line 43): bug — empty file left behind when saving fails
- `js:note` (line 73): ok
- `blobReaderJs` (line 91): ok

### app/src/main/java/com/ios/safari/engine/NowPlaying.kt — file read

- `update` (line 22): ok
- `remove` (line 30): ok
- `removeIf` (line 34): ok
- `forgetPaused` (line 38): ok
- `prune` (line 46): ok
- `current` (line 50): ok
- `playing` (line 54): ok
- `isEmpty` (line 56): ok

### app/src/main/java/com/ios/safari/engine/OnlineWallpapers.kt — file read

- `isOnline` (line 43): ok
- `isDark` (line 45): ok
- `name` (line 48): ok
- `parse` (line 52): ok
- `folder` (line 55): ok
- `file` (line 57): ok
- `downloaded` (line 59): ok
- `catalog` (line 63): ok
- `thumbnail` (line 69): ok
- `download` (line 76): ok
- `remove` (line 79): ok
- `saveToPhotos` (line 84): ok
- `isPicture` (line 114): ok
- `fetch` (line 121): ok

### app/src/main/java/com/ios/safari/engine/PageWatcher.kt — file read

- `visibleText` (line 39): ok
- `fingerprint` (line 42): ok
- `workName` (line 46): ok
- `prefs` (line 47): ok
- `schedule` (line 49): ok
- `cancel` (line 59): ok
- `download` (line 65): ok
- `notifyChanged` (line 89): ok
- `doWork` (line 114): ok

### app/src/main/java/com/ios/safari/engine/PasswordScripts.kt — file read

- `js:visible` (line 10): ok
- `js:passwords` (line 11): ok
- `js:nameField` (line 12): ok
- `js:send` (line 19): ok
- `js:offer` (line 30): ok
- `fill` (line 48): ok
- `js:put` (line 51): ok

### app/src/main/java/com/ios/safari/engine/PlaybackService.kt — file read

- `onBind` (line 40): ok
- `onReceive` (line 44): ok
- `onCreate` (line 51): ok
- `onPlay` (line 58): ok
- `onPause` (line 59): ok
- `onStop` (line 60): ok
- `onSeekTo` (line 61): ok
- `onFastForward` (line 62): ok
- `onRewind` (line 63): ok
- `onCustomAction` (line 64): ok
- `onStartCommand` (line 74): ok
- `render` (line 91): ok
- `builder` (line 155): ok
- `enterForeground` (line 160): ok
- `press` (line 172): ok
- `action` (line 174): ok
- `holdAwake` (line 177): ok
- `onTaskRemoved` (line 190): ok
- `onDestroy` (line 192): ok

### app/src/main/java/com/ios/safari/engine/PullToRefresh.kt — file read

- `grab` (line 42): ok
- `drag` (line 49): ok
- `letGo` (line 54): ok
- `loadFinished` (line 62): ok
- `dismiss` (line 70): ok
- `reset` (line 76): ok
- `start` (line 85): ok
- `finish` (line 94): ok
- `moveTo` (line 102): ok
- `animateTo` (line 107): ok
- `onAnimationCancel` (line 116): ok
- `onAnimationEnd` (line 117): ok
- `limit` (line 123): ok
- `offsetFor` (line 125): ok
- `travelFor` (line 127): ok
- `now` (line 129): ok
- `rubberBand` (line 135): ok
- `rubberBandTravel` (line 139): ok

### app/src/main/java/com/ios/safari/engine/RangeDownload.kt — file read

- `stop` (line 50): ok
- `run` (line 56): ok
- `describe` (line 75): ok
- `reset` (line 78): ok
- `attempt` (line 86): ok
- `probe` (line 138): ok
- `split` (line 181): ok
- `work` (line 189): ok
- `retire` (line 227): ok
- `pause` (line 235): ok
- `fetch` (line 239): ok
- `close` (line 269): ok
- `connect` (line 275): ok
- `startFrom` (line 301): ok
- `totalFrom` (line 304): ok

### app/src/main/java/com/ios/safari/engine/SafariController.kt — file read

- `updateState` (line 196): ok
- `dismissOverlays` (line 215): ok
- `searchFromOutside` (line 225): ok
- `openFromWidget` (line 231): ok
- `showBlankTab` (line 269): ok
- `openUrlInActiveTab` (line 274): ok
- `openNewTab` (line 313): ok
- `selectTab` (line 357): ok
- `switchAdjacentTab` (line 377): ok
- `closeTab` (line 395): ok
- `showActiveTint` (line 440): ok
- `leavePageTools` (line 445): ok
- `undoCloseTab` (line 451): bug — restores into a deleted group; entry stays in Recently Closed
- `restoreClosedTab` (line 474): ok
- `closeAllVisibleTabs` (line 481): ok
- `togglePinTab` (line 506): ok
- `duplicateTab` (line 510): ok
- `sortVisibleTabs` (line 515): ok
- `onPasswordMessage` (line 549): ok
- `fillPassword` (line 574): ok
- `changeVault` (line 584): ok
- `keepOfferedPassword` (line 593): ok
- `neverSaveForOffer` (line 600): ok
- `storePassword` (line 606): ok
- `deletePassword` (line 611): ok
- `openPasswords` (line 613): ok
- `switchToPrivateMode` (line 622): ok
- `performPrivateSwitch` (line 638): ok
- `unlockPrivateTabs` (line 662): ok
- `groupTabsByTopic` (line 670): ok
- `saveUserScript` (line 697): ok
- `deleteUserScript` (line 705): ok
- `getUserScripts` (line 710): ok
- `summarizePage` (line 717): bug — late answer from another page or tab
- `createGroupWithTab` (line 735): ok
- `share` (line 751): ok
- `createTabGroup` (line 753): ok
- `selectTabGroup` (line 771): ok
- `deleteTabGroup` (line 795): ok
- `moveTabToGroup` (line 822): ok
- `leavePrivateSession` (line 838): ok
- `goBack` (line 853): ok
- `jumpHistory` (line 874): ok
- `goForward` (line 879): ok
- `reloadOrStop` (line 884): ok
- `toggleReaderMode` (line 894): bug — late answer applies after the tab has navigated
- `exitReaderMode` (line 916): ok
- `toggleListenToPage` (line 923): bug — late answer applies after the tab has navigated
- `cycleSpeechRate` (line 957): ok
- `startSpeaking` (line 965): ok
- `speakFrom` (line 991): ok
- `onStart` (line 1003): ok
- `onDone` (line 1005): ok
- `onError` (line 1010): ok
- `onSpeechEvent` (line 1013): ok
- `stopSpeaking` (line 1019): ok
- `startDistractionControl` (line 1027): ok
- `hideSelectedDistraction` (line 1035): ok
- `showHiddenItemsOnSite` (line 1049): ok
- `exitDistractionControl` (line 1061): ok
- `hiddenItemCountForCurrentSite` (line 1068): ok
- `startFindOnPage` (line 1075): ok
- `updateFindQuery` (line 1084): ok
- `findNextMatch` (line 1089): ok
- `closeFindOnPage` (line 1093): ok
- `adjustCurrentSiteZoom` (line 1101): ok
- `currentZoomPercent` (line 1113): ok
- `asShown` (line 1119): ok
- `toggleDesktopSite` (line 1122): bug — desktop choice leaks to other sites
- `translateCurrentPage` (line 1138): ok
- `printCurrentPage` (line 1146): ok
- `isUrlBookmarked` (line 1153): ok
- `addOrUpdateBookmark` (line 1155): bug — host:port address not given https://
- `exportPage` (line 1179): ok
- `moveFavorite` (line 1183): ok
- `bookmarkTabs` (line 1196): ok
- `deleteBookmark` (line 1213): ok
- `deleteBookmarkFolder` (line 1218): ok
- `createBookmarkFolder` (line 1228): ok
- `addToReadingList` (line 1234): ok
- `toggleReadingListRead` (line 1251): ok
- `deleteReadingListItem` (line 1257): ok
- `clearHistory` (line 1261): ok
- `deleteHistoryItem` (line 1281): ok
- `clearRecentSearches` (line 1285): ok
- `deleteDownload` (line 1290): ok
- `clearDownloads` (line 1298): ok
- `tidyDownloads` (line 1304): ok
- `showToast` (line 1323): ok
- `pauseDownload` (line 1325): ok
- `resumeDownload` (line 1327): ok
- `retryDownload` (line 1331): ok
- `scheduleDownloadPoll` (line 1345): ok
- `pollDownloads` (line 1350): ok
- `applyDownloadSnapshots` (line 1362): ok
- `syncDownloads` (line 1366): ok
- `publishDownloads` (line 1370): ok
- `watchHoursFor` (line 1385): ok
- `setPageWatch` (line 1388): ok
- `restoreBackup` (line 1413): ok
- `confirmIdentity` (line 1423): ok
- `updateSettings` (line 1427): ok
- `applySettings` (line 1434): ok
- `updateStartPage` (line 1443): ok
- `resetStartPageDefaults` (line 1447): ok
- `isAdBlockPausedForUrl` (line 1454): ok
- `toggleAdBlockForCurrentSite` (line 1460): ok
- `removeAllowlistedDomain` (line 1479): ok
- `addCustomBlockedDomain` (line 1489): ok
- `removeCustomBlockedDomain` (line 1501): ok
- `toggleAdaptiveDarkForCurrentSite` (line 1507): ok
- `isAdaptiveDarkActiveOnCurrentSite` (line 1540): ok
- `shareCurrentPage` (line 1545): ok
- `updateTab` (line 1549): ok
- `recordHistory` (line 1555): ok
- `applyAutoClosePolicy` (line 1574): bug — private tabs' addresses written to Recently Closed, which is saved
- `getSettings` (line 1601): ok
- `isDarkModeEffective` (line 1603): ok
- `getHiddenSelectorsForHost` (line 1609): ok
- `getZoomForHost` (line 1612): ok
- `getDesktopForHost` (line 1615): ok
- `getAllowlistedAdBlockDomains` (line 1618): ok
- `getCustomBlockedDomains` (line 1621): ok
- `isAdaptiveDarkAllowedForHost` (line 1624): ok
- `onPageUrlChanged` (line 1630): ok
- `onPageTitleChanged` (line 1634): ok
- `onPageFinished` (line 1638): ok
- `onThemeColorDetected` (line 1643): ok
- `onTrackerBlocked` (line 1652): ok
- `flushBlockedRecords` (line 1662): ok
- `onScrollChanged` (line 1672): ok
- `onOpenNewTab` (line 1690): ok
- `onOpenPopup` (line 1695): ok
- `onClosePopup` (line 1712): ok
- `onShowJsDialog` (line 1718): ok
- `onShowContextMenu` (line 1722): ok
- `onDownloadStarted` (line 1726): ok
- `onShowFileChooser` (line 1743): ok
- `onRequestSystemPermissions` (line 1747): ok
- `onShowFullscreenVideo` (line 1751): ok
- `onHideFullscreenVideo` (line 1755): ok
- `onFindMatchUpdated` (line 1759): ok
- `onDistractionSelectorPicked` (line 1764): ok
- `onAppForeground` (line 1770): ok
- `onAppBackgrounded` (line 1772): ok
- `shutdown` (line 1784): ok

### app/src/main/java/com/ios/safari/engine/SafariScripts.kt — file read

- `js:rgba` (line 24): ok
- `js:over` (line 31): ok
- `js:stuck` (line 39): ok
- `js:header` (line 46): ok
- `buildCosmeticAdBlockJs` (line 67): bug — syntax error when cookie banner blocking is on
- `buildFilterListJs` (line 103): bug — YouTube host check never matches
- `js:add` (line 118): ok
- `js:scan` (line 123): ok
- `js:note` (line 126): ok
- `js:skipVideoAd` (line 136): ok
- `js:cleanText` (line 235): ok
- `buildErrorPageJs` (line 315): bug — syntax error, the error page never shows
- `js:add` (line 322): ok
- `buildApplyHiddenSelectorsJs` (line 329): ok
- `js:cssPath` (line 357): ok

### app/src/main/java/com/ios/safari/engine/SafariWebView.kt — file read

- `dispatchTouchEvent` (line 18): ok
- `onScrollChanged` (line 36): ok
- `onOverScrolled` (line 43): ok
- `onDetachedFromWindow` (line 48): ok
- `onTouchEvent` (line 56): ok
- `startPull` (line 96): ok
- `endPull` (line 104): ok

### app/src/main/java/com/ios/safari/engine/SafariWebViewManager.kt — file read

- `getUserScripts` (line 81): ok
- `getSettings` (line 82): ok
- `isDarkModeEffective` (line 83): ok
- `getHiddenSelectorsForHost` (line 84): ok
- `getZoomForHost` (line 85): ok
- `getDesktopForHost` (line 86): ok
- `getAllowlistedAdBlockDomains` (line 87): ok
- `getCustomBlockedDomains` (line 88): ok
- `isAdaptiveDarkAllowedForHost` (line 89): ok
- `onPageUrlChanged` (line 90): ok
- `onPageTitleChanged` (line 91): ok
- `onPageFinished` (line 92): ok
- `onThemeColorDetected` (line 93): ok
- `onTrackerBlocked` (line 94): ok
- `onScrollChanged` (line 95): ok
- `onOpenNewTab` (line 96): ok
- `onOpenPopup` (line 98): ok
- `onClosePopup` (line 99): ok
- `onShowJsDialog` (line 100): ok
- `onShowContextMenu` (line 101): ok
- `onDownloadStarted` (line 102): ok
- `onShowFileChooser` (line 103): ok
- `onRequestSystemPermissions` (line 104): ok
- `onShowFullscreenVideo` (line 105): ok
- `onHideFullscreenVideo` (line 106): ok
- `onFindMatchUpdated` (line 107): ok
- `onDistractionSelectorPicked` (line 108): ok
- `onPasswordMessage` (line 110): ok
- `clearSavedIcons` (line 119): ok
- `takeCrashLoop` (line 143): ok
- `dropDeadWebView` (line 149): ok
- `getOrCreateWebView` (line 191): ok
- `getExistingWebView` (line 203): ok
- `hasBottomBar` (line 217): ok
- `bottomBarColor` (line 222): ok
- `liftBars` (line 224): ok
- `setBarLift` (line 240): ok
- `checkBottomBar` (line 247): ok
- `forgetBottomBarOnNewSite` (line 262): ok
- `saveHistory` (line 272): ok
- `saveAllHistory` (line 293): ok
- `restoreHistory` (line 296): ok
- `pruneHistory` (line 316): ok
- `clearSavedHistory` (line 322): ok
- `changeUserAgent` (line 332): ok
- `usePrivateProfile` (line 342): ok
- `wipePrivateProfile` (line 356): ok
- `cookieManagerFor` (line 364): ok
- `isAllowlisted` (line 371): ok
- `syncYouTubeShield` (line 376): ok
- `syncSocialShield` (line 391): ok
- `syncSpotifyShield` (line 404): ok
- `syncShieldScripts` (line 419): ok
- `createWebView` (line 426): unsure — a failed load is still added to History
- `saveBlob` (line 462): ok
- `hideRulesFor` (line 472): ok
- `onDistractionSelected` (line 480): ok
- `onReceivedError` (line 546): ok
- `onRenderProcessGone` (line 550): ok
- `shouldInterceptRequest` (line 555): ok
- `shouldOverrideUrlLoading` (line 589): ok
- `onPageStarted` (line 650): ok
- `doUpdateVisitedHistory` (line 671): ok
- `onPageCommitVisible` (line 685): ok
- `onPageFinished` (line 692): ok
- `onReceivedSslError` (line 753): ok
- `onProgressChanged` (line 787): ok
- `onReceivedTitle` (line 798): ok
- `onReceivedIcon` (line 804): ok
- `onCreateWindow` (line 816): ok
- `onCloseWindow` (line 845): ok
- `onJsAlert` (line 850): ok
- `onJsConfirm` (line 862): ok
- `onJsPrompt` (line 874): ok
- `onGeolocationPermissionsShowPrompt` (line 893): ok
- `onPermissionRequest` (line 916): ok
- `onShowFileChooser` (line 955): ok
- `onShowCustomView` (line 968): ok
- `onHideCustomView` (line 974): ok
- `applySettingsToWebView` (line 983): ok
- `applyWebTheme` (line 1023): ok
- `shouldDarken` (line 1028): ok
- `applyAdaptiveDark` (line 1035): ok
- `sampleTopColor` (line 1054): ok
- `applyColorScheme` (line 1072): ok
- `userAgentFor` (line 1085): ok
- `applyHostOverrides` (line 1095): ok
- `applyAllSettings` (line 1108): ok
- `loadUrl` (line 1118): ok
- `reload` (line 1127): ok
- `stopLoading` (line 1131): ok
- `goBack` (line 1135): ok
- `goForward` (line 1137): ok
- `goToHistoryIndex` (line 1139): ok
- `goBy` (line 1143): bug — Back carries desktop mode to other sites
- `setZoom` (line 1160): ok
- `setDesktopMode` (line 1164): ok
- `findOnPage` (line 1172): ok
- `countOnPage` (line 1178): ok
- `evaluate` (line 1186): ok
- `tapCentre` (line 1191): ok
- `findNext` (line 1201): ok
- `clearFind` (line 1205): ok
- `extractReaderArticle` (line 1209): ok
- `setDistractionControl` (line 1252): ok
- `animateHideDistraction` (line 1258): ok
- `clearHiddenDistractions` (line 1262): ok
- `printCurrentPage` (line 1266): ok
- `exportPage` (line 1273): ok
- `getSslDetails` (line 1282): bug — a site continued past a bad certificate shows as secure later
- `refreshPageEnhancements` (line 1300): ok
- `captureThumbnail` (line 1315): ok
- `enqueueDownload` (line 1335): bug — data: downloads always fail
- `saveLocalDownload` (line 1381): ok
- `destroyTabWebView` (line 1398): ok
- `clearAllWebsiteData` (line 1424): ok
- `destroyAll` (line 1436): ok
- `syncHistoryStacks` (line 1440): ok
- `updateLiveState` (line 1456): ok
- `darkenedColor` (line 1463): ok

### app/src/main/java/com/ios/safari/engine/ShieldScripts.kt — file read

- `js:prune` (line 14): ok
- `socialOrigins` (line 52): ok
- `clean` (line 64): ok

### app/src/main/java/com/ios/safari/engine/SitePermissions.kt — file read

- `protectedMedia` (line 13): ok
- `isStreamingSite` (line 26): ok
- `supported` (line 29): ok
- `describe` (line 38): ok
- `grantable` (line 48): ok

### app/src/main/java/com/ios/safari/engine/TvCast.kt — file read

- `startSearch` (line 57): ok
- `onServiceFound` (line 61): ok
- `onServiceLost` (line 65): ok
- `onDiscoveryStarted` (line 69): ok
- `onDiscoveryStopped` (line 70): ok
- `onStartDiscoveryFailed` (line 71): ok
- `onStopDiscoveryFailed` (line 74): ok
- `stopSearch` (line 81): ok
- `resolveNext` (line 89): ok
- `onServiceResolved` (line 94): ok
- `onResolveFailed` (line 108): ok
- `send` (line 116): ok
- `stop` (line 141): ok
- `checkClientTrusted` (line 167): ok
- `checkServerTrusted` (line 168): ok
- `getAcceptedIssuers` (line 169): ok
- `close` (line 188): ok
- `say` (line 192): ok
- `ask` (line 195): ok
- `await` (line 198): ok
- `running` (line 211): ok
- `launch` (line 217): ok
- `playLink` (line 226): ok
- `playYouTube` (line 241): ok
- `stopApp` (line 252): ok
- `play` (line 278): ok
- `post` (line 303): ok

### app/src/main/java/com/ios/safari/engine/Vpn.kt — file read

- `getName` (line 46): ok
- `onStateChange` (line 49): ok
- `backend` (line 56): ok
- `file` (line 59): ok
- `prefs` (line 61): ok
- `savedConfig` (line 64): ok
- `restoreConfig` (line 67): ok
- `refresh` (line 71): ok
- `import` (line 80): ok
- `remove` (line 102): ok
- `connect` (line 111): ok
- `awaitHandshake` (line 139): ok
- `disconnect` (line 160): ok
- `restore` (line 175): ok
- `holdsBackgroundTraffic` (line 192): ok
- `whenReady` (line 196): ok
- `finishRestore` (line 200): ok
- `holdPages` (line 209): ok

### app/src/main/java/com/ios/safari/engine/VpnConfig.kt — file read

- `parse` (line 11): ok
- `server` (line 25): ok

### app/src/main/java/com/ios/safari/input/BrowserCommand.kt — file read

- `from` (line 35): ok

### app/src/main/java/com/ios/safari/input/BrowserInput.kt — file read

- `onKey` (line 28): ok
- `remoteKey` (line 47): ok
- `videoKey` (line 61): ok
- `mediaKey` (line 81): ok
- `escape` (line 96): ok
- `run` (line 112): ok
- `sheet` (line 117): ok
- `library` (line 121): ok
- `leaveOverlays` (line 125): ok
- `editAddress` (line 170): ok
- `stepTab` (line 176): ok
- `onTouch` (line 190): ok
- `longPress` (line 209): ok
- `send` (line 211): ok
- `openBehind` (line 221): ok
- `onGenericMotion` (line 244): ok

### app/src/main/java/com/ios/safari/input/InputDevices.kt — file read

- `isRemoteFirst` (line 12): ok
- `fromRemote` (line 23): ok

### app/src/main/java/com/ios/safari/input/PointerMotion.kt — file read

- `stepDp` (line 11): ok
- `move` (line 14): ok

### app/src/main/java/com/ios/safari/input/RemotePointer.kt — file read

- `onKey` (line 33): ok
- `press` (line 66): ok
- `dismiss` (line 81): ok
- `show` (line 90): ok
- `touch` (line 104): ok
- `wheel` (line 111): ok
- `at` (line 160): ok
- `onDraw` (line 166): ok

### app/src/main/java/com/ios/safari/input/ShortcutList.kt — file read

- `group` (line 9): ok
- `item` (line 12): ok

### app/src/main/java/com/ios/safari/ui/SafariBrowserApp.kt — file read

- `SafariBrowserApp` (line 133): bug — address screen Bookmarks/History segment opens the homepage
- `neighbour` (line 330): ok
- `dragTabs` (line 335): ok
- `releaseTabs` (line 341): ok
- `SafariContextMenuOverlay` (line 1447): ok

### app/src/main/java/com/ios/safari/ui/components/BookmarkFolderRows.kt — file read

- `folderTitle` (line 20): ok
- `DeleteFolderRow` (line 24): ok

### app/src/main/java/com/ios/safari/ui/components/Bounce.kt — file read

- `Modifier.iosBounce` (line 28): ok
- `onPreScroll` (line 37): ok
- `onPostScroll` (line 46): ok
- `settle` (line 52): ok
- `onPreFling` (line 57): ok
- `onPostFling` (line 63): ok

### app/src/main/java/com/ios/safari/ui/components/CastPanel.kt — file read

- `CastPanel` (line 35): ok
- `CastRow` (line 74): ok
- `Spinner` (line 88): ok

### app/src/main/java/com/ios/safari/ui/components/CondensedLight.kt — file read

- `ContourGlowOverlay` (line 14): ok

### app/src/main/java/com/ios/safari/ui/components/DropMorph.kt — file read

- `spot` (line 39): ok
- `rememberDrop` (line 45): ok
- `Modifier.dropFrom` (line 64): ok
- `Modifier.dropRows` (line 99): ok

### app/src/main/java/com/ios/safari/ui/components/Effects.kt — file read

- `captureWindow` (line 69): ok
- `rememberReveal` (line 95): ok
- `RevealOverlay` (line 118): ok
- `toastIcon` (line 130): ok
- `SafariToast` (line 141): ok
- `DownloadFlight` (line 179): ok

### app/src/main/java/com/ios/safari/ui/components/FavoriteTile.kt — file read

- `FavoriteTile` (line 33): ok

### app/src/main/java/com/ios/safari/ui/components/Frost.kt — file read

- `CountAsOpenMenu` (line 49): ok
- `rememberBackdrop` (line 73): ok
- `Modifier.backdropSource` (line 82): ok
- `Modifier.backdropBlur` (line 97): ok
- `Modifier.liquidPopup` (line 139): ok

### app/src/main/java/com/ios/safari/ui/components/GlasmioGlass.kt — file read

- `DrawScope.drawBackdrop` (line 34): ok
- `Modifier.glasmioGlass` (line 59): ok

### app/src/main/java/com/ios/safari/ui/components/GlasmioKit.kt — file read

- `usesGlasmio` (line 30): ok
- `GlasmioSkin` (line 34): ok
- `DrawScope.drawBackdrop` (line 42): ok
- `Modifier.glasmioOver` (line 58): ok

### app/src/main/java/com/ios/safari/ui/components/GlassOptics.kt — file read

- `glassShader` (line 76): ok
- `glassOptics` (line 85): ok

### app/src/main/java/com/ios/safari/ui/components/GlowControls.kt — file read

- `DropdownMenuItem` (line 17): ok
- `TextButton` (line 41): ok

### app/src/main/java/com/ios/safari/ui/components/IosComponents.kt — file read

- `Modifier.toolbarShadowLine` (line 117): ok
- `Modifier.toolbarRim` (line 133): ok
- `vertical` (line 135): ok
- `LiquidGlassSurface` (line 165): ok
- `slidAlpha` (line 182): ok
- `LiquidGlassCircleButton` (line 280): ok
- `Modifier.iosBounceClick` (line 307): ok
- `IosToggleSwitch` (line 346): ok
- `settle` (line 371): ok
- `IosGlassSlider` (line 459): ok
- `report` (line 489): ok
- `IosSegmentedControl` (line 536): ok
- `SheetColors` (line 591): ok
- `IosBottomSheetOverlay` (line 601): ok
- `IosAlertDialog` (line 719): ok
- `IosInsetGroup` (line 812): ok
- `IosRow` (line 851): ok
- `IosDivider` (line 928): ok
- `SafariWallpaperBackground` (line 957): ok
- `SiteMonogramAvatar` (line 1056): ok
- `IosDropdownMenu` (line 1109): ok

### app/src/main/java/com/ios/safari/ui/components/IosIndication.kt — file read

- `highlightShape` (line 41): ok
- `menuHighlight` (line 51): ok
- `create` (line 65): ok
- `onPointerEvent` (line 91): ok
- `onCancelPointerInput` (line 100): ok
- `onAttach` (line 102): ok
- `ContentDrawScope.draw` (line 133): ok

### app/src/main/java/com/ios/safari/ui/components/LandscapeBars.kt — file read

- `HideStatusBar` (line 19): ok

### app/src/main/java/com/ios/safari/ui/components/LensGlass.kt — file read

- `rememberLensSource` (line 29): ok
- `Modifier.lensSource` (line 35): ok
- `Modifier.lensGlass` (line 46): ok
- `DrawScope.knobLens` (line 71): ok

### app/src/main/java/com/ios/safari/ui/components/LiquidGlass.kt — file read

- `rubberBand` (line 34): ok
- `Modifier.liquidPress` (line 42): ok

### app/src/main/java/com/ios/safari/ui/components/LiquidMotion.kt — file read

- `step` (line 29): ok
- `soft` (line 87): ok
- `reset` (line 108): ok
- `step` (line 117): ok
- `centre` (line 211): ok
- `tabAt` (line 212): ok
- `travel` (line 214): ok
- `layout` (line 221): ok
- `pullTo` (line 231): ok
- `along` (line 233): ok
- `press` (line 246): ok
- `move` (line 261): ok
- `release` (line 273): ok
- `select` (line 286): ok
- `step` (line 293): ok

### app/src/main/java/com/ios/safari/ui/components/LiquidTabs.kt — file read

- `kick` (line 44): ok
- `show` (line 49): ok
- `run` (line 54): ok
- `rememberLiquidTabs` (line 68): ok
- `Modifier.liquidBar` (line 79): ok
- `Modifier.liquidTabGestures` (line 88): ok
- `LiquidTabLens` (line 135): ok

### app/src/main/java/com/ios/safari/ui/components/MenuDropPath.kt — file read

- `menuDropPath` (line 13): ok
- `x` (line 17): ok
- `y` (line 18): ok
- `mix` (line 27): ok

### app/src/main/java/com/ios/safari/ui/components/MenuMorph.kt — file read

- `smooth` (line 31): ok
- `pillAlpha` (line 37): ok
- `sideAlpha` (line 40): ok
- `drop` (line 51): ok

### app/src/main/java/com/ios/safari/ui/components/PadToolbar.kt — file read

- `PadButton` (line 68): ok
- `PadToolbar` (line 88): ok
- `landscapeSideInset` (line 149): ok
- `PadTabStrip` (line 158): ok

### app/src/main/java/com/ios/safari/ui/components/PopupGlass.kt — file read

- `DrawScope.shadowPaint` (line 65): ok
- `DrawScope.drawOutside` (line 70): ok
- `DrawScope.drawGlassShadow` (line 75): ok
- `popupShadowAlpha` (line 80): ok
- `Modifier.glassShadow` (line 86): ok
- `Modifier.glassRim` (line 93): ok
- `popupBlurs` (line 112): ok
- `Modifier.popupGlass` (line 120): ok
- `Modifier.glassCardShadow` (line 147): ok
- `Modifier.glassCard` (line 150): ok
- `calculatePosition` (line 159): ok
- `GlassMenuPopup` (line 167): ok

### app/src/main/java/com/ios/safari/ui/components/PullSpinner.kt — file read

- `PullSpinner` (line 35): ok

### app/src/main/java/com/ios/safari/ui/components/Reorder.kt — file read

- `List<T>.moved` (line 30): ok
- `ReorderColumn` (line 38): ok

### app/src/main/java/com/ios/safari/ui/components/SafariAddressChrome.kt — file read

- `SafariAddressChrome` (line 118): bug — fixed. Vertical swipe kept the old layout rule after the layout changed
- `BottomNavigationGlassPill` (line 619): ok
- `SafariOmniboxOverlay` (line 710): ok
- `FindOnPageBar` (line 1042): ok
- `DistractionControlBar` (line 1102): ok
- `webBottomInset` (line 1148): ok
- `SuggestionHeader` (line 1158): ok
- `SuggestionRow` (line 1169): ok
- `compactBarInset` (line 1195): ok

### app/src/main/java/com/ios/safari/ui/components/TabTransitions.kt — file read

- `NeighbourTabPage` (line 21): ok

### app/src/main/java/com/ios/safari/ui/components/TabsMenu.kt — file read

- `MenuRow` (line 54): ok
- `AddressMenu` (line 74): ok
- `act` (line 85): ok
- `NewTabGroupDialog` (line 141): ok
- `TabsMenu` (line 171): ok
- `act` (line 176): ok

### app/src/main/java/com/ios/safari/ui/components/VerticalTabsRail.kt — file read

- `VerticalTabsRail` (line 51): ok

### app/src/main/java/com/ios/safari/ui/components/VideoControls.kt — file read

- `js:area` (line 134): ok
- `float` (line 154): ok
- `js:area` (line 155): ok
- `playingSize` (line 207): ok
- `pipRatio` (line 214): ok
- `boost` (line 223): ok
- `command` (line 239): ok
- `parse` (line 241): ok
- `clock` (line 247): ok
- `pressGlow` (line 268): ok
- `VideoPlayer` (line 293): ok
- `PlayerGlass` (line 333): ok
- `GlassButton` (line 346): ok
- `Icon` (line 366): ok
- `DrawScope.play` (line 368): ok
- `DrawScope.pause` (line 376): ok
- `DrawScope.skip` (line 382): ok
- `DrawScope.close` (line 396): ok
- `DrawScope.pip` (line 403): ok
- `DrawScope.airplay` (line 422): ok
- `DrawScope.gauge` (line 440): ok
- `DrawScope.speaker` (line 452): ok
- `VideoControls` (line 474): ok
- `run` (line 524): ok
- `SkipControl` (line 661): ok
- `VolumeBar` (line 671): ok
- `DrawScope.track` (line 725): ok
- `Scrubber` (line 732): unsure — dragging on a live stream seeks to the start (traced; reported to the Picture in Picture thread, which owns this file)
- `dot` (line 790): ok
- `round` (line 793): ok
- `at` (line 836): ok
- `mix` (line 843): ok
- `Drop.bounds` (line 853): ok
- `Drop.shape` (line 863): ok
- `add` (line 875): ok
- `on` (line 881): ok
- `SpeedMenu` (line 899): ok

### app/src/main/java/com/ios/safari/ui/components/VoiceSearch.kt — file read

- `VoiceSearchOverlay` (line 61): bug — fixed. Mic button did nothing after the permission was refused
- `nextService` (line 92): ok
- `onReadyForSpeech` (line 117): ok
- `onBeginningOfSpeech` (line 118): ok
- `onRmsChanged` (line 119): ok
- `onBufferReceived` (line 120): ok
- `onEndOfSpeech` (line 121): ok
- `onEvent` (line 122): ok
- `onPartialResults` (line 124): ok
- `onResults` (line 129): ok
- `onError` (line 139): ok

### app/src/main/java/com/ios/safari/ui/components/Wallpapers.kt — file read

- `isPhoto` (line 37): ok
- `file` (line 39): ok
- `save` (line 42): bug — fixed. A failed write deleted the old photo wallpaper first
- `PhotoWallpaperBackground` (line 78): ok
- `OnlineWallpaperBackground` (line 97): ok
- `isColor` (line 120): ok
- `id` (line 122): ok
- `rgb` (line 124): ok
- `isDark` (line 128): ok
- `linear` (line 129): ok
- `isDarkWallpaper` (line 138): ok
- `DrawScope.ridge` (line 140): ok
- `DrawScope.drawScene` (line 157): ok
- `next` (line 189): ok

### app/src/main/java/com/ios/safari/ui/components/WebScrollIndicator.kt — file read

- `WebScrollIndicator` (line 45): ok

### app/src/main/java/com/ios/safari/ui/icons/SafariIcons.kt — file read

- `SafariGlyph` (line 50): ok
- `roundedPath` (line 69): ok
- `toward` (line 70): ok
- `shieldPath` (line 94): ok
- `DrawScope.drawGlyph` (line 106): ok
- `x` (line 113): ok
- `y` (line 114): ok
- `p` (line 115): ok
- `SafariCompassLogo` (line 759): ok

### app/src/main/java/com/ios/safari/ui/screens/ReaderModeView.kt — file read

- `ReaderModeView` (line 68): ok
- `ReaderImage` (line 399): ok
- `loadArticleImage` (line 413): ok
- `InputStream.readAtMost` (line 433): ok

### app/src/main/java/com/ios/safari/ui/screens/SafariHomeHub.kt — file read

- `SafariHomeHub` (line 120): ok
- `TopHomeSegmentPill` (line 324): ok
- `StartPageGridContent` (line 383): ok
- `entry` (line 561): ok
- `RecentlyViewedGroupCard` (line 791): ok
- `label` (line 858): ok
- `BookmarksReferenceContent` (line 877): ok
- `ReadingListReferenceContent` (line 1042): ok
- `HistoryReferenceContent` (line 1120): ok
- `TopicsFannedRow` (line 1201): unsure — shows two hard-coded topics ("Google Services", "Technology") that open the first bookmark or reading item. Changing it changes the feature

### app/src/main/java/com/ios/safari/ui/screens/StartPageView.kt — file read

- `StartPageView` (line 67): unsure — dead code, never called (SafariHomeHub is used). Left in place

### app/src/main/java/com/ios/safari/ui/screens/TabOverviewScreen.kt — file read

- `TabOverviewScreen` (line 174): ok
- `isStart` (line 266): ok
- `canZoom` (line 267): ok
- `newTab` (line 270): ok
- `expand` (line 296): ok
- `tabsFor` (line 349): ok
- `nextSlot` (line 915): ok
- `MiniStartPage` (line 926): ok
- `GroupCarousel` (line 1007): ok
- `width` (line 1015): ok
- `center` (line 1016): ok
- `MenuHeading` (line 1183): ok
- `MenuRow` (line 1193): ok
- `PrivateIntro` (line 1213): ok
- `TabOverviewCard` (line 1234): ok
- `pick` (line 1352): ok
- `PrivateLockedContent` (line 1386): ok

### app/src/main/java/com/ios/safari/ui/screens/TopicPage.kt — file read

- `TopicPage` (line 50): ok
- `round` (line 73): ok
- `entry` (line 79): ok
- `viewedAgo` (line 136): ok

### app/src/main/java/com/ios/safari/ui/sheets/AddToHomeSheet.kt — file read

- `AddToHomeSheet` (line 52): ok

### app/src/main/java/com/ios/safari/ui/sheets/AppIconPicker.kt — file read

- `component` (line 40): ok
- `currentAppIcon` (line 59): ok
- `setAppIcon` (line 66): ok
- `set` (line 67): ok
- `AppIconPicker` (line 75): ok

### app/src/main/java/com/ios/safari/ui/sheets/BackupSettings.kt — file read

- `BackupSettingsGroup` (line 45): unsure — if the screen is rebuilt while the system file picker is open, the typed password resets to empty; a late result could then write an unencrypted backup. Not reproduced, left alone
- `forget` (line 68): ok
- `open` (line 76): ok
- `chooseFile` (line 129): ok
- `SecretField` (line 236): ok

### app/src/main/java/com/ios/safari/ui/sheets/CustomizeMenuSheet.kt — file read

- `byId` (line 63): ok
- `CustomizeMenuSheetContent` (line 68): ok
- `MenuCard` (line 102): ok
- `MenuEditRow` (line 114): ok

### app/src/main/java/com/ios/safari/ui/sheets/CustomizeStartPageSheet.kt — file read

- `sectionTitle` (line 74): ok
- `StartPageConfig.isShown` (line 83): ok
- `StartPageConfig.shown` (line 92): ok
- `CustomizeStartPageSheetContent` (line 102): ok
- `ColourPicker` (line 233): ok
- `colour` (line 248): ok
- `push` (line 249): ok
- `ColourTrack` (line 286): ok

### app/src/main/java/com/ios/safari/ui/sheets/DownloadsSheet.kt — file read

- `DownloadsSheetContent` (line 66): ok
- `DownloadRow` (line 165): ok
- `RowButton` (line 267): ok

### app/src/main/java/com/ios/safari/ui/sheets/ExtensionSheets.kt — file read

- `Field` (line 43): ok
- `Action` (line 62): ok
- `ExtensionsSheetContent` (line 73): ok
- `SummarySheetContent` (line 160): ok

### app/src/main/java/com/ios/safari/ui/sheets/FloatingPageMenuPopover.kt — file read

- `FloatingPageMenuPopover` (line 108): ok
- `run` (line 168): ok
- `toggle` (line 169): ok
- `dim` (line 171): ok
- `submenu` (line 174): ok
- `row` (line 203): ok
- `rest` (line 280): ok
- `outline` (line 425): ok
- `PopoverRow` (line 524): ok
- `PopoverZoomRow` (line 554): ok
- `step` (line 562): ok
- `PopoverGroupDivider` (line 573): ok

### app/src/main/java/com/ios/safari/ui/sheets/OnlineWallpaperGallery.kt — file read

- `OnlineWallpaperGallery` (line 63): ok
- `back` (line 78): ok
- `Thumbnail` (line 159): ok
- `WallpaperDetail` (line 168): ok
- `fetchThen` (line 181): ok
- `saveToPhotos` (line 192): ok

### app/src/main/java/com/ios/safari/ui/sheets/PasswordsUi.kt — file read

- `copySecret` (line 48): ok
- `TextAction` (line 59): ok
- `Field` (line 70): ok
- `PasswordsSheetContent` (line 88): bug — fixed. Typing "http://x.com" as the site saved the host as "http:"
- `PasswordCard` (line 174): ok

### app/src/main/java/com/ios/safari/ui/sheets/SafariSettingsSheet.kt — file read

- `SafariSettingsSheetContent` (line 54): ok
- `setHomepage` (line 77): ok
- `TabLayoutOption` (line 580): ok

### app/src/main/java/com/ios/safari/ui/sheets/SafariSheets.kt — file read

- `SheetHeader` (line 77): ok
- `PageMenuSheetContent` (line 107): unsure — dead code, imported but never called. Left in place
- `QuickMenuTile` (line 400): ok
- `BookmarksSheetContent` (line 432): ok
- `PrivacyReportSheetContent` (line 765): ok
- `StatCard` (line 883): ok
- `TabGroupsSheetContent` (line 901): ok
- `SslInfoSheetContent` (line 1016): ok
- `QrCodeSheetContent` (line 1078): ok
- `ReaderOptionsSheetContent` (line 1113): ok
- `ClearHistorySheetContent` (line 1187): ok
- `HistoryStackSheetContent` (line 1217): ok
- `BookmarkEditorSheetContent` (line 1254): ok
- `nameOf` (line 1275): ok
- `iconOf` (line 1282): ok
- `place` (line 1289): ok
- `EditorHeader` (line 1374): ok
- `EditorField` (line 1395): ok

### app/src/main/java/com/ios/safari/ui/sheets/ShareSheet.kt — file read

- `targets` (line 79): ok
- `ShareSheetContent` (line 97): ok
- `send` (line 126): ok
- `start` (line 127): ok
- `Modifier.under` (line 191): ok
- `Action` (line 304): ok
- `CloseButton` (line 309): ok
- `Cell` (line 318): ok
- `RoundAction` (line 330): ok
- `ShareOverlay` (line 345): ok

### app/src/main/java/com/ios/safari/ui/sheets/SheetScaffold.kt — file read

- `SheetScaffold` (line 44): ok
- `SheetFrame` (line 64): ok
- `SheetIconButton` (line 91): ok
- `SheetTextButton` (line 114): ok

### app/src/main/java/com/ios/safari/ui/sheets/VpnSettings.kt — file read

- `VpnSettingsGroup` (line 20): ok

### app/src/main/java/com/ios/safari/ui/sheets/WidgetSettings.kt — file read

- `WidgetSettingsGroup` (line 23): ok
- `changed` (line 28): ok

### app/src/main/java/com/ios/safari/ui/theme/SafariTheme.kt — file read

- `iosSpring` (line 158): ok
- `PageTint` (line 268): ok
- `ProvideSafariTheme` (line 295): ok

### app/src/main/java/com/ios/safari/util/BrowserUtils.kt — file read

- `withScheme` (line 31): ok
- `isSameAddress` (line 35): ok
- `resolveInputToUrl` (line 43): ok
- `isLocalAddress` (line 70): ok
- `formatDisplayDomain` (line 76): ok
- `isGoogleHost` (line 87): ok
- `extractHost` (line 90): ok
- `isSecureUrl` (line 98): ok
- `parseHexColor` (line 100): ok
- `formatFileSize` (line 122): ok
- `describeDownload` (line 135): ok
- `describeProgress` (line 138): ok
- `formatDuration` (line 155): ok
- `formatDayBucket` (line 161): ok
- `startOfDay` (line 174): ok
- `generateQrCodeBitmap` (line 182): ok
- `buildTranslateUrl` (line 205): ok
- `fetchSearchSuggestions` (line 210): ok
- `parseSuggestionsJson` (line 231): ok

### app/src/main/java/com/ios/safari/util/FileTypes.kt — file read

- `accepted` (line 8): ok

### app/src/main/java/com/ios/safari/util/PageSummarizer.kt — file read

- `words` (line 13): ok
- `summarize` (line 16): ok

### app/src/main/java/com/ios/safari/util/QuickAnswer.kt — file read

- `of` (line 8): ok
- `format` (line 14): ok
- `conversion` (line 35): bug — fixed. A very small conversion showed as 0
- `sum` (line 55): ok
- `peek` (line 62): ok
- `expression` (line 63): ok
- `factor` (line 64): ok
- `term` (line 80): ok

### app/src/main/java/com/ios/safari/util/RecentTopics.kt — file read

- `from` (line 16): ok
- `site` (line 30): ok

### app/src/main/java/com/ios/safari/util/SpeechChunker.kt — file read

- `split` (line 6): ok

### app/src/main/java/com/ios/safari/util/TabTopicCategorizer.kt — file read

- `categorize` (line 21): bug — fixed. x.com matching also caught other hosts ending in x.com
- `groupByTopic` (line 30): ok

### app/src/main/java/com/ios/safari/widget/SafariWidgets.kt — file read

- `searchLayout` (line 47): ok
- `tileGrid` (line 54): ok
- `readingRows` (line 57): ok
- `favorites` (line 59): ok
- `blockedSince` (line 61): ok
- `read` (line 77): ok
- `tap` (line 84): ok
- `refresh` (line 95): ok
- `iconFile` (line 112): ok
- `draw` (line 114): ok
- `glass` (line 134): ok
- `views` (line 145): ok
- `search` (line 147): ok
- `logo` (line 167): ok
- `favorites` (line 183): ok
- `readingList` (line 211): ok
- `showEmpty` (line 227): ok
- `privacy` (line 234): ok
- `tileBitmap` (line 247): ok
- `redraw` (line 285): ok
- `onUpdate` (line 290): ok
- `onAppWidgetOptionsChanged` (line 292): ok

### app/src/main/java/com/ios/safari/widget/WidgetGlass.kt — file read

- `next` (line 32): ok
- `file` (line 37): ok
- `prefs` (line 38): ok
- `exists` (line 40): ok
- `picture` (line 42): ok
- `spots` (line 45): ok
- `restore` (line 48): ok
- `load` (line 54): ok
- `save` (line 58): ok
- `remove` (line 68): ok
- `spot` (line 72): ok
- `frosted` (line 76): ok
- `setFrosted` (line 78): ok
- `setSpot` (line 82): ok
- `slice` (line 94): ok
- `draw` (line 113): ok
- `wallpaperColours` (line 158): ok
- `seeThrough` (line 166): ok
- `render` (line 185): ok
- `rim` (line 212): ok
- `white` (line 217): ok

### app/src/main/java/dev/liquiddroid/portable/RuneBackdrop.kt — file read

- `rememberRuneBackdrop` (line 57): ok
- `Modifier.runeSource` (line 63): ok
- `create` (line 67): ok
- `update` (line 68): ok
- `InspectorInfo.inspectableProperties` (line 69): ok
- `replace` (line 80): ok
- `clear` (line 85): ok
- `release` (line 93): ok
- `onReset` (line 98): ok
- `onDetach` (line 99): ok
- `onGloballyPositioned` (line 101): ok
- `ContentDrawScope.draw` (line 106): ok
- `sourcePosition` (line 144): ok
- `recordAt` (line 148): ok
- `invalidate` (line 155): ok
- `Modifier.runeGlass` (line 160): ok

### tools/make_wallpapers.py — file read

- `rgb` (line 26): ok
- `ramp` (line 30): ok
- `mix` (line 40): ok
- `screen` (line 45): ok
- `smooth` (line 50): ok
- `noise` (line 55): ok
- `fbm` (line 68): ok
- `glow` (line 77): ok
- `flow` (line 84): ok
- `ridge_line` (line 110): ok
- `land` (line 117): ok
- `stars` (line 157): ok
- `night` (line 173): ok
- `mesh` (line 204): ok
- `glass` (line 222): ok
- `soft` (line 251): ok
- `L` (line 267): ok
- `recipes` (line 338): ok
- `add` (line 341): ok
- `is_dark` (line 357): ok
- `render` (line 364): ok
- `main` (line 378): ok

### tools/tv_banner.py — file read

- `svg_paths` (line 14): ok

### tools/widget_glass.py — file read

- `over` (line 27): ok
- `draw` (line 33): ok
- `nine_patch` (line 62): ok
