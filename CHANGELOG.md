# Changelog

All notable changes to Artha are recorded here. The format follows
[Keep a Changelog](https://keepachangelog.com/en/1.1.0/) and the project uses
[Semantic Versioning](https://semver.org/). Each release on GitHub shows the matching section as its notes.

To publish a new version: change the number in `VERSION`, add a section below with the same number, and push.

## [0.8.0] - 2026-12-12

### Added
- A left menu (swipe from the edge, or tap the menu button) with Accounts, Categories, Feedback (coming soon), Check for updates, Profile and Settings.
- Accounts page: see every account with its balance, add, edit and delete accounts, and open the transactions of one account.
- Categories page: choose a colour, a symbol and a note for every category, besides its name.
- Profile page: a profile picture, name, email, mobile and city. All of it stays on the phone.
- App lock: set a 4-digit PIN in Settings → Security, and optionally unlock with your fingerprint.
- Transactions can be filtered by type, account, category and date range, on top of the monthly view and search.

### Changed
- "Activity" is now called "Transactions", with larger dates and amounts, tighter rows and a light line between them.
- Home no longer shows the account cards or the "you've used x%" message; the balance card is all there is.
- Name and profile settings moved from Settings to Profile; categories moved from Settings to the menu.

## [0.7.0] - 2026-12-12

### Added
- Category management screen (Settings → Categories): add, rename and delete categories. Deleting one in use asks where its transactions should move.
- "New category" when adding or editing a transaction and from the review card.
- Choose which account's balance Home shows, or all together.

### Changed
- Balances on Home are hidden as dots until you tap the eye (they hide again after 10 seconds). Switch this off in Settings → Privacy on Home.
- The Home greeting types your name out when the app opens.
- Transaction lists now show the category as the title and the note as the subtitle.
- Deleting a transaction, by swipe or from the editor, now asks "Are you sure?" first.

## [0.6.0] - 2026-12-12

### Changed
- A new welcome experience: animated logo, sliding pages, and items that rise in one by one.
- Permissions are now a friendly checklist. Each card explains why it is needed and ticks over when allowed, with an optional "keep running in the background" card.
- A short "How it works" and "Private by design" introduction before your name is asked.

## [0.5.0] - 2026-12-12

### Added
- Analysis tab with category breakdown, income against spending, spending pace, weekday pattern, income sources, top payees and budgets.
- Artha asks for your name when you first open it, together with the permission requests.
- Updates: when you open the app and a newer version exists, Artha downloads and installs it in place. No account or token needed.
- Versioned releases with notes, using semantic versioning.

### Changed
- New look based on the Artha logo: deep maroon, saffron and warm cream.
- New launcher icon.
- Reports moved into the Analysis tab.

### Removed
- The default name that used to be filled in for everyone.

### Security
- The signing key is no longer stored in the repository.
