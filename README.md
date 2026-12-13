# Artha (अर्थ)

A calm, private expense tracker for Android. It notices bank SMS in the background, queues them,
and lets you approve them in a couple of minutes each evening. Everything stays on your phone.

![Artha logo](docs/logo.png)

## Download

Get the latest `Artha.apk` from the [Releases page](../../releases/latest). Every release lists what changed.
Allow "Install unknown apps" for your browser when Android asks. Once installed, Artha updates itself:
when a new version is published, a pop-up appears and one tap downloads and installs it, keeping all your data.

## What it does

- **Review queue.** Bank SMS are read as they arrive and wait in a queue. At your chosen time you get a nudge,
  swipe through the cards, adjust anything and approve. Artha learns your usual categories.
- **Home, Transactions, Analysis.** Balances (hidden until you tap the eye), search and filters by type, account, category and date, and charts: category breakdown, income against spending,
  spending pace against the last period, weekday pattern, income sources, top payees and budgets.
- **Private.** No account, no server, no tracking. The only network use is checking GitHub for a new version of Artha.
  See [PRIVACY.md](PRIVACY.md).
- **Move your data.** Imports and exports `.mbak` backup files, so you can bring in history from another expense app or keep your own backups.

## First run

1. Open Artha. It asks your name, then for SMS and notification permission.
2. Home → tap your account and enter the last 4 digits that appear in its SMS, so messages match the right account.
3. Settings → pick your review time. If your phone kills background apps (Xiaomi, Oppo, Vivo, Samsung), allow background running.
4. Optional: Settings → Import backup, to bring in an existing `.mbak` file.

## Versions and releases

Artha uses [semantic versioning](https://semver.org/). The version lives in the [`VERSION`](VERSION) file and every
release's notes come from [`CHANGELOG.md`](CHANGELOG.md). To publish: change `VERSION`, add a matching section to
the changelog, push to `main`. The GitHub Actions workflow builds, signs and publishes the release. Android installs
a new build over the old one only if it is signed with the same key, so the key is kept in repository secrets.

### Maintainer setup (once)

Create a signing key and add two repository secrets, `KEYSTORE_BASE64` and `KEYSTORE_PASSWORD`.
Step by step instructions are in [docs/RELEASING.md](docs/RELEASING.md).

## Building

JDK 17, Gradle 8.9: `gradle :app:assembleRelease -PverCode=1`. Or push to GitHub and let Actions do it.
Tests: `gradle :app:testDebugUnitTest`.

## Project layout

- `SmsParser.kt` SMS to transaction (pure Kotlin, unit tested)
- `Background.kt` SMS receiver, reminder, boot receiver, inbox scan, settings storage
- `Db.kt` local SQLite database; `Suggest.kt` category learning; `MbakCodec.kt` backup import and export
- `Theme.kt`, `Components.kt`, `Frame.kt`, `Motion` helpers: the design system ([DESIGN.md](DESIGN.md))
- `HomeScreen.kt`, `ReviewScreen.kt`, `AnalysisScreen.kt`, `TransactionsScreen.kt`, `Drawer.kt` (left menu), `Accounts.kt`, `Categories.kt`, `Profile.kt`, `Lock.kt` (PIN and fingerprint), `EditorScreen.kt`, `SettingsScreen.kt`, `Onboarding.kt`, `Calculator.kt`, `Appearance.kt`, `Themes.kt`, `Pickers.kt`, `Insights.kt`, `InsightCards.kt`, `Skeleton.kt`: screens and small widgets
- `Updater.kt`, `UpdateUi.kt`: in-app updates

## Limits

- Not financial advice or accounting software; check important figures against your bank statement.
- SMS parsing covers common Indian bank formats. Please share *anonymised* examples of messages that do not parse.
- Not yet built: recurring entries, split payments, savings goals, CSV export, app lock.

## Documentation

| Document | What it covers |
|---|---|
| [docs/ARCHITECTURE.md](docs/ARCHITECTURE.md) | How the app is built and how data flows |
| [docs/RELEASING.md](docs/RELEASING.md) | Versioning, publishing, signing key setup, how updates work |
| [DESIGN.md](DESIGN.md) | Colours, type, motion and components |
| [CHANGELOG.md](CHANGELOG.md) | What changed in each version |
| [PRIVACY.md](PRIVACY.md) | What data the app touches |
| [SECURITY.md](SECURITY.md) | Reporting vulnerabilities |
| [CONTRIBUTING.md](CONTRIBUTING.md), [CODE_OF_CONDUCT.md](CODE_OF_CONDUCT.md) | Working on the project |

## Contributing, security, licence

See [CONTRIBUTING.md](CONTRIBUTING.md) and [SECURITY.md](SECURITY.md). Code is MIT licensed ([LICENSE](LICENSE));
the name and logo are reserved (see [THIRD_PARTY_NOTICES.md](THIRD_PARTY_NOTICES.md)). Fonts and icons keep their own open licences.
