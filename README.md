## SimpleTG (Telegram Android fork)

Fork of the official [Telegram for Android](https://github.com/DrKLO/Telegram) source.

### Build setup

Requires JDK 17, Android NDK 27.2.12479018, Android SDK 36,
Build Tools 36.0.0 and CMake 3.22.1. Android Studio 2025.1.4 is optional.
Initialize the upstream native and Java library submodules before building:

```bash
git submodule update --init --recursive --depth=1
```

Debug builds use `./gradlew :TMessagesProj_App:assembleAfatDebug` and Android's
automatically generated debug signing key, without release credentials.
The `.beta` package requires its own matching Firebase `google-services.json`
entry for push; the checked-in configuration supports the release package.
Do not skip Google Services processing when push is required.

For the release build (also the default of `Tools/build-local.sh`):

1. Copy `local.properties.example` → `local.properties` and `keystore.properties.example` → `keystore.properties`.
2. Generate a release keystore (skip if you already have `TMessagesProj/config/release.keystore`):

```bash
keytool -genkeypair -v \
  -keystore TMessagesProj/config/release.keystore \
  -alias simpletg \
  -keyalg RSA -keysize 2048 -validity 10000 \
  -storepass YOUR_STORE_PASSWORD -keypass YOUR_KEY_PASSWORD \
  -dname "CN=SimpleTG, OU=Mobile, O=notcgi, L=Unknown, ST=Unknown, C=US"
```

3. Fill `RELEASE_*` in `keystore.properties` (or `local.properties`).
4. Get **your own** `api_id` / `api_hash` at https://my.telegram.org/apps and put them in `local.properties` as `APP_ID` / `APP_HASH`.
5. Set `sdk.dir` in `local.properties` to your Android SDK path.
6. Open the project in Android Studio (Open, do not Import) or build:

```bash
./gradlew :TMessagesProj_App:assembleAfatRelease
```

On this Mac, `./Tools/build-local.sh` selects the locally installed JDK 17
and runs the same release build. You can also set `JAVA_HOME` explicitly.
Fill `APP_ID` and `APP_HASH` in `local.properties` before building.

Builds target ARM64 only. See [native media notes](docs/native-media.md) for
system codec usage, retained native dependencies and the post-build ELF audit.

Keep a private backup of `TMessagesProj/config/release.keystore` and
`keystore.properties`. Future updates must use the same signing key.
These files and `local.properties` are ignored by Git.

Do **not** publish using Telegram’s sample `APP_ID` — it will hit `API_ID_PUBLISHED_FLOOD`.

Optional: create your own Firebase Android apps for `org.simpletg.messenger` / `org.simpletg.messenger.beta` and replace `google-services.json` files for push.

### Upstream notes

Telegram API manuals: https://core.telegram.org/api

MTproto protocol manuals: https://core.telegram.org/mtproto

### Localization

Translations: https://translations.telegram.org/en/android/
