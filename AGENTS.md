# Working on qr2copy

Rules for anyone, person or AI agent, changing this repo. `README.md` covers what the app does, how to build it and what each file is for.

## Ask first

Agents need the owner's yes before each of these. A yes covers only what was asked.

- **Commit:** one commit per finished, tested feature or fix.
- **Push or delete a branch.**
- **Release:** merging into `main` and pushing a `v*` tag publishes an APK to everyone.
- **Design changes:** show samples before replacing the icon, colours or layout.

Explain the plan before a larger change. Say plainly what was tested and what wasn't.

## Principles

- **Small and fast.** Do only what was asked. Reuse what is here before adding code, and prefer what Android or the browser already provides.
- **No frameworks, npm packages, Gradle or AndroidX.** `public/jsQR.js` is the only library; leave it unmodified.
- **Offline and private.** `CAMERA` is the only permission. Never add `INTERNET`, analytics or remote files. The release build fails on any other permission.
- **Works on any phone.** Detect what a device can do; never check for a model or brand. Support Android 8.1 (API 27) and newer.
- **UPI: copy the ID, then open the UPI app normally.** Never send it a prefilled `upi://pay` link or invent merchant details: UPI apps refuse payments to a person that start from a link (NPCI circular OC 76A).

## Code

- **`public/index.html`** holds the whole page. 2 spaces, single quotes, semicolons, modern plain JavaScript.
  - QR text is untrusted: show it with `textContent`, never as HTML.
  - Async work compares its `session` number after every `await` and stops if it is out of date.
  - Use the colour variables in `:root`, so light and dark mode both work. Only the camera screen has fixed colours.
  - Keep buttons at least 3rem, focus visible, icon-only buttons labelled, and messages in a `role="status"` element.
- **`android/src`** is plain Java, 4 spaces, for what a web page can't do. The page calls it through `window.androidApp`; methods that touch the screen use `runOnUiThread`. Treat everything another app sends as untrusted.
- **`android/build.mjs`** uses only Node.js built-ins and must work on Windows and Linux. It empties `android/build/` on every run.
- **Comments** say why, not what. **Messages in the app** are short and say what to do next.
- **Bundled fonts, icons and libraries** need their license file in `public/`.
- **Never commit** keys, passwords or a real person's UPI ID or QR code.

## Test

There are no automated tests. Run `npm run apk`, install the debug APK (it sits next to the released app) and check what you changed, plus:

- Scan, flash and OK button
- Upload, and share an image from the gallery
- Copy, and a UPI code: ID copied, UPI app list opens
- Back button, light mode and dark mode

## Branches

| Branch | Starts from | Merges into | For |
|---|---|---|---|
| `main` | | | Released versions only, each one tagged |
| `develop` | | | Finished work for the next release |
| `feature/<name>` | `develop` | `develop` | New features, normal fixes, docs |
| `release/<version>` | `develop` | `main`, then `develop` | Preparing a release |
| `hotfix/<version>` | `main` | `main`, then `develop` | Urgent fix to the released version |

Never commit directly to `main` or `develop`. Always merge with `--no-ff`. Commit subjects are short and start with a verb: `Add share menu support`.

### Feature

```sh
git switch develop && git pull --ff-only
git switch -c feature/<name>
# change, test, add a line under [Unreleased] in CHANGELOG.md if users will notice, commit
git switch develop
git merge --no-ff feature/<name> -m "Merge feature/<name> into develop"
git push origin develop
```

The push builds a debug APK on GitHub. Check that it passes.

### Release

```sh
git switch develop && git pull --ff-only
git switch -c release/<version>
# set the version (below), test, commit
git switch main && git pull --ff-only
git merge --no-ff release/<version> -m "Merge release/<version> into main"
git tag -a v<version> -m "qr2copy <version>"
git switch develop
git merge --no-ff main -m "Merge v<version> back into develop"
git push --atomic origin main develop v<version>
```

**Set the version** in the same commit:

- `package.json`: `version`
- `android/AndroidManifest.xml`: the same `versionName`, and `versionCode` plus 1
- `CHANGELOG.md`: move the `[Unreleased]` lines under `## [<version>] - YYYY-MM-DD`, dated the release day. They become the public release notes.

New features raise the middle number (1.4.2 to 1.5.0); fixes raise the last (1.4.2 to 1.4.3).

### Hotfix

```sh
git switch main && git pull --ff-only
git switch -c hotfix/<version>
# fix, set the version (above), test, commit
```

Then follow the release steps from `git switch main`, with `hotfix/<version>` in place of `release/<version>`. The changelog lines go straight under the new version. If `develop` has moved on, keep both sides when `CHANGELOG.md` conflicts.

### After pushing a tag

1. Check that the run passes at https://github.com/subhafx/qr2copy/actions. It refuses a tag that isn't on `main`, doesn't match the version or has no changelog notes.
2. Download the APK from the [latest release](https://github.com/subhafx/qr2copy/releases/latest) and install it over the previous version.
3. Delete the merged branch with `git branch -d`.

**If the run fails, nothing is published.**

- **Wrong secret** (`keystore password was incorrect`): the owner corrects it in the GitHub settings, then uses **Re-run failed jobs**. The tag stays.
- **Problem in the code:** fix it as a hotfix with the next version number. Never move or reuse a pushed tag.

**Never replace the release key.** Phones refuse an update signed with a different one. Only the owner has the key and password; never ask for them.
