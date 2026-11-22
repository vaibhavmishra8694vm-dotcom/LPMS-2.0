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
    MINIMAL_WHITE("minimal_white", "Minimal White"),
    EMERALD_GOLD("emerald_gold", "Emerald & Gold"),
    ROYAL_PURPLE("royal_purple", "Royal Purple"),
    CHARCOAL_MINIMAL("charcoal_minimal", "Charcoal Minimal"),
    SUNSET_GRADIENT("sunset_gradient", "Sunset Gradient"),
    OCEAN_TEAL("ocean_teal", "Ocean Teal"),
    CLASSIC_CREAM_SERIF("classic_cream_serif", "Classic Cream"),
    BOLD_BLACK_WHITE("bold_black_white", "Bold B&W"),
    ROSE_GOLD("rose_gold", "Rose Gold");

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
    val mobileCountryCode: String = "+91",
    val alternateMobile: String = "",
    val alternateMobileCountryCode: String = "+91",
    val email: String = "",
    val website: String = "",
    val officeAddress: String = "",
    val photoPath: String? = null,
    val selectedTemplate: String = BusinessCardTemplate.CLASSIC_NAVY.id,
) {
    val isEmpty: Boolean
        get() = fullName.isBlank()

    val template: BusinessCardTemplate
        get() = BusinessCardTemplate.fromId(selectedTemplate)

    val fullMobile: String
        get() = formatPhoneWithCountryCode(mobileCountryCode, mobile)

    val fullAlternateMobile: String
        get() = formatPhoneWithCountryCode(alternateMobileCountryCode, alternateMobile)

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
