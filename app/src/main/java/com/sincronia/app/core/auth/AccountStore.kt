package com.sincronia.app.core.auth

import android.content.Context
import androidx.datastore.core.DataMigration
import androidx.datastore.preferences.core.MutablePreferences
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map

enum class AuthState {
    /** Signed in, consent not finished yet. */
    SIGNED_IN,
    AUTHORIZED,
    /** The user unchecked Calendar or Tasks on the consent screen. */
    MISSING_SCOPES,
    /** Consent is needed but the app was in the background (spec 6.4, step 6). */
    NEEDS_REAUTH,
}

/**
 * A connected Google account. [slot] is its fixed place (1 to [AccountSlots.MAX]), which gives it
 * its color; it never changes while the account stays connected (Sprint 2, decision of 15/11/2026).
 */
data class GoogleAccount(
    val accountId: String,
    val email: String,
    val displayName: String?,
    val photoUrl: String?,
    val authState: AuthState,
    val slot: Int = 1,
)

/** Fixed places of the accounts: c1 blue, c2 green, c3 red (pure RGB, decision of the owner). */
object AccountSlots {
    const val MAX = 3
    val SLOTS = 1..MAX

    /** ARGB of each place. */
    fun color(slot: Int): Long = when (slot) {
        1 -> 0xFF0000FF
        2 -> 0xFF00FF00
        else -> 0xFFFF0000
    }

    /** First free place, or null when all [MAX] are taken. */
    fun firstFree(taken: Collection<Int>): Int? = SLOTS.firstOrNull { it !in taken }
}

private object Keys {
    fun id(slot: Int) = stringPreferencesKey("s${slot}_account_id")
    fun email(slot: Int) = stringPreferencesKey("s${slot}_email")
    fun name(slot: Int) = stringPreferencesKey("s${slot}_display_name")
    fun photo(slot: Int) = stringPreferencesKey("s${slot}_photo_url")
    fun state(slot: Int) = stringPreferencesKey("s${slot}_auth_state")

    // Single-account keys up to Sprint 1.
    val legacyId = stringPreferencesKey("account_id")
    val legacyEmail = stringPreferencesKey("email")
    val legacyName = stringPreferencesKey("display_name")
    val legacyPhoto = stringPreferencesKey("photo_url")
    val legacyState = stringPreferencesKey("auth_state")
}

/** The account signed in before Sprint 2 becomes c1, without signing in again. */
internal object LegacyAccountMigration : DataMigration<Preferences> {
    override suspend fun shouldMigrate(currentData: Preferences) = currentData[Keys.legacyId] != null

    override suspend fun migrate(currentData: Preferences): Preferences {
        val prefs = currentData.toMutablePreferences()
        prefs[Keys.id(1)] = prefs[Keys.legacyId]!!
        prefs.move(Keys.legacyEmail, Keys.email(1))
        prefs.move(Keys.legacyName, Keys.name(1))
        prefs.move(Keys.legacyPhoto, Keys.photo(1))
        prefs.move(Keys.legacyState, Keys.state(1))
        prefs.remove(Keys.legacyId)
        return prefs.toPreferences()
    }

    override suspend fun cleanUp() = Unit

    private fun MutablePreferences.move(from: Preferences.Key<String>, to: Preferences.Key<String>) {
        get(from)?.let { this[to] = it }
        remove(from)
    }
}

private val Context.accountDataStore by preferencesDataStore("account", produceMigrations = { listOf(LegacyAccountMigration) })

@Singleton
class AccountStore @Inject constructor(@param:ApplicationContext private val context: Context) {
    /** Connected accounts, in slot order. */
    val accounts: Flow<List<GoogleAccount>> = context.accountDataStore.data.map { prefs ->
        AccountSlots.SLOTS.mapNotNull { slot -> prefs.read(slot) }
    }

    /** First connected account (lowest slot); the single account of the screens until Sprint 2, step 4. */
    val account: Flow<GoogleAccount?> = accounts.map { it.firstOrNull() }

    suspend fun current(): GoogleAccount? = account.first()

    suspend fun all(): List<GoogleAccount> = accounts.first()

    suspend fun byId(accountId: String): GoogleAccount? = all().firstOrNull { it.accountId == accountId }

    /**
     * Saves a signed-in account: the same account keeps its slot, a new one takes the first free
     * slot. Returns the slot, or null when 3 other accounts are already connected.
     */
    suspend fun save(accountId: String, email: String, displayName: String?, photoUrl: String?): Int? {
        var saved: Int? = null
        context.accountDataStore.edit { prefs ->
            val taken = AccountSlots.SLOTS.filter { prefs[Keys.id(it)] != null }
            val slot = taken.firstOrNull { prefs[Keys.id(it)] == accountId } ?: AccountSlots.firstFree(taken) ?: return@edit
            prefs[Keys.id(slot)] = accountId
            prefs[Keys.email(slot)] = email
            if (displayName != null) prefs[Keys.name(slot)] = displayName else prefs.remove(Keys.name(slot))
            if (photoUrl != null) prefs[Keys.photo(slot)] = photoUrl else prefs.remove(Keys.photo(slot))
            prefs[Keys.state(slot)] = AuthState.SIGNED_IN.name
            saved = slot
        }
        return saved
    }

    /** State of one account; [accountId] null = the first account (single-account callers). */
    suspend fun setAuthState(state: AuthState, accountId: String? = null) {
        context.accountDataStore.edit { prefs ->
            val slot = AccountSlots.SLOTS.firstOrNull { prefs[Keys.id(it)] != null &&
                (accountId == null || prefs[Keys.id(it)] == accountId) } ?: return@edit
            prefs[Keys.state(slot)] = state.name
        }
    }

    /** Frees the slot of one account; the others keep theirs. */
    suspend fun remove(accountId: String) {
        context.accountDataStore.edit { prefs ->
            val slot = AccountSlots.SLOTS.firstOrNull { prefs[Keys.id(it)] == accountId } ?: return@edit
            listOf(Keys.id(slot), Keys.email(slot), Keys.name(slot), Keys.photo(slot), Keys.state(slot)).forEach(prefs::remove)
        }
    }

    suspend fun clear() {
        context.accountDataStore.edit { it.clear() }
    }

    private fun Preferences.read(slot: Int): GoogleAccount? {
        val id = this[Keys.id(slot)] ?: return null
        return GoogleAccount(
            accountId = id,
            email = this[Keys.email(slot)].orEmpty(),
            displayName = this[Keys.name(slot)],
            photoUrl = this[Keys.photo(slot)],
            authState = this[Keys.state(slot)]?.let { runCatching { AuthState.valueOf(it) }.getOrNull() } ?: AuthState.SIGNED_IN,
            slot = slot,
        )
    }
}
