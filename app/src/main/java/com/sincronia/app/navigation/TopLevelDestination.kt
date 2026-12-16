package com.sincronia.app.navigation

import androidx.annotation.DrawableRes
import androidx.annotation.StringRes
import com.sincronia.app.R

/** Bottom bar of the Agenda mode. Sprint 3: Ajustes left the bar and now lives inside Perfil. */
enum class TopLevelDestination(
    val route: String,
    @param:StringRes val labelRes: Int,
    @param:DrawableRes val iconRes: Int,
) {
    TODAY("today", R.string.nav_today, R.drawable.ic_nav_today),
    AGENDA("agenda", R.string.nav_agenda, R.drawable.ic_nav_agenda),
    TASKS("tasks", R.string.nav_tasks, R.drawable.ic_nav_tasks),
}

/** Sprint 3: other routes of the app. */
object Routes {
    const val HABITS = "habits"
    const val GOALS = "goals"
    const val THEMES = "themes"
    const val GOAL_EDITOR = "goal?id={id}&habit={habit}"
    const val PROFILE = "profile"
    const val EDITOR = "editor?type={type}&id={id}&date={date}&list={list}"
}
