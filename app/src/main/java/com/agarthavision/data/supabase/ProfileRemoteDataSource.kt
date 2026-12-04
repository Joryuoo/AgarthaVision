package com.agarthavision.data.supabase

import com.agarthavision.data.local.entity.ColleagueEntity
import com.agarthavision.domain.model.LocalIdentity
import io.github.jan.supabase.SupabaseClient
import io.github.jan.supabase.postgrest.postgrest
import io.github.jan.supabase.postgrest.query.Columns
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import javax.inject.Inject

/**
 * Reads `profiles` from Supabase: colleagues' names (`fetchColleagues`) and the signed-in
 * medtech's own name (`fetchOwnFullName`).
 *
 * A colleague is someone who authored a session or report on a patient the signed-in user is
 * assigned to, the rule `profiles_select_colleague` (`supabase/migrations/0008_colleague_names.sql`)
 * gives a medtech. The pull works out those ids from the rows on the device and asks for them
 * by id, because the same table also hands an org admin every profile in their laboratory and a
 * super admin every profile (14zcqntjt3p). The caller's own row is allowed by
 * `profiles_select_own` (`auth.uid() = id`).
 *
 * Only `id` and `full_name` are selected. Role is never read from a profile row, and the
 * app reads no role or organization from `user_metadata` either.
 */
class ProfileRemoteDataSource @Inject constructor(
    private val supabaseProvider: dagger.Lazy<SupabaseClient>,
) {
    private val supabase: SupabaseClient get() = supabaseProvider.get()

    /**
     * Reads the signed-in medtech's own `full_name` from `profiles` (allowed by
     * `profiles_select_own`: `auth.uid() = id`). Returns null when the row is absent,
     * blank, or still holds [LocalIdentity.PENDING_PROFILE_PLACEHOLDER].
     */
    suspend fun fetchOwnFullName(userId: String): String? =
        supabase.postgrest[PROFILES_TABLE].select(Columns.list("id", "full_name")) {
            filter { eq("id", userId) }
        }.decodeList<ColleagueRow>().singleOrNull().let(::normalizeOwnProfileName)

    /** Callers chunk the ids and must guard against an empty list. */
    suspend fun fetchColleagues(colleagueIds: List<String>): List<ColleagueEntity> =
        supabase.postgrest[PROFILES_TABLE].select(Columns.list("id", "full_name")) {
            filter { isIn("id", colleagueIds) }
        }.decodeList<ColleagueRow>().map {
            ColleagueEntity(
                userId = it.id,
                fullName = it.fullName?.trim()?.takeIf { name -> name.isNotEmpty() }
                    ?: LocalIdentity.PENDING_PROFILE_PLACEHOLDER,
            )
        }

    @Serializable
    internal data class ColleagueRow(
        @SerialName("id") val id: String,
        @SerialName("full_name") val fullName: String? = null,
    )

    private companion object {
        const val PROFILES_TABLE = "profiles"
    }
}

internal fun normalizeOwnProfileName(row: ProfileRemoteDataSource.ColleagueRow?): String? =
    LocalIdentity.normalizeDisplayName(row?.fullName)
