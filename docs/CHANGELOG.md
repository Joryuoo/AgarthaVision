# Changelog

Reconstructed from `git log`. **Releases** are pre-releases on GitHub Releases, each with the
signed APK attached (<https://github.com/Joryuoo/AgarthaVision/releases>):

- **`v0.1.3-mvp`** (latest), cut from `main` after the Sprint 7 work (#171 to #179) was promoted.
  It is the first release whose `versionName` / `versionCode` match the tag: `0.1.3-mvp` / `4`
  (`app/build.gradle.kts` `defaultConfig`).
- `v0.1.2-mvp`, published 2026-11-29 from `main` at `366a117`.
- `v0.1.1-mvp`, published 2026-11-22 from `feat/report-qr-validation`.
- `v0.1.0-mvp`, published 2026-11-05; its tag points at `036ae57`, the head of `development`
  that day.

`v0.1.1-mvp` and `v0.1.2-mvp` still reported `versionName = "0.1.0-mvp"`, `versionCode = 1`. There
is no release branch. What follows is grouped by the work that actually landed, dated from the
commits themselves, not by release. Nothing here is invented.

Verify any entry with `git log --oneline --reverse`.

---

## feature/capture-keep-or-retake — keep or retake each photo before inference · 2026-12-03

### Let the medtech keep or retake each photo before it goes to inference · `14zcqnu1eg2`

- **Check every photo.** After each capture the photo covers the camera with Keep and Retake
  (`ui/capture/CaptureReviewOverlay.kt`), with pinch zoom to judge focus. No timeout: it stays
  until one is tapped. Replaces the 4-second thumbnail and photo viewer from #172.
- **Only kept photos reach a model.** Capture now saves `inference_state = 'awaiting_review'`,
  which the inference queue skips. Keep moves it to `queued` and wakes the queue
  (`KeepCapturedFrameUseCase`); Retake deletes it after a confirm, so it is never inferred or
  synced.
- **Nothing is lost.** The photo under review is read from Room, so one left waiting by a killed
  process comes back. Photos left waiting in another session are queued as kept
  (`ReleaseAwaitingCapturesUseCase`). A waiting frame shows a "Not kept yet" queue badge.
- **No migration.** `inference_state` is plain text in Room and local only; Supabase is
  untouched.

---

## ux/clearer-unanswered-detection-card — Clearer unanswered detection card · 2026-12-03

### Make the unanswered detection card clearer: state label, wording and answer options · `14zcqntz9jj`

- **State label (`DetectionStatusBadge`).** Replaces the red all-caps `UNANSWERED` pill with a
  gold-tinted `"Needs your answer"` badge (`goldTint` / `goldText`, 5.82:1 light / 8.13:1 dark)
  on its own row, and pairs it with clear answered states (`"Answered"` in `successTint` /
  `successText`, `"Answered · Not an egg"` in `surfaceMuted` / `textPrimary`). `"Answered"` shows only
  once the detection is complete, so a confirmed egg still missing its species (for example
  after `"Different species"`) keeps `"Needs your answer"`, matching the footer count.
- **Question wording & equal-weight options (`UnansweredDetectionPrompt`).** Shows `"AI suggestion: <Species>"`
  once on the card (binomials italicised only per C11, removing the duplicate `"Model:"` header
  subtitle), asks `"Is this detection correct?"` (or `"Is there a parasitic egg in this box?"`
  when unmapped), and presents `"Confirm detection"`, `"Different species"`, and `"Not an egg"`
  as equal-width, 48dp-minimum outlined buttons inside the single detection card.
- **Navigation controls (`CycleButton`).** Clearly dims disabled previous/next buttons when
  viewing a single detection (`"Detection 1 of 1"`).

---

## feature/change-password-redesign — Change password gets the new look · 2026-12-01

### Redesign the Change password screen, look and feedback only · `14zcqnu123n`

- **Layout.** A maroon header (back button, title, the signed-in email) over a rounded sheet,
  mirroring the sign-in screen; the form scrolls with the keyboard open and at large font sizes.
- **Live strength advice.** A four-segment meter and five tips under the new password (length, lowercase and uppercase, number, symbol, different), from
  `ui/settings/PasswordStrength.kt`. Advice only: submitting, the field checks and the server's
  strength rules are unchanged.
- **Feedback.** Inline errors with an icon, a gold offline notice, and a "Password updated" done
  state. Changing a password behaves exactly as before.
- **Icons.** `Visibility`, `VisibilityOff`, `Error` and `WifiOff` join `AgarthaIcons`.

---

## feature/capture-photo-preview — capture shows the photo it just took · 2026-12-01

- The capture screen's "Frame captured / View" toast is replaced by a screenshot-style preview
  thumbnail of the exact photo just taken (bottom-left, above the gallery thumbnail). Tapping it
  opens a photo-only viewer with pinch zoom; it dismisses on its own, by close button, or by swipe.
- The bottom-left verification queue button is now a camera-app-style gallery thumbnail of the
  newest unreviewed frame, with the unreviewed-count badge kept.
- `CaptureEvent` and the capture-time verification sheet are removed; `CaptureState` gains
  `capturePreview` and `viewedPhoto`. Inference timing is unchanged.

---

## fix/require-medtech-name — a medtech's name must be required, so no profile can exist without one · 2026-11-19

### Require non-empty full_name across database, Room schema, and authorship notes · `14zcqntx3v6`

- **Database migration `0019_require_profile_full_name.sql`.** Backfills null or blank `full_name` fields on existing profiles with `'Pending Profile Setup'` (omitting email prefix derivations), sets `profiles.full_name` to `NOT NULL` with a `CHECK (trim(full_name) <> '')` constraint, and updates `handle_new_user()` to default to `'Pending Profile Setup'` when metadata is missing so Admin Console onboarding invitations and dashboard creations succeed without aborting before accept RPCs run.
- **Room migration `MIGRATION_25_26` & `ColleagueEntity`.** Rebuilds the `colleagues` table with `full_name TEXT NOT NULL`, bumps Room database version to 26, and exports schema `26.json`.
- **Fault-tolerant network decoding & identity fallbacks.** Updates `ProfileRemoteDataSource` to decode `fullName: String? = null` at the network boundary, falling back to `LocalIdentity.PENDING_PROFILE_PLACEHOLDER` so colleague sync never crashes if the mobile build is deployed before the manual database migration is applied. Removes email-prefix derivation from `LocalIdentity` and `SupabaseAuthRepository`.
- **Domain & use-case guarantees.** Guarantees non-null `displayName` in `LocalIdentity` and `RecordAuthor.Colleague(name: String)`, removing obsolete "Recorded by another medtech" fallbacks across UI screens, author notes, and strings.
- **Documentation & test coverage.** Documents constraints in `docs/map/objects/Profile.md`, adds `Migration25To26Test`, and updates schema test assertions.

---

## feat/unverified-report-warning — reports warn about unverified fields · 2026-11-18

- Session and patient report previews show how many captured fields will be excluded and
  require an acknowledgment before generating the PDF (14zcqntx3up). The count includes
  fields awaiting inference and skips deleted fields. The PDF still uses verified fields.

---

## feat/offline-laboratory-branding · 2026-11-17

The signed-in identity carries its laboratory's name and optional PNG logo after a
successful sign-in or online sync (14zcqntx3v7). The app fetches only the account's own
active laboratory and keeps the last successful result for offline use. Signing out or
switching accounts clears the previous account's branding. The read uses the admin
repository's migration 0024 (`docs/map/processes/sign-in.md`).

## fix/login-deactivated-laboratory-message — sign-in explains a deactivated laboratory · 2026-11-10

### Replace "User is banned" with a plain message at sign-in · `14zcqnttvpa`

- **`SupabaseAuthRepository::signIn`** turns `user_banned` into `LaboratoryAccessInactiveException`;
  **`LoginViewModel`** shows "Your laboratory's access to AgarthaVision is not active. Contact your
  laboratory's administrator." (DEF-44, found by ST-06). Wrong password, unknown e-mail and a
  refused human check show what they showed before.
- **`docs/map/processes/sign-in.md`** describes the new refusal.

## fix/redact-inference-auth-logging — debug builds no longer log the access token · 2026-11-10

### Redact the Authorization header in the inference client's HTTP log · `14zcqnttvpb`

- **`core/di/InferenceModule.kt::provideOkHttpClient`** calls `redactHeader("Authorization")` on the
  `HttpLoggingInterceptor`. Before, debug builds (`Level.HEADERS`) wrote the full
  `Authorization: Bearer <token>` line to Logcat on every inference call (DEF-45, found by ST-03).
  The request still carries the real token; only the log line is redacted. Release builds still log nothing.
- **`docs/constraints.md`** no longer lists the leak as a known limit.

## refactor/shared-supabase-row-decoding — Supabase remote data sources share a fault-tolerant row decoder · 2026-11-08

### Decode Supabase rows through one shared skip-malformed helper · `14zcqnttqu6`

- **Shared decode helper.** Remote data sources decode Supabase responses using `decodeRowsSkippingMalformed<Row, Entity>`, ensuring bad individual rows are skipped and logged as warnings rather than failing the entire fetch or sync pass.
- **Traceable logging.** Bad rows emit a `Log.WARN` prefixed with `Skipping malformed <kind> row` tagged by data source class name (`SampleRemoteDataSource`, `PatientRemoteDataSource`, etc.), restoring distinct logging for `patient link` versus `patient`.
- **Tests.** `RowDecodingTest` covers AC1–AC3: decoding valid rows, dropping malformed entries while retaining valid data, and asserting the expected warning logs via Robolectric's `ShadowLog`.
## refactor/replace-page-size-magic-number — the sync page size is defined once · 2026-11-06

---

### Shared PostgREST page size constant · `14zcqnttqu7`

- **`data/supabase/RemotePaging.kt::REMOTE_PAGE_SIZE`** (500L) is now the single source of truth for the PostgREST page size across the remote data sources and the sync loop.
- **Five remote data source default arguments** (`SessionRemoteDataSource::fetchOwnSessions`, `SessionRemoteDataSource::fetchSessionsForPatients`, `PatientRemoteDataSource::fetchPatientLinks`, `ReportRemoteDataSource::fetchOwnReports`, and `ReportRemoteDataSource::fetchReportsForSessions`) now default `limit` to `REMOTE_PAGE_SIZE`.
- **`FetchRemoteDataUseCase`** drops its local `PAGE_SIZE = 500` constant and imports `REMOTE_PAGE_SIZE`, guaranteeing that the paging loop (`offset += REMOTE_PAGE_SIZE`, `if (page.size < REMOTE_PAGE_SIZE) break`) and remote data source defaults cannot drift apart.

---

## docs/readme-release-and-env — the README names the deployment and every build variable · 2026-11-05

### README deployment and environment variables · `14zcqntnr07`

- `README.md` gains a Deployment section: the GitHub release that will carry the signed APK
  (`v0.1.0-mvp`), the admin console URL, and Supabase as the backend.
- `README.md` lists the five `local.properties` names (each `_DEV` for debug builds and
  `_PROD` for release builds), matching `local.properties.example` and `app/build.gradle.kts`.
- `.gitignore` ignores `*.jks` beside `*.keystore`, the format Android Studio saves a new
  release keystore in.

---

## fix/inference-verifies-supabase-jwt — cloud inference accepts the app's signed-in user again · 2026-11-05

### Inference container verifies the Supabase JWT · `14zcqnttfeq`

- PR #120 made the app send the user's Supabase access token instead of `INFERENCE_API_KEY`,
  but the container still compared the bearer token with that key, so it refused every cloud
  call with a `401`, and frames were silently scored by the on-device model instead.
- `inference/server.py::verify_user` replaces `verify_key`. It checks the token's signature
  against the project's JWKS (ES256/RS256 only), plus `exp`, `iss`, `aud` and
  `role = authenticated`. A missing or bad token is `401`, and an unreachable JWKS is `503`
  with `Retry-After`. The container's only auth setting is `SUPABASE_URL`, and
  `INFERENCE_API_KEY` is gone. New dependency: `PyJWT[crypto]`.
- The Kaggle notebook's copy of `server.py` is back in sync. It had also been missing
  `agnostic_nms=True` (14zcqntk1vd).
- The container's Ultralytics fork is pinned to `kazuretsu/ultralytics@06fae7a`, which adds the
  YOLO26 + EfficientNetV2-S config, in `requirements.txt` and the notebook. The old
  `DMKuZu/ultralytics` URL only resolved through GitHub's rename redirect.
- The server now defaults to the cloud model, `yolo26n-mobilenetv4hybridlarge`
  (`MODEL_VERSION=yolo26n-mobv4hybridl-v1-cloud-fp32`), in `server.py`, the notebook's copy of it
  and its config cell. The phone keeps `yolo26n-efficientnetv2s`. The Hybrid-Large weights are
  kept in the Kaggle dataset, not the repo. The remaining docs that name EfficientNetV2-S as the
  cloud model are left to `14zcqnttfer`.
- The notebook reads `SUPABASE_URL` and `CLOUDFLARE_TUNNEL_TOKEN` from Kaggle Secrets, and finds
  the weights under `/kaggle/input/` instead of hardcoding the dataset's mount path. Its
  smoke-test and "point the app at it" notes are gone, so it no longer holds the project URL or
  the tunnel's hostname.
- `inference/tests/test_server.py` covers valid, missing, expired, wrong-signature, wrong-role,
  wrong-issuer, wrong-audience, no-expiry and HS256 tokens, and an unreachable JWKS.

---

## fix/patient-duplicate-key-fallback — a patient the server already holds syncs instead of failing · 2026-10-29

### Re-sync a patient the server already holds · `14zcqntr43e`

- A patient already on Supabase never synced again: its insert hit `patients_pkey`, the update
  fallback from 86d4brr1f never fired, and the patient, its sessions and its samples stayed
  `sync_failed` behind it. Seen on a device as "1 failed" under Patients, Sessions and Samples in
  Data & Sync.
- **The conflict is read from the HTTP status.** `PatientRemoteDataSource::upsertPatient` looked
  for SQLSTATE `23505` in the exception message, but supabase-kt 3.0.3 drops PostgREST's code, so
  a `RestException` carries only the message, details and status. It now takes a 409 as the
  conflict. `isDuplicateKey` and `UNIQUE_VIOLATION` are gone.
- **A 409 alone does not prove the row exists**, because PostgREST answers 409 for a foreign-key
  violation too. The fallback update now asks for the row back with `select()`. An empty result
  means it matched nothing (the row is absent, or RLS hid it), and the original insert error is
  rethrown instead of marking the patient synced on a write that never happened.
- `PatientRemoteDataSourceUpsertTest` drives the real client against a local `HttpServer` that
  answers like PostgREST. It covers a new patient (one insert), a held patient (falls through to
  an update of that row), a conflict whose update matches no row (rethrows), and a non-conflict
  error (rethrown without an update).

---

## feature/edit-sample-screen-redesign — the verification sheet, session reports and empty states are restyled · 2026-10-17

### Edit sample screen and session reports restyle · `14zcqntkegh`, `14zcqntk7ae`

- **A UI restyle; no data, sync or schema change.** It touches `ui/verify`, `ui/records`,
  `ui/sessions`, `ui/patients`, `strings.xml` and drawables only.
- **Verification sheet** (`VerificationSheet`, `VerificationFindings`, `ModalSheetComponents`,
  `SpeciesDropdown`). The sample image is square (`aspectRatio(1f)`) and scrolls with the content
  column. The action bar is pinned (`SheetActionRow`): "Discard" and "Save changes" in edit mode,
  "Discard" and "Submit" in first verification. The model output sits in one card with the boxes
  toggle, on a maroon gradient with white type, and the AI disclaimer is outside the card.
- **Added species** are restyled as numbered cards with an "Added by you" chip, an egg-count
  stepper that shows the field-total floor and boxed count, and Remove and Save actions. Remarks
  and the detection questions are tidied and grouped as cards.
- **Session Detail** gets a redesigned reports card (`ReportsSection`: a check icon on a synced
  report, dates written "MMM d, yyyy · HH:mm", `formatReportPositiveSpecies` for the species
  line) and a tab strip (`SessionDetailTabItem`). `DescriptionFilled` is a new filled PDF icon.
  The patient preview card shows sessions and unverified counts as chips (`PatientCardChip`).
- **Empty states.** New light and dark illustrations for "nothing captured yet" in the
  verification queue (`ill_empty_capture_*`) and for a session with no verified samples
  (`ill_empty_samples_*`). The patient empty states use the activity illustration at a
  constrained width.
- Tests: `VerificationSheetContentTest` adds edit and submit action labels, pinned actions
  visible without scrolling, and the added species card; `ReportsSectionTest` covers
  `formatReportPositiveSpecies`. `docs/features.md` gains a "Verification layout and actions"
  paragraph.

---

## fix/session-detail-unread-session — an unverified session shows no result, not a negative one · 2026-10-13

### Session Detail LPF card · `14zcqntk7bg`

- A session exists from the moment it is named, so Session Detail could open on one with no
  verified field and read "No parasites found" under "No confirmed eggs in 0 fields". With no
  verified field, `LpfHeroCard` now says no field has been verified, so there is no result,
  and the line beside the total says "No fields verified yet". Screen readers get the same.
- A verified session with nothing counted still says "No parasites found"; a session with
  detections is unchanged. Neither PDF is affected: both refuse or drop a session with no
  verified field.
- `LpfHeroCardTest` covers the unread, read-but-clean and positive cases
  (`SessionDetailTestTags.NOT_READ`, `NO_PARASITES`).

---

## feat/captcha-sign-in — sign-in passes a Cloudflare Turnstile check · 2026-10-16

### Human check on sign-in · `14zcqntnqxf`

- **Sign-in and the password change send a Turnstile token.** `HumanCheckWidget` renders the
  widget in a WebView with `https://<hostname>/` as its base URL, the way Cloudflare documents
  Turnstile for native apps, and hands the token to `SupabaseAuthRepository`, which passes it to
  Supabase as `captchaToken`. Supabase checks it with Cloudflare; the app never holds the
  widget's secret.
- **Submit waits for the check**, and every failed attempt runs it again: a token is single-use.
  An expired token is replaced by the widget on its own. A widget that cannot load says so and
  offers a retry.
- **A refused check says so.** Supabase's `captcha_failed` becomes `HumanCheckRejectedException`
  (sign-in) or `PasswordChangeResult.HumanCheckRejected` (password change), with their own
  messages, never "invalid credentials".
- **Configured per build** from `local.properties`: `TURNSTILE_SITE_KEY_DEV/_PROD` and
  `TURNSTILE_HOSTNAME_DEV/_PROD`. Blank turns the check off, which only works while Supabase's
  CAPTCHA protection is off.
- **Order matters.** Supabase's CAPTCHA setting applies to every client. This release has to be
  out and installed by medtechs, and the console's part live, before it is switched on.

---

## chore/publishable-key — the app is built with Supabase's publishable key · 2026-10-16

### Key in every APK · `14zcqntnqxg`

- **`SUPABASE_ANON_KEY_DEV/_PROD` take the publishable key** (`sb_publishable_…`, Project
  Settings → API Keys), not the legacy anon JWT. The property names stay; only the value changes.
  `local.properties.example`, the README and `docs/stack.md` say so.
- **No code change.** supabase-kt 3.0.3 sends the key as `apikey`, and as the bearer token only
  before sign-in, which Supabase accepts for a publishable key; every signed-in call carries the
  user's own token. Nothing in the app or `inference/` reads the key as a JWT.
- **Order matters.** A release built with the publishable key has to be installed by medtechs
  before the legacy keys are disabled: disabling them breaks every APK built with the old key.

---

## fix/active-member-writes — field data is written only by an active laboratory member · 2026-10-16

### Write policies check the laboratory · `14zcqntnqpa`

- **`0018_writes_need_active_lab_member.sql`** adds a RESTRICTIVE policy to every insert, update
  and delete the app allows on `patients`, `sessions`, `samples`, `detections`, `predictions`,
  `sample_species_findings` and `reports`, and to inserts and updates in the `samples` and
  `reports` buckets. Each calls `app_private.require_active_lab_member()`: the caller must be an
  active member, of any role, of an active laboratory (the console's `console_member_org()`
  rule). The existing ownership checks still apply. A deactivated medtech, every member of a
  deactivated laboratory, and an account in no laboratory are refused with 42501 and
  `not_active_lab_member` in the message. Reads are unchanged.
- **The 35 `TO public` policies are now `TO authenticated`**, rules unchanged.
- **The phone says why.** When a sync pass hits that refusal, the Settings sync card shows
  "Your account is no longer an active member of a laboratory…" instead of the raw error. The
  unsynced work stays on the phone (`domain/sync/InactiveMemberRefusal.kt`,
  `SyncPendingDataUseCase`).
- Applied by hand (C6) after 0017. Its header carries a read-only query listing recent writers
  who would be refused; check it first. No row changed (C8).
- Tested with the console's db tests against `0001`–`0018` and the console's migrations, in
  both orders (app then console, and live's console then app): the new
  `app_0018_writes_need_active_lab_member.test.sql` there replays 16 phone writes as an active
  medtech and an active org admin (allowed), as each refused kind of account, and signed out.

---

## fix/advisor-hardening — signed-out visitors reach no app table or function · 2026-10-16

### Supabase security advisor findings · `14zcqntnqxe`

- **`0017_advisor_hardening.sql`** clears the app's findings from the advisor run of 2026-10-15.
  `sessions_patient_is_fixed()` gets a fixed search_path. The trigger functions
  (`handle_new_user`, `handle_deleted_user`, `link_patient_creator`, `dedupe_session_label`,
  `sessions_patient_is_fixed`) lose EXECUTE for every client role; a trigger still fires
  without it. The policy helpers and the two admin RPCs lose EXECUTE for `anon` and PUBLIC and
  keep it for `authenticated`.
- **`anon` loses every right on the nine app tables.** A signed-out read is now refused (42501)
  instead of returning `[]`, so turning RLS off on a table by mistake no longer opens it.
- **`is_admin(uuid)` answers a client only about themselves.** The check moved to
  `app_private.is_admin(uuid)`; `public.is_admin` is security invoker and returns false when a
  signed-in caller names someone else. Security-definer callers (the console's RPCs) still ask
  about anyone. Signature unchanged, so no policy or view changed.
- Applied by hand (C6), independent of any build. No row changed (C8).
- Tested with the console's db tests against `0001`–`0017` and the console's migrations:
  the new `app_0017_advisor_hardening.test.sql` there checks each grant, a signed-out read and
  RPC call, `is_admin()` from each side, and the phone's write flow as a medtech.

---

## docs/console-gate-reads-super-admins — the shelf says the console's gate asks is_admin() · 2026-10-13

### Console gate documented as built · `14zcqntm62u`

- **Docs only.** `docs/map/objects/Profile.md` and `docs/file-tree.md` still said the Admin
  Console's gate reads `profiles.role` until 14zcqntjwjf, so a hand-made super admin needed
  `role = 'admin'` as well as a `super_admins` row. That ticket is built.
- Both files now say the console asks `is_admin()` like every policy here and reads `role`
  nowhere, so a super admin granted by hand needs only the row.
- No code, SQL or test changed.

---

## feat/biometric-app-lock — the app locks behind fingerprint or face on launch and resume · 2026-10-09

### Biometric app lock · `86d4bywtk`

- **A Settings switch turns the lock on.** `BiometricLockCard` shows only when
  `BiometricPromptManager::getBiometricStatus` reports `READY` (strong or weak biometrics). The
  choice is kept in DataStore by `BiometricLockRepositoryImpl`, key `is_biometric_lock_enabled`,
  off by default.
- **A full-screen overlay hides the app while it is locked.** `MainViewModel` starts locked, so
  a cold launch is locked. `MainActivity.onStop` locks again whenever the lock is on, so a
  resume is too. `BiometricLockOverlay` shows only for a signed-in user (`AuthGate.Authed`) with
  the lock on. The system prompt opens by itself, and again from the overlay's unlock button.
- `BiometricPromptManager::showBiometricPrompt` wraps `androidx.biometric` and returns
  `BiometricResult` as `Success`, `Cancelled` or `Error`. Only `Success` calls `unlockApp()`.
  `MainActivity` is now a `FragmentActivity`, which the prompt needs.
- **A login-screen biometric button was added and then removed in the same PR.** The final
  diff has no biometric code on the login screen or in `LoginViewModel`; the overlay is the only
  entry. The `login_biometric_button` string is left behind.
- New dependency `androidx.biometric:biometric-ktx` 1.2.0-alpha05 and the `USE_BIOMETRIC`
  permission. Tests: `BiometricLockRepositoryTest` (default off, on, back off), plus
  `MainViewModelTest` and `SettingsViewModelTest` additions.

---

## feature/session-sample-screens-redesign — Session Detail, the sample gallery and the patient report sheet are restyled · 2026-10-06

### Session and sample screens redesign · `14zcqntkbre`

- **Session Detail hero card** (`LpfHeroCard`): a maroon gradient card with the confirmed egg
  total at 68 sp, "N species · M fields", and a "PER-FIELD DENSITY (LPF)" list. Each species
  row shows its descriptor and burden level as a chip and its density in large type.
  `LpfDensity.displayText()` writes a single value as "N LPF" when min equals max, and a range
  otherwise (`LpfFormattingTest`).
- **Samples tab is a 3-column gallery** (`LazyVerticalGrid`) of `SampleTile`, with a "Manual"
  badge on manual captures and an egg-count pill past one egg. The box drawing moved out of
  `SampleDetailScreen` into `DetectionOverlay.kt` so the tiles reuse it. A session with no
  samples shows `EmptyState`.
- **Patient report sheet** (`PatientReportSheet`) is redesigned: a subtitle with the patient and
  session count, a From and To card pair that open `SingleDatePickerDialog`, quick ranges
  (All time, Last 30 days, Last 7 days), a SESSIONS list with check boxes and an "Outside date
  range" tag, and a summary line of the sessions and verified samples that will be included.
- `SessionsViewModel::onSelectAllReportSessions` toggles every session eligible under the chosen
  range, and clears them if all are already selected.
- Tests: `PatientReportSheetTest`, `SessionDetailStateTest`, `SampleTileTest`,
  `LpfFormattingTest` and a select-all case in `SessionsViewModelTest`. New `Check`, `Close` and
  `Description` icons and the strings for all of the above.

---

## docs/record-applied-migrations — the shelf records which migrations are applied to agarthavision · 2026-10-06

### Record 0007–0010, 0015 and 0016 as applied · `14zcqntk68x`

- **Docs only.** Checked on 2026-10-06 with a read-only catalog query in the SQL editor.
- `docs/file-tree.md` gains the missing `0007`–`0010` rows in the migrations table (shared
  history, colleague names, session label collisions, writes need own session). `0010`, `0015`
  and `0016` now say they are applied to `agarthavision`, checked on 2026-10-06.
- The matching entries in this file (`feat/patient-shared-history`,
  `feature/patient-report-and-address-pdf-only` and
  `fix/patient-report-own-patient-sessions`) gain the same "applied" note.
- No code, SQL or test changed.

---

## security/forbid-direct-logging-detekt-rule — logging goes through one wrapper that is silent in release builds · 2026-10-06

### Forbid direct `android.util.Log` and `println` · `86d4byvgj`

- **`core/util/Logger.kt::Logger` is the only way to log.** It has `v`, `d`, `i`, `w` and `e`
  and writes only when `BuildConfig.DEBUG` is true, so a release build logs nothing through it.
- **`detekt.yml` forbids the rest.** `ForbiddenImport` bans `android.util.Log`, and
  `ForbiddenMethodCall` bans `Log.v/d/i/w/e/println` and Kotlin's `println` and `print`. Both
  exclude `Logger.kt` and the test source sets.
- 26 files move their logging calls to `Logger`: the sync use cases and remote data sources, the
  inference queue and on-device engine, the seeders, `SyncWorker`, `AgarthaVisionApp` and
  several view models.
- `Logger`'s comment says it sanitizes throwables so raw SQL cannot reach Logcat, but
  `sanitizeThrowable` returns the throwable unchanged. Release builds are safe only because
  nothing is logged at all.
- No test was added; detekt is the check.

---

## feature/onboarding-redesign — onboarding, login and the empty states get illustrations, and sign-in stops waiting on the full download · 2026-10-06

### Onboarding, login and empty-state illustrations · `14zcqntk43w`, `14zcqntk43u`, `14zcqntk7ae`

- **Onboarding** (`OnboardingContent`) is four pages with a light and dark vector illustration
  each (`ill_onboarding_1`–`4`) and an entrance animation. `rememberReducedMotion()` turns it
  off when the system "Remove animations" setting is on. The start route is fixed for the life
  of the nav graph (`startRouteFor`, `onboardingExitRoute`), first run exits to Login, and the
  seen flag is saved before navigating. Before, finishing onboarding showed a dashboard frame,
  because the flag flipping rebuilt the nav host.
- **Login screen** has a maroon hero panel and a sign-in sheet. `ResizeForKeyboard()` switches
  the activity to adjustResize while it shows (the default pans), and change password does the
  same.
- **Sign-in no longer waits on a full sync.** `CompleteSignInUseCase` awaits only
  `FetchRemoteDataUseCase::pullPatientsOnly`, then asks for a background pass with
  `SyncScheduler::requestSyncAfterSignIn`. That uses `APPEND_OR_REPLACE`, because `KEEP` could
  drop it behind an app-start pass that had read "no identity". It runs even when the pull
  failed, and a throw cannot strand the user on Login. The login button shows staged progress.
- **First-download status.** `ObserveInitialDownloadDoneUseCase` drives an
  `InitialDownloadBanner` on the dashboard and a "still downloading" empty state on an empty,
  unfiltered Patients list, which keeps its new-patient action.
- **Empty states** use the new `ill_empty_*` illustrations (sessions, activity, patients,
  smears, reports) through `EmptyState`, at 80% opacity. The session card's three-dot menu from
  `feat/restore-session-rename` is replaced by a long press on the medtech's own card, with a
  custom accessibility action. A colleague's card still has none.
- Tests: `CompleteSignInUseCaseTest`, `FetchRemoteDataUseCaseTest`, `OnboardingContentTest`,
  `StartRouteTest`, `LoginScreenRedesignTest`, `InitialDownloadBannerTest`, `EmptyStateTest`,
  `ReducedMotionTest`, `PatientsEmptyContentTest`, and updates to the view model and
  `SessionCardUiTest` tests.

---

## security/remove-client-inference-api-key — the APK no longer carries the inference key · 2026-10-06

### Cloud inference sends the user's Supabase token · `86d4bywtf`, `86d4c2pzt`

- **`INFERENCE_API_KEY` is gone from the app.** The `buildConfigField` for it is removed from
  both build types in `app/build.gradle.kts`, leaving `SUPABASE_URL`, `SUPABASE_ANON_KEY` and
  `INFERENCE_URL`.
- **The OkHttp interceptor in `core/di/InferenceModule.kt` sends the signed-in user's access
  token** (`auth.currentAccessTokenOrNull()`) as the bearer token, and sends no
  `Authorization` header when there is none.
- **The container did not accept it.** The PR's docs say `INFERENCE_API_KEY` is held
  server-side, but `inference/server.py` still compared the bearer token with that key, so
  every cloud call was refused until `fix/inference-verifies-supabase-jwt` (2026-11-05).
- **Remote rows decode tolerantly** (86d4c2pzt). The patient, session, sample, detection,
  prediction, finding and report sources decode each row on its own, skip and log one that is
  malformed, and keep the good ones. Report `lpf_per_species` accepts `min` and `max` written as
  floats (`toIntFlexible`) instead of reading them as 0.
- Tests in `SupabaseMapperContractTest`: float min and max, a missing min or max or a
  non-object value, and a bad row among good ones. `docs/stack.md` and the `infer` map are
  updated.

---

## fix/patient-report-own-patient-sessions — a patient report pools only that patient's own sessions · 2026-10-05

### Patient report insert rule · `14zcqntk68x`

- **`0016_patient_report_own_patient_sessions.sql`** recreates `reports_insert_own_session`. A
  patient report is accepted only when `session_ids` names at least one session, and every one
  is the writer's own **and** belongs to the report's `patient_id`. Before it, a medtech linked
  to two patients could file a report on patient A pooling a session of patient B, and a Lab B
  session's findings would reach Lab A's org admin through the console's `patient_id` read
  (admin/0004). Session reports are checked exactly as before. An empty or null `session_ids`
  is now refused; the phone never sends one.
- **`sessions.patient_id` is fixed once written.** A trigger refuses any update that changes
  it, for every role. Without it the new rule could be met by moving a session onto the report's
  patient and back. The phone never moves a session; its upserts resend the same value.
- Applied by hand (C6), independent of any build. Applied to `agarthavision`, checked on
  2026-10-06. The file's header carries a read-only count of existing patient reports the old
  rule let in; nothing is fixed in place (C8).
- Tested locally against `0001`–`0016` through RLS: the ticket's repro is refused with 42501,
  a report on the patient's own sessions still inserts, and session reports are unchanged.

---

## docs/lpf-range-and-no-infectivity-tier-decision-records — the LPF range and the missing infectivity tier are written down · 2026-10-05

### LPF range definition and no-infectivity-tier rationale · `86d4be4vc`

- **Docs only** (`docs/features.md`, `docs/map/objects/Finding.md`, `docs/map/processes/report.md`).
- The LPF range is written as `min(eggCount)..max(eggCount)` per species across every field the
  session recorded, and a field with none of that species counts as 0, not as absent, because
  dropping empty fields would overstate every result. There is no floor or cap on the number of
  fields.
- The descriptor comes from the worst field, not the mean: rare 1–2, few 3–5, moderate 6–10,
  numerous above 10. It is paired with an estimated burden level (`LpfDensity.kt::LpfDescriptor`
  and `ParasiteBurdenLevel`). The thresholds match `LpfDescriptor.forMax`.
- WHO and DOH intensity tables are defined for Kato-Katz EPG and cannot be rescaled to
  direct-smear LPF, so no infectivity tier is reported. Re-adding one needs a cutoff table signed
  off clinically by name and date.
- No code or test changed.

---

## test/supabase-mapper-contract-tests — Supabase rows are pinned to the entities they map to · 2026-10-05

### Row-to-entity mapper contract tests · `86d4c2q2k`

- **The read-path row types and mappers are now `internal` top-level declarations.** `PatientRow`,
  `PatientUserRow`, `SessionRow`, `SampleRow`, `DetectionRow`, `PredictionRow`, `FindingRow` and
  `ReportRow`, and their `toEntity()` functions, move out of the data source classes so a test
  can reach them.
- **The report mapper is hardened.** `ReportRow.toEntity()` reads `lpf_per_species` without
  throwing: a non-object value, or a `min` or `max` that is missing or not an integer, becomes 0
  instead of crashing the pull.
- `SupabaseMapperContractTest` adds twelve cases: a well-formed row for each type, a malformed
  one for patient, session and report rows (null optionals, empty or null fields), and a
  tombstoned sample carrying `deleted_at`.

---

## feat/first-run-intro-screen — a first-run intro shows once, before sign-in · 2026-10-05

### First-run onboarding intro · `86d4amrbk`

- **A three-step intro opens a fresh install.** `OnboardingScreen` is a `HorizontalPager`: capture
  microscopic fields, detect and verify eggs, report and parasite burden. It has Skip, Next and
  "Get Started", and Back (the button and the system back) after the first step.
- **Swipe and the step dots both navigate.** The dots are tappable.
- **Shown once.** `OnboardingPreferenceRepositoryImpl` keeps `has_seen_onboarding` in DataStore,
  false by default. `MainViewModel.hasSeenOnboarding` is null while it loads, and the splash
  screen and the nav graph both wait for it. The start route is Onboarding when unseen, then
  Login or Dashboard by auth state. `OnboardingViewModel::onCompleteOnboarding` sets the flag.
- Finishing navigates to Dashboard and pops Onboarding. `feature/onboarding-redesign` changed
  this to exit to Login on first run.
- Tests: `OnboardingViewModelTest` and a `MainViewModelTest` case for the new flag.

---

## feat/infection-level-classification — each species' LPF density carries a Low, Moderate or High burden label · 2026-10-04

### Estimated parasite burden level · `86d4bzmah`

- **`ParasiteBurdenLevel` is `LOW`, `MODERATE` or `HIGH`**, read off the LPF descriptor of the
  worst field (`LpfDensity::burdenLevel`): rare and few are Low, moderate is Moderate, numerous
  is High, and no descriptor gives none. The code says it avoids unqualified "WHO infectivity
  tier" claims, which apply only to Kato-Katz EPG, so despite the branch name the label is a
  burden estimate, not an infection level.
- **Session Detail shows it** on each species row of `LpfHeroCard`, as the descriptor and the
  burden joined by a dot, for example "Few · Low Burden". A second commit restacks the row: the
  species name and range on one line, the descriptor and burden below it, descriptor capitalised.
- The labels are the new `parasite_burden_low`, `parasite_burden_moderate` and
  `parasite_burden_high` strings, mapped by `ParasiteBurdenLevel.labelRes` in `LpfFormatting.kt`.
- Neither PDF is touched; only the screen changed.
- `LpfAggregationTest` covers the mapping: 0 gives none, 2 and 5 give Low, 10 gives Moderate and
  12 gives High.

---

## fix/instant-verification-save — saving a verification closes the sheet without waiting on the upload · 2026-10-04

### Verification save no longer awaits the push · `14zcqntk2pb`

- Saving a sample awaited its push to Supabase before the sheet closed: about 3 s on Wi-Fi,
  against about 0.14 s offline (figures from the commit message), for a result nothing read,
  since a failure only marks the row `sync_failed`.
- **`BackgroundSamplePush` runs the push in a process-lifetime scope.** `SubmitVerificationUseCase`
  calls `backgroundSamplePush.push(sampleId)` and no longer holds `SyncSampleUseCase` or
  `SyncScheduler`. The push still runs first and then asks for a sync pass, in that order, so
  the pass does not start alongside the direct push, and a request dropped by the scheduler's
  `KEEP` while a pass runs is still covered. A throw is caught and logged, since nothing is left
  to observe it.
- **The sheet blocks input while a save is in flight.** Only Submit was locked before, so an
  edit made in that window was overwritten by the save's copy, and paging re-armed Submit and
  let the finished save close the sheet on another sample. `SavingInputBlocker` swallows
  touches and clears focus, the sheet's semantics are cleared so TalkBack cannot get past it,
  and `VerificationViewModel` ignores `setFrame`, leaving, and `onDeleteFrame` while
  `isSubmitting`.
- A process killed mid-push leaves the row `verified` for the next foreground trigger, which is
  no worse than a kill mid-save was.
- Tests: `BackgroundSamplePushTest`, plus `SubmitVerificationUseCaseTest`,
  `VerificationViewModelTest` and `VerificationSheetContentTest` additions.

---

## chore/remove-unused-count-queries — two egg-count queries nothing called are removed · 2026-10-03

### Remove `observeConfirmedEggCountsSince` and `observeSessionsWithStats` · `14zcqntjg99`

- **Dead code out.** `DetectionDao::observeConfirmedEggCountsSince` and
  `SessionDao::observeSessionsWithStats` go, with their `DetectionRepository` and
  `SessionRepository` declarations and implementations. Nothing called them.
- The test doubles that overrode them in the records, sessions and session-label tests are
  trimmed with them. `observeSessionsPage`, which feeds the Sessions list, is unchanged.
- `docs/features.md` drops the "declared but called by nothing" row, and `validate.md` now
  names only `SessionDao::observeSessionsPage` as filtering `d.verdict != 'false_positive'`.

---

## feat/restore-session-rename — a session can be renamed from the patient's sessions list · 2026-10-03

### Rename session menu and sheet · `14zcqntjt3j`

- **Your own session cards get a three-dot menu with Rename.** `SessionCard` shows a
  `SessionKebabMenu` (test tag `sessionKebab_<id>`) that calls `onRenameClick`. A colleague's
  card shows no menu, since it is read-only.
- **`RenameSessionSheet`** is a bottom sheet prefilled with the current label. It shows the
  view model's duplicate-label error, and closes when the label changes in the list.
- The list is split out of `SessionsScreen` into `SessionsScreenList` and `SessionCardSupport.kt`.
  The rename itself (`SessionsViewModel::onRenameSession`) is not in this diff, so it is the
  existing behaviour with its UI restored.
- `feature/onboarding-redesign` later replaced the three-dot menu with a long press.
- Tests: `SessionCardUiTest` covers the menu opening Rename for an own session, and no menu on
  a colleague's session. Four new strings.

---

## fix/session-card-egg-total — the session card and the report count the same eggs · 2026-10-03

### One egg-counting rule · `14zcqntjg98`

- **The Sessions list counted fewer eggs than the report.** `SessionDao::observeSessionsPage`
  joined only `verdict = 'confirmed'`, while the report counted everything that is not a false
  positive, so a smear with a wrong-class or box-incorrect egg showed fewer on its card.
- Its join is now `d.verdict != 'false_positive'`, as is the join in `observeSessionsWithStats`
  and the query in `DetectionDao::observeConfirmedEggCountsSince`. A misclassified or misplaced
  egg is still an egg; only a rejected box is excluded.
- `SessionSummaryQueryTest` adds a session with `WRONG_CLASS`, `BOX_INCORRECT` and
  `FALSE_POSITIVE` detections and expects 2 eggs.
- `validate.md` swaps "the inconsistency worth knowing" for a "Unified egg counting rule"
  section, and the effects map no longer says the queries disagree. The two other queries are
  removed by `chore/remove-unused-count-queries`.

---

## fix/verified-sample-deletion — deleting a verified sample reaches Supabase · 2026-10-01

### Push the `deleted_at` tombstone on sync · `14zcqntjg97`

- A deleted verified sample is soft-deleted on the phone (C8), but its `deleted_at` was never
  sent, so it stayed live in Postgres and on every other device. `SyncSampleUseCase` already read
  the sample including deleted, but `SampleInsertRow` had no `deleted_at` field.
- **`SampleInsertRow` now carries `deleted_at`**, written as an ISO instant from the epoch
  millis when it is above 0 and null otherwise. A pull already honoured a remote `deleted_at`.
- `SyncUseCasesTest` covers syncing a tombstoned sample: the entity handed to `syncSample` keeps
  its `deletedAt`.
- `Sample.md` and `delete-sample.md` lose their "drift, the tombstone is local-only" notes.

---

## feature/patient-report-and-address-pdf-only — patient-scoped PDF reports; session card shows the full address; barangay search takes commas · 2026-09-29

### Patient reports (pooled, PDF-only) · `14zcqntj2uz`

- **`GeneratePatientReportUseCase`** pools every session a `PatientReportScope` resolves to
  (default: all of a patient's sessions; a date range and/or an explicit session-id subset
  narrow it) into one PDF-only document. A foreign session id in the subset fails generation
  rather than silently dropping it.
- **Pooled, not per-session-summed.** Findings from every included session are collected and
  passed to a single `aggregateLpfPerSpecies` call, so the headline species table is one pooled
  range across the whole scope; a per-session breakdown table keeps each smear's own range
  visible alongside it.
- **Zero-sample sessions are excluded**, not reported as a zero row (`GetPatientReportCandidatesUseCase`
  shows them disabled in the "Generate report" sheet, `ui/sessions/PatientReportSheet.kt`), and
  never start checked. Picking a date range re-derives the selection to sessions that are both
  eligible and inside it, so a checked box never survives being pushed out of scope
  (`SessionsViewModel.onReportDateRangeSelected`). A scope with nothing left fails with
  `NO_VERIFIED_SAMPLES_MESSAGE`; an empty selection at generation time (e.g. a range with nothing
  in it) shows a distinct "No verified samples in the selected range." instead.
- **Room 24 → 25 (`MIGRATION_24_25`)**: `reports.session_id` becomes nullable; `patient_id` and
  `session_ids_json` are added. `supabase/migrations/0015_patient_reports.sql` mirrors this on
  Postgres, widens `report_type` to allow `'patient'`, adds `reports_scope_check`, and requires
  a `patient_users` link on a patient-report insert. Must apply before the build reaches any
  device that can generate one — an older build decoding `session_id` as non-null crashes on
  the first patient report row it pulls. Applied to `agarthavision`, checked on 2026-10-06.
- **Sync mirrors session reports**: the row goes to `public.reports`, the PDF to the `reports`
  Storage bucket, restored via `RestoreReportFilesUseCase`'s patient branch
  (`writePatientPdf`). An unrecognised `report_type` on pull is skipped, not stored.
- **Reports tab** shows a patient title for these cards, with no NPE on the now-nullable
  `sessionId` (`ReportCard`, `RecordsScreen`). Its Open/Share PDF actions restore the file from
  the `reports` Storage bucket the same way Session Detail does when it isn't on this device yet
  (`RecordsViewModel.restoreReportFiles`, `RestoreReportFilesUseCase`'s patient branch) — a
  patient report synced from another device now opens here, not just from Session Detail.
- **PDF** prints the patient's full display name, age at generation, sex, and full address
  (`PsgcBarangay.fullAddress`, falling back to the raw PSGC code); filenames are UUID-only.

### Session card shows the full address; barangay search takes commas · `14zcqntj2tm`

- **`PsgcBarangay.fullAddress`** ("Lahug, City of Cebu" / "Adams, Adams, Ilocos Norte") is now
  the single display form for a patient's location. The session patient card reads it instead of
  the bare barangay name.
- **Barangay search accepts a comma.** "lahug, city of cebu" still matches every typed segment,
  but ranks by the segment before the comma alone, so it is not diluted by what follows.
  `PsgcSearchQuery.parse` returns both the full term list and the name-ranking terms;
  `PsgcBarangayDao.search` and the repository's cache key follow.

### PDF-only reports, with a patient header · `86d4be47c`

A generated report is now always a PDF, and the PDF always carries who it is about.

- **CSV export is retired.** `ReportCsvBuilder`, `ReportFormat`, and the export-format picker
  (`ExportFormat`/`ExportFormatMenu`) are gone; `GenerateSessionReportUseCase` writes one PDF,
  no format argument. `ReportFileStore.writeCsv` and the CSV share/view helpers in
  `ReportSharing.kt` are gone with it. `csv_file_path` stays on `Report`/`ReportEntity` as a
  legacy-only column (C8) — old CSV-only rows keep listing, but nothing restores, shares, or
  opens them any more.
- **The PDF gains a patient block.** Name, sex, age (computed at the same instant as
  `generatedAt`), and address (`PsgcBarangay.fullAddress`, or the raw PSGC code if it no longer
  resolves — the same display form the patient report and the session patient card use) print
  above the session and summary sections. A session whose patient has not yet synced to this
  device fails generation with a clear message rather than a crash or a blank header.
- **The findings table's empty state is a plural sentence** ("No parasites found across N
  field(s) examined.") instead of a fixed string, and the LPF column header and unit note read
  more explicitly ("Eggs per LPF (range)", "Direct Fecal Smear").
- Session Detail's generate control is a direct tap (no PDF/CSV menu); the Reports list card
  drops its CSV button and share-format menu.

---

## feat/effv2s-offline-model — EfficientNetV2-S everywhere · 2026-10-04

`14zcqntk2nm`. Depends on `fix/one-box-per-egg`.

- **On-device runs EfficientNetV2-S.** `assets/models/` now bundles only
  `yolo26n-effv2s-v1-tflite-fp32` (81.2 MB, against ≈ 27 MB for B0), and
  `OnDeviceModels.SHIPPED` points at it. The B0 build is removed.
- **Fast enough on a Redmi Note 11.** `OnDeviceInferenceParityTest`, fp32 on GPU+CPU: 20/20
  frames matched the checkpoint, mean IoU 0.9933, 100% class agreement; inference median
  762 ms, total median 817 ms per frame.
- **One model everywhere.** `inference/server.py`, the Kaggle notebook and the export scripts
  default to `yolo26n-efficientnetv2s.pt` / `yolo26n-effv2s-v1-*`. The cloud container needs the
  new weights and `MODEL_VERSION` when redeployed.
- **Old checkpoints retired.** `yolo26n-efficientnetv2b0.pt` and
  `yolo26n-mobilenetv4convsmall.pt` are removed from `inference/weights/`.

---

## fix/one-box-per-egg — one egg, one detection · 2026-10-04

`14zcqntk1vd`.

- **Duplicate removal ignores species.** Both engines removed overlapping boxes only within a
  species, so an egg the model could not place came back once per species it considered.
  Sample `ec940c6e`: two eggs, four detections, three of them stacked on one egg at 92–96% IoU
  (Trichuris 0.50, Hookworm 0.44, Ascaris 0.29). Now the most confident box wins.
- **Cloud:** `inference/server.py` passes `agnostic_nms=True`; the container must be
  redeployed for it to reach phones. `make_parity_fixture.py` does the same.
- **On-device:** `YoloOutputDecoder` runs one greedy NMS across all classes.
- **Separate eggs are untouched.** Boxes under the IoU threshold (0.7) are all kept, whatever
  their species. The 20 parity fixtures give identical results under either rule, so they
  were not regenerated.

---

## refactor/super-admins-table — super admins get their own table · 2026-10-02

`14zcqntjwje`, Admin decision D22. SQL and docs; no app code changed, because nothing on the
phone reads `role`.

- **`0014_super_admins.sql`** creates `super_admins`, one row per grant, and points
  `is_admin()` at it with the same signature. Every `role = 'admin'` profile is copied in as one
  active row, so `is_admin()` answers the same for everyone. Applied by hand to
  `agarthavision` on 2026-10-02.
- **Nobody signed in can read or write it.** RLS with no policy, and no privilege for `anon` or
  `authenticated`. Colleagues and org admins can no longer learn who the super admins are from it.
- **Revoking is a tombstone (C8).** A trigger allows only setting `revoked_at` on an active grant.
- **`profiles.role` is retired, not dropped**, and `handle_new_user()` no longer names it.
- **Docs:** `schema.ts` (`SuperAdmin`), the `Profile` card, C6, `file-tree.md` and the effects
  index say where super admins live now.
- **Console, not here:** its gate reads `role` until 14zcqntjwjf, so until then a super admin
  granted by hand needs both. Its database tests make super admins through `role` and must
  insert a `super_admins` row instead.

---

## fix/assigned-patients-only — an org admin's phone holds only their own patients · 2026-10-01

`14zcqntjt3p`.

- **The pull scopes itself.** Every fetch used to rely on RLS alone, so an org admin (console
  `admin/0002`) who signed in on a phone downloaded their whole laboratory. An org admin may
  use the phone, and in a small laboratory is often a medtech as well. Now the links are
  filtered to the user, patients are fetched by the ids those links name, and sessions, samples
  and reports are each fetched as the user's own plus those under their patients. That is
  exactly what a medtech's policies return, so a medtech's phone holds what it did before.
- **Super admins do not use the phone.** They belong to no organization, so a patient they
  registered would have none. Were one to sign in, the same scoping holds: since `0013`
  (below) `is_admin()` gives them no patient, session or sample, and the link fetch filters
  out every patient link it still does.
- **Colleagues' names by id.** Only the authors on the user's own patients, read off the device
  (`ColleagueDao::getColleagueIdsOnLinkedPatients`), never a laboratory's staff list.
- **Ids go 100 at a time**, and a row returned both as the user's own and under a parent is
  written once.
- **Not cleaned up:** a phone that already synced as an org admin keeps those rows, hidden,
  until its storage is cleared.

---

## docs/profile-outlives-login — authorship outlives the login, written down · 2026-10-01

`14zcqntjvjx`. Docs only; the schema change is `0011_profile_outlives_login.sql` from
`feat/deactivation-sign-out` (#98).

- **C8 states the rule.** Offboarding deletes the login; the profile and everything it authored
  stay, still naming the person, and the email is free for another laboratory or a rehire. It
  also says a rehire still gets a fresh profile, since reconnecting them is its own ticket.
- **`Profile` card** names the ticket and notes that the cascades *from* a profile
  (`patient_users`, and the console's `organizations`, `organization_members` and audit log)
  never fire.

---

## feat/deidentified-patient-reads — super admins read patients de-identified at the database · 2026-10-01

`14zcqntjvjw`, with the Admin Console's `14zcqntjvky`.

- **`0012_deidentified_reads.sql`, step 1, additive.** Three views a super admin reads instead
  of the tables: `patients_deidentified` (no name, sex or birthdate), `sessions_deidentified`
  (no `label`, which spells the patient's initials, sex and age) and `samples_deidentified`
  (no `user_note`). Each returns rows only to `is_admin(auth.uid())`, is `security_barrier`,
  and is readable by `authenticated` only.
- **Step 2 is the console.** It reads a super admin's patients, sessions and samples from the
  views, and works with or without step 3.
- **`0013_super_admin_reads_deidentified.sql`, step 3.** The `patients`, `sessions` and
  `samples` read policies and `can_read_session()` lose their `is_admin()` branch, and the
  `reports` bucket loses `reports: admin read all`, because a report prints the name. The
  admin branch of the detections, findings and predictions policies moves outside their
  subquery on `samples`, so super admins keep reading those. `session_label_duplicates()`
  returns session ids without the label. Applied only after the console from step 2 was
  deployed.
- **All three steps are live.** The console's step 2 (its PR 11) is deployed, and `0012` and
  `0013` are applied to `agarthavision`, checked on 2026-10-02.
- **Unchanged:** medtechs, colleagues on a shared patient (0007), organization admins, report
  rows, patient links, sample frames and `barangay_prevalence()`. The console's
  `bun run test:db` covers each, against both files.
- `patient-pii-position.md` Position 6 and C10 say what the policies now do.
- **The console's set is live, so the entry below is out of date.** `admin/0001`–`0003`
  merged to the console's `staging` (`cb8246c`, same SQL) and were applied to `agarthavision`
  on 2026-10-01. `file-tree.md` says so, and that the org-admin phone download recorded below
  is now real for any org admin who signs in on a phone.

---

## docs/admin-migrations-schema — the Admin Console's migrations are on the shelf · 2026-10-01

`14zcqntjpha`. Docs only; no code or SQL changed.

The Admin Console now adds its own migrations to the same `agarthavision` database, from its
own repository (`supabase/migrations/admin/NNNN_*.sql`, own number sequence, additive only).
Before this change, C6 read as if this repository held the whole schema.

- **`file-tree.md`** gains one section on that set:
  - where it lives and its additive-only rule
  - what its three files add
  - the one trigger on `patients` (`console_on_patient_created`, never raises)
  - the org-admin read policies on app-owned tables
  - the app columns it depends on, and its assumption that `profiles.id` is the login id,
    which `0011`'s `account_id` will one day end
- **C6** says this folder is the authority for what this repository owns, and points there.
- **`Patient` and `Profile` cards** note the trigger, the laboratory that owns a patient, and
  that an org admin is a membership role rather than a `profiles.role` value. Both re-verified
  at `6590f32f`, after `0007`–`0011`.
- **Effects:** the data-model checklist asks whether a change touches a name the console reads.
  The RLS section says not every policy is in this repository.
- **Recorded, not fixed:** the phone's pull has no user filter on patients, links, sessions,
  samples, reports or colleagues' names, so an org admin who signs in on a phone downloads the
  rows of the laboratory's whole clinical record. Has to be fixed before the console's
  `admin/0002` is applied; none of its set was on `agarthavision` on 2026-10-01.

---

## feat/change-password — change password in Settings · 2026-10-01

`14zcqntjph9`.

- **Settings → Change password.** Current password, new, confirm, each with show/hide. Blank
  fields (spaces only included, which sign-in would refuse), a mismatched confirmation and an
  unchanged password are caught on the phone.
- **Online only.** Offline the screen says it needs a connection and the button is disabled. A
  connection lost before the server is reached says the password was not changed; one lost after
  the new password was sent says it may already be changed.
- **The current password is checked first**, by signing in with it again, so a wrong one is
  refused on its field before anything changes. The provider's strength rules, and its own
  explanation, land under the new password.
- **This phone stays signed in.** Local data, the cached identity and unsynced work are
  untouched. Supabase signs out the account's other sessions; they need the new password, and
  other phones go through #98's wipe, keeping unsynced work. On this phone the change and #98's
  account check share a lock (`AuthSessionLock`), so a renewal of the session being replaced
  can never be refused and wipe the phone that made the change.

## feat/deactivation-sign-out — a removed account's phone signs out and wipes itself · 2026-10-01

`14zcqntjph8`.

- **The signal is a refused login renewal.** At the start of every sync pass the phone asks the
  server to renew its login (at most every five minutes). A 4xx answer, or the SDK having dropped
  the session for one, means the account is gone; 408, 429, 5xx, timeouts and no network do not.
  It does not matter whether the Admin Console deleted the login or banned it.
- **The wipe.** Every synced row on the phone, the `colleagues` name cache from #97, its JPEGs,
  Coil's image caches and its exported report files. Every unsynced row stays, the signed-out
  account's included: a password changed on the web or another phone gets the same refusal as
  a deleted login, and the phone cannot tell them apart. Then sign-out, and the login screen
  says why and how many unuploaded items are waiting for the next sign-in.
- **`0011_profile_outlives_login.sql`.** Deleting a login used to fail for any medtech who had
  authored a row, because `profiles.id` cascaded from `auth.users`. The profile now outlives the
  login: `profiles.account_id` (text, provider-neutral) names the login and is nulled when it is
  deleted. Applied to `agarthavision` on 2026-10-01; nothing reads `account_id` yet.
- **Sign-out order flipped**: the cached identity is cleared before the Supabase session, so a
  medtech's own sign-out never looks like a refusal.

## feat/patient-shared-history — a patient's history is shared, and a colleague's is read-only · 2026-09-30

`14zcqntjph5`, `14zcqntjph6`, `14zcqntjph7`. Four migrations to apply by hand, in order: 0007,
0008, 0009, 0010. Room 23 → 24. All four are applied to `agarthavision`, checked on 2026-10-06.

- **Shared history (0007).** A medtech assigned to a patient reads every session, sample,
  detection, finding, prediction and report on it, and both buckets' files, whoever wrote them.
  Additive SELECT policies only; writes stay author-only. Reverses 0003's "not patient-linked"
  reports rule. The pull drops its author filter, skips rows whose parent is not on the device,
  and removes assignments the server no longer returns.
- **Read-only colleagues (0008, Room v24).** A colleague's session and sample cannot be resumed,
  edited, re-verified, deleted or renamed on the phone, and say "Recorded by …". Names come from
  a new `colleagues` cache filled from `profiles`, which colleagues can now read of each other.
- **Distinct labels (0009).** A server trigger renames a clashing session label
  `<label>-<first 4 of id>` instead of rejecting it; existing duplicates get a report and a
  one-time rename. The pull settles clashes once every page is in. A rename now uploads.
- **Writes need the writer's own session (0010).** Restrictive INSERT/UPDATE policies on
  `samples` and `reports`: a row can only be written into a session its writer authored, now
  that 0007 hands colleagues' session ids to the phone.

---

## docs/sprint-2-alignment — the shelf matches the code again · 2026-09-29

`14zcqntjg5f`. Docs only; no code changed.

An audit of `development` @ `feaa4803` found the shelf's structure sound and its content
drifting: most Kotlin line citations pointed at the wrong code after later edits.

- **Citations by symbol.** Every Kotlin, Gradle, Python, TOML and `schema.ts` citation is now
  `path::symbol`, never a line number. Only SQL migrations keep `path:line`, since an applied
  migration never changes. Every legacy migration reference carries its `legacy-dev/` prefix.
- **Card frontmatter.** Every card under `docs/map/` opens with `type`, `status`
  (`stub` / `verified` / `stale`), `verified` and `commit`. A PR that touches cited code updates
  the card or marks it stale (`docs/CONTEXT.md` house rule 5).
- **Four new process cards:** `sign-in`, `register-patient`, `session-lifecycle`,
  `delete-sample`, plus effects rows for sign-in, patients, sessions and the Home dashboard.
- **Drift fixed**, among others: `validate.md` rewritten for the checkbox questions, species-first
  counting and the pending-inference lock; the Finding card's `stage` is live, not dormant;
  report files do reach the `reports` bucket; C2, C4, C5 and C6 restated as the code has them;
  the session label format; the screen list; the `samples` Storage policies re-cited to the
  consolidated schema.
- **Code findings recorded, not fixed:** a tombstone never reaches Postgres (`SampleInsertRow`
  has no `deleted_at`); the Sessions list egg total counts only `confirmed` while the report
  counts every non-false-positive; four ViewModels call repositories directly (C1).
- **`connectedAndroidTest` is a non-negotiable now:** it uninstalls the app and wipes unsynced
  samples. `AGENTS.example.md` gains a tool-agnostic "keep the shelf current" section.

## feat/server-micro-batching — the inference server queues, batches and uses both GPUs · 2026-09-27

`14zcqntj6p2`.

`/infer` used to run the model on the event loop. Every inference blocked uvicorn, `/health` hung
behind it, nothing bounded the pile-up, and the second T4 sat idle.

- **A bounded queue** (`QUEUE_SIZE`, 32) sits in front of the model. When it is full, the server
  answers `503` with `Retry-After` at once. A request that waits longer than `REQUEST_TIMEOUT_S`
  (25 s, under the app's 30 s read timeout and Cloudflare's ~100 s) gets a `503` too.
- **Micro-batching:** a worker takes up to `MAX_BATCH_SIZE` (8) frames, waiting at most
  `MAX_QUEUE_DELAY_MS` (15) for companions, and runs them as one forward pass.
- **One worker per GPU**, each with its own model loaded and warmed up at start-up, all pulling
  from the same queue.
- JPEG decoding and the forward pass run off the event loop, so **`/health` answers during
  inference**.
- **The contract is unchanged:** the same endpoints, auth and response body. An unreadable body
  is now a `400`, not a `500`. `X-Inference-Batch-Size` and `X-Inference-Device` headers make
  batching visible from outside.
- `tests/` covers all of the above against a fake model: 10 tests, no GPU needed. The notebook's
  `%%writefile` cell is regenerated from `server.py`, and its GPU cell lists every device.

## feat/verify-pending-inference — a pending sample says so, and the medtech can stop waiting · 2026-09-27

`14zcqntj6p1`.

- **Pending is visible.** While a sample waits on inference, its Model Output section shows a
  spinner and "Queued for inference", or "Frame is in inference" once it is the frame being
  run: the same split as the queue's badge. Read off the frame's own `InferenceState`. There is no
  second flag. `isResolving` keeps its own meaning (a frame still being fetched), because
  merging the two would conflate a frame with no model output yet and a frame with no image
  yet.
- **Annotation is locked meanwhile.** Add species, remarks and Submit are disabled, and the view
  model ignores those inputs too. The model pre-fills the species, so anything entered before
  it lands would collide with it.
- **Cancel inference, confirmed.** The dialog says the sample will never get a model output.
  Confirming calls `CancelInferenceUseCase`, the frame switches to manual in place, and it can
  be annotated at once. Dismissing leaves it pending. When the result beats the tap, there is
  nothing to cancel and the result shows.
- **The result updates in place.** When the store re-emits the open frame with its output,
  the section, the boxes and the pre-filled answers appear without leaving the screen. This
  only happens while the frame is pending, so a medtech's answers are never overwritten.
- **#78 still holds.** Nothing can be edited while pending, so leaving never asks then.
  Cancelling is not an edit. Edits after a cancel are guarded as usual.
- The "no model output" copy now covers a cancelled frame and one the queue gave up on, not
  only an unreachable server.

---

## feat/queue-inference-badges — every queue row says where its model output is · 2026-09-27

`14zcqntj6p0`.

Each Verification Queue row's badge now shows the sample's inference state: **Queued**, **In
inference**, **Ready** or **Manual**. It replaces the "AI-suggested" / "Manual" pill, which could
only say whether a model was ever involved.

- Four states, not two. Frames run one at a time and the on-device path takes seconds each, so
  labelling every waiting frame "In inference" would misstate what the system is doing.
- The label is always drawn, and the tone only reinforces it: neutral for queued, gold for in
  inference, the accent tint for ready (as AI rows had) and the warning tint for manual (as
  manual rows had). All come from theme tokens.
- It updates live. The queue is a Room query and `QueueSample` compares by value, so a row
  moves Queued → In inference → Ready without leaving the screen.
- Every row stays tappable, pending ones included.

---

## feat/instant-capture — the shutter confirms at once and never spins · 2026-09-27

`14zcqntj6nz`.

A tap saves the frame and shows "Frame captured" immediately. The model output comes later from
the background inference queue, so there is nothing left for the shutter to wait on.

- **No busy state.** `CaptureState.isBusy` is gone, and with it the shutter's dimmed
  travelling arc, the "Capturing sample" description, the back button's disabled state and the
  system-back lock. The medtech can capture field after field without pausing.
- **A double tap saves one sample.** The busy state was also what stopped a second tap from
  saving the same cached frame again. `CaptureViewModel` now saves each cached frame once, by
  identity; the next tap takes the analyzer's next frame. A failed save can be retried.
- **Taps less than 750 ms apart save once (2026-09-29).** Identity alone was not enough: the
  analyzer replaces the frame every ~33 ms, so a fast double tap lands on a new, near-identical
  frame, and rapid tapping saved 9 samples of one field in 1.25 s on a Redmi Note 11. The
  cooldown drops those taps. Moving to the next field takes far longer than 750 ms.
- **The save still survives leaving the screen.** It runs under `NonCancellable`, so a medtech
  who leaves in the milliseconds it takes loses only the confirmation, not the frame.
- **One confirmation for every tap.** `CaptureOutcome` no longer carries a source. Whether a
  model answers is decided later by the queue, so "Frame captured · model unavailable" is gone.
  The toast's action still opens the exact sample that tap wrote.
- `ConnectionLossBanner` is unchanged. Whether it still earns its place now that the phone can
  answer offline is an open question for Tabada.

---

## feat/background-inference-queue — capture saves at once, and the model answers later · 2026-09-27

`14zcqntj6ny`.

**Capture waits on nothing.** `CaptureFieldUseCase` saves the frame as `queued` and returns. It
used to run inference first, so every tap waited on the network (up to 40 s against a dead
server), and an unreachable server turned the frame into a Manual Capture that could never get a
model output.

**A queue in Room, with one consumer.** `samples.inference_state` holds `queued` →
`in_inference` → `ready`, or `manual`. `InferenceQueueProcessor` takes one frame at a time,
oldest first: the cloud first, the on-device model when the cloud fails for any reason, a `503`
included. `CloudCircuitBreaker` skips the cloud for 60 s after three failures in a row, doubling
per failed probe up to 10 minutes. It runs through WorkManager (`WorkManagerInferenceQueue`), like
sync: each capture and each app launch appends an `InferenceQueueWorker` pass to one unique chain,
so passes never overlap, and `InferenceRetryWorker` wakes the queue when a failed frame is due. A
frame interrupted by a killed process is put back in the queue on the next pass. The queue keeps
going after the app is swiped away, whenever Android allows it background work; on MIUI that needs
Autostart, as sync does. The queue itself is the rows in Room, on the phone.

**When both engines fail**, the frame waits 30 s, then twice as long each time up to 5 minutes,
and becomes manual after 5 attempts (`samples.inference_attempts`). Other frames keep moving.

**Cancel is atomic and final.** Every transition is one conditional UPDATE. A result is written
only if the row is still `in_inference`, so a cancel or delete that lands first discards it.
`CancelInferenceUseCase` records the sample manual (`inference_model_version = 'manual'`). The
Verification Screen's UI for it is a separate ticket.

**A pending sample is never a clean field.** It shows as `ModelOutput.InProgress`,
`isCleanField` is false, and `SubmitVerificationUseCase` refuses it. Counts, reports, the dashboard
and sync already skip it because it is still `flagged`.

**Room 23, the first hand-written migration.** `MIGRATION_22_23` adds the two columns and marks
existing manual rows `manual`. From here the phone holds frames that exist nowhere else, so every
bump ships a `Migration` (C6). Destructive fallback stays only for installs older than 22.

**Connect timeout 10 s → 5 s.** Nobody waits on the call now, and the phone answers when the
cloud cannot.

**The connection-loss banner no longer says captures become Manual.** It reads "Cloud model
unreachable · Captures are still recorded. This phone reads them instead, more slowly."

---

## feat/offline-inference-engine — the on-device model is back, and it agrees with the cloud · 2026-09-27

`14zcqntj6nw` with `14zcqntj6nx`.

**Inference versions name the engine and the precision.** `<arch>-v<training-version>-<target>-<precision>`:
the cloud reports `yolo12n-effv2s-v1-cloud-fp32` (`server.py`, the notebook), on-device results
`yolo12n-effv2s-v1-tflite-fp16` or `-int8`. The old `yolov26-efficientnetv2-v1` named the wrong
architecture: `best.pt` was trained from `effnet-v12.yaml`, a YOLOv12-nano neck on EfficientNetV2-S,
and its head is not NMS-free.

**The export tooling is ported from `feat/offline-inference` and fixed.** Two faults behind the
2026-09-06 deferral were export faults, not the phone's:

- The "fp16" file was byte-identical to fp32 (78 MB). onnx2tf 2.x also emits a model that is fp16
  end to end, which LiteRT's CPU kernels reject. `export_mobile.py` now drives onnx2tf's
  `tf_converter` backend and TensorFlow's converter itself, and refuses a build whose dtypes,
  I/O or box geometry do not match its name. fp16 is 39.4 MB, int8 22.8 MB.
- The TFLite head emits box geometry normalised to 0..1, and the old decoder read it as pixels:
  the "zero boxes matched" result. Manifests now say `box_coordinates: normalized`.

Both builds ship in `app/src/main/assets/models/` through Git LFS, each with a manifest named after
its version. Model artifacts are no longer ignored there; capture fixtures still are.

**`OnDeviceInferenceEngine`** (`data/inference/ondevice/`), on LiteRT 2.2's `CompiledModel` API.
It compiles once, GPU first with CPU placement for unsupported ops, and runs on one thread.
Preprocessing is Ultralytics' letterbox, and decoding runs NMS with the container's defaults. A
missing or refused model reports unavailable instead of crashing. It is provided but not routed
to yet: capture still calls the cloud only.

Measured on a Redmi Note 11 against the cloud model's answers for the same 20 capture-shaped
frames (`OnDeviceInferenceParityTest`):

| | fp16 | int8 |
|---|---|---|
| Matched / missed / invented | 20 / 0 / 0 | 20 / 0 / 0 |
| Mean IoU, mean confidence delta | 0.994, 0.0007 | 0.918, 0.027 |
| Infer median (p90) | 4,885 ms (4,904) | 4,836 ms (4,856) |

All 829 ops run on the GPU in one partition, against 20.8 s per frame on CPU last time. int8 buys
no speed on the GPU and costs box accuracy, so fp16 is `OnDeviceModels.SHIPPED`. On the desktop,
fp16 matched all 607 of `best.pt`'s detections across the 600 val images (mean IoU 0.993).

**Build:** `android.uniquePackageNames=false`, because `litert` and `litert-api` share a namespace
that AGP 9 rejects ([LiteRT#6965](https://github.com/google-ai-edge/LiteRT/issues/6965)).

**2026-09-28: new weights, YOLO26-nano on EfficientNetV2-B0.** `best.pt` is replaced by
`inference/weights/yolo26n-efficientnetv2b0.pt` (val mAP50-95 0.913), which the cloud and the phone
both run. `yolo26n-mobilenetv4convsmall.pt` (0.901) is committed beside it as the next on-device
candidate. Versions are now `yolo26n-effv2b0-v1-cloud-fp32` and `yolo26n-effv2b0-v1-tflite-fp32`.
The tables above measure the old model.

- **Fork pin `c2b1563` → `1fd2043`** (`feat/optimized-inference`) in `requirements.txt`, the export
  requirements and the notebook. The old pin has no `TimmBackbone` and cannot load either file.
- **The phone ships fp32**, 26.9 MB, to see whether it runs the B0 model at all before trading
  accuracy for size. The old fp16 and int8 builds are removed. `export_mobile.py` now also writes
  the fp32 build, and patches `TimmBackbone` instead of `EfficientNetV2Backbone`.
- **Output layout unchanged.** These heads were trained with YOLO26's one-to-one branch off, so
  the TFLite output is still `[1, 7, 8400]` normalised, and the decoder and its NMS stand as they are.
- **Parity on the desktop**, 20 capture-shaped frames: fp32 matched 22 of 22 of the PyTorch
  checkpoint's detections at IoU 1.0000; fp16 22 of 22 at 0.9972. Not yet measured on the phone.

---

## feat/home-and-ui-redesign — offline province/town boundary geometry · 2026-09-27

`14zcqntj3bv` (Phase 8 of 10). No boundary data existed anywhere in the repo — the on-device
map planned for later phases needs province/town geometry keyed on the same PSGC codes the
barangay picker already ships. `tools/geo/` reverses the Negros Island Region and Sulu
renumbering to join a 2023-vintage shapefile onto the current q2_2026 PSGC dataset
(1,642/1,642 towns, 85 province-level units including the NCR pseudo-province), and packs the
result into two custom quantized binary assets well inside their 200 KB/900 KB budgets. New
pure-Kotlin `domain/geo` primitives (projection, hit-testing, view-fit, choropleth binning) and
a `BoundaryRepository` read them — no Room table, no schema change, no map UI yet.

---

## fix/detection-box-provenance — the model's output is stored, and a box says who drew it · 2026-09-24

`14zcqnthrx6` with `14zcqnthrx8`.

**A rejected box is no longer stored as where the egg is.** A `BOX_INCORRECT` row the medtech did
not redraw used to fall back to the model's geometry, so it passed the exhaustiveness rule
(`bbox_x is null`) and a frame carrying a box a human called misplaced qualified for background
sampling. It is now written with no box; a redraw still writes the medtech's.

**New `predictions` table** (`0004_predictions.sql`) — the model's raw output, one immutable row
per box, pushed in the same sync call as its sample and only for verified samples.
`detections.prediction_id` links each ruling to its claim; null means an egg the medtech added.
With the fix above, every linked row answers who drew its box by itself, so the reopen path's
half-pixel geometry comparison is gone. The table needs no Room mirror: the device keeps
`predictions_json`, rows are built from it on push and folded back into it on pull.

**`detections.species_touched` and `detections.verified_by_user` are dropped** (`0006`, Room
version 22). `species_touched` recorded taps, not judgements — a medtech who read a pre-filled
row and agreed submitted it untouched — and every row it marked for a real reason was already
marked by its verdict or a null `prediction_id`. `verified_by_user` had been gone from Postgres
since legacy `0002` and was hardcoded `true` in Room. Version 21 is skipped: `development`
briefly carried a `21.json` of another shape. The bump is destructive, so devices must sync
before installing.

**Found on the way:** every pull overwrote the capturing device's own `predictions_json` with
null, because the server's sample row has none. A pull now keeps the device's copy, and restores
it from `predictions` on a device that never had one — so a sample reopened elsewhere draws the
model's real boxes. The fallback that rebuilds predictions from detection rows now stops at a
row with no box instead of skipping it, which would have shifted every later ordinal.

**Deploy order:** apply `0004` before this build syncs. The backfill recomputes the derived ids in SQL and
finds 8 legacy prediction-backed detections across 4 samples; it links the 5 on the 3 samples
with no `BOX_INCORRECT` row. The fourth sample is left unlinked, because whether its box was
redrawn cannot be recovered from the server. Apply `0006` only once no device runs an older build:
those still send `species_touched`, and PostgREST rejects a payload naming a dropped column.

---

## refactor/never-ending-sessions — sessions stay open, the queue holds everything · 2026-09-14

`86d4ab4vm` with `86d4ab4tq` and `86d4ad75y`. The session
lifecycle, the verification queue model, and what "delete" means — from the 2026-09-07
consultation with Dr. Bayron.

**A session no longer ends.** One session is one fecal smear and the medtech keeps coming back
to it, so `stopSession` is gone and nothing writes `sessions.ended_at`. The column stays
nullable and `SessionRemoteDataSource.closeSession` stays with it, because sessions closed
before this are real history; `resumeSession` still refuses to reopen one. Three things fell out
of it: sign-out now detaches (`SessionManager.clearActive`) instead of being blocked forever,
`NetworkMonitor` polls `/health` only while a capture screen is mounted instead of forever, and
the active session id is persisted and restored at launch — without which a process restart
would come back idle with a smear still open and render the queue empty.

**The queue is the whole session, in two buckets.** Verified and Unverified; the AI/Manual split
was dropped as unnecessary (revised 2026-09-12). Verified samples stay visible and reopen with
the medtech's own previous answers, so an edit is a correction rather than a re-review. New
`QueueSample` carries no `ByteArray` — the old row rendered from bytes re-read off disk on every
emission, survivable while the queue drained and an OOM risk once it only grows.

**Delete replaces the repeat flag.** Long-press for batch select; an unverified frame is
hard-deleted, a verified sample is tombstoned via `samples.deleted_at`. `is_repeat` existed only
because deletion was impossible, and it is removed entirely — including from the report CSV,
which loses a column. The confirmation dialog states the split, because the two halves are
irreversible in different ways.

**One verification screen.** `ManualSheet`, `ManualCaptureViewModel` and
`SubmitManualCaptureUseCase` are deleted (~1,150 lines). A manual capture is just a frame with
no model output: no box means no box questions. Polyparasitism lands with it —
`sample_species_findings` records several species and stages per frame with per-species counts,
because WHO thresholds are species-specific and a combined per-field count cannot be graded.

**Schema:** Room 9 → 12 (skipping two contested numbers), migrations `0012` and `0013`, and
`AgarthaDatabaseSchemaTest` pinning the result so the collision that nearly shipped in September
cannot recur silently.

Two hazards worth knowing about, both fixed before they shipped: detection ids were random, so
re-saving an edited sample would have appended a second full set and doubled every egg count
with no error anywhere; and `updateSampleOnVerify` nulled `predictions_json`, which would have
left a reopened sample with no boxes to draw.

**Merged `staging` in on 2026-09-14**, which changed three of the decisions above.

- The branch had cherry-picked `86d4a6jwy` (the egg-stage dropdown) before staging reverted it.
  The merge did not raise that as a conflict — this branch had edited lines next to the reverted
  ones, so git kept both sides — so the revert is **re-applied here by hand**: no `EggStage`, no
  `detections.stage`, no stage in the CSV, and nothing in the UI asks for one.
  `sample_species_findings.stage` stays as a dormant, always-null column, because `0012` is
  applied and frozen under C6. Findings are keyed per species, not per species-and-stage.
- The silent species pre-fill is **replaced by 86d4auj84's explicit confirm step**, which does
  the same job better: the sheet asks "Is this egg *Ascaris lumbricoides*?" rather than filling
  the answer in and hoping the medtech notices. `detections.species_touched` stays and is now
  true on every row by construction — kept, and asserted, because a future path that writes a
  species without asking would show up as a false rather than entering the corpus unremarked.
- Two guards in the merged-in sheet were corrected. The question chain stopped at a misplaced
  box, which drops a real countable egg from the per-species count and leaves the frame
  unsubmittable, since `Finding.isComplete` asks for a species on a `BOX_INCORRECT` row; and
  `onSpeciesConfirmed` read its suggestion from `frame.predictions[currentDetectionIndex]`,
  which walks off the end of the list once a medtech appends a species the model never boxed.

The Sessions list needed the same treatment. `86d4aprzc`'s date filter and pagination exempt
"active" sessions from the filter as `ended_at IS NULL` — which matched every session once
sessions stopped ending, so the filter would have matched everything while still looking right.
The exemption is now pinned to the one active session id, and the header counts frames awaiting
review instead of open sessions.

## feature/editable-report — verification sheet layout · 2026-09-13

- The frame preview on both sheets fills the width between the side margins at the frame's
  own aspect ratio (`previewAspectRatio()`, `ui/verify/ModalSheetComponents.kt`) instead of a
  fixed-height strip that letterboxed a square field. Previous/Next frame moved beneath it
  (`FrameNavRow`).
- Submit is the brand maroon with white text; Discard is a neutral grey chip. It opens a
  confirmation dialog, so it no longer needs to look destructive itself (`SheetActionRow`).
- "Note" is now "Remarks" on both sheets, as a plain labelled field — the manual sheet's
  enclosing card is gone. Labels and the top-bar meta line dropped the platform monospace
  face for the app's Inter styles (`SheetSectionLabel`, `MonoSmallStyle`), matching the records
  screens.
- The AI sheet's species line is now a card — "SPECIES" small, the model's class large,
  position and provenance pill inside — followed on model frames by a caution that the result
  is AI-suggested and may be inaccurate (`DetectionCard`, `ui/verify/VerificationSheet.kt`).
  Manual frames get the card without the caution. The old "Prev/Next detection" pills became
  full-width "Previous egg / Next egg" buttons under the card, shown only when the frame has
  more than one box, each side dead at its end of the range. The Boxes toggle moved up to sit
  directly above the first question, which is about the highlighted box.
- The species step now asks "Is this egg *Ascaris lumbricoides*?" before offering a list. Yes
  records the model's species as the answer in one tap; only a no opens the "Which species is
  it?" picker, and a class the app cannot map to a species skips straight to it
  (`VerificationAnswers.speciesConfirmed`, `VerificationViewModel.onSpeciesConfirmed`).
- Reverted the egg-stage classification (86d4a6jwy, deprioritised): Room back to staging's v10,
  `detections.stage` and its migration gone. The species dropdown keeps type-to-search.

## feat/86d4ab4xr-sample-geospatial — PSGC barangay on sessions · 2026-09-11

Cut from `staging`. Serves the 4th general objective (DOH-compliant surveillance reports and
geospatial maps) and the SRS adjustment "samples should have location to allow for geospatial
mapping". The map itself belongs to the Admin Website (a separate project); this is the app's
share — the schema, the dataset and the picker.

**The GPS fix was never the answer.** Every sample has carried one since migration `0001` and
nothing has ever read it. It is taken at the moment of capture — the medtech at the microscope
— so it records where the smear was *read*, not where the infection came from; plotted, it
maps laboratories. It stays as audit provenance. Sessions now carry the patient's barangay
instead, which is also the unit STH surveillance actually decides on: prevalence per
administrative unit against the WHO 10% / 20% thresholds, never individual pins.

**Schema.** `sessions.psgc_barangay_code`, nullable, one column — a barangay code resolves
upward to city/municipality, province and region by itself. Stored as the canonical
zero-padded 10-digit PSGC with a `CHECK` to match, which is what keeps the Admin Website's
boundary join from silently missing every unit in regions 01–09. Room 8 → 9.

**Aggregation is an RPC, not a view,** because access has to be decided per row-owner and
`GRANT` cannot tell an admin from a medtech — both hold `authenticated`. It counts smears
rather than samples, and withholds figures below a minimum cell size: a barangay with one
smear is effectively an identified patient. PostGIS stays off; with PSGC as the key the
choropleth is a `GROUP BY`.

**The dataset ships in the APK** (42,010 barangays, 342 KB gzipped) and is Room-seeded on
first run, because medtechs collect where there is no signal. Pinned to **PSGC 2Q 2026**,
PSA's current release, and the pin is load-bearing: the boundary GeoJSON the admin map will
render has to join on the same vintage or it fails silently for the units that moved.

**The first cut of this was built at 4Q 2023 and was wrong by 1,763 barangays** — 4.2% of the
country. Its upstream stopped publishing in September 2024 and missed two reorganisations:
the Negros Island Region (RA 12000, 2Q 2024) took Negros Occidental, Negros Oriental,
Siquijor and Bacolod out of Regions VI and VII into region `18`, and Sulu left BARMM for
Region IX after the Supreme Court ruling. Both roll up to the *region* a surveillance map
aggregates on, and `sessions.psgc_barangay_code` is written once with nothing to backfill it.
Two popular alternatives, `psgc.gitlab.io` and `psgc.cloud`, are 9-digit and also pre-NIR;
9-digit is a different code system and does not join at all. Changing the vintage is a
dataset swap plus four constants: the seeder re-seeds when `PsgcDataset.VINTAGE` changes.

**Two things the real data forced.** Searching the dataset showed that matching the query as
one string returns nothing for "cebu city" — PSA spells it "City of Cebu" — so search matches
each term independently, which also narrows "lahug cebu" to a single barangay. And Manila's
14 sub-municipalities turn out to live in the *barangay* file as parents of its 897
barangays; they are rolled up to the chartered city for display and kept searchable.

**Conventions recorded:** the vintage pin and the aggregate-before-display privacy rule, both
in the new `docs/map/objects/PsgcBarangay.md` — the seventh object card, and the only one
with no Supabase table.

---

## fix/framesampler-stale-cache — camera frames carry a freshness stamp · 2026-09-11

`86d4au2n1`. A shutter tap landing before the analyzer delivered a frame for the *current*
camera binding recorded the **previous session's image** under the current `sessionId`.
`FrameSampler` is `@Singleton`, its cache was never reset, and `CaptureViewModel.onCapture`
guarded only against `null` — a stale array is not null, so the guard passed and the frame was
persisted. Reachable on a second session in one process, on re-entering the capture screen, and
on any camera rebind. In this app a session is a patient, and C8 makes a misattributed frame
permanent once it is verified.

- `FrameSampler` now publishes `CachedFrame(jpegBytes, elapsedRealtimeMs)` from `latestFrame`
  (was `latestFrameBytes`), stamped as the frame is encoded.
- `CaptureViewModel.onCapture` rejects anything older than `MAX_FRAME_AGE_MS` (1 s) with the
  existing "Waiting for a live frame" message. A bound analyzer delivers ~30 fps, so a live
  frame is never more than ~33 ms old; every stale path leaves a far longer gap. Fails closed
  with no lifecycle wiring to maintain, which is why this is a stamp and not a reset call.
- New `core/util/ElapsedClock.kt`, bound unscoped in `core/di/ClockModule.kt`. A seam over
  `SystemClock.elapsedRealtime()` so both classes stay unit-testable on the plain JVM —
  `app/build.gradle.kts` does not set `returnDefaultValues`. Unscoped keeps C5's `@Singleton`
  list closed.

`FrameSampler` gained no session knowledge; it remains a camera-layer component.

---

## feat/build-optimization — cloud-only inference, bug fixes for validation · 2026-09-06

Cut from `staging`. Carries forward the documentation shelf, the admin storage policy fix,
the offline-access fixes and the tooling templates, and leaves on-device inference behind.

**Mobile compute deferred.** An on-device TFLite path was built and benchmarked on a Redmi
Note 11 over 14 real capture frames, 3 iterations, 42 frames per engine, 0 failures:

- Device infer p50 **20,800 ms** (p95 21,804, max 29,389) against cloud end-to-end p50
  **2,784 ms** — 7.5x slower, and 10x slower than the 2-second capture cadence the app
  samples at. The GPU delegate never ran: TFLite built it, rejected the graph over a
  dynamic-sized tensor, and fell back to XNNPACK CPU, so that is the CPU ceiling. The
  exported artifact is 78 MB against the 40-45 MB the export README predicted.
- 0.00% recall against cloud with **zero boxes matched** at IoU 0.5, while detection counts
  agreed on 13 of 14 frames including the negative. That pattern is a coordinate-decode
  fault, not a weak model — fixable, and irrelevant, because fixing geometry does not fix
  21 seconds.

The engine, selector, benchmark harness and Python export tooling are preserved on
`feat/offline-inference`. Rationale and next steps are in the vault note
`offline-inference-deferred.md`.

**Kept from that branch, because neither needs TFLite:**

- The domain inference abstraction — `domain/inference/` types, and `FlaggedFrame` now holds
  domain `Prediction` values instead of the wire `PredictionDto`, so `domain/` no longer
  imports a response type.
- `RemoteInferenceEngine`, now the cloud call path. `InferFrameUseCase` routes through it
  rather than reaching into `InferenceApi` itself (C1), transport errors go through
  `NetworkErrorMapper`, and the container's `inference_ms` reaches the app so cloud compute
  is separable from network time.

**Also in this branch:**

- Fixed: the Settings screen was unreachable — the route was registered but no tab or
  affordance pointed at it. The bottom bar now carries a fourth tab, and tab labels moved
  from hardcoded literals to `strings.xml`.
- Fixed: C11 and `non-negotiables.md` claimed "no icon library" while
  `material-icons-extended` has been a declared dependency and is used in four screens.
- Fixed: `features.md` claimed the bottom bar shows on every screen but Login and Capture;
  it is gated on `bottomBarRoutes`, so drill-downs hide it too.
- Restored the ignore rules for model artifacts and capture fixtures, which had arrived with
  the dropped on-device commits.

**Field-test fixes · 2026-09-06.** Four issues from a session on real hardware, plus the two
latent defects they exposed. Remaining findings are logged in the vault, not here.

- Fixed: the verification sheet's frame counter was stuck at `1/144` while Next/Previous
  changed the image underneath. `setFrame` never recomputed `frameIndexInQueue` — only the
  store collector did, and paging does not make the store re-emit. Both paths now share one
  helper, and the frame buttons dim at the ends of the queue.
- Fixed: the toast rendered top-center over the verification queue button. That button and its
  badge moved to the bottom-left slot, replacing a `FRAMES` pill that counted the same value.
- Fixed: the JPEG posted for inference had device-dependent geometry, was never rotated out of
  sensor orientation, and had no on-screen boundary. Preview and analysis now share a 4:3
  field of view, frames are rotated, centre-cropped square and downscaled to a uniform 640,
  and `CaptureFrameBoundary` marks the captured region. The preview moved to `FIT_CENTER`, so
  it is no longer edge-to-edge — under `FILL_CENTER` the analysed region is wider than the
  screen and no boundary could be honest.
- Fixed: detection toasts were verbose, queued behind one another, and could not be dismissed.
  Copy is now `{species} detected` through `EggSpecies.fromClassLabel`, they last 2s, a new one
  replaces the old, and either swipe dismisses. Manual capture gained a toast at all.
- Fixed: sharing a report meant leaving the app for a file manager. The generation snackbar
  carries a `Share` action, and reports moved from the Downloads root to
  `Documents/AgarthaVision/` — through `MediaStore` on API 29+, which is the only way to make
  a folder in shared storage. `shareReportCsv` handles both the `content://` and path shapes
  and now reports failures instead of returning silently.

**Second defect pass · 2026-09-07.** Six latent defects found while fixing the field-test
issues, plus ten items from a second round of testing.

*Correctness.*

- Fixed: marking a frame as repeat left the verification queue's Repeat filter and chip counts
  stale. `FlaggedFrame.equals` compared `sampleId` alone, so the Room re-emission compared equal
  to the list already held and `StateFlow` conflated it away. Equality now covers every property
  except `jpegBytes`, which must stay out — the store re-reads the JPEG from disk on each
  emission, so array reference equality would make a frame unequal to itself. Both sheets moved
  their `LaunchedEffect` key to `sampleId` in the same change: widening equality alone would have
  re-seeded the sheet on every emission and wiped in-progress answers.
- Fixed: the queue list keyed rows by `capturedAt` millis, so two frames captured in the same
  millisecond crashed it. Keyed by `sampleId` now.
- Fixed: the capture toast keyed on `capturedAt` too, so two frames sharing a millisecond
  produced no toast at all.
- Fixed: frame analysis ran on the main thread. `FrameSampler` JPEG-encodes every frame before
  throttling, and the capture-boundary work had made that heavier.
- Changed: repeat frames no longer block ending a session. Only unverified, non-repeat frames do.

*Frame cycling.*

- Fixed: Next/Previous walked the whole store, so paging from a detection could land on a manual
  capture while the AI sheet kept rendering. Each sheet now cycles its own source only.
- Added: the manual sheet gained the navigation the AI sheet always had — prev/next, a position
  readout, and delete advancing to a neighbour. `ManualCaptureViewModel` had no tests; it has six.

*Interface.*

- Changed: the capture toast moved below the top chrome instead of over it, and the vacated
  top-right slot became a Records shortcut to the active session.
- Removed: the session row kebab menu. Its export item was a stub, but note that link/unlink
  account and end-session-from-the-list had no other entry point and are now unreachable.
- Changed: session rows show unverified frame counts — repeats excluded, matching the
  end-of-session check — in place of the Active badge.
- Removed: the bottom bar's Sessions badge, which the nav graph had always passed 0.
- Fixed: the record and settings screens drew under the status bar. One cause — the root graph
  zeroes `contentWindowInsets` app-wide and those two screens never applied their own.
- Fixed: settings used a Switch for the theme while the dashboard used a sun/moon button; the
  empty report state showed two identical generate affordances and a subtitle that squeezed the
  pill out of shape; the two record screens each had their own stat-run composable; back was
  rendered six different ways; and sample detail's label rows had no left padding.

**Repeat filter and preview fixes · 2026-09-07.**

- Fixed: a frame marked repeat still appeared under the AI chip and was still reachable by
  Next/Previous, so a duplicate could be verified by accident. The AI category now means "AI
  frames still needing review"; repeats stay reachable under Repeat and All. Marking the open
  frame drops it from the cycle but keeps it on screen so the mark can be undone — it reports no
  position and both frame buttons dim, rather than showing `Frame 0/N`.
- Fixed: the manual capture preview used `ContentScale.Crop` where the AI sheet uses `Fit`, so a
  square 640x640 frame overflowed the landscape container and the rounded clip cut the top and
  bottom off. The medtech was labelling a specimen they could only partly see.
- Corrected in `constraints.md`: C1's as-built note claimed a composable still rendered a wire
  DTO. That stopped being true when `FlaggedFrame` moved to domain `Prediction` values; nothing
  under `ui/` imports from `data/remote/dto/`.

## Unreleased — documentation architecture · 2026-08-31

Replaced the previous agent-documentation setup with a router plus a shelf.

- Added `SESSION_INIT.md` as the single session entry point, and `docs/` with a contract in
  each subfolder.
- Archived the three-stage scope/implement/QA pipeline to `docs/_archive/stages`.
- Added the rules layer (`constraints.md`, `non-negotiables.md`, `stack.md`, `commands.md`),
  the inventory layer (`features.md`, this file, `file-tree.md`), and the system map
  (`map/objects`, `map/processes`, `map/effects`).
- Retired the root `AGENTS.md` and `CONTEXT.md`.

## Tooling and hooks · 2026-08-11

- Husky git hooks: `pre-commit` runs compile → unit tests → `assembleDebug` → ktlint + detekt;
  `pre-push` runs `assembleDebug`. `JAVA_HOME` auto-detection with an Android Studio JBR
  fallback.
- **The `commit-msg` hook was added and then removed in the same day's work** — commit
  format went unchecked from then until `12509f8` restored it. See `constraints.md` C9.
- Documentation consolidation: the previous multi-file documentation tree collapsed into two
  root files, `CONTEXT.md` and `schema.ts`.

## Detekt debt cleanup · 2026-07-10

Mechanical fixes, targeted DI suppressions, and parameter bundling to reach a zero-violation
detekt run.

## Offline access and identity · 2026-07-09

The largest behavioural change in the project's history.

- The app now opens on the Dashboard; the login wall is gone
  (`ui/navigation/AgarthaNavGraph.kt:120`).
- Sessions, manual captures, and verification work fully offline; a cached `LocalIdentity`
  attributes offline work to the last signed-in medtech.
- Unowned rows are claimed at the next login, cascading sessions → samples → reports, followed
  by a trigger-based sync pass.
- Per-session "link to account" opt-out (`claim_exempt`).
- Sign-out: revokes the token *and* clears the cached identity; blocked while a session is
  active.
- New Settings screen: account, data and sync, appearance, about.
- Room schema v8 — `sessions.supabase_status`, `sessions.claim_exempt`, nullable
  `samples.user_id`. **No Supabase migration**; all three are Room-only.

## Rebrand · 2026-07-07

CIT-U maroon and gold replace the previous cobalt palette, with a light/dark mode toggle
persisted in DataStore. The earlier KomoUI design system is removed from both the app code and
the Gradle dependency graph.

## UI polish and branding · 2026-06-13 → 2026-06-27

Deprecated files deleted, records theming cleaned up, raw confidence values removed from the
medtech-facing UI, dialog corner radius fixed, custom adaptive launcher icon added, global
screen padding and keyboard clipping fixed. Kaggle setup added for inference experimentation.
The first agent-documentation setup ("ICM for AI tools") landed on 2026-06-22 — that is the
structure this change replaces.

## Reports · 2026-05-29

Persisted session reports as first-class rows in Room and Supabase (migration
`0008_reports.sql`), row-only sync with the CSV staying local, and the full UI screen revamp
against the design system.

## EPG, manual capture, sessions-as-smears · 2026-05-28

- Session redefined as one fecal smear; `sessions.label` added (`0005_session_label.sql`).
- Manual capture: `samples.is_manual` (`0006`) with nullable detection bounding boxes
  (`0007`).
- EPG shipped via the hardcoded Kato-Katz multiplier of 24.
- Verification queue converted from a sheet to a full screen; shutter button; species dropdown
  backed by the `EggSpecies` enum.

## Records browser · 2026-05-27 → 2026-05-29

Records list, session detail, sample detail with a signed-URL Storage fallback for images,
records filter bar, and local sample persistence.

## Sprint 1 — capture, auth, sync · 2026-05-25 → 2026-05-26

Supabase login flow, continuous frame sampling wired to inference, recording sessions
persisted to Supabase, `SyncSampleUseCase`, inference connection monitoring, and the
verification sheet scaffold. Migrations `0001`–`0004` land in this window.

## Project initialization · 2026-05-22

Gradle setup, project structure, README.
