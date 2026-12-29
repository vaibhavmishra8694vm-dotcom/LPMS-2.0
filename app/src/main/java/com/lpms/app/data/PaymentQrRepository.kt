package com.lpms.app.data

import android.content.Context
import android.graphics.Bitmap
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.lpms.app.util.QrCodeGenerator
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream

private val Context.paymentQrDataStore: DataStore<Preferences> by preferencesDataStore(
    name = "lpms_payment_qr",
)

enum class CardQrMode(
    val key: String,
    val label: String,
) {
    CONTACT("contact", "Contact QR"),
    PAYMENT("payment", "Payment QR"),
    BOTH("both", "Both"),
    ;

    companion object {
        fun fromKey(key: String?): CardQrMode =
            entries.firstOrNull { it.key == key } ?: CONTACT
    }
}

data class PaymentQrConfig(
    val hasQrImage: Boolean = false,
    val qrImagePath: String? = null,
    val upiId: String = "",
    val payeeName: String = "",
    val showUpiIdOnCard: Boolean = true,
    val cardQrMode: CardQrMode = CardQrMode.CONTACT,
    val imageVersion: Long = 0L,
) {
    val isConfigured: Boolean
        get() = hasQrImage && !qrImagePath.isNullOrBlank()
}

/**
 * Stores the Payment QR PNG inside private app storage (filesDir/payment_qr.png)
 * and persists UPI metadata + business card QR display settings in DataStore.
 * No Room schema changes are required.
 */
class PaymentQrRepository(
    context: Context,
) {
    private val appContext = context.applicationContext
    private val dataStore = appContext.paymentQrDataStore

    private object Keys {
        val UPI_ID = stringPreferencesKey("payment_upi_id")
        val PAYEE_NAME = stringPreferencesKey("payment_payee_name")
        val SHOW_UPI_ID_ON_CARD = booleanPreferencesKey("payment_show_upi_id_on_card")
        val CARD_QR_MODE = stringPreferencesKey("payment_card_qr_mode")
        val IMAGE_VERSION = longPreferencesKey("payment_qr_image_version")
    }

    val qrFile: File
        get() = File(appContext.filesDir, PAYMENT_QR_FILENAME)

    val paymentQrFlow: Flow<PaymentQrConfig> = dataStore.data.map { prefs ->
        val file = qrFile
        val exists = file.exists() && file.length() > 0L
        PaymentQrConfig(
            hasQrImage = exists,
            qrImagePath = if (exists) file.absolutePath else null,
            upiId = prefs[Keys.UPI_ID].orEmpty(),
            payeeName = prefs[Keys.PAYEE_NAME].orEmpty(),
            showUpiIdOnCard = prefs[Keys.SHOW_UPI_ID_ON_CARD] ?: true,
            cardQrMode = if (exists) {
                CardQrMode.fromKey(prefs[Keys.CARD_QR_MODE])
            } else {
                CardQrMode.CONTACT
            },
            imageVersion = prefs[Keys.IMAGE_VERSION] ?: (if (exists) file.lastModified() else 0L),
        )
    }

    /**
     * Writes an already-cropped square QR bitmap to filesDir/payment_qr.png (lossless PNG).
     * Returns the absolute file path on success, or null on failure.
     */
    fun saveQrBitmapSync(bitmap: Bitmap): String? {
        return runCatching {
            val scaled = scaleToMaxSquare(bitmap, maxDim = 1024)
            val target = qrFile
            val tmpFile = File(appContext.filesDir, "${PAYMENT_QR_FILENAME}.tmp")
            FileOutputStream(tmpFile).use { out ->
                scaled.compress(Bitmap.CompressFormat.PNG, 100, out)
            }
            if (scaled != bitmap) scaled.recycle()
            if (!tmpFile.renameTo(target)) {
                tmpFile.copyTo(target, overwrite = true)
                tmpFile.delete()
            }
            target.absolutePath
        }.getOrNull()
    }

    suspend fun clearAll() = withContext(Dispatchers.IO) {
        runCatching { if (qrFile.exists()) qrFile.delete() }
        dataStore.edit { it.clear() }
    }

    suspend fun onUploadedQrSaved(defaultPayeeName: String = "") {
        val now = System.currentTimeMillis()
        dataStore.edit { prefs ->
            prefs[Keys.IMAGE_VERSION] = now
            if (prefs[Keys.PAYEE_NAME].isNullOrBlank() && defaultPayeeName.isNotBlank()) {
                prefs[Keys.PAYEE_NAME] = defaultPayeeName.trim()
            }
        }
    }

    suspend fun generateFromUpiId(
        upiId: String,
        payeeName: String,
    ): Boolean = withContext(Dispatchers.IO) {
        val cleanUpi = upiId.trim()
        val cleanName = payeeName.trim()
        if (!QrCodeGenerator.isValidUpiId(cleanUpi)) return@withContext false

        val uri = QrCodeGenerator.buildUpiUri(cleanUpi, cleanName)
        val matrix = QrCodeGenerator.encode(uri)
        val bitmap = QrCodeGenerator.renderToBitmap(matrix, sizePx = 1024, quietZoneModules = 4)
        val savedPath = saveQrBitmapSync(bitmap)
        bitmap.recycle()
        if (savedPath == null) return@withContext false

        val now = System.currentTimeMillis()
        dataStore.edit { prefs ->
            prefs[Keys.UPI_ID] = cleanUpi
            prefs[Keys.PAYEE_NAME] = cleanName
            prefs[Keys.IMAGE_VERSION] = now
        }
        true
    }

    suspend fun updateUpiMetadata(
        upiId: String,
        payeeName: String,
    ) {
        dataStore.edit { prefs ->
            prefs[Keys.UPI_ID] = upiId.trim()
            prefs[Keys.PAYEE_NAME] = payeeName.trim()
        }
    }

    suspend fun setShowUpiIdOnCard(show: Boolean) {
        dataStore.edit { prefs ->
            prefs[Keys.SHOW_UPI_ID_ON_CARD] = show
        }
    }

    suspend fun setCardQrMode(mode: CardQrMode) {
        dataStore.edit { prefs ->
            prefs[Keys.CARD_QR_MODE] = mode.key
        }
    }

    suspend fun removePaymentQr() {
        withContext(Dispatchers.IO) {
            val file = qrFile
            if (file.exists()) {
                file.delete()
            }
        }
        dataStore.edit { prefs ->
            prefs.remove(Keys.UPI_ID)
            prefs.remove(Keys.PAYEE_NAME)
            prefs[Keys.SHOW_UPI_ID_ON_CARD] = true
            prefs[Keys.CARD_QR_MODE] = CardQrMode.CONTACT.key
            prefs[Keys.IMAGE_VERSION] = System.currentTimeMillis()
        }
    }

    private fun scaleToMaxSquare(bitmap: Bitmap, maxDim: Int): Bitmap {
        val w = bitmap.width
        val h = bitmap.height
        if (w <= maxDim && h <= maxDim) return bitmap
        val ratio = maxDim.toFloat() / maxOf(w, h).toFloat()
        val targetW = (w * ratio).toInt().coerceAtLeast(1)
        val targetH = (h * ratio).toInt().coerceAtLeast(1)
        return Bitmap.createScaledBitmap(bitmap, targetW, targetH, true)
    }

    companion object {
        const val PAYMENT_QR_FILENAME = "payment_qr.png"

        @Volatile
        private var instance: PaymentQrRepository? = null

        fun getInstance(context: Context): PaymentQrRepository {
            return instance ?: synchronized(this) {
                instance ?: PaymentQrRepository(context.applicationContext).also {
                    instance = it
                }
            }
        }
    }
}
