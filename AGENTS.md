# User preferences for QuangTV Preview

- The user explicitly requires OTA for future Preview updates. After the candidate passes the applicable checks, publish the tested APK to the existing Preview 2 release channel and verify the app's actual release selector against the live GitHub release feed. Give the in-app update path first; a manual APK link is a fallback.
- Preserve package `com.quangduren.quangtv.autopreview2`, its existing Preview-only signer, increasing versionCode, release tag `auto-preview2-buildN`, and APK asset `QuangTV-Auto-Preview2-buildN-arm64.apk`. Keep this channel separate from production/latest.
- OTA means download and install from the app with Android's confirmation. The current Preview installer routes through KingInstaller; do not promise silent installation or an end-to-end device update unless tested.
- Distinguish code/fixture checks from real Samsung, Vietmap Live and car tests. Never report synthetic Vietmap UI as the actual application.
- Native advertising rules are bundled in the APK. Do not claim that changing the Cloudflare Mây deployment automatically updates those rules. Compare the actual host/DOM/popup mechanisms before claiming parity; do not promise complete removal of first-party or unskippable YouTube ads.
