# Privacy

Artha is built to keep your money information on your phone.

**What Artha reads.** With your permission it reads incoming SMS and the SMS inbox, to find bank
transaction messages (amount, debit or credit, payee, reference, last digits of the account). Messages
that do not look like bank transactions are ignored and not stored.

**Where it is stored.** Only in Artha's private database on your phone. There is no account, no server,
no analytics, no advertising and no crash-reporting service.

**What goes online.** Only one thing: when you open the app, Artha asks GitHub's public Releases page
whether a newer version exists and, if you accept, downloads it. That request contains nothing about
you or your transactions. (Like any web request, GitHub can see your IP address.)

**Backups.** "Export backup" writes a file you choose. Keep it somewhere safe: it contains your
transactions. Android's own cloud backup is switched off for Artha.

**Profile and app lock.** Your profile picture, email, mobile number and city are optional and are kept only inside the app's private storage on your phone. The app-lock PIN is stored only as a salted hash, never as the digits. Fingerprint checks are done by Android itself; Artha never sees your fingerprint. A forgotten PIN cannot be recovered, because there is no account or server to reset it.

**Deleting your data.** Uninstalling Artha, or clearing its storage in Android settings, removes everything it holds.

**Permissions.** Read and receive SMS (find bank messages), notifications (the review reminder),
exact alarms and boot completed (schedule the reminder), internet (update check), install packages
(install an update you approved).

Questions: open an issue on the project's GitHub page.
