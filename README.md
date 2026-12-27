<img src="app/src/main/res/mipmap-xxxhdpi/ic_launcher.webp" width="92" height="92" alt="Fincket wallet and growth chart">

# Fincket

[![Android build checks](https://github.com/ASH-Was-Here/Fincket/actions/workflows/android.yml/badge.svg?branch=main)](https://github.com/ASH-Was-Here/Fincket/actions/workflows/android.yml)

**1.0.0** · Android · Java · Room · [Mahdi Karami](https://github.com/ASH-Was-Here) · Apache-2.0

**Pocket Your Finances**

Fincket is a personal finance app for Android with Persian (RTL) and English (LTR) interfaces. It stores your records locally and lets you plan a budget, compare debt repayment strategies and scan receipts on the device.

## Features

- Record income and expenses, organize categories and review charts and recent transactions.
- Choose a Persian or Gregorian budget month independently of the interface language. Track spending, forecasts and alerts.
- Manage debts, receivables, installment schedules and savings goals. Compare Snowball and Avalanche before recording a payment.
- Explore six months of financial activity, recurring expenses, outliers and a financial health score.
- Read Persian, English and Arabic receipts offline. Review suggested values before creating a transaction.
- Use TGJU exchange rates, scheduled reminders and password-protected local backups.
- Search by description, category, amount or date. Filter by type, category, Gregorian date range and toman amount. Export visible rows to CSV, XLSX or PDF.
- Set language, currency and theme independently. Choose a device lock, automatic timeout, private notifications and a masked dashboard.

## Quick start

1. Add an income and an expense. Tap a row to edit it or hold it to delete. Move transactions out of a category before deleting it.
2. Tap the budget card to set the current limit. Review analytics, both charts and up to five recent transactions. Open all transactions to filter or export.
3. Open the drawer for the scanner, debts and loans, savings goals, categories, reminders, backups or issue reporting. **Settings & help** is in the drawer header.
4. Choose automatic, toman or dollar display. Automatic follows the interface language. A missing rate falls back to toman. The rate panel shows connectivity, source and time.

## Build

Open the folder containing `settings.gradle.kts` in Android Studio. Use the supplied Gradle wrapper, JDK 21 for the Gradle daemon and Android SDK 36.1. The app uses Java 11 source compatibility. Sync Gradle and run one of these commands from the repository root.

| Platform | Debug build |
| --- | --- |
| Windows PowerShell | `.\gradlew.bat :app:assembleDebug` |
| macOS or Linux | `bash gradlew :app:assembleDebug` |

The debug APK is written under `app/build/outputs/apk/debug/`. Minimum Android version is 7.0 (API 24). Local backup requires Android 8.0 (API 26) or later. The first sync needs access to the Android and Maven repositories and JitPack.

## Status

Version **1.0.0** · Version code **6** · Application ID and namespace **com.fincket.app** · Room schema **11** · Target SDK **36**. The intended release tag is `v1.0.0`. Validate the signed build on a device before distribution.

The build uses Room **2.8.5** for both runtime and annotation processing, SQLCipher for Android **4.22.0** and jsoup **1.24.1**. The Room library version and the database schema version are independent.

**Existing installations.** For an in-place update, keep the same application ID and a compatible signing certificate. Back up first and test against a copy of your data. If an earlier build used a different application ID, Android installs Fincket separately. On Android 8 or later, keep the old installation, export a password-protected backup there and import it into an empty new installation. Verify totals, images, receipt links, recurring reminders and repayment plans before removing any original. Never copy a database or Keystore files between applications. Builds made from this project use the same application ID unless you change it explicitly.

## Changes in this release

- Transaction success follows the database commit. Monetary records use integer hundredths of one toman. The storage layer encrypts the database and includes receipt images in the same transaction.
- Search, filters, spreadsheet and PDF export, device authentication, appearance preferences, independent currency, a quick guide and local data reset are available.
- Tap the budget card to manage the active budget. The editor checks both calendars and flags conflicting records from older installations.
- Smart analytics and Add Transaction appear above both charts and the recent transaction list. The side menu holds seven secondary actions.
- The reporting service sends confirmed reports to a fixed recipient with the subject **Fincket Report**. With an empty endpoint, users can write and copy a report locally. With a configured endpoint, they can also send it after confirmation. Keep configured copies out of public repositories.
- [Google Apps Script setup](#google-apps-script-setup) · [Optional Python relay](#optional-python-relay)

## Privacy

The app stores records and processed receipt images in a local SQLCipher database. Android Keystore protects the database key. The scanner uses the system camera and file picker. Temporary camera files are removed after processing or cancellation. OCR runs on the device. Settings such as reminder dates, payment plan and exchange rate are stored separately in app-private preferences.

Choosing dollars or manually refreshing the rate makes a public HTTPS request to TGJU. Only a confirmed support report transmits the typed text and a random request ID to the configured endpoint. Hosting and mail providers may retain messages and network metadata. Avoid financial details in reports. Copying a report places the text on the device clipboard.

Settings & help includes a local reset. After two confirmations, Android clears the app's local data. External exports, backups and previously sent reports are outside that reset. CSV, Excel and PDF files contain readable financial data. Use a protected destination and remove unnecessary copies.

## License

Copyright 2026 Mahdi Karami (@ASH-Was-Here). Original Fincket code is available under the **Apache License 2.0**. See `LICENSE` and `NOTICE`. Third-party terms remain in effect. The app includes notices under Settings & help.

| Component | Attribution and terms |
| --- | --- |
| AndroidX, Material Components, Tesseract4Android, MPAndroidChart | Apache 2.0, see `LICENSES/Apache-2.0.txt` |
| English, Persian and Arabic OCR models | tessdata_fast, Apache 2.0. The bundled bytes matched the corresponding upstream models by SHA-256 during packaging. See `app/src/main/assets/tessdata/LICENSE.txt`. |
| SQLCipher for Android | Zetetic, see `LICENSES/SQLCipher.txt` |
| jsoup | Jonathan Hedley, see `LICENSES/jsoup.txt` |

Review dependencies and notices against the exact binary you distribute.

## Documentation

- [Technical report](#technical-report)
- [QA plan](#qa-plan)
- [Release gate](#release-gate)
- [Security notes](#security-notes)
- [Local signing instructions](#local-signing-instructions)

## Continuous integration

The workflow in `.github/workflows/android.yml` checks the public template, documentation links, standalone tests, simulated reports and the optional relay before debug and release assembly, unit tests and lint. CI has no signing credentials. Review the actual GitHub Actions run and test the signed build separately.

## Technical report

### Architecture and data

The Android module uses Java, XML, Activities, LiveData and ViewModels. Repositories coordinate Room DAOs on a serialized writer. The scanner and analytics also read Room directly. A transaction result survives screen rotation. Storage opens in the background before the ledger appears. The device authenticates users when the optional app lock is enabled.

```mermaid
flowchart TD
  UI[Activities and XML] --> VM[ViewModels and LiveData]
  VM --> Repo[Repositories]
  Repo --> DB[Room and SQLCipher]
  UI --> Scan[Local receipt OCR]
  Scan --> DB
  UI --> Analysis[Financial analysis]
  Analysis --> DB
  UI --> Reports[Confirmed support reports]
  UI --> Rate[TGJU rate lookup]
```

```mermaid
erDiagram
  CATEGORY ||..o{ TRANSACTION : classifies
  TRANSACTION o|..o{ RECEIPT : links
  RECEIPT ||--o{ RECEIPT_PART : stores
  DEBT ||--o{ DEBT_PAYMENT : receives
  FINANCIAL_GOAL ||--o{ GOAL_CONTRIBUTION : records
  BUDGET }o..o{ TRANSACTION : "matches by period"
```

The budget relation uses dates. Category and transaction links are checked by application logic. Payment, contribution and image rows use cascading foreign keys. Removing a transaction detaches receipts. Removing a receipt deletes its image chunks and preserves the transaction.

The historical migration chain adds transaction indices (4→5), debts and payments (5→6), goals and contributions (6→7), receipt records (7→8), goal colors (8→9), receipt-link repair (9→10) and integer amounts plus image chunks (10→11). The new installation imports older data through schema 10 backups. Each amount rounds half up to two decimals. An amount outside 0.01 to 10,000,000,000,000 toman after rounding is rejected. Test representative data before switching.

### Source map

| Location inside `app/src/main/java/com/fincket/app` | Responsibility |
| --- | --- |
| `data/` | Room entities, DAOs, migrations, protected key and repositories |
| `viewmodel/` | Form results, filtering, file tasks and report state |
| `util/` | Budget periods, payoff, analytics, validation, exchange rate, export and backup |
| `ocr/` and `notification/` | Receipt extraction and reminder scheduling |
| `ProtectedActivity`, `UnlockActivity`, `PreferencesActivity` | Authentication, privacy, help and local controls |

### Budgets and cash flow

Balance equals income minus expenses. Both calendar systems map to local date intervals that include the first day and exclude the first day of the next month. Two intervals overlap when `a.start < b.end && b.start < a.end`. The editor checks other rows inside a Room transaction. If older records both include today, the dashboard reports a conflict and pauses budget-specific alerts until the user resolves it.

A budget of 5,000,000 toman with 4,000,000 spent has 1,000,000 remaining and 80% utilization. The progress bar is clamped to 0–100%. The budget forecast extrapolates spending per elapsed day over the full period.

### Debt and savings

`Settlement` works in integer hundredths. Each month it optionally accrues interest at the annual percentage divided by 1,200, then checks and pays the minimums. Snowball directs extra funds to the smallest remaining balance. Avalanche prioritizes the highest rate. Ties follow input order. The simulation stops on repayment, insufficient cash for minimums or a 600-month limit. The result includes first-month payments, payoff order, balances and total interest. Receivables and settled items are excluded.

`InstallmentPlanner` computes a payment from the balance and term when needed. It flags a payment that cannot cover interest and clamps dates to each month's last day. The forecast leaves recorded payments untouched. Actual debt payments have a separate ledger from income and expense transactions.

`GoalMath` calculates remaining savings as `max(0, target − saved)`, caps progress at 100% and rounds required daily savings up. Withdrawals are limited to the saved amount. Reminder advice uses 1, 7 or 30 days capped by days to deadline. A reminder moves no money.

### Analytics

The six-month view uses Gregorian months. Invalid and future dates are skipped. Net savings equal income minus expenses. Savings rate divides net savings by positive income.

- **Forecast** starts an exponential moving average at the first nonzero historical monthly expense and averages each later nonzero month with the prior estimate. It blends that estimate with the current pace using elapsed and remaining days as weights. The result is at least the amount already spent.
- **Outliers** require at least four earlier expenses in the same category. For a sorted history of length `n`, use the zero-based indices `floor((n−1)/4)` and `floor(3(n−1)/4)`. Flag amounts above `Q3 + 1.5 × (Q3 − Q1)`.
- **Recurrence** requires the same trimmed, lowercased description and normalized amount in three distinct months.
- **Health score** uses up to 30 points for savings, 20 for absence of overdue debt, 25 for budget adherence and 10 for the change in expenses. It normalizes over available criteria and requires positive income. The score describes activity in the app.

### OCR, rates and reminders

Tesseract4Android runs the three bundled models locally. Receipt processing handles orientation, resizing, candidate merchant, final amount, date, currency and category. Exact duplicate checks use the saved JPEG's SHA-256 digest. Similarity warnings use receipt metadata. Review the proposed rial-to-toman conversion before creating a transaction.

`ExchangeRate` reads the adjacent value of the TGJU current-rate cell via HTTPS and jsoup. Successful lookups cache a positive rial-per-dollar rate and timestamp. Refreshes use a 15-minute cache window and 15-second network timeout. Dollars equal `toman × 10 / rate`. Forms capture the rate on opening and retain an unchanged original amount. USD selection falls back to IRT without a valid rate. A change in the source page can interrupt refreshes.

AlarmManager and receivers handle scheduled reminders, reboot and clock changes. Budget checks also run after applicable edits. Verify notification permission, channel settings and battery restrictions when testing delivery. The camera delegates to a camera app and the gallery uses the system content chooser.

[Back to documentation](#documentation)

## QA plan

Run the following from the repository root in Bash. The service simulations use local test doubles. They do not deliver mail.

| Check | Command | Expected coverage |
| --- | --- | --- |
| JVM unit tests | `bash gradlew :app:testDebugUnitTest` | 3 tests for rate parsing, amounts and search |
| Standalone Java suites | `bash tools/check-java.sh` | 124 checks |
| Report client and Apps Script | `bash tools/check-reports.sh` | 53 client checks also counted above, 13 service simulations |
| Optional Python relay | `python3 -B -m unittest discover -s report-service` | 6 tests |

Use JDK 21, Node 18+ for the Apps Script simulation and Python 3.11+ for the relay. The counts above concern host tests. Run `python3 tools/check-public.py` on a clean public checkout before Android Studio creates `local.properties`. This check intentionally rejects a configured reporting endpoint. Run the Android checks from the project root.

```sh
bash gradlew :app:assembleDebug :app:testDebugUnitTest :app:lintDebug :app:assembleRelease
```

Verify that a signed update opens an existing encrypted ledger before importing any backup. Compare transaction totals, receipt images and debt balances. Separately restore a backup on an empty test installation. Use `bash gradlew :app:connectedDebugAndroidTest` on an isolated test device. The device suite includes budget overlap, concurrent inserts, schema 10 conversion, invalid-row rollback and receipt image deletion.

Record the build, device model, Android version, expected result and actual result. Use synthetic data for all evidence.

| On-device exercise | Expected behavior |
| --- | --- |
| Check app lock from launcher and notification | Cancel, retry, rotate, return after each timeout and verify private previews. |
| Filter by date, type, category and range | Open CSV, XLSX and PDF. Compare visible rows, Persian text, literal descriptions and base amounts. |
| Set currency, theme and language independently | Reopen and verify that changing one choice preserves the others. |
| Reset on a disposable device | Cancel first. Confirm only on throwaway data. External backups remain. |
| Insert, edit and delete an expense | Balances and both charts refresh. Income does not consume a budget. |
| Enter overlapping Persian and Gregorian months | The second period is rejected. Restored conflicts stay visible for correction. |
| Cross 80% and 100% with notifications allowed, then test a disabled alert | Enabled alerts trigger once per threshold. Check permissions again on a fresh Android 13+ install. |
| Compare strategies, add a real payment, deposit and withdraw savings | Simulations preserve the ledger. Real entries update balances and history. |
| Scan offline and review the OCR result | Only a confirmed transaction enters the ledger. Removing that transaction preserves the receipt. |
| Test TGJU on Wi-Fi, mobile data and offline | Check cached age, IRT fallback and both currencies without changing base values. |
| Test support reporting | With a blank endpoint check copy-only mode. With a configured service check cancellation, offline retry and one confirmed synthetic message in the intended mailbox. |
| Restore a backup on disposable data | Compare records, images, preferences and totals. Try an incorrect password, an invalid file and low storage. |
| Switch language, theme and font scale, then reboot | Check RTL/LTR, readable dialogs, saved preferences and reminder rescheduling. |

[Back to documentation](#documentation)

## Release gate

The release owner records acceptance against an identified build.

- [ ] Android build and lint reviewed
- [ ] Historical migration tests completed
- [ ] QA plan executed on physical device and signed release
- [ ] No unresolved critical defects and exceptions documented
- [ ] Backup/restore tested with disposable data and across devices
- [ ] OCR, exchange rates and notifications validated
- [ ] Dependency and model notices verified in the final binary
- [ ] Signed APK built locally and signature verified
- [ ] Update tested with compatible signing key
- [ ] SHA-256 checksums recorded for distributed binaries
- [ ] QA records sanitized
- [ ] GitHub CI verified and stable tag v1.0.0 created only after approval

[Back to documentation](#documentation)

## Security notes

Report suspected vulnerabilities privately to the repository owner. Omit personal receipts, transaction details, backup files and signing credentials from public issues. Keep passwords, signing keys, production email addresses and editor access private. A deployed web app URL is visible to people who install a connected build. Anyone who obtains the URL can consume its quota.

The standalone backup uses AES-256-GCM and PBKDF2-HMAC-SHA256 with 600,000 iterations, a random 128-bit salt and a 96-bit nonce. The encrypted database uses a different, device-bound key. The biometric prompt controls screen access. Background reminder checks need access to the ledger. An unlocked or compromised device can expose local information.

Backup writes schema 11 and reads schemas 10 and 11. The PFB payload contains eight logical tables, JPEGs and selected preferences. Its limits are 32 MiB for plaintext and 20 MiB for images. The app checks types, relationships and image hashes, then replaces financial rows and images in one transaction. A journal keeps prior preferences until commit and replays them at next database open after interruption. Screen lock, appearance, language and currency choices remain device-local.

### Known limitations

- The app depends on the public TGJU page layout. Cached rates can age and are indicative only.
- Analytics use Gregorian months. Budget calendars are independent. The filtered export always uses ISO dates and original toman amounts.
- OCR quality depends on the paper, language and lighting. Financial entries require review.
- Notifications can be delayed by battery controls. The optional lock uses the device credentials. Keep a recoverable backup before changing device security.
- A failed external export can leave a partial document. Discard it and retry. Low-memory devices may require smaller archives.
- The build badge tracks the public main branch. Device testing, signing and independent security review are separate steps.

### Contribution and maintenance

Keep changes focused. Add tests for calculations or migrations, document user-facing changes and use synthetic examples. Reproduce ordinary defects with version, platform and steps. Report security issues privately. For subsequent releases, test upgrades on copies of prior data, revisit dependency updates and document any changed data format.

See [Google Apps Script setup](#google-apps-script-setup) and [Optional Python relay](#optional-python-relay) for delivery controls.

[Back to documentation](#documentation)

## Local signing instructions

1. Keep the previous application installed until backup recovery has been verified. For an in-place upgrade, use the same application ID and a compatible signing certificate. A different ID creates a separate installation.
2. Run `bash gradlew :app:assembleRelease` or `.\gradlew.bat :app:assembleRelease` on Windows. The source project leaves release credentials to the owner.
3. In Android Studio choose **Build → Generate Signed Bundle / APK → APK**. Select module `app`, your existing keystore and alias, and the `release` variant. Store the key outside Git.
4. Verify `com.fincket.app`, version 1.0.0 (6) and the signing certificate. Test both a fresh install and recovery from a known backup.
5. Optimization is opt-in with `-PfincketOptimize=true`. Retest Room, OCR native libraries, charts, reports and backups for any optimized build.

[Back to documentation](#documentation)

## Google Apps Script setup

The public template is in `report-service/apps-script/Code.gs`. Set FINCKET_SENDER and FINCKET_RECIPIENT only in a private standalone Google Apps Script project. Use the intended sender as the deployment owner. No SMTP host, password or Gmail application password is required for this route.

1. Copy `report-service/apps-script/Code.gs` into the private editor and configure both addresses. Run setupFincket and review its permissions as the sender. This checks the effective account and mail quota without sending mail.
2. Deploy a versioned web app that executes as the owner and accepts anonymous callers if appropriate. A signed-out GET on the /exec URL should show FINCKET READY. Never share editor access.
3. Put only the public URL in app/src/main/res/values/report_config.xml. Rebuild and verify delivery using synthetic text. Clear this XML value in the public source copy.
4. Keep either this route or the optional Python relay configured. Android selects the transport using the URL. The Python relay is not required for Apps Script.

### Request and acknowledgement

POST text/plain encoded as UTF-8 to the deployment URL. The first line is FINCKET/1 followed by a space and a random UUID v4. A newline separates the confirmed user text. The client sends no account ID, transaction, image, device details or log. The server pins the recipient and subject. No caller-supplied fields can set mail headers.

A successful receipt is plain text in the form `FINCKET/1 ACCEPTED <same-uuid>`. A bare HTTP success, login page, or unrelated receipt does not count. A Google ContentService 302 or 303 is followed only with a bodyless GET to the HTTPS script.googleusercontent.com/macros/echo response path. No report is posted again. Google response format changes may require updating this check. The user must independently verify delivery in the recipient mailbox.

### Limits and privacy

The endpoint is public. Anyone with the URL can submit reports or consume quota. The example applies a global limit of 5 new attempts in 60 seconds and 60 in 24 hours, plus the remaining provider quota. A script lock serializes reservations. A request fingerprint, time and status are kept in script properties. The raw text is sent by email and is not persisted in those properties. Old entries are dropped on subsequent successful state writes. The 24-hour retry window is independent of physical data deletion. Mail and hosting providers can retain messages and network metadata.

Repeated identical text with the same ID reuses the previous acknowledgement. An ambiguous mail operation keeps its reservation to avoid an automatic duplicate. Closing a form may generate a new ID on the next attempt. This is a modest-volume configuration. Before broad distribution, consider stronger traffic controls and review disclosure, mailbox access and retention. An owner can archive a deployment to stop requests.

Run `bash tools/check-reports.sh` in the Fincket directory with a JDK 21 and Node 18+ for an offline wire-format simulation. It does not contact Google. Verify live delivery separately in the destination mailbox.

### Google references

- [Deploying web apps and choosing the execution identity](https://developers.google.com/apps-script/guides/web)
- [Content Service and redirect handling](https://developers.google.com/apps-script/guides/content)
- [Effective user](https://developers.google.com/apps-script/reference/base/session)
- [MailApp](https://developers.google.com/apps-script/reference/mail/mail-app)
- [Service quotas](https://developers.google.com/apps-script/guides/services/quotas)

[Back to changes](#changes-in-this-release)

## Optional Python relay

The `report-service` directory contains a Python relay that runs on a separate host. Leave `report_endpoint` empty until the relay is ready. Users can still write and copy reports locally.

### 1. Configure email

Choose one sender address for Fincket and one inbox for the administrator. The provider must allow SMTP authentication over implicit TLS and authorize the sender address. The relay uses password authentication and implicit TLS. It does not support STARTTLS on port 587 or OAuth. Set the following environment variables on the host using its private configuration or secrets manager.

| Variable | Value |
| --- | --- |
| `SMTP_HOST` | SMTP server hostname |
| `SMTP_PORT` | Implicit TLS port, default 465 |
| `SMTP_USER` | Username for the sending account |
| `SMTP_PASSWORD` | SMTP password or an app-specific password if supported |
| `REPORT_FROM` | One authorized sender address for Fincket |
| `REPORT_TO` | One fixed address for the administrator |

The server sets the sender, recipient and subject. Use **Fincket Report** as the subject filter in the administrator’s inbox. Keep the addresses and credentials out of the Android project, repository and APK. The form collects no email address from the user, so the administrator cannot reply directly.

### 2. Test and deploy the relay

On the relay host, run these commands from the `report-service` directory with Python 3.11 or later. The tests simulate SMTP without sending email.

```sh
python3 -B -m unittest -v
python3 -m venv .venv
.venv/bin/python -m pip install gunicorn
.venv/bin/gunicorn --bind 127.0.0.1:8090 --workers 1 --threads 4 --timeout 45 relay:application
```

For a persistent deployment, use the host’s service manager to run Gunicorn under a low-privilege account. Keep the internal port private and expose only the route below through an HTTPS reverse proxy with a valid certificate. This Nginx snippet assumes you have configured the hostname, certificate and TLS settings for your environment.

```nginx
# In the http block, outside server
limit_req_zone $binary_remote_addr zone=fincket:10m rate=3r/m;

# Inside the HTTPS server block
location = /v1/reports {
    limit_req zone=fincket burst=2 nodelay;
    limit_req_status 429;
    client_max_body_size 8k;
    proxy_read_timeout 25s;
    proxy_pass http://127.0.0.1:8090;
    access_log off;
}
```

Send the report as a UTF-8 plain-text `POST` body of up to 2,000 characters. Include a random UUID v4 in the `X-Report-ID` header. This ID identifies a single submission so the server can recognize retries without identifying the user or device. An HTTP `204` response with the header `X-Fincket-Report: accepted` indicates that SMTP accepted the message. Check the recipient’s inbox to confirm delivery.

Before exposing the endpoint publicly, set per-IP rate limits, review the provider’s daily quota, configure abuse monitoring and define a data retention policy. Exclude request bodies, passwords and financial information from server and proxy logs. The hosting and email providers can see network metadata.

Each relay process tracks up to 20 attempts per minute in memory. For 15 minutes after a successful submission, it suppresses retries with the same request ID and body. A restart clears this state, and separate processes maintain independent records. Use shared storage for rate limits and duplicate detection when scaling up.

### 3. Connect the Android app

Once the relay is ready, put only its public HTTPS URL in `app/src/main/res/values/report_config.xml`. Replace the example domain below with your own.

```xml
<resources>
    <string name="report_endpoint" translatable="false">https://reports.example.org/v1/reports</string>
</resources>
```

Use the exact path `/v1/reports`. Avoid redirects, query parameters and embedded usernames. Rebuild the app and install it with the same signing key as the previous version. Before making the service public, send a synthetic report to an authorized test recipient and verify delivery in the inbox. If the domain and path stay the same, you can change the email addresses in the server configuration alone.

[Back to changes](#changes-in-this-release) · [Back to documentation](#documentation)
