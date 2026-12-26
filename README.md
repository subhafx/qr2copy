# qr2copy

A tiny, offline Android app that turns any QR code into text you can copy. For UPI payment codes, it also copies the UPI ID and opens your UPI app, ready for you to paste it.

## Why

UPI apps limit payments to **₹2,000** when you upload a QR code from your gallery instead of scanning it live. That gets in the way when someone sends you their QR code as an image and you need to pay more.

qr2copy reads the image, copies the UPI ID and lets you pay to that ID instead. Your UPI app and bank still apply their own limits.

> **Check before you pay.** The ₹2,000 limit exists to reduce fraud. Make sure the name shown in your UPI app is the person you mean to pay, especially if the QR code came from someone you don't know.

It works just as well for everything else: links, Wi-Fi codes, contact cards or plain text. Scan it, copy it, done.

## Download

Get the APK from the [latest release](https://github.com/subhafx/qr2copy/releases/latest) and open it on your phone. It isn't on the Play Store, so Android may ask you to allow the install or scan the app first.

## Features

- Scan with a full-screen camera, with a flash button
- Upload an image, or share one to qr2copy from your gallery or a chat
- See the text and copy it with one tap
- UPI codes: the UPI ID is copied automatically, then you choose your UPI app. You paste the ID and enter the amount and PIN there
- Follows your phone's light or dark mode
- Works offline. The camera is its only permission; it has no internet access, so your codes never leave the phone
- Under 200 KB, for Android 8.1 and newer

**Good to know:** if an image has several QR codes, only one is read. For UPI codes, only the ID is copied, not a name, amount or order number stored in the code. You paste it yourself because UPI apps refuse payments to a person that another app starts with a link.

## Planned

UPI codes get their own flow today. Other types could too, such as joining a Wi-Fi network or saving a contact. Want one? [Open an issue](https://github.com/subhafx/qr2copy/issues) and say what kind of code it is and what should happen after scanning.

## Tech stack

- **App:** plain HTML, CSS and JavaScript in one file, with no framework
- **Android:** a small Java wrapper that shows the page in Android's built-in WebView
- **Reading QR codes:** the built-in `BarcodeDetector` where the phone has it, with [jsQR](https://github.com/cozmo/jsQR) as the backup
- **Build:** one Node.js script that calls the Android SDK tools directly, with no Gradle and no npm packages

## Build it yourself

It takes a few seconds and doesn't need Android Studio or Gradle.

You need:

- [Node.js](https://nodejs.org) 22 or newer
- A JDK, 17 or newer
- The Android SDK with a platform (36 or newer) and build-tools (36 or newer). With the [command-line tools](https://developer.android.com/studio#command-line-tools-only): `sdkmanager "platforms;android-36" "build-tools;36.0.0"`

If the SDK isn't in `%LOCALAPPDATA%\Android\Sdk`, set `ANDROID_HOME` to its folder. Then:

```sh
git clone https://github.com/subhafx/qr2copy.git
cd qr2copy
npm run apk
```

The APK is saved as `android/build/qr2copy-<version>-debug.apk`. Copy it to your phone and open it, or run `adb install` with its path. It installs next to the released app, as "qr2copy debug". There is nothing to `npm install`.

It builds on Windows and Linux; macOS is untested.

### Signing with your own key

Create a key once, and keep it and its password safe. Updates only install over an app signed with the same key.

```sh
keytool -genkeypair -keystore qr2copy-release.jks -alias qr2copy -keyalg RSA -keysize 2048 -validity 10950 -dname "CN=your name"
```

Move `qr2copy-release.jks` to the `.android` folder in your home folder, then run `npm run release`.

## Branches and releases

This repo follows git flow: `feature/*` branches merge into `develop`, and `main` holds released versions only.

- **Push to `develop`:** GitHub Actions builds a debug APK and attaches it to the run.
- **Push a tag such as `v1.4.2` on `main`:** it builds the signed APK and publishes it as a release, with the notes from `CHANGELOG.md`.

For a new version, update `versionCode` and `versionName` in `android/AndroidManifest.xml`, `version` in `package.json`, and `CHANGELOG.md`.

If you fork this, the release needs your own key: set the secrets `RELEASE_KEYSTORE_BASE64`, `RELEASE_KEYSTORE_PASSWORD` and `DEBUG_KEYSTORE_BASE64`, and replace the key fingerprint in `.github/workflows/build.yml`.

## Code

| Path | What it is |
|---|---|
| `public/index.html` | The whole app: page, styles and logic |
| `android/src` | The Android part: camera permission, file picker, copying, UPI apps, share menu |
| `android/build.mjs` | The build script |
| `.github` | The automatic builds |

## License

[MIT-0](LICENSE): use it, change it, sell it, make it your own. No credit needed.

The bundled parts keep their own licenses: [jsQR](public/jsQR.LICENSE.txt) (Apache 2.0), [Phosphor Icons](public/icons.LICENSE.txt) (MIT) and the title font, [Bricolage Grotesque](public/title.LICENSE.txt) (SIL OFL 1.1).
