# Preview 62 OTA verification

The user requires OTA delivery for subsequent Preview updates. Preview 62 is published as `auto-preview2-build62` with `QuangTV-Auto-Preview2-build62-arm64.apk`, on the existing channel consumed by `quang_update_release.dart`.

The actual Dart selector was executed against the live GitHub releases feed. It selected build 62 and its expected asset. GitHub's asset digest matched the tested local APK: `f65ae0f4373f35a096ed64af878d668ec3df1f389fedd568d002614faf092688`.

This establishes feed discovery and artifact identity, not an end-to-end OTA installation on the user's Samsung. The Preview install method uses KingInstaller and Android confirmation.

Advertising comparison: `overrides/may_gecko/ad_policy.js` contains all 28 unique advertising hosts in the local Mây Cloudflare worker source, plus 15 additional hosts. Native Gecko cancels matching network requests, denies new sessions/popups and applies cosmetic cleanup while preserving player/dialog controls. Cloudflare also rewrites HTML/URLs and applies proxy/sandbox boundaries; these are different mechanisms. The native rules are packaged, not automatically refreshed by a Cloudflare deployment. The YouTube helper clicks only a visible, enabled Skip button. Full parity and complete YouTube ad removal have not been established.
