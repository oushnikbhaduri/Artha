# Changelog

All notable changes to Artha are recorded here. The format follows
[Keep a Changelog](https://keepachangelog.com/en/1.1.0/) and the project uses
[Semantic Versioning](https://semver.org/). Each release on GitHub shows the matching section as its notes.

To publish a new version: change the number in `VERSION`, add a section below with the same number, and push.

## [0.20.0] - 2026-12-21

### Added
- Recaps: a story-style look back at your week, month and year (spent, how it compares, top category, biggest expense, quiet days). A card appears on Home on Sunday evening, at the end of the month and at the end of the year, and the menu's Recaps page opens any of them at any time.
- Review streak: Home shows how many days in a row you have looked after your Review queue.
- A quiet note on Home in the evening when you haven't spent anything that day.
- Quick-add notification (Settings, Shortcuts): type something like 250 chai into a notification and it is logged to your default account without opening Artha.
- Home screen widget: today's spending, how much is waiting in Review and an Add button. It shows Locked instead of the amount while you have an app lock set.

## [0.19.0] - 2026-12-21

### Added
- Export (Settings, Your data): a spreadsheet (CSV) of this month, last month, the last three months, this year or everything, or a one-page PDF report for any of the last twelve months. You choose which app to send it to.
- Automatic backup: pick a folder in Settings and Artha saves a .mbak backup there every day or every week, keeping the newest five. Choosing a folder also makes the first backup straight away, and "Back up now" does one on demand.
- A monthly summary notification in the first days of each month, which you can turn off in Settings.

### Notes
- Backups use the .mbak format so Import backup can read them. That format has a fixed key, so keep the backup folder somewhere private.

## [0.18.0] - 2026-12-21

### Added
- People (menu, People): note money you lent or borrowed, see who owes what, and record partial payments as they come back. It only keeps count and never changes your transactions.
- Split a bill: enter the total and who shared it, and everyone's share is added to People.
- Tags: type #trip, #office or any #word in a note. Tag chips on the Transactions tab filter by tag with one tap, and the editor suggests your most used tags.
- Bill photos: attach a photo of a bill to a transaction. It is shrunk and kept only on this phone.
- Statement and SMS notes can carry tags too, since tags live in the note.

## [0.17.1] - 2026-12-21

### Added
- Review: a Select button lets you tick several messages, or Select all, and approve or discard them in one go. Messages without an account are left for you to fix and the app tells you how many.

## [0.17.0] - 2026-12-21

### Added
- Recurring payments (menu, Recurring): rent, subscriptions, SIPs and anything that repeats daily, weekly, monthly or yearly. Artha adds each one on its due date, or puts it in Review for you to confirm. If you have not opened Artha for a while it catches up on missed dates. A notification warns you shortly before a payment falls due.
- Budget alerts: a notification when a category reaches 80% of its monthly budget, and again when it goes over. Budget bars in Analysis now pulse softly when you are close to the limit.
- Savings goals (menu, Savings goals): a jar that fills as you note money put aside, with how much to save each month to reach a deadline, and a small celebration when the jar is full. A goal only keeps count. It does not move money between accounts.

## [0.16.0] - 2026-12-21

### Added
- Import a bank statement. In Settings, choose Import statement and pick the CSV or Excel (.xlsx) file from your bank app.
  - Artha finds the columns by itself (date, description, money out, money in, balance, reference). If it can't, you choose them once and it remembers the layout for that account.
  - You choose which account the statement belongs to.
  - Transactions already in Artha, from SMS or an earlier import, are left out. The rest go to Review so you can check them first.
  - PDF statements can't be read. Download Excel or CSV from your bank app instead.

## [0.15.0] - 2026-12-21

### Added
- Delete account: each account has a Delete button. If it has transactions you choose to move them to another account or delete them too, and Artha asks you to confirm.
- A living sky behind the Home greeting: a drifting sun and clouds in the day, a warm glow at dusk, and twinkling stars with a moon at night.
- The logo gently sways and breathes on the welcome screen, and a leaf sprouts when you clear Review.
- Approving a Review card sends it off with a green burst, and discarding folds it away. The cards below slide up to fill the gap.

### Changed
- Totals on Home and Analysis count up to their values.
- Transactions slide smoothly when the list changes.
- More space between cards in Review and Analysis.

## [0.14.0] - 2026-12-20

### Changed
- A new Artha logo: a sprout growing from a maroon and gold bowl under a golden arc. It is the launcher icon (on a cream background) and the logo on the welcome screen and in the README.

## [0.13.1] - 2026-12-18

### Changed
- Review cards now show just two buttons: Approve, tinted green, and Discard, tinted red. Skip is gone.
- Discard asks "Are you sure?" first, then removes the message from Review for good.
- The "Not a transaction" button inside the card's details is removed, since Discard does the same job.

## [0.13.0] - 2026-12-14

### Added
- Accounts have their own colourful icons. Pick one when adding or editing an account, or let Artha choose from the name. They show in Accounts, in the balance picker and when choosing an account in Review.
- Settings has "Send a test reminder", so you can check the notification works. If notifications are off it takes you to the right place.

### Changed
- Scan inbox now sits below your recent transactions.
- The top of Home has more room: more space around the greeting, the menu button and the balance.
- The app lock only asks for your PIN or fingerprint after the app has been away for 5 minutes.
- Search in Transactions finds notes, categories and accounts, and stays pinned at the top while you scroll.
- "When in the day" shows each time range under its bar: morning 5 am to 12 pm, afternoon 12 pm to 5 pm, evening 5 pm to 9 pm, night 9 pm to 5 am.
- Profile no longer shows arrows on rows that do not open anything.
- Marigold now reads "Bright and sunny", so it no longer repeats Maroon's "warm".

### Fixed
- The daily review reminder now appears at the chosen time even when nothing is waiting, asks for notification permission when you switch it on, and tells you if notifications are blocked.

## [0.12.0] - 2026-12-13

### Added
- Analysis has new cards, all worked out on your phone:
  - Worth knowing: a few plain sentences about the period, such as which category rose and which weekday you spend most on.
  - Where it is heading: your spending projected to the end of the week, month or year, against last time and your budgets.
  - Savings rate for the last 6 periods, and balance over time (all accounts or one).
  - Categories against last month, and one category's spending over the last 6 periods.
  - When in the day you spend, a day-by-day heat map, your biggest expenses, and spending by account.
  - Payments that repeat every month, with the next likely date and a monthly total.
  - Daily rhythm: average spend a day and days without spending.

## [0.11.0] - 2026-12-13

### Added
- Colourful illustrated icons for every category, so each one has its own colours on its tile (category colours still choose the tile).
- Artha's own date, time and dropdown pickers, in your theme: a month calendar, a clock, and a rounded list with a tick on the chosen row. They replace the plain Android dialogs everywhere.
- The update pop-up now shows steps (Download, Install, Restart) with a moving bar while installing, and tells you what to do if Android asks for confirmation.

### Changed
- The Home top section is lighter: only the balance sits in the card, with a shorter hidden amount. Income and spent stay in the This month card below.
- The Spending pace card now says "this month / last month" (or week or year) instead of "this period / last period".

## [0.10.0] - 2026-12-13

### Added
- An Appearance page in the left menu. Choose Auto (Sky, Ocean, Dusk and Midnight through the day) or one of ten themes: Maroon, Forest, Marigold, Indigo, Rose, Slate, Sandstone, Mint, Plum and Charcoal. Every theme has a light and a dark version, set to follow the phone or fixed.
- A new Home greeting with a sunrise, sun, sunset or moon icon, your name, and either the date or how many messages wait in Review.

### Changed
- Appearance moved from Settings to its own page. Maroon is now one of the themes instead of the default; Auto is the default.
- "Good night" is used late in the evening and the small hours.

## [0.9.0] - 2026-12-13

### Added
- Four colour palettes that follow the time of day and fade into each other: Sky (morning), Ocean (afternoon), Dusk (evening) and Midnight (night). Pick Auto or pin one in Settings → Appearance.
- A small calculator in the add and edit screen, so a cost can be added up and used as the amount.
- Time of day can be set on a transaction, next to the date.
- Review is now a scrolling list of cards. Open a card to edit it, then approve with the button.
- Scan inbox sits next to Recent on Home, and you choose how many days to look back.
- Loading placeholders (shimmering shapes) the first time each screen opens.

### Changed
- Expenses are shown in red.
- Rows no longer repeat the rupee sign, and always show the account under the category. The daily totals beside date headings are gone.
- The category in the add and edit screen is a dropdown, and it can create a new category.
- Review no longer picks an account for you. The account must be chosen before a transaction is approved, unless the last digits in the SMS match one of your accounts.
- The Home balance panel is lighter, with a smaller amount and small In and Out chips, and there is space below it.
- Appearance now chooses a palette instead of System, Light or Dark.

### Removed
- The "SMS goes to" setting and "Scan inbox" from Settings.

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
