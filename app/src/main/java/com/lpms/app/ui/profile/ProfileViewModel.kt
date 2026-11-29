package com.lpms.app.ui.profile

import android.content.Context
import android.graphics.Bitmap
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.lpms.app.data.AdvocateProfileEntity
import com.lpms.app.data.BusinessCardTemplate
import com.lpms.app.data.CardQrMode
import com.lpms.app.data.LpmsRepository
import com.lpms.app.data.PaymentQrConfig
import com.lpms.app.data.PaymentQrRepository
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class ProfileViewModel(
    private val repository: LpmsRepository,
    private val paymentQrRepository: PaymentQrRepository,
) : ViewModel() {

    val profile: StateFlow<AdvocateProfileEntity?> = repository.observeProfile()
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000),
            initialValue = null,
        )

    val paymentQr: StateFlow<PaymentQrConfig> = paymentQrRepository.paymentQrFlow
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000),
            initialValue = PaymentQrConfig(),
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

    fun saveUploadedQrBitmapSync(bitmap: Bitmap): String? {
        return paymentQrRepository.saveQrBitmapSync(bitmap)
    }

    fun onUploadedQrSaved(defaultPayeeName: String = "") {
        viewModelScope.launch {
            paymentQrRepository.onUploadedQrSaved(defaultPayeeName)
        }
    }

    fun generatePaymentQrFromUpi(
        upiId: String,
        payeeName: String,
        onResult: (Boolean) -> Unit = {},
    ) {
        viewModelScope.launch {
            val ok = paymentQrRepository.generateFromUpiId(upiId = upiId, payeeName = payeeName)
            onResult(ok)
        }
    }

    fun updatePaymentUpiDetails(
        upiId: String,
        payeeName: String,
    ) {
        viewModelScope.launch {
            paymentQrRepository.updateUpiMetadata(upiId = upiId, payeeName = payeeName)
        }
    }

    fun setShowUpiIdOnCard(show: Boolean) {
        viewModelScope.launch {
            paymentQrRepository.setShowUpiIdOnCard(show)
        }
    }

    fun setCardQrMode(mode: CardQrMode) {
        viewModelScope.launch {
            paymentQrRepository.setCardQrMode(mode)
        }
    }

    fun removePaymentQr() {
        viewModelScope.launch {
            paymentQrRepository.removePaymentQr()
        }
    }

    companion object {
        fun factory(context: Context): ViewModelProvider.Factory {
            val appContext = context.applicationContext
            return object : ViewModelProvider.Factory {
                @Suppress("UNCHECKED_CAST")
                override fun <T : ViewModel> create(modelClass: Class<T>): T {
                    return ProfileViewModel(
                        repository = LpmsRepository.getInstance(appContext),
                        paymentQrRepository = PaymentQrRepository.getInstance(appContext),
                    ) as T
                }
            }
        }
    }
}
