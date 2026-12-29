# Play Console forms: Modern Browser

Check each answer before submitting; the account owner is responsible for them.

## App content
- Privacy policy: https://gadgetcue.in/modernbrowser-privacy.html (publish it first)
- App access: all features work without sign-in
- Ads: no
- Content rating: utility / browser. Answer **yes** to unrestricted internet access
- Target audience: 18 and over (simplest), not designed for children
- News app: no. Government app: no. Financial features: none. Health features: none

## Data safety
- Collects or shares user data: **yes**
  - App activity > In-app search history: collected, processed ephemerally, optional
    (turn off Search Engine Suggestions), purpose: app functionality. Typed text goes to
    the chosen search engine. The developer receives nothing.
  - Not shared: searches the person runs themselves are a user-initiated transfer
- Data encrypted in transit: yes
- Account creation: none
- Location, camera and microphone are used only by websites the person opens and allows.
  Google's form excludes data from open-web browsing.

## Declarations
- Foreground service, data sync: "Keeps a download the person started running, with its progress
  in a notification." Needs a short screen recording: start a large download, press Home, open the
  notification.
- VPN, background media playback, accessibility, all-files access: not used

## Release
- Upload `ModernBrowser-0.20.0.aab` to Testing > Internal testing first
- Keep Play App Signing on. The upload key is keys/modern-browser-upload.jks in project files
- New personal accounts: closed test with 12 testers for 14 days, then apply for production
