package com.example.zkylight.data

import com.example.zkylight.model.AppSettings
import com.example.zkylight.model.FamilyMember
import com.example.zkylight.model.MemberRole
import com.example.zkylight.model.WeatherInfo
import com.example.zkylight.model.ZkylightState

object SampleDataFactory {

    /**
     * Clean initial starter state with generic placeholder family profiles (0 starting stars)
     * and zero hardcoded API keys, credentials, or personal events.
     * Customize profiles and connect your own services in Settings (default PIN: 1234).
     */
    fun createInitialState(): ZkylightState {
        val members = listOf(
            FamilyMember(
                id = "family",
                name = "Family",
                role = MemberRole.FAMILY,
                colorHex = 0xFF00897B,
                emoji = "🏠"
            ),
            FamilyMember(
                id = "parent_1",
                name = "Parent 1",
                role = MemberRole.PARENT,
                colorHex = 0xFF5C6BC0,
                emoji = "👩"
            ),
            FamilyMember(
                id = "parent_2",
                name = "Parent 2",
                role = MemberRole.PARENT,
                colorHex = 0xFF26A69A,
                emoji = "👨"
            ),
            FamilyMember(
                id = "kid_1",
                name = "Alex",
                role = MemberRole.KID,
                colorHex = 0xFFEC407A,
                emoji = "🦋",
                stars = 0
            ),
            FamilyMember(
                id = "kid_2",
                name = "Sam",
                role = MemberRole.KID,
                colorHex = 0xFF42A5F5,
                emoji = "🚀",
                stars = 0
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
