# Preview 66 OTA verification

Released `auto-preview2-build66`, source `fb1e6289759208bf8469c5303833ec10dbee6dea`, candidate run 49224211289. The exact tested APK is `QuangTV-Auto-Preview2-build66-arm64.apk`, 122447596 bytes, SHA-256 `774e21e34f9284c99953e22268d46d04b7bd7b0127af66b064ecf98f3098c58e`.

The existing Dart release/APK selector was executed against the live GitHub releases feed after publication. It selected build 66 and the Preview 2 asset, whose GitHub digest matched the published SHA256SUMS and locally tested APK. Package and stable Preview signer were verified. This validates discovery and identity, not an OTA installation on the user's Samsung. Android/KingInstaller confirmation remains required.

Release was staged as a draft, filled from the successful CI artifact, downloaded and tested locally, then promoted. The workflow token could not create a release (HTTP 403); the authenticated local GitHub CLI created the draft, and the workflow successfully uploaded the unchanged artifact. Future artifact relays can fill a precreated draft and require its existing tag to match the successful candidate's source SHA.

Runtime scope and screenshots: [one-icon AA checks](android-auto-single-icon.md). Login/settings results in `vietmap-drive-evidence` are synthetic fixture tests only; actual Samsung/Vietmap Live and AA 18.1 remain unverified.
