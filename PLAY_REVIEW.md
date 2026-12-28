# Trail Android review notes

Google Play Protect blocked the installation of the Android 0.7 preview on a user's phone. The warning describes possible sensitive data access. It does not identify a single cause. Leave Play Protect enabled. A package signature or checksum cannot establish app safety or reverse a Play Protect decision.

## Blocked artifact

- Package `app.trail.explorer`
- Version `0.7-preview` (code 2)
- [Original source and workflow](https://github.com/karwin-kypsos/Genshin-explorer/tree/27c9417ec5f5cf997e7ca1f892e878d9f49a7bbe)
- APK SHA-256 `ee31cc3034f9f86b39c3554861a51d5e77fb311deb8596a963c48a4135c3c5d4`

The hash above identifies the original APK inside the ZIP. It does not identify the ZIP, a rebuild or the 0.8 review bundle.

## Developer review

[Google Play Protect Appeals Submission Form](https://support.google.com/googleplay/android-developer/contact/protectappeals)

Google requests an email address, package name, SHA-256 of the exact APK uploaded to VirusTotal, and supporting information. VirusTotal submissions may be shared with security vendors or other parties. The project has not uploaded a sample to VirusTotal or submitted an appeal. Only an authorized owner who agrees to disclosure should proceed. Google's form says decisions are final and there is no response. Do not submit the new Android App Bundle as the blocked APK.

### Factual description for the owner to verify

Trail is an experimental game automation app. The blocked preview declares an Accessibility service with window-content and gesture permissions. It checks the foreground package and uses simulated touches during a user-started route in the global Genshin Impact client. The app also uses Android MediaProjection to compare a shared screen against visual references. Shared frames may include sensitive notifications. The preview has an optional floating ledger and Internet access for importing a video from YouTube via youtubedl-android. This is a gameplay tool, not a disability accessibility tool. The source is public. Please review the identified 0.7 preview against the installation warning.

## Changes for 0.8

The floating window and associated special-use service were removed. The accessibility event filter specifies only com.miHoYo.GenshinImpact. This reduces unsolicited events but does not sandbox the accessibility service. The service retains the ability to inspect window content and perform gestures. The screen capture service and network permission remain. No claim of Google approval is made.

CI builds an unsigned release AAB for developer review and reports permission sources and unit test results. An AAB is not directly installable. Actual distribution requires owner-controlled signing, declarations, a distribution account and any required approval. Google's [AccessibilityService rules](https://support.google.com/googleplay/android-developer/answer/10964491) restrict autonomous behavior. The current design may be ineligible. Do not claim accessibility-tool status or publish without addressing the applicable policies. Do not put credentials or signing keys in source control.
