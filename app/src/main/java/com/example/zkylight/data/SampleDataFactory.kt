package com.example.zkylight.data

import com.example.zkylight.model.AppSettings
import com.example.zkylight.model.FamilyMember
import com.example.zkylight.model.MemberRole
import com.example.zkylight.model.WeatherInfo
import com.example.zkylight.model.ZkylightState

object SampleDataFactory {

    /**
     * Strictly empty starter state: no pre-seeded parent/kid profiles, no API keys,
     * no personal locations, no chores, no calendar events, and no Keep lists.
     * Only keeps a single generic "Family" calendar entry; add your own family members
     * and integrations in Settings (default PIN: 1234).
     */
    fun createInitialState(): ZkylightState {
        val members = listOf(
            FamilyMember(
                id = "family",
                name = "Family",
                role = MemberRole.FAMILY,
                colorHex = 0xFF00897B,
                emoji = "🏠"
            )
        )

        return ZkylightState(
            members = members,
            events = emptyList(),
            chores = emptyList(),
            redemptions = emptyList(),
            telegramAlerts = emptyList(),
            keepLists = emptyList(),
            albums = emptyList(),
            photos = emptyList(),
            weather = WeatherInfo(),
            settings = AppSettings()
        )
    }
}
