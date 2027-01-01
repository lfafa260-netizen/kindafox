# KindaFox

KindaFox is an independent Android application runtime that installs and runs classic
Firefox OS Open Web Apps and games. Import a packaged `.zip` app (with its
`manifest.webapp`), and KindaFox reads the manifest, shows the app's original icon,
and launches the app's entry point in a Material 3 launcher with a WebView-based
runtime. Packaged apps are served from a per-app local `https://<app>.kindafox/`
origin (intercepted on-device), so ES modules, `fetch()` data files and per-app
`localStorage` work the way they did on Firefox OS — unlike raw `file://`.

> KindaFox is an independent project inspired by the Firefox OS Open Web App
> ecosystem. It is not an official Mozilla product and is not affiliated with or
> endorsed by Mozilla.

## Features

- **ZIP import & library** — extract packaged apps into private storage, parse
  `manifest.webapp` (or Chromium-style `manifest.json`), display original icons,
  entry points, sizes and install/play timestamps. Zip-slip entries are rejected.
- **Material Design 3 throughout** — Jetpack Compose Material 3 components,
  fox-orange fallback color scheme, optional Android 12+ dynamic color, light/dark/
  system themes, Navigation Bar on phones and Navigation Rail on wider screens,
  edge-to-edge layout.
- **Functional, persistent settings** — General, Runtime, Input, Storage &
  Applications, Compatibility and Advanced categories. Every switch actually does
  something in the launcher or the runtime, and everything persists locally.
  Per-application manifest values (orientation, fullscreen) take priority unless a
  per-app override is set in App info.
- **Emulator-style runtime** — fullscreen/orientation handling, hidden system bars
  when configured, an unobtrusive overlay menu (Resume / Restart / Exit / runtime
  info), optional virtual controls, HTML5 fullscreen video, file chooser support,
  and Firefox OS compatibility shims (`navigator.mozApps`, orientation lock,
  wake lock, legacy gamepad) that can be toggled individually.
- **About screen** — real version/build numbers, WebView engine information,
  Android platform info, licenses, privacy notes, dependency list, and links to
  the actual GitHub repository, issue tracker and releases (including an in-app
  update check against the GitHub API).

## Building — GitHub Actions only

All Android compilation happens on GitHub-hosted Ubuntu runners. You never need
Gradle, the Android SDK or Java on your own machine to produce an APK: edit the
source here, push, and let Actions build.

The workflow in [`.github/workflows/build.yml`](.github/workflows/build.yml):

- **Manual dispatch / push to `main`** — runs unit tests, builds both release
  APKs, validates them (package id, version, required entries, ABI), and uploads
  them as workflow artifacts.
- **Push a semantic-version tag** (e.g. `v1.0.0`) — additionally requires release
  signing secrets, then publishes a GitHub Release containing exactly two assets:

  - `KindaFox-v1.0.0-arm32.apk` — ARM 32-bit (`armeabi-v7a`)
  - `KindaFox-v1.0.0-arm64.apk` — ARM 64-bit (`arm64-v8a`)

  The version name and a monotonic version code are derived from the tag
  (`1.2.3` → versionCode `10203`). If either ABI build fails, nothing is
  published.

### Release signing secrets

Tag releases are signed with the project keystore, supplied to CI as GitHub
Actions secrets. Nothing credential-related is committed to this repository.
If those secrets are not configured, a tag build instead publishes a clearly
labelled **pre-release signed with a disposable debug key** (installable test
APKs, but *not* production-signed — future production builds won't install as
updates over it):

| Secret              | Meaning                          |
|---------------------|----------------------------------|
| `KEYSTORE_BASE64`   | Base64-encoded release keystore (`.p12` or `.jks`) |
| `KEYSTORE_PASSWORD` | Keystore password                |
| `KEY_ALIAS`         | Signing key alias                |
| `KEY_PASSWORD`      | Key password                     |

While the secrets are absent the workflow says so loudly in the run log,
the job summary and the release notes, and marks the GitHub Release as a
pre-release. Non-tag CI builds run unsigned and are clearly marked as
unsigned artifacts.

Generate the base64 value locally with
`base64 -w0 kindafox-release.p12` and add it under
*Settings → Secrets and variables → Actions*.

## Project layout

```
app/src/main/java/com/kindafox/app/
  KindaFoxApplication.kt     app entry point, runtime log init
  data/
    Models.kt                settings model + persistence, runtime log
    LibraryManager.kt        ZIP import, manifest parsing, library storage
    CompatShims.kt           Firefox OS compatibility JavaScript
    RuntimeInfo.kt           WebView provider / platform information
  ui/
    MainActivity.kt          Material 3 shell: Home, Installed Apps, dialogs
    SettingsScreen.kt        all settings categories (functional)
    AboutScreen.kt           about, licenses, links, update check
    RuntimeActivity.kt       WebView runtime + in-game overlay menu
    Theme.kt                 Material 3 color schemes (dynamic + fox fallback)
    AppIcon.kt, Components.kt
```

Package id `com.kindafox.app` is kept constant across releases so users can
update existing installations in place.

## License

GNU General Public License v3.0 — see [LICENSE](LICENSE). Third-party
components (AndroidX, Jetpack Compose, Kotlin) remain under their respective
Apache-2.0 licenses; see the in-app *About → Open-source licenses* screen.

---

*README note on build status: CI/CD is only considered working once a GitHub
Actions run for this workflow has completed successfully. Check the Actions tab
and the generated artifacts/releases rather than trusting this document.*
