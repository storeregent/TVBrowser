BrowseHere Android TV Browser
> Translated to English on 2026-12-03. Original wording: commit `8b55834`. Line numbers cited by older reports refer to that commit.

Reverse Engineering — Initial Technical Findings

Reference APK: Browser TV Web – BrowseHere
Version: 8.0.770
Package Name: "com.tcl.browser"
Version Code: 830770
APK Size: Approximately 7.5 MB
SHA-256: "b86673a53463d0e4f47bdc9b67c28a7fe86e1076b10fd04c93440bd63e217fad"

Analysis Type: Static APK Analysis
Important: The APK was not executed. The findings are based on inspection of the APK's manifest, DEX classes, resources, libraries and embedded strings.

---

1. Application Architecture

1. The application is based on a native Android architecture.
2. Main application class: "com.tcl.browser.Browser"
3. Main activity: "BrowserActivity"
4. The application uses Java-based Android code.
5. One "classes.dex" file was found in the APK.
6. No evidence of a Flutter, React Native or Electron architecture was found.
7. No bundled native ".so" library was found in the APK.
8. The application enables hardware acceleration.
9. The Android TV/Leanback launcher category is present in the manifest.

Initial assessment: This is a native Android browser, not a simple website wrapper.

2. Browser Engine

Strong evidence was found that the APK uses Android's built-in "android.webkit.WebView".

Related classes/APIs:

- "BrowserWebView"
- "BrowserWebViewFactory"
- "WebViewClient"
- "WebChromeClient"
- "CookieManager"
- "DownloadManager"

Additional WebView APIs:

- "onShowCustomView"
- "onDownloadStart"
- "shouldInterceptRequest"

This shows an architecture for website rendering, browser callbacks, downloads and custom full-screen content handling in the browser.

Important unknowns:

- Actual Chromium/WebView runtime version.
- JavaScript configuration.
- DOM storage settings.
- Cookie persistence configuration.
- Cache strategy.
- User-Agent customization.
- HTML5 video compatibility.
- Hardware-accelerated video playback behavior.

3. Tabs and Browser Management

The following classes were identified in the APK:

- "Tab"
- "TabControl"
- "Controller"
- "Bookmarks"
- "BrowserActivity"

This confirms a dedicated architecture for tab management and a browser controller.

Browser history, bookmarks and browser provider-related classes were also found.

The exact tab lifecycle, background tab behavior and memory management have not yet been verified by runtime testing.

4. Android TV Remote and Navigation

Custom TV interaction-related classes were found in the APK:

- "MouseControl"
- "PieControl"
- "PieMenu"
- "PieItem"

This indicates that the application has a custom interaction layer for the Android TV remote.

Possible functionality:

- Pointer/mouse navigation.
- Custom pie-style navigation menu.
- Remote-control based browser interaction.

The actual remote behavior must be tested on an Android TV device.

5. Networking Libraries

The following networking libraries were identified in the APK:

- OkHttp
- Okio
- OkGo ("com.lzy.okgo")
- Gson
- Apache HTTP legacy classes
- KSOAP2
- XML Pull Parser
- KXML2
- Android JSON APIs

Their possible use:

- HTTP requests.
- JSON data exchange.
- SOAP web-service communication.
- XML processing.
- Server responses handling.

These libraries are not paid services themselves. Several of them are open-source frameworks.

6. TCL Backend / External Services

The following endpoints were found in the APK's DEX strings:

Browser homepage/resources:

- "http://browser.tcloudfamily.com/tclbrowser/newtab.html"
- "http://browser.tcloudfamily.com/tclbrowser/tclindex.html"
- "http://browser.tcloudfamily.com/tclbrowser/browserZip.zip"

User-related service:

- "http://tvuser-ch.cedock.com/uc/json"
- "http://webservice.uc.tcl.com/insertUser"

Browser navigation/search configuration:

- "http://browsernav.api.my7v.com/tvbase/pageSearchApi/findPageConfig?"

SOAP service paths:

- "/TCLUserCollection/services/browserWebService?wsdl"
- "/TCLUserCollection/services/favoriateWebService?wsdl"
- "/TCLUserCollection/services/userWebService?wsdl"
- "/TCLUserCollection/services/userlogWebService?wsdl"

"SubmitDataService" and "LocalPageDownloadService" were also found among the related classes.

Important: Finding endpoints in the APK is not proof that they are currently operational. The actual requests and responses must be verified by runtime network inspection.

7. Homepage and Web Assets

Local HTML, CSS, JavaScript and image assets exist inside the APK.

Identified files:

- "assets/newtab.html"
- "assets/tclindex.html"
- "assets/tclindex_small_icon.html"
- "assets/css/golbal.css"
- "assets/css/header.css"
- "assets/html/"
- "assets/images/"

This shows that the homepage and some browser UI content are implemented with HTML/CSS/JavaScript.

Obfuscated/eval-packed code was also found in the new-tab JavaScript.

Possible architecture: Native Android browser shell + WebView + HTML/CSS/JavaScript based homepage.

8. Voice Search

The following Android speech recognition references were found in the APK:

- "startVoiceRecognizer"
- "android.speech.action.RECOGNIZE_SPEECH"
- "android.speech.extra.RESULTS"

This is evidence of an Android speech recognition integration.

But it was not verified which provider the voice recognition runs through, or whether there is a dependency on an external paid API.

9. Video Playback

The following evidence was found in the APK:

- Android WebView.
- WebChromeClient.
- "onShowCustomView".
- Custom full-screen content handling.

But no evidence of bundled video-player frameworks was found:

- ExoPlayer
- AndroidX Media3
- IJKPlayer
- Vitamio

No bundled native video-player library was identified either.

Initial assessment: Video playback is possible through WebView and Android system capabilities. The actual playback compatibility and codec support must be verified by device-level testing.

10. Local Database and Storage

Evidence of a browser-related local data architecture was found in the APK:

- BrowserProvider
- SQLite-related schema
- Browser history
- Bookmarks
- Preferences/settings

This shows an implementation of local browser data management.

11. Android Permissions

The following permissions were found in the manifest:

- INTERNET
- ACCESS_NETWORK_STATE
- ACCESS_WIFI_STATE
- ACCESS_FINE_LOCATION
- ACCESS_COARSE_LOCATION
- READ_EXTERNAL_STORAGE
- WRITE_EXTERNAL_STORAGE
- GET_ACCOUNTS
- USE_CREDENTIALS
- READ_CONTACTS
- READ_PROFILE
- NFC
- WAKE_LOCK
- WRITE_SETTINGS
- READ_SYNC_SETTINGS
- WRITE_SYNC_SETTINGS
- MANAGE_ACCOUNTS
- Browser history/bookmark permissions
- Download manager-related permission
- Wallpaper
- Launcher shortcut

Important: A permission being present in the manifest is not proof that the application actively uses every permission.

In a modern application, the necessity and privacy implications of every permission must be reviewed.

12. TCL-Specific Android Integrations

Optional shared libraries were found in the manifest:

- "com.tcl.tvmanager"
- "android.tclwidget"
- "com.tcl.tvos.addon"

These are evidence of TCL-specific TV integrations.

The expert must evaluate how the browser can be made to operate on generic Android TV devices without these integrations.

13. APK Signing

In the signing certificate:

- Subject: TCL
- Signature algorithm: SHA1withRSA
- Certificate validity: 2014-06-05 to 2041-10-21

This is an old signing configuration.

There is no need to reuse this certificate in our application. Our application must have its own independent signing key.

14. Ads and Paid Services — Findings

In the static inspection:

- Networking frameworks such as OkHttp/OkGo were found.
- TCL backend endpoints were found.
- No confirmed paid API subscription was identified.
- No Firebase/AdMob SDK strings were identified.
- No identifiable dedicated ad-blocking library or EasyList implementation was found.
- The APK also has an asset named "AD.jpg", but this by itself is not proof of an active advertising system.

Conclusion: This APK does not confirm any mandatory paid third-party API or subscription. The operational and financial model of the TCL backend is unknown.

---

15. Technical Configuration

Property| Finding
Package| "com.tcl.browser"
Version| 8.0.770
Version Code| 830770
Min SDK| 14
Target SDK| 23
Platform build name| 5.1.1-1.0.0
Platform build code| 22
Hardware acceleration| Enabled
Native ".so" libraries| None found
DEX files| One
Leanback launcher| Present

This configuration is from an old Android generation. Reproducing this architecture directly on modern Android TV devices without compatibility testing cannot be recommended.

---

I want to build a browser for Android TV. Above, I have pasted the reverse-engineering information of the best browser for Android TV. (translated from Roman Urdu)

I have some questions. Please understand and answer them with this in mind: our goal is to build a better browser than this one. (translated from Roman Urdu)

Here's My Questions List:

A. Architecture

1. Is it better to reproduce BrowseHere's native Android + WebView architecture in modern Kotlin?
2. Is the Android System WebView sufficient, or will a custom Chromium engine be needed?
3. Will it be easy to update the WebView engine in the future?

B. Android TV Experience

4. What is the best architecture for remote-control navigation and the mouse pointer?
5. Is a custom Pie Menu needed?
6. How should different Android TV manufacturers and remotes be supported?

C. Video Playback

7. Is WebView sufficient for HTML5 video and full-screen playback?
8. Should Media3/ExoPlayer be integrated?
9. How should different codecs, DRM and streaming formats be handled?

D. Browser Features

10. What is an efficient architecture for multiple tabs?
11. What is the best local database/storage approach for bookmarks, history and downloads?
12. What is a reliable way to implement ad blocking?
13. How should incognito mode and private browsing be implemented?

E. Backend and Costs

14. Can the browser be developed on a completely offline/local architecture?
15. Will paid APIs be needed for the search engine, voice search and homepage?
16. Should we build our own lightweight backend?
17. What are the alternatives to TCL's backend integrations?

F. Security and Compatibility

18. Which of the old APK's permissions are unnecessary?
19. How should HTTPS, certificate handling, cookies and browsing data be kept secure?
20. How should compatibility be ensured on modern Android TV versions and Google TV devices?

---