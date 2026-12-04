---
type: process
status: verified
verified: 2026-12-03
commit: 8ba272d4
---

# sign-in

Getting a medtech onto the device, and off it.

**Input** — a dashboard-provisioned email and password, and a network.
**Output** — a cached `LocalIdentity` that every later write is owned by; on sign-out, that
identity gone and the medtech's unsynced work discarded; when the server refuses the account,
the identity gone and the account's clinical data wiped from the phone; on a password change,
the same identity signing in with a new password.

**consumes** [`Profile`](../objects/Profile.md) (through Supabase Auth)
**produces** the cached identity; pulls [`Patient`](../objects/Patient.md),
[`Session`](../objects/Session.md), [`Sample`](../objects/Sample.md) and
[`Report`](../objects/Report.md) rows onto the device

## Movement — launch

1. **Gate on the cached identity, not live auth.** `MainViewModel` runs
   `ResolveAuthGateUseCase`: a cached user id means `Authed`, none means `NeedsLogin`, and
   `MainActivity` picks the start destination from it while the splash holds on `Loading`. The gate
   is **first-run only** — once anyone has signed in on this device, an expired token or an offline
   cold start still opens the app. That is the point: a medtech in a barangay with no signal must
   not be sent to a login screen whose submit is disabled offline.
2. **The start route is fixed for the life of the graph.** `MainActivity` computes it once
   (`startRouteFor`: not seen onboarding -> Onboarding, else Login or Dashboard by the gate), so
   finishing onboarding does not rebuild the NavHost. Onboarding saves its flag, then exits to
   `onboardingExitRoute`: Login when the gate is `NeedsLogin`, Dashboard otherwise.

## Movement — sign in

1. **Online only.** `LoginViewModel` blocks submit without connectivity (`ConnectivityObserver`).
   There is no sign-up flow; accounts are made in the Supabase dashboard.
2. **Pass the human check** (14zcqntnqxf). When the build carries a Turnstile site key and
   hostname (`HumanCheckConfig`, from `local.properties`), the form shows
   `ui/components/HumanCheckWidget.kt`: Turnstile in a WebView, loaded with
   `https://<hostname>/` as its base URL so Cloudflare sees the hostname the widget is registered
   for. Submit stays disabled until it hands back a token. A token is single-use, so every failed
   attempt drops it and the widget runs again; an expired one is replaced by the widget itself.
   Without a site key there is no widget and no token, which only works while Supabase's CAPTCHA
   protection is off.
3. **Authenticate, then cache.** `SignInUseCase` → `SupabaseAuthRepository.kt::signIn` signs in
   with email, password and the token (`captchaToken`), then `LocalIdentityCache.kt::saveIdentity` writes user id,
   email and any real `full_name` from auth metadata (blank and `'Pending Profile Setup'`
   placeholders normalize to null via `LocalIdentity.kt::normalizeDisplayName`) to DataStore. Supabase checks the
   token with Cloudflare; a refused one (`captcha_failed`) becomes `HumanCheckRejectedException`,
   and the screen says the security check expired or did not pass, never that the password was
   wrong. A banned account (`user_banned`, which is what deactivating a laboratory in the Admin
   Console does) becomes `LaboratoryAccessInactiveException`, and the screen says the laboratory's
   access is not active and to contact its administrator, not the server's "User is banned".
   Other refusals (wrong password, unknown e-mail) still show the server's own message.
   `SupabaseAuthRepository.kt::refreshProfileAndBranding` also reads the member's own
   `profiles.full_name` (`ProfileRemoteDataSource.kt::fetchOwnFullName` →
   `LocalIdentityCache.kt::saveDisplayName`, falling back to auth `user_metadata.full_name` when
   `profiles.full_name` is absent or `'Pending Profile Setup'`, so console-invited medtechs
   receive their real name) alongside the active laboratory name and optional PNG from
   `get_my_laboratory_branding` (admin migration 0024, stored via
   `LocalIdentityCache.kt::saveLaboratory`). Consumers read `displayName` and `laboratory`
   offline from `LocalIdentity`. The sign-in refresh has a short timeout;
   `FetchRemoteDataUseCase.kt::invoke` (manual "Sync now" and background pulls) and
   `SyncWorker.kt::doWork` retry both during online sync. A failed fetch keeps the same
   account's last successful result. A successful response with no active laboratory clears it,
   and a laboratory without a logo keeps just its name.
4. **Await the patient list only, then leave the screen.** `LoginViewModel` calls
   `CompleteSignInUseCase`, which awaits `FetchRemoteDataUseCase::pullPatientsOnly` (about a
   second or two) and then calls `SyncScheduler::requestSyncAfterSignIn`, even if the pull failed.
   The login screen shows staged text meanwhile (`LoginStage`: signing in, then downloading
   patients). Everything else (push, the other pulls, image caching) is a background WorkManager
   pass. A failed or skipped pull never blocks navigation. The medtech still has their patients
   on the device before leaving the clinic. See [`sync`](sync.md).

## Movement — sign out

1. **Detach, do not end.** `SignOutUseCase` calls `SessionManager.clearActive`; the session stays
   open, as sessions never end.
2. **Discard unsynced work — before clearing the identity.** `DiscardUnsyncedDataUseCase`, scoped
   by the cached user id, deletes the medtech's reports, samples, sessions and patients that never
   reached Supabase, plus flagged frames under those sessions, then their JPEGs. The Settings
   dialog says how many items that is and that it cannot be undone
   (`settings_sign_out_dialog_body_pending`). It runs before `signOut` because `signOut` clears the
   id it is scoped by.
3. **Forget, then sign out.** `SupabaseAuthRepository.kt::signOut` removes cached identity and branding
   first and revokes the Supabase session second. The order matters: a cached identity with no
   Supabase session is what the account check below reads as "the server refused this account",
   so the medtech's own sign-out must never pass through that state.

## Movement — the server refuses the account (14zcqntjph8)

An org admin offboards a medtech by deleting their login (or banning it). The phone learns it
the next time it reaches the server, and wipes itself. A password changed on the web or on
another phone revokes this phone's login the same way, and the phone cannot tell the two
apart, so the wipe is shaped to cost that medtech nothing but a sign-in.

1. **Checked at every sync pass, online only.** `data/sync/SyncWorker.kt::doWork` runs
   `EnforceAccountAccessUseCase` before pushing. Offline or with nobody signed in it does nothing
   and returns `UNKNOWN` (`EnforceAccountAccessUseCase::invoke`). Sync passes run at app start,
   after every save, and when the signal returns, so this is "the next time the phone reaches the
   server".
2. **The signal is a refused renewal of the login.**
   `SupabaseAccountAccessRepository::checkAccountAccess` answers `REFUSED` when the SDK holds no
   session while an identity is cached (supabase-kt drops the session on a 4xx renewal without
   saying why), or when a renewal it asks for is answered 4xx
   (`accessForRenewalStatus`). 408, 429, 5xx, timeouts and no network are `UNKNOWN`; a token that
   expired offline is the SDK's `RefreshFailure` and renews when the signal returns. Provider-
   neutral: it does not care whether the login was deleted or banned (D7). A successful answer is
   trusted for five minutes.
3. **On a refusal:** detach from the active session; `WipeLocalAccountDataUseCase` removes
   everything synced (`data/local/dao/AccountWipeDao.kt`) and the `colleagues` name cache, those
   rows' JPEGs, Coil's image caches and the exported report files, clears the initial-fetch flag,
   and counts the account's unsynced items; the count is stored (`SignedOutNoticeStore`); then
   `signOut`. **Every unsynced row stays, the signed-out account's included**, with the parents
   it needs: it uploads after that medtech signs back in (C8).
4. **The medtech sees why.** `MainViewModel.signedOutByServer` sends any open screen to Login with
   the graph popped (`AgarthaNavGraph`); `LoginScreen.kt::SignedOutNoticeCard` says the phone was
   signed out, to sign in with the new password if it changed, and how many unuploaded items
   are waiting. The notice stays until the next
   successful sign-in (`SignInUseCase`).

## Movement — change password (14zcqntjph9)

Accounts are invite-only: the invitee sets a first password on the Admin Console. After that
the medtech changes it from Settings.

1. **Reached from Settings, signed in only.** `SettingsCards.kt::ChangePasswordRow` opens
   `ui/settings/ChangePasswordScreen.kt` (`Screen.ChangePassword`). The row stays tappable
   offline; the screen says it needs a connection.
2. **Checked on the phone first.** `ChangePasswordViewModel::onSubmit` refuses a blank field (a
   password of spaces too, which the login form would refuse), a confirmation that does not
   match, and a new password equal to the current one, without calling the server. Offline, `canSubmit` is false and the form shows
   `change_password_offline_notice`.
3. **Online only.** `ChangePasswordUseCase` answers `NoConnection` offline without trying.
4. **Current password, then new.** `SupabaseAuthRepository.kt::changePassword` signs in again
   with the session's email and the current password, and so passes the same human check as
   sign-in (14zcqntnqxf): the screen shows the widget and sends its token, and a refused one is
   `HumanCheckRejected`. A wrong password is `WrongCurrentPassword` (`passwordCheckFailure`) and
   nothing changes. Then `updateUser` sets
   the new one; the provider's strength rules, and its `same_password`, come back through
   `passwordUpdateFailure`. A connection lost on the update is `Unconfirmed`, not "nothing
   changed": the server may have set it. Supabase does not require the current password, so
   checking it is our choice: a phone left unlocked cannot have its password changed by
   whoever picks it up. The whole change holds `AuthSessionLock`, which the account check
   above also takes, so no renewal of the session being replaced is in flight when the
   password changes.
5. **This phone stays signed in.** The re-sign-in replaced its session with a fresh one for the
   same account, and Supabase keeps the session that made the change. The cached identity is
   untouched, so every owner-scoped query and the unsynced push queue carry on as before.
6. **Strength advice, not a gate.** `ChangePasswordUiState::strength`
   (`ui/settings/PasswordStrength.kt::passwordStrength`) rates the new password live as the
   medtech types: the meter and the five tips (8 characters, lowercase and uppercase, a number, a
   symbol, different from the current one; the character rules mirror the provider's own message) are shown under the field by `ChangePasswordParts.kt::StrengthAdvice`.
   It is advice only and never touches `canSubmit` or `withFieldErrors`; the server still
   decides whether the password is strong enough (`WEAK`).
7. **What the screen shows.** The header carries the signed-in medtech's email
   (`ChangePasswordUiState::email`, from `ObserveLocalIdentityUseCase`) and the sheet below it
   holds the offline notice, the three fields with inline errors, the failure notice, the
   human check and the button. After a change the same screen turns into "Password updated"
   with a Done button.
8. **Other sign-ins end.** Supabase revokes every other session of the account on a password
   change. Other phones and the Admin Console then need the new password; another phone goes
   through the refusal above, removing its synced data and keeping its unsynced work.

## Why this shape

Offline-first work needs an owner before it exists: a patient belongs to a user, a session to a
patient. So one sign-in is required, once; after that the cached identity carries attribution
through any amount of offline work. The discard on sign-out exists because the push queue is
scoped by `user_id` — left behind, another medtech's unsynced rows would sit invisible and never
upload.

## If you change this

**Hits**
- Every owner-scoped query and the sync push set, which all key on the cached user id.
- The order inside `SignOutUseCase`. Discard after `signOut` silently discards nothing.
- `DiscardUnsyncedDataUseCase` deletes verified samples outright. That is inside C8 only because
  they never reached the corpus; anything that widens what it selects has to keep that true.
- `SupabaseAccountAccessRepository::checkAccountAccess`. Widen what counts as `REFUSED` and a
  working medtech's phone is wiped; the one rule is in `accessForRenewalStatus` and its test.
- The order inside `SupabaseAuthRepository.kt::signOut` (identity before session), for the same
  reason.
- Re-checking the current password by signing in. Swap it for `updateUser` alone and anyone
  holding an unlocked phone can change the password; swap it for Supabase's reauthentication
  nonce and the medtech needs their email open to change a password they already know.
- `AuthSessionLock`. Drop it from either side and a renewal of the old session, in flight while
  the password changes, is refused and wipes the phone that made the change.

**Does not hit**
- Local data, on a password change. Nothing is pushed, pulled, discarded or re-owned.
- `profiles` writes or `role` / admin checks. The app reads only the medtech's own `full_name`
  (`ProfileRemoteDataSource.kt::fetchOwnFullName`) and colleagues' `full_name`; role and admin
  capability live only in RLS ([`Profile`](../objects/Profile.md)).
- Frames still queued for inference in a session that *did* sync. They stay on the device.

## Surfaces

`ui/login/LoginScreen.kt` and `LoginViewModel` (including the signed-out-by-server notice), the
splash gate and the jump to Login in `MainActivity` / `AgarthaNavGraph`, the sign-out button
and dialog on `ui/settings/SettingsScreen.kt`, and `ui/settings/ChangePasswordScreen.kt` with
`ChangePasswordViewModel`.

## See

`domain/usecase/auth/`, `data/repository/SupabaseAuthRepository.kt`,
`data/repository/SupabaseAccountAccessRepository.kt`, `data/local/dao/AccountWipeDao.kt`,
`domain/usecase/sync/FetchRemoteDataUseCase.kt`.
