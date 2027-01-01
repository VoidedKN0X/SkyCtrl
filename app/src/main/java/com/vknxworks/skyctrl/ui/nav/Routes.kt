package com.vknxworks.skyctrl.ui.nav

import kotlinx.serialization.Serializable

// Tabs
@Serializable data object TodayRoute
@Serializable data object HourlyRoute
@Serializable data object DailyRoute
@Serializable data object PlacesRoute

// Opened from the profile picture: the You page, and Settings from there
@Serializable data object YouRoute
@Serializable data object SettingsRoute

// Pushed screens
@Serializable data object AirRoute
@Serializable data object AlertsRoute
@Serializable data object SearchRoute

/** A day's page: [index] days from today. */
@Serializable data class DayRoute(val index: Int)

/** The options of the home-screen widget with the number [id]. */
@Serializable data class WidgetRoute(val id: Int)
