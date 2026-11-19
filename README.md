# LendLoop — Borrow. Return. Repeat.

LendLoop is a campus borrowing platform built as a Java desktop application. Students borrow calculators, lab coats, books, kits and sports gear from each other instead of buying things they only need for a few days. Every pickup and return is verified in person with a single-use QR code, and two-way ratings build trust across the community.

![Dashboard](docs/screenshots/02-dashboard.png)

| Sign in | Explore | Item details |
|---|---|---|
| ![Sign in](docs/screenshots/01-sign-in.png) | ![Explore](docs/screenshots/03-explore.png) | ![Item](docs/screenshots/04-item-details.png) |
| **QR handoff** | **Admin overview** | **Pickup code** |
| ![QR](docs/screenshots/08-qr-handoff.png) | ![Admin](docs/screenshots/11-admin-overview.png) | ![QR code](docs/screenshots/16-dialog-qr-code.png) |

All screenshots are in [`docs/screenshots`](docs/screenshots).

---

## Contents

1. [Features](#features)
2. [Technology stack](#technology-stack)
3. [Installation and running](#installation-and-running)
4. [Sample accounts](#sample-accounts)
5. [Live demo script](#live-demo-script)
6. [Project structure](#project-structure)
7. [Architecture](#architecture)
8. [Database design](#database-design)
9. [How the key features work](#how-the-key-features-work)
10. [Security](#security)
11. [Testing](#testing)
12. [Configuration](#configuration)
13. [Troubleshooting](#troubleshooting)
14. [Credits and licences](#credits-and-licences)

---

## Features

**Accounts and profiles**
- Registration restricted to college e-mail addresses (`@campus.edu`, configurable), sign-in, sign-out, change password.
- Passwords hashed with PBKDF2-HMAC-SHA512 (210,000 iterations, random salt per user).
- Student and administrator roles. Suspended accounts cannot sign in, and are signed out within 20 seconds if suspended mid-session.
- Profiles with name, department, year, phone, bio and profile picture.

**Browse and discover**
- Marketplace grid of item cards with photos, category badges, live availability and owner rating.
- Search by name, description or category; filter by category, condition and "available now"; sort by newest, top-rated owner, most borrowed or name.
- Item details: large photo, description, borrowing terms, pickup location, owner card with ratings, and an availability calendar that shows booked dates.

**Listings**
- List an item with a drag-and-drop photo, title, category, condition, description, maximum borrowing period, pickup location and terms, with a live preview of the card.
- Edit, pause/resume or delete listings. Deleting is blocked while the item is lent out; pending requests are cancelled and their borrowers notified.

**Borrowing**
- Request an item for specific dates. The date pickers disable booked days and enforce the owner's maximum period.
- Owners approve or decline, optionally with a note. Approving automatically declines other overlapping requests.
- Double booking is impossible (see [concurrency](#preventing-double-booking)).
- My Borrowings: active, overdue, pending, completed and closed. My Listings: items, incoming requests, items lent out and lending history.

**QR handoff**
- Approval issues a single-use pickup code; pickup issues a return code. Codes are shown as branded QR images (with a typeable 12-character code) and can be saved as PNG.
- Owners verify by webcam scan, by uploading a photo/screenshot of the code, or by typing the code. Pickup and return times are recorded.
- Codes cannot be reused, and only the item's owner can verify them.

**Return tracking and notifications**
- Due dates, countdowns and progress bars; overdue loans are detected automatically.
- A background job sends "due today/tomorrow" reminders and overdue alerts (once each), expires unanswered requests and closes missed pickups.
- In-app notification centre with unread filter and badges; new notifications pop up as toasts while the app is open.

**Reputation**
- After a completed loan, borrower and lender rate each other once (1–5 stars plus a comment).
- Profiles show average rating, separate lender/borrower ratings, review list and an on-time return reliability score.

**Administration**
- Overview with platform statistics, a 30-day request chart, listings-by-category donut, loans-by-category bars, top lenders and open reports.
- User directory: search/filter, suspend/reactivate, grant/remove admin rights.
- Listing moderation (remove with a reason, restore), transaction monitor with state filters, and report/dispute handling (start review, resolve, dismiss, suspend user, remove listing).

**Interface**
- Custom design system on FlatLaf: Inter typeface, Lucide vector icons, indigo brand palette, rounded cards with soft shadows.
- Custom Swing components: buttons with animated hover, item cards with lift and image zoom, segmented tabs with a sliding indicator, toasts, modal dialogs over a dimmed window, calendar date pickers, charts, empty states and loading spinners.
- Responsive layouts (the item grid reflows with the window width) and background loading so the UI never freezes.

## Technology stack

| Purpose | Technology |
|---|---|
| Language | Java 17 (runs on any JDK 17 or newer) |
| User interface | Java Swing, FlatLaf 3.8 (+ Inter font, SVG icons), MigLayout |
| Database | MySQL 8.0, JDBC (MySQL Connector/J 8.4) |
| QR codes | ZXing 3.5 (generation and decoding), webcam-capture (optional live scanning) |
| Build | Maven (wrapper included, no installation needed) |
| Tests | JUnit 5 |

## Installation and running

### 1. Prerequisites

- **JDK 17 or newer** on the PATH (`java -version`).
- **MySQL Server 8.0** running locally (the default port is 3306).

Maven does not need to be installed: the project includes the Maven wrapper (`mvnw.cmd` / `mvnw`), which downloads Maven automatically the first time.

### 2. Create the database

Choose one option.

**Option A — let LendLoop create it.** Configure the connection (step 3) and start the app. If the `lendloop` database doesn't exist yet, LendLoop shows a setup screen with a *Create database with sample data* button that runs the bundled script.

**Option B — run the script yourself.** In MySQL Workbench open `database/lendloop.sql` and execute it, or from a terminal:

```bat
mysql -u root -p < database\lendloop.sql
```

The script creates the `lendloop` database, all tables, constraints, indexes, two reporting views and realistic sample data. **It drops an existing `lendloop` database first**, so running it again resets the demo data.

> All sample dates are relative to the moment the script runs, so loans are always "due tomorrow", "overdue" and so on exactly as designed. **Re-run the script on the day of your demonstration** for the freshest data.

### 3. Configure the connection

Copy `config/db.properties.example` to `config/db.properties` and fill in your MySQL details:

```properties
db.host=localhost
db.port=3306
db.name=lendloop
db.user=lendloop_app
db.password=your-password
```

Using a dedicated account instead of `root` is recommended (least privilege). `database/create_app_user.sql` creates one; run it once as root after changing the password inside it.

> On the development machine this is already done: a `lendloop_app` MySQL user exists with rights only on the `lendloop` and `lendloop_test` databases, and its password is stored in `config/db.properties`. The root password is not stored anywhere.

`config/db.properties` is excluded from version control and its values are never shown in the application. LendLoop also looks for the file in `~/.lendloop/db.properties`, or wherever `-Dlendloop.config=path` points.

### 4. Build and run

**Easiest (Windows):** double-click `run.bat`. It builds the app the first time and then starts it.

**From a terminal:**

```bat
mvnw.cmd clean package          :: builds target\LendLoop.jar and runs the tests
java -jar target\LendLoop.jar
```

On macOS/Linux use `./mvnw clean package` and `./run.sh`. To skip the tests while building, add `-DskipTests`.

**From an IDE (IntelliJ IDEA, Eclipse, NetBeans, VS Code):** open the folder as a Maven project and run `com.lendloop.LendLoopApp`.

## Sample accounts

| Role | Email | Password | Notes |
|---|---|---|---|
| Administrator | `admin@campus.edu` | `Admin@123` | Meera Krishnan, admin console |
| Student (main demo) | `aarav.sharma@campus.edu` | `Student@123` | Has active, overdue, pending and completed loans, plus incoming requests |
| Student | `priya.patel@campus.edu` | `Student@123` | Lent Aarav the calculator; is borrowing his screwdriver set |
| Student | `kabir.singh@campus.edu` | `Student@123` | Requested Aarav's HDMI cable |
| Student | `aditya.verma@campus.edu` | `Student@123` | Approved Aarav's DSLR booking (pickup pending) |
| Student | `neha.joshi@campus.edu`, `sneha.reddy@campus.edu` | `Student@123` | Overlapping requests for Aarav's GATE papers |
| Suspended | `karan.malhotra@campus.edu` | `Student@123` | Shows the "account suspended" sign-in error |

Every other sample student (`rohan.mehta`, `ananya.iyer`, `arjun.nair`, `diya.kapoor`, `vikram.rao`, `ishita.gupta`, `tanvi.desai` at `@campus.edu`) also uses `Student@123`. The sign-in screen has *Student demo* and *Admin demo* buttons that fill in the first two accounts (turn them off with `demo.quick-login=false`, see [Configuration](#configuration)).

## Live demo script

A 10-minute walkthrough that shows every major feature:

1. **Sign in** as *Student demo* (Aarav). Point out the dashboard: overdue warning, due-soon progress bars, incoming requests and recent activity.
2. **Explore**: search "calculator", filter *Electronics*, toggle *Available now*, resize the window to show the grid reflowing.
3. **Item details**: open a free item, pick dates (booked days are disabled), send a request.
4. **My Listings → Requests**: Neha and Sneha both want the GATE papers for overlapping dates. Approve Neha's; Sneha's is declined automatically (double-booking prevention).
5. **QR handoff (borrower side)**: My Borrowings → *Show pickup QR* on the Canon DSLR → *Save as image*.
6. **QR handoff (owner side)**: sign out, sign in as `aditya.verma@campus.edu`, open *QR Handoff* → *Upload QR image* and pick the saved PNG (or hold a phone showing the code up to the webcam with *Scan with camera*, or type the 12-character code) → *Confirm pickup*. Upload the same image again: it is rejected as already used.
7. **Return and review**: Priya is still holding Aarav's screwdriver set. Sign in as Priya → My Borrowings → *Show return QR* → *Save as image*. Sign in as Aarav → QR Handoff → *Upload QR image* → *Confirm return*, then rate Priya under My Listings → History.
8. **Notifications and profile**: show the notification centre and Aarav's profile (ratings, reliability, reviews).
9. **Admin**: sign in as *Admin demo*. Show the overview charts, suspend/reactivate a user, remove a listing with a reason, filter overdue transactions and resolve the open late-return report.

## Project structure

```
LendLoop/
├── pom.xml                      Maven build (dependencies, runnable jar)
├── mvnw, mvnw.cmd, .mvn/        Maven wrapper
├── run.bat, run.sh              Launchers
├── config/
│   ├── db.properties            Your database connection (not committed)
│   └── db.properties.example    Template
├── database/
│   ├── lendloop.sql             Schema, constraints, views and sample data
│   └── create_app_user.sql      Optional least-privilege MySQL user
├── docs/screenshots/            Screenshots of every screen and dialog
└── src/
    ├── main/java/com/lendloop/
    │   ├── LendLoopApp.java     Entry point
    │   ├── model/               Entity classes and enums (User, Item, BorrowRequest, Loan, ...)
    │   ├── database/            Configuration, connection pool, transactions, installer
    │   ├── dao/                 One DAO per table, all SQL with prepared statements
    │   ├── service/             Business rules, authorization, notifications, reminders
    │   ├── controller/          Screen controllers, navigation, background tasks
    │   ├── view/                Main window and shell
    │   │   ├── theme/           Colours, fonts, icons, FlatLaf overrides
    │   │   ├── components/      Reusable custom Swing components
    │   │   ├── screens/         The application screens (+ admin/)
    │   │   └── dialogs/         Modal dialogs
    │   ├── utils/               Password hashing, validation, dates, images, QR, webcam
    │   └── devtools/            Not used at runtime: sample-image and screenshot generators
    ├── main/resources/
    │   ├── icons/               Lucide SVG icons
    │   ├── images/              Logo (SVG) and illustrated sample item images
    │   ├── config/              Default app settings
    │   └── com/lendloop/view/theme/FlatLightLaf.properties
    └── test/java/               JUnit tests
```

## Architecture

LendLoop uses a layered MVC design. Each layer only talks to the one below it.

```mermaid
flowchart TD
    V[View<br/>Swing screens, dialogs, components] -->|user actions| C[Controller<br/>one per screen + MainController]
    C -->|calls in background via UiTask| S[Service<br/>business rules, authorization]
    S --> D[DAO<br/>SQL with PreparedStatement]
    D --> DB[(MySQL<br/>lendloop)]
    S --> U[Utils<br/>hashing, QR, images, validation]
    C -->|render data| V
```

- **View** classes only build the interface and forward events to their controller. They never touch the database.
- **Controllers** (e.g. `ExploreController`) run service calls on a background thread with `UiTask` (a `SwingWorker`), then hand the result to the view, so the window never freezes. Errors become friendly toasts via `Errors`.
- **Services** hold every business rule and check permissions using the signed-in user from `Session` (e.g. "only the owner can approve", "you can't borrow your own item"). They throw `ServiceException` with a message that is safe to show.
- **DAOs** contain all SQL. `BaseDao` binds every parameter through `PreparedStatement`.
- **`Database`** provides a small connection pool and `inTransaction(...)`, which commits on success, rolls back on any error and retries if MySQL reports a deadlock.
- **`AppContext`** is the composition root: it creates the DAOs and services once and injects them through constructors (dependency injection without a framework).

SOLID in practice: single-responsibility classes per layer; services depend on DAO objects passed in through their constructors; reusable components (`LLButton`, `RoundedPanel`, `ItemCard`, ...) are open for new variants without modifying screens.

## Database design

Database `lendloop` (MySQL 8, InnoDB, utf8mb4). Tables are in third normal form; derived values (overdue status, ratings) are computed, not stored.

```mermaid
erDiagram
    departments ||--o{ users : "belongs to"
    users ||--o{ items : owns
    categories ||--o{ items : classifies
    items ||--o{ borrow_requests : "requested in"
    users ||--o{ borrow_requests : makes
    borrow_requests ||--o| transactions : "approved as"
    transactions ||--o{ qr_verifications : "verified by"
    transactions ||--o{ reviews : "reviewed in"
    users ||--o{ reviews : "writes / receives"
    users ||--o{ notifications : receives
    users ||--o{ reports : "files / is subject of"
    items ||--o{ reports : "is subject of"
```

| Table | Purpose | Key constraints |
|---|---|---|
| `departments` | Academic departments | unique code and name |
| `users` | Students and admins | unique email, role/status enums, year 1–6 check |
| `categories` | Electronics, Books, Lab Equipment, Sports, Tools, Miscellaneous | unique name, colour format check |
| `items` | Listings | FK owner/category, condition enum, max days 1–30, soft-delete status |
| `borrow_requests` | A request for a date range | FK item/borrower, `end_date >= start_date`, status enum |
| `transactions` | The physical loan for an approved request | one per request (unique), pickup/return timestamps, `returned_at >= picked_up_at` |
| `qr_verifications` | Single-use pickup/return codes | unique token, unique (transaction, purpose), verifier FK |
| `reviews` | Ratings after a loan | rating 1–5, one review per person per loan (unique), no self-review |
| `notifications` | In-app notification centre | FK user (cascade delete), optional FK request |
| `reports` | Reports about users or listings | must target a user or an item (check), status enum |

Views: `v_user_reputation` (average ratings per user and per role) and `v_loan_details` (one row per loan with item, people and a computed `is_overdue`).

Items and users are never hard-deleted (`DELETED`/`REMOVED` and `SUSPENDED` statuses), so borrowing history, reviews and reports keep their references intact.

## How the key features work

### Preventing double booking

Three layers protect against two people booking the same item:

1. The calendar and date pickers disable dates that already have an approved booking.
2. `BorrowService.requestItem` checks for an overlapping approved or active loan inside a transaction.
3. `BorrowService.approve` locks the item row with `SELECT ... FOR UPDATE`, re-checks for overlaps, approves, creates the loan and declines all other overlapping pending requests, all in one transaction. Rows are always locked in the same order (item, then request) to avoid deadlocks, and `Database.inTransaction` retries if MySQL still picks a deadlock victim.

An active loan that is overdue keeps blocking the item until it is actually returned. The automated test `concurrentApprovalsNeverDoubleBook` approves two overlapping requests from two threads at the same moment and checks that exactly one succeeds.

### QR handoff

```
approve request ──► transaction AWAITING_PICKUP + PICKUP code (single use)
owner scans pickup code ──► transaction ACTIVE, picked_up_at recorded, RETURN code issued
owner scans return code ──► transaction RETURNED, returned_at recorded ──► both can review
```

Codes are 12 random characters from an alphabet without look-alike characters (no 0/O or 1/I), generated with `SecureRandom` and stored with a unique index. The QR image encodes `LENDLOOP:PICKUP:<code>` with error-correction level H, so the logo in the centre doesn't affect scanning. `QrService.verify` locks the code row and the loan, then checks: the code exists and is unused, the scanner is the item's owner, the loan is in the right state, the booking hasn't ended, and (for pickups) the item isn't still out with a previous borrower. Only then does it record the timestamps, all in one transaction.

### Reminders and overdue detection

`ReminderService` runs every 5 minutes on a daemon thread. It expires requests whose start date passed without an answer, closes bookings that were never picked up, sends "due today/tomorrow" reminders and overdue alerts. Each loan stores when its reminder and overdue alert were sent (`reminder_sent_at`, `overdue_notified_at`), so nobody is notified twice, even if several copies of the app share the database.

### Reputation

Reviews are linked to the completed loan; the unique key `(transaction_id, reviewer_id)` guarantees one review per person per loan. Reliability is the share of loans returned on or before the due date (currently overdue loans count as late).

## Security

- Passwords: PBKDF2-HMAC-SHA512, 210,000 iterations, 16-byte random salt, constant-time comparison. Plain-text passwords are never stored or logged.
- Sign-in: the same message for "unknown email" and "wrong password" (no account enumeration), equal timing for both paths, and a 2-minute lock after 5 failed attempts.
- SQL injection: every query uses `PreparedStatement` parameters; user search text is escaped for `LIKE`.
- Authorization lives in the service layer (owner-only approval and verification, admin-only console actions), so it can't be bypassed from the UI.
- Input validation on both the forms (instant feedback) and the services (authoritative).
- Uploaded images are re-encoded (stripping metadata such as GPS location), size-limited and saved under random names.
- Database credentials stay in `config/db.properties`; connection errors shown to users never include them.

## Testing

```bat
mvnw.cmd test
```

- `UtilsTest`: password hashing and salting, college e-mail and password rules, QR encode/decode round trip, date texts.
- `BorrowingWorkflowTest` (integration, real MySQL): builds a throw-away `lendloop_test` database from `lendloop.sql` before each test and checks sign-in rules (including suspended accounts), registration rules, own-item and overlap prevention, the full lifecycle (request → approve → auto-decline → QR pickup → QR return → reviews, including reuse and permission failures), concurrent approvals, reminder idempotency, admin moderation and delete protection.

The integration tests are skipped automatically when MySQL isn't reachable. The demo `lendloop` database is never modified by the tests.

## Configuration

`src/main/resources/config/app.properties` holds defaults. Override any of them by creating `config/app.properties` in the project folder:

```properties
college.name=Campus University
college.email.domains=campus.edu          # comma-separated list
uploads.dir=                              # default: <home>/.lendloop/uploads
booking.max-advance-days=60
reminders.interval-minutes=5
demo.quick-login=true                     # demo buttons on the sign-in screen
```

Uploaded photos are stored in the uploads folder; sample-data images are bundled inside the application.

## Troubleshooting

| Problem | Fix |
|---|---|
| "Can't connect to the database" | Start the MySQL service (`services.msc` → MySQL80) and check host, port, user and password in `config/db.properties`. The screen shows which settings file was used. |
| "MySQL refused the user name or password" | The user in `config/db.properties` doesn't exist or has a different password. Run `database/create_app_user.sql` as root or use your root credentials. |
| Setup screen asks to create the database | Click *Create database with sample data*, or run `database/lendloop.sql`. |
| Webcam scanning shows "No camera found" | Use *Upload QR image* (a photo or screenshot of the code) or type the 12-character code. |
| Demo dates look old | Re-run `database/lendloop.sql`; all sample dates are relative to when it runs. |
| `mvnw.cmd` can't find Java | Install a JDK 17+ and make sure `java -version` works, or set `JAVA_HOME`. |

## Credits and licences

- [FlatLaf](https://www.formdev.com/flatlaf/) and the bundled Inter typeface (Apache 2.0 / SIL OFL 1.1)
- [Lucide](https://lucide.dev) icons (ISC licence, see `src/main/resources/icons/LICENSE-lucide.txt`)
- [ZXing](https://github.com/zxing/zxing) (Apache 2.0), [MigLayout](https://www.miglayout.com) (BSD), [webcam-capture](https://github.com/sarxos/webcam-capture) (MIT), MySQL Connector/J (GPL with FOSS exception)
- Item pictures in the sample data are illustrations generated by `devtools/SampleImageGenerator`; listings created in the app use real uploaded photos.
- The LendLoop name, logo and sample data are original to this project.
