# Architecture

Artha is a single-module Android app written in Kotlin with Jetpack Compose. It has no server and
no third-party runtime libraries beyond AndroidX, Compose and coroutines.

## Data flow

```
Bank SMS --> SmsReceiver --> SmsParser --> pending queue (SQLite)
                                              |
                       daily reminder         v
                      ReminderReceiver --> Review tab: edit, approve / skip / dismiss
                                              |
                                              v
                                   transactions (SQLite) --> Home, Transactions, Analysis
```

1. **Capture.** `SmsReceiver` wakes for each incoming SMS. `SmsIngest` filters by the optional sender list,
   asks `SmsParser` whether it is a bank transaction, de-duplicates by reference or hash, and stores it in the
   `pending` table. Nothing reaches the transaction history yet.
2. **Review.** At the chosen time `ReminderReceiver` posts a notification. The Review tab shows the queue as a card
   stack. `Suggest` pre-fills category and account from learned payee rules (`rules` table). Approving saves a
   transaction, marks the queued item done and teaches the rule.
3. **Insight.** Home, Transactions and Analysis read the `records` table only.

## Modules (all in `app/src/main/java/com/artha/app`)

| File | Responsibility |
|---|---|
| `SmsParser.kt` | Pure parsing of bank SMS text. Covered by unit tests. |
| `Background.kt` | SMS receiver, inbox scan, reminder alarm, boot receiver, `Prefs` (settings storage). |
| `Db.kt` | SQLite schema and queries. Money is stored as `Long` paise. |
| `Suggest.kt` | Category and account suggestions. |
| `MbakCodec.kt` | `.mbak` import and export (encrypted JSON). |
| `Money.kt` | Formatting and parsing of amounts. |
| `AppState.kt` | `Store` (database and refresh counter), `Session`, `Haptics`, `Dates`. |
| `Theme.kt`, `CategoryStyle.kt`, `Components.kt`, `Frame.kt` | Design system. See `DESIGN.md`. |
| `HomeScreen.kt`, `ReviewScreen.kt`, `AnalysisScreen.kt`, `TransactionsScreen.kt`, `Drawer.kt`, `Accounts.kt`, `Categories.kt`, `Profile.kt`, `Lock.kt`, `EditorScreen.kt`, `SettingsScreen.kt`, `Onboarding.kt`, `MainActivity.kt` | Screens and navigation. |
| `Updater.kt`, `UpdateUi.kt` | In-app updates. |

## State and refresh

Screens read from `Store.db` inside `remember(Store.version)`. After any write, code calls `Store.bump()`,
which increments a Compose state and makes every screen re-query. This keeps the code simple at the data
sizes of a personal finance app.

## Database

`artha.db` tables: `accounts`, `categories`, `records` (type 1 income, 2 expense, 3 transfer), `budgets`,
`pending` (status 0 waiting, 1 approved, 2 dismissed) and `rules` (payee key to category). Record ids are
timestamps in milliseconds. Schema changes need a version bump and a migration in `Db.onUpgrade`.

## Updates

See [RELEASING.md](RELEASING.md). `Updater` reads `releases/latest` from the public GitHub API, compares
semantic versions, downloads the APK and installs it through `PackageInstaller`.

## Privacy boundaries

The app's only network use is `Updater`. Do not add other network calls. Backups never leave the device
unless the user exports them.
