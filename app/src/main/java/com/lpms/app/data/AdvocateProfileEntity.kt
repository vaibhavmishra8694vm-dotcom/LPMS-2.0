package com.lpms.app.data

import androidx.room.Entity
import androidx.room.PrimaryKey

enum class BusinessCardTemplate(
    val id: String,
    val displayName: String,
) {
    CLASSIC_NAVY("classic_navy", "Classic Navy"),
    IVORY_GOLD("ivory_gold", "Ivory & Gold"),
    CHAMBERS_CHARCOAL("chambers_charcoal", "Chambers Charcoal"),
    MINIMAL_WHITE("minimal_white", "Minimal White");

    companion object {
        fun fromId(id: String?): BusinessCardTemplate {
            return entries.firstOrNull { it.id == id } ?: CLASSIC_NAVY
        }
    }
}

@Entity(tableName = "advocate_profile")
data class AdvocateProfileEntity(
    @PrimaryKey val id: Int = SINGLETON_ID,
    val fullName: String = "",
    val designation: String = "",
    val barCouncilNo: String = "",
    val mobile: String = "",
    val email: String = "",
    val officeAddress: String = "",
    val photoPath: String? = null,
    val selectedTemplate: String = BusinessCardTemplate.CLASSIC_NAVY.id,
) {
    val isEmpty: Boolean
        get() = fullName.isBlank()

    val template: BusinessCardTemplate
        get() = BusinessCardTemplate.fromId(selectedTemplate)

    val formattedAdvocateName: String
        get() {
            val trimmed = fullName.trim()
            if (trimmed.isEmpty()) return ""
            return if (trimmed.startsWith("Adv.", ignoreCase = true)) {
                trimmed
            } else {
                "Adv. $trimmed"
            }
        }

    companion object {
        const val SINGLETON_ID = 1
    }
}
