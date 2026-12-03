# Deploy and release

## Source of truth
- GitHub: https://github.com/Johnny008man/KhaleejiLens (private, default branch `main`)
- `main` is pushed from this workspace with a token from the Vault (`$GITHUB_TOKEN_3`); commit SHAs there match the workspace history.

## Build the APK
```
./gradlew :app:assembleDebug
```
- Output: `app/build/outputs/apk/debug/app-debug.apk` (~62 MB, package `com.khaleejilens.debug`)
- Android SDK path comes from `local.properties` (git-ignored; recreate it on a fresh clone).

## Not committed on purpose
- `app/build/`, `*.apk`, `local.properties` are ignored — the APK is a build artifact, not source.
- The download page `index.html` reads the APK from `downloads/khaleejilens-1.0.0-debug.apk`, which is also untracked; rebuild it or attach it as a GitHub Release asset.
