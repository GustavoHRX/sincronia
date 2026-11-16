package com.sincronia.app.core.auth

import android.content.Context
import androidx.datastore.preferences.core.mutablePreferencesOf
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.test.core.app.ApplicationProvider
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class AccountStoreTest {
    private val context = ApplicationProvider.getApplicationContext<Context>()
    private val store = AccountStore(context)

    @After fun tearDown() = runBlocking { store.clear() }

    @Test fun `accounts take the first free slot and keep it`() = runBlocking {
        assertEquals(1, store.save("a", "a@x", null, null))
        assertEquals(2, store.save("b", "b@x", null, null))
        assertEquals(3, store.save("c", "c@x", null, null))
        // Signing in again keeps the same slot.
        assertEquals(2, store.save("b", "b2@x", "B", null))
        assertEquals(listOf("a" to 1, "b" to 2, "c" to 3), store.all().map { it.accountId to it.slot })
        assertEquals("b2@x", store.byId("b")!!.email)
    }

    @Test fun `a fourth account is refused`() = runBlocking {
        listOf("a", "b", "c").forEach { store.save(it, "$it@x", null, null) }
        assertNull(store.save("d", "d@x", null, null))
        assertEquals(3, store.all().size)
    }

    @Test fun `leaving frees only that slot and the next account takes it`() = runBlocking {
        listOf("a", "b", "c").forEach { store.save(it, "$it@x", null, null) }
        store.remove("a")
        // The others keep their colors and order.
        assertEquals(listOf("b" to 2, "c" to 3), store.all().map { it.accountId to it.slot })
        assertEquals("b", store.current()!!.accountId)
        assertEquals(1, store.save("d", "d@x", null, null))
        assertEquals(listOf("d", "b", "c"), store.all().map { it.accountId })
    }

    @Test fun `auth state is per account`() = runBlocking {
        store.save("a", "a@x", null, null)
        store.save("b", "b@x", null, null)
        store.setAuthState(AuthState.NEEDS_REAUTH, "b")
        assertEquals(AuthState.SIGNED_IN, store.byId("a")!!.authState)
        assertEquals(AuthState.NEEDS_REAUTH, store.byId("b")!!.authState)
        // Without an id it still means the first account, as before Sprint 2.
        store.setAuthState(AuthState.AUTHORIZED)
        assertEquals(AuthState.AUTHORIZED, store.byId("a")!!.authState)
    }

    @Test fun `the single account of Sprint 1 becomes c1`() = runBlocking {
        val legacy = mutablePreferencesOf(
            stringPreferencesKey("account_id") to "sub-1",
            stringPreferencesKey("email") to "me@x",
            stringPreferencesKey("auth_state") to "AUTHORIZED",
        )
        assertTrue(LegacyAccountMigration.shouldMigrate(legacy))
        val migrated = LegacyAccountMigration.migrate(legacy)
        assertEquals("sub-1", migrated[stringPreferencesKey("s1_account_id")])
        assertEquals("me@x", migrated[stringPreferencesKey("s1_email")])
        assertEquals("AUTHORIZED", migrated[stringPreferencesKey("s1_auth_state")])
        assertNull(migrated[stringPreferencesKey("account_id")])
        assertFalse(LegacyAccountMigration.shouldMigrate(migrated))
    }

    @Test fun `slot colors are pure RGB`() {
        assertEquals(0xFF0000FF, AccountSlots.color(1))
        assertEquals(0xFF00FF00, AccountSlots.color(2))
        assertEquals(0xFFFF0000, AccountSlots.color(3))
        assertEquals(2, AccountSlots.firstFree(listOf(1, 3)))
        assertNull(AccountSlots.firstFree(listOf(1, 2, 3)))
    }
}
