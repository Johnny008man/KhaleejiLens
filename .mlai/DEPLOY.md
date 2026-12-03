# Deploy and release

## Source of truth
- GitHub: https://github.com/Johnny008man/KhaleejiLens (private, default branch `main`).
- Pushed from this workspace with the Vault token `$GITHUB_TOKEN_3`; commit SHAs on GitHub match the workspace history.

## Build the APK
```
ANDROID_HOME=/vercel/sandbox/android-sdk ANDROID_USER_HOME=/vercel/sandbox/android-home \
GRADLE_USER_HOME=/vercel/sandbox/gradle-home JAVA_HOME=/opt/java/jdk \
/vercel/sandbox/gradle-8.9/bin/gradle :app:assembleDebug --console=plain
```
Output: `app/build/outputs/apk/debug/app-debug.apk` (~64 MB, `com.khaleejilens.debug`). Verify with
`$ANDROID_HOME/build-tools/35.0.0/aapt2 dump badging <apk>`.

## Cut a release
1. Bump `versionCode` and `versionName` in `app/build.gradle.kts`.
2. Copy the APK to `downloads/khaleejilens-<version>-debug.apk`, update the filename and
   `SHA-256` (`sha256sum`) in `index.html`.
3. `POST /repos/Johnny008man/KhaleejiLens/releases` (`tag_name`, `name`, `body`, `target_commitish: main`),
   then upload with `POST https://uploads.github.com/repos/.../releases/<id>/assets?name=<file>` and
   `Content-Type: application/vnd.android.package-archive`.
4. Check the asset: `GET /repos/.../releases/assets/<asset id>` with `Accept: application/octet-stream`
   and compare the SHA-256 (the browser `/releases/download/...` URL 404s for a private repo without a session).

## Not committed on purpose
`app/build/`, `*.apk`, `local.properties` are git-ignored; the APK ships as a GitHub Release asset.
