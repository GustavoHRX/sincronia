package com.sincronia.app.core.network

import com.sincronia.app.core.auth.GoogleAuthManager
import java.util.concurrent.ConcurrentHashMap
import javax.inject.Inject
import javax.inject.Singleton

/** Google APIs of one account: each account has its own token (Sprint 2). */
interface GoogleApiProvider {
    fun calendar(accountId: String): CalendarApi
    fun tasks(accountId: String): TasksApi
}

/** One HTTP client per connected account, created on first use and kept for the process. */
@Singleton
class PerAccountApis @Inject constructor(private val auth: GoogleAuthManager) : GoogleApiProvider {
    private class Apis(val calendar: CalendarApi, val tasks: TasksApi)

    private val cache = ConcurrentHashMap<String, Apis>()

    private fun apis(accountId: String) = cache.getOrPut(accountId) {
        val retrofit = GoogleHttp.retrofit(GoogleHttp.client(auth.tokensFor(accountId)))
        Apis(retrofit.create(CalendarApi::class.java), retrofit.create(TasksApi::class.java))
    }

    override fun calendar(accountId: String) = apis(accountId).calendar
    override fun tasks(accountId: String) = apis(accountId).tasks
}

/** Same APIs for every account: tests and the single fake server. */
class FixedApis(private val calendar: CalendarApi, private val tasks: TasksApi) : GoogleApiProvider {
    override fun calendar(accountId: String) = calendar
    override fun tasks(accountId: String) = tasks
}
