# Aforro

Android app (Kotlin + Jetpack Compose) to follow Portuguese savings certificates (Certificados de Aforro, Séries E and F) held at the IGCP's AforroNet site.

## Features

- **Import from AforroNet:** logs in on a hidden WebView and reads holdings, balances and movements. Certificates can also be entered by hand.
- **Base:** total value, accumulated interest, IRS withheld (28%), the expected interest for this year and next, upcoming interest payments and a chart.
- **Saldos / Movimentos:** account extracts (recent and monthly), cached daily.
- **Agenda:** monthly rate updates, each subscription's quarterly capitalization and the end of its term.
- **Simulator and new subscriptions:** projections with a constant 3-month Euribor and each series' loyalty premium.
- **Rates:** Euribor history and forecast, and the loyalty premiums.
- **Mensagens AforroNet:** the site's messages, read, opened and deleted in the app.
- **Navegador Aforro:** opens the official site already logged in.
- **Notifications:** a background job warns about new movements and upcoming events.
- **Settings:** access data, and biometric lock. Colours (app, icon and splash) follow the wallpaper on Android 12+ (Material You).

## Privacy

- Credentials stay on the device, encrypted with an Android Keystore AES-GCM key.
- Backups are disabled.
- Release builds strip all logging.

## Build

Requirements: JDK 17+, Android SDK (compileSdk 37), minSdk 30.

```sh
./gradlew testDebugUnitTest   # unit tests
./gradlew assembleDebug       # app/build/outputs/apk/debug/
./gradlew assembleRelease     # app/build/outputs/apk/release/ (needs signing, below)
```

### Release signing

Release builds read `keystore.properties` in the project root:

```properties
storeFile=release.jks
storePassword=...
keyAlias=...
keyPassword=...
```

Both files are git-ignored. Keep a backup of them: without the same key, an update can't be installed over the existing app, and uninstalling it loses its data.

## Layout

| File | Purpose |
|------|---------|
| `MainActivity.kt` | App state, navigation, data loading and caches |
| `Ui.kt` | All Compose screens |
| `Certs.kt` | Interest, agenda and simulation calculations |
| `Scraper.kt` | AforroNet login and page parsing |
| `WebActivity.kt` | Visible WebView for imports and the logged-in site |
| `Euribor.kt` | Euribor rates and forecast |
| `Store.kt` | Local storage (SharedPreferences, encrypted credentials) |
| `UpdateJob.kt` | Background updates and notifications |

Not affiliated with the IGCP. Projections are estimates.

## Credits

- **IGCP logo** (`app/src/main/res/drawable-nodpi/logo_igcp.png`): property of the Agência de Gestão da Tesouraria e da Dívida Pública – IGCP, E.P.E. It is used only to identify the AforroNet import and is not covered by this project's license.
- **Data sources:**
  - [AforroNet](https://aforronet.igcp.pt) (IGCP): holdings, movements and messages.
  - [European Central Bank Data Portal](https://data.ecb.europa.eu): monthly Euribor history, and the current rate when euribor-rates.eu is unavailable.
  - [euribor-rates.eu](https://www.euribor-rates.eu): current Euribor.
  - [LongForecast](https://longforecast.com): Euribor forecast.

## License

GNU General Public License v3.0 or later. See [LICENSE](LICENSE).
