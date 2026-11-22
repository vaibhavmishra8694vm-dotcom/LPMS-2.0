package com.lpms.app.ui.profile

import android.content.Context
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.lpms.app.data.AdvocateProfileEntity
import com.lpms.app.data.BusinessCardTemplate
import com.lpms.app.data.LpmsRepository
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class ProfileViewModel(
    private val repository: LpmsRepository,
) : ViewModel() {

    val profile: StateFlow<AdvocateProfileEntity?> = repository.observeProfile()
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000),
            initialValue = null,
        )

    fun saveProfile(
        fullName: String,
        designation: String,
        barCouncilNo: String,
        mobile: String,
        mobileCountryCode: String = "+91",
        alternateMobile: String = "",
        alternateMobileCountryCode: String = "+91",
        email: String,
        website: String = "",
        officeAddress: String,
        photoPath: String?,
    ) {
        viewModelScope.launch {
            repository.saveProfile(
                fullName = fullName,
                designation = designation,
                barCouncilNo = barCouncilNo,
                mobile = mobile,
                mobileCountryCode = mobileCountryCode,
                alternateMobile = alternateMobile,
                alternateMobileCountryCode = alternateMobileCountryCode,
                email = email,
                website = website,
                officeAddress = officeAddress,
                photoPath = photoPath,
            )
        }
    }

    fun selectTemplate(template: BusinessCardTemplate) {
        viewModelScope.launch {
            repository.updateSelectedTemplate(template.id)
        }
    }

    companion object {
        fun factory(context: Context): ViewModelProvider.Factory {
            val appContext = context.applicationContext
            return object : ViewModelProvider.Factory {
                @Suppress("UNCHECKED_CAST")
                override fun <T : ViewModel> create(modelClass: Class<T>): T {
                    return ProfileViewModel(LpmsRepository.getInstance(appContext)) as T
                }
            }
        }
    }
}
