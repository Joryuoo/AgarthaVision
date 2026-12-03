package com.agarthavision.domain.model

/**
 * Cached snapshot of the last authenticated medtech, persisted device-side so that
 * offline work can be attributed to an owner without a live Supabase session.
 *
 * Distinct from whether Supabase currently holds a valid token: the identity survives
 * token expiry and offline cold starts. Per ADR-007 (offline-first entry).
 */
data class LocalIdentity(
    /** Supabase Auth user id (matches `profiles.id` / `auth.uid()`). */
    val userId: String,
    /** Email the user signed in with; shown in the Dashboard account state. */
    val email: String,
    /** Medtech's cached full name from `profiles.full_name` (or auth metadata fallback), or null when unknown. */
    val displayName: String? = null,
    /** Last known branding for the signed-in medtech's active laboratory. */
    val laboratory: LaboratoryBranding? = null,
) {
    companion object {
        const val PENDING_PROFILE_PLACEHOLDER = "Pending Profile Setup"

        /**
         * Returns a trimmed real display name, or null when [raw] is null, blank, or the
         * temporary [PENDING_PROFILE_PLACEHOLDER] sentinel.
         */
        fun normalizeDisplayName(raw: String?): String? = raw
            ?.trim()
            ?.takeIf { it.isNotEmpty() && !it.equals(PENDING_PROFILE_PLACEHOLDER, ignoreCase = true) }
    }
}
