package com.sincronia.app.data.settings

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** Sprint 3: the app opens in the last mode used; anything unknown opens the agenda. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class AppModeTest {
    private val context = ApplicationProvider.getApplicationContext<Context>()
    private val settings = SettingsRepository(context)

    @After fun tearDown() = runBlocking { settings.clear() }

    @Test fun `first run opens the agenda`() = runBlocking {
        assertEquals(AppMode.AGENDA, settings.appMode.first())
    }

    @Test fun `the chosen mode is kept`() = runBlocking {
        settings.setAppMode(AppMode.HABITS)
        assertEquals(AppMode.HABITS, settings.appMode.first())
        settings.setAppMode(AppMode.AGENDA)
        assertEquals(AppMode.AGENDA, settings.appMode.first())
    }

    @Test fun `disconnecting clears the mode with the other settings`() = runBlocking {
        settings.setAppMode(AppMode.HABITS)
        settings.clear()
        assertEquals(AppMode.AGENDA, settings.appMode.first())
    }

    @Test fun `unknown or missing values fall back to the agenda`() {
        assertEquals(AppMode.AGENDA, AppMode.fromKey(null))
        assertEquals(AppMode.AGENDA, AppMode.fromKey("SOMETHING_ELSE"))
        assertEquals(AppMode.HABITS, AppMode.fromKey("HABITS"))
        assertEquals(AppMode.GOALS, AppMode.fromKey("GOALS"))
    }

    @Test fun `Metas is kept like the other modes`() = runBlocking {
        settings.setAppMode(AppMode.GOALS)
        assertEquals(AppMode.GOALS, settings.appMode.first())
    }

    // Sprint 7: dragging the title moves one mode at a time without wrapping; a tap cycles the three.
    @Test fun `the three modes are in order, dragging stops at the ends and a tap cycles`() {
        assertEquals(listOf(AppMode.AGENDA, AppMode.HABITS, AppMode.GOALS), AppMode.entries)
        assertEquals(AppMode.HABITS, AppMode.AGENDA.next)
        assertEquals(AppMode.GOALS, AppMode.HABITS.next)
        assertEquals(null, AppMode.GOALS.next)
        assertEquals(null, AppMode.AGENDA.previous)
        assertEquals(AppMode.HABITS, AppMode.GOALS.previous)
        assertEquals(AppMode.HABITS, AppMode.AGENDA.cycled)
        assertEquals(AppMode.GOALS, AppMode.HABITS.cycled)
        assertEquals(AppMode.AGENDA, AppMode.GOALS.cycled)
    }
}
