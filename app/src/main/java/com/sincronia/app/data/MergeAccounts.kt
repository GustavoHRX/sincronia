package com.sincronia.app.data

import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flowOf

/**
 * Sprint 2: the same per-account query for every connected account, joined into one list. The
 * caller sorts again, since each account's list is sorted only within itself.
 */
fun <T> List<String>.mergeAccounts(query: (String) -> Flow<List<T>>): Flow<List<T>> =
    if (isEmpty()) flowOf(emptyList()) else combine(map(query)) { lists -> lists.flatMap { it } }
