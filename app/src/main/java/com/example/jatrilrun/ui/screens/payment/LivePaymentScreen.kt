package com.example.jatrilrun.ui.screens.payment

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Color as AndroidColor
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.HorizontalDivider
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.jatrilrun.R
import com.example.jatrilrun.data.remote.api.ApiService
import com.example.jatrilrun.data.remote.dto.RegistrationDto
import com.example.jatrilrun.data.remote.dto.SubmitPaymentRequest
import com.example.jatrilrun.data.remote.dto.TransactionDto
import com.example.jatrilrun.ui.screens.checkout.ErrorTint
import com.example.jatrilrun.ui.screens.checkout.EventStatusBadge
import com.example.jatrilrun.ui.screens.checkout.PaymentMethodItem
import com.example.jatrilrun.ui.screens.checkout.RegistrationStepper
import com.example.jatrilrun.ui.screens.checkout.StatusTone
import com.example.jatrilrun.ui.screens.checkout.SuccessTint
import com.example.jatrilrun.ui.screens.event.*
import com.example.jatrilrun.ui.theme.JatrilrunTheme
import com.google.zxing.BarcodeFormat
import com.google.zxing.EncodeHintType
import com.google.zxing.qrcode.QRCodeWriter
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaTypeOrNull
import okhttp3.MultipartBody
import okhttp3.RequestBody.Companion.toRequestBody
import javax.inject.Inject

private val WaitingTint = Color(0xFFF0E7CA)

sealed interface LivePaymentState {
    data object Loading : LivePaymentState
    data class Ready(val transaction: TransactionDto, val registration: RegistrationDto? = null) : LivePaymentState
    data class Error(val message: String) : LivePaymentState
}

@HiltViewModel
class LivePaymentViewModel @Inject constructor(
    private val api: ApiService,
    @param:ApplicationContext private val context: Context
) : ViewModel() {
    private val _state = MutableStateFlow<LivePaymentState>(LivePaymentState.Loading)
    val state = _state.asStateFlow()
    private val _uploading = MutableStateFlow(false)
    val uploading = _uploading.asStateFlow()
    private val _uploadError = MutableStateFlow<String?>(null)
    val uploadError = _uploadError.asStateFlow()
    private val _method = MutableStateFlow("TRANSFER_BANK")
    val method = _method.asStateFlow()
    private var registrationId: String = ""

    fun start(id: String) {
        if (registrationId != id) registrationId = id
        refresh()
    }

    fun setMethod(value: String) { _method.value = value }

    fun refresh() = viewModelScope.launch {
        _state.value = LivePaymentState.Loading
        _state.value = try {
            val regResponse = runCatching { api.registrations() }.getOrNull()
            val registration = regResponse?.takeIf { it.isSuccessful }?.body()?.data
                ?.firstOrNull { it.id == registrationId }

            val txResponse = api.transactions()
            val transactions = if (txResponse.isSuccessful) txResponse.body()?.data.orEmpty() else emptyList()

            val matchedFromList = transactions.firstOrNull { it.registrationId == registrationId }
                ?: registration?.transaction?.id?.let { txId -> transactions.firstOrNull { it.id == txId } }
                ?: registration?.let { reg ->
                    transactions.firstOrNull { tx ->
                        tx.eventName.equals(reg.event?.name, ignoreCase = true) &&
                            (reg.categoryName.isNullOrBlank() || tx.categoryName.equals(reg.categoryName, ignoreCase = true)) &&
                            (tx.transactionType == null || tx.transactionType.equals("REGISTRATION", ignoreCase = true))
                    }
                }

            val transaction = when {
                matchedFromList != null -> matchedFromList.copy(
                    registrationId = matchedFromList.registrationId ?: registrationId,
                    amount = matchedFromList.amount ?: registration?.transaction?.amount,
                    status = matchedFromList.status ?: registration?.transaction?.status,
                    expired = matchedFromList.expired ?: registration?.transaction?.expired
                )
                registration?.transaction != null -> TransactionDto(
                    id = registration.transaction.id,
                    registrationId = registrationId,
                    eventName = registration.event?.name,
                    categoryName = registration.categoryName ?: registration.category?.type?.name,
                    amount = registration.transaction.amount,
                    status = registration.transaction.status,
                    expired = registration.transaction.expired
                )
                !txResponse.isSuccessful -> error("Transaksi gagal dimuat (${txResponse.code()}).")
                else -> error("Transaksi pendaftaran belum ditemukan di server.")
            }
            LivePaymentState.Ready(transaction, registration)
        } catch (error: Exception) {
            LivePaymentState.Error(error.localizedMessage ?: "Transaksi gagal dimuat.")
        }
    }

    fun submitProof(uri: Uri) = viewModelScope.launch {
        val transaction = (_state.value as? LivePaymentState.Ready)?.transaction ?: return@launch
        _uploadError.value = null
        _uploading.value = true
        try {
            val bytes = withContext(Dispatchers.IO) {
                context.contentResolver.openInputStream(uri)?.use { it.readBytes() }
            } ?: error("Bukti pembayaran tidak dapat dibaca.")
            if (bytes.size > 10 * 1024 * 1024) error("Ukuran bukti maksimal 10 MB.")
            val mime = context.contentResolver.getType(uri) ?: "image/jpeg"
            if (mime !in setOf("image/jpeg", "image/png", "image/webp", "image/gif")) {
                error("Format bukti harus JPG, PNG, WEBP, atau GIF.")
            }
            val extension = when (mime) {
                "image/png" -> "png"
                "image/webp" -> "webp"
                "image/gif" -> "gif"
                else -> "jpg"
            }
            val part = MultipartBody.Part.createFormData(
                "file", "bukti-pembayaran.$extension", bytes.toRequestBody(mime.toMediaTypeOrNull())
            )
            val uploaded = api.uploadProof(part, "photo".toRequestBody())
            if (!uploaded.isSuccessful) error("Bukti gagal diunggah (${uploaded.code()}).")
            val path = uploaded.body()?.data?.relativePath ?: error("Lokasi bukti tidak dikirim server.")
            val submitted = api.submitPayment(transaction.id, SubmitPaymentRequest(_method.value, path))
            if (!submitted.isSuccessful) error("Bukti ditolak server (${submitted.code()}). ${submitted.errorBody()?.string().orEmpty().take(240)}")
            refresh()
        } catch (error: Exception) {
            _uploadError.value = error.localizedMessage ?: "Bukti gagal dikirim."
        } finally {
            _uploading.value = false
        }
    }
}

@Composable
fun LivePaymentScreen(
    registrationId: String,
    onBack: () -> Unit,
    onHome: () -> Unit,
    viewModel: LivePaymentViewModel = hiltViewModel()
) {
    val state by viewModel.state.collectAsState()
    val uploading by viewModel.uploading.collectAsState()
    val uploadError by viewModel.uploadError.collectAsState()
    val method by viewModel.method.collectAsState()
    val picker = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri ->
        if (uri != null) viewModel.submitProof(uri)
    }
    LaunchedEffect(registrationId) { viewModel.start(registrationId) }

    val readyState = state as? LivePaymentState.Ready
    val readyTransaction = readyState?.transaction
    val readyRegistration = readyState?.registration
    val isWaitingConfirmation = readyTransaction != null && (
        readyTransaction.proofPath != null ||
            readyTransaction.registrationStatus.equals("WAITING_CONFIRMATION", ignoreCase = true) ||
            readyRegistration?.status.equals("WAITING_CONFIRMATION", ignoreCase = true)
        )
    val needsProof = readyTransaction != null &&
        readyTransaction.status !in setOf("APPROVED", "REJECTED", "EXPIRED") &&
        !isWaitingConfirmation

    val screenTitle = when {
        readyTransaction?.status == "APPROVED" -> "Pembayaran berhasil"
        readyTransaction?.status in setOf("REJECTED", "EXPIRED") -> "Pembayaran gagal"
        isWaitingConfirmation -> "Status pembayaran"
        else -> "Pembayaran"
    }

    EventScreen(screenTitle, onBack, bottomBar = {
        when {
            needsProof -> EventFooter(
                label = if (uploading) "Mengirim bukti pembayaran..." else "Pilih & kirim bukti pembayaran",
                onClick = { picker.launch("image/*") },
                enabled = !uploading
            )
            readyTransaction != null -> EventFooter("Kembali ke Beranda", onHome)
        }
    }) {
        if (needsProof) {
            RegistrationStepper(step = 3, label = "3 dari 4 · Pembayaran")
            EventTitle("Bayar dengan\ncara pilihanmu.")
        }

        when (val current = state) {
            LivePaymentState.Loading -> EventCaption("Memeriksa transaksi di server...")
            is LivePaymentState.Error -> {
                EventNotice("Transaksi belum dapat ditampilkan", current.message, warning = true)
                EventAction("Coba lagi", { viewModel.refresh() }, secondary = true)
            }
            is LivePaymentState.Ready -> {
                val transaction = current.transaction
                val registration = current.registration
                val amountInt = transaction.amount?.toInt() ?: 0

                if (needsProof) {
                    PaymentMethodItem(
                        title = "Transfer Bank",
                        note = "Transfer rekening tujuan · Verifikasi admin",
                        selected = method == "TRANSFER_BANK",
                        onClick = { viewModel.setMethod("TRANSFER_BANK") }
                    )
                    PaymentMethodItem(
                        title = "QRIS",
                        note = "Bank & dompet digital",
                        selected = method == "QRIS",
                        onClick = { viewModel.setMethod("QRIS") }
                    )

                    if (method == "TRANSFER_BANK") {
                        EventPanel("Rekening tujuan transfer") {
                            InfoRow(R.drawable.wallet, "Bank tujuan", "Bank Mandiri · a.n. PT Jatrilrun Indonesia")
                            HorizontalDivider(color = JatrilrunTheme.colors.border)
                            InfoRow(R.drawable.info, "Nomor rekening", "1370 0094 8271 5")
                            EventCaption("Transfer sesuai total pembayaran, lalu pilih gambar bukti transfer di tombol bawah untuk langsung mengirim.")
                        }
                    } else {
                        val qrisPayload = "00020101021226680016ID.CO.JATRILRUN.WWW01189360000800000000010215JTR-${transaction.id.take(8)}520479995303360540${amountInt}5802ID5911Jatrilrun6007Jakarta6304ABCD"
                        val qrBitmap by produceState<ImageBitmap?>(initialValue = null, key1 = qrisPayload) {
                            value = withContext(Dispatchers.Default) { generatePaymentQrBitmap(qrisPayload, 512) }
                        }
                        EventPanel("Scan QRIS") {
                            Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                                if (qrBitmap != null) {
                                    Image(
                                        bitmap = qrBitmap!!,
                                        contentDescription = "Kode QRIS Pembayaran",
                                        modifier = Modifier.size(180.dp).background(JatrilrunTheme.colors.backgroundPrimary),
                                        contentScale = ContentScale.Fit
                                    )
                                } else {
                                    Image(
                                        painterResource(R.drawable.qr_demo_registration),
                                        contentDescription = "Kode QRIS Pembayaran",
                                        modifier = Modifier.size(180.dp).background(JatrilrunTheme.colors.backgroundPrimary)
                                    )
                                }
                            }
                            EventCaption("Scan QRIS menggunakan aplikasi bank atau e-wallet, lalu pilih gambar bukti bayar di tombol bawah untuk langsung mengirim.")
                        }
                    }

                    EventPanel {
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            EventBody("Pendaftaran ${transaction.categoryName ?: registration?.categoryName ?: "Event"}")
                            EventText(rupiah(amountInt), JatrilrunTheme.typography.label)
                        }
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            EventBody("Status")
                            EventText(transaction.status ?: "PENDING", JatrilrunTheme.typography.label)
                        }
                        transaction.expired?.let {
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                EventBody("Batas waktu")
                                EventCaption(it.take(16).replace('T', ' '))
                            }
                        }
                        HorizontalDivider(color = JatrilrunTheme.colors.border)
                        Row(
                            Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            EventText("Total pembayaran", JatrilrunTheme.typography.label)
                            EventText(
                                rupiah(amountInt),
                                JatrilrunTheme.typography.subheading,
                                JatrilrunTheme.colors.textBrand
                            )
                        }
                    }

                    uploadError?.let {
                        EventNotice("Gagal mengirim bukti", it, warning = true)
                    }

                    EventNotice(
                        "Status pembayaran terlihat di aplikasi",
                        "Selesaikan pembayaran dan unggah bukti agar pendaftaran dapat diverifikasi."
                    )
                } else {
                    val colors = JatrilrunTheme.colors
                    val isApproved = transaction.status == "APPROVED"
                    val isFailed = transaction.status in setOf("REJECTED", "EXPIRED")

                    val cardColor = when {
                        isApproved -> SuccessTint
                        isFailed -> ErrorTint
                        else -> WaitingTint
                    }
                    val statusTone = when {
                        isApproved -> StatusTone.Success
                        isFailed -> StatusTone.Error
                        else -> StatusTone.Warning
                    }
                    val badgeLabel = when {
                        isApproved -> "Pembayaran lunas"
                        isFailed -> "Pembayaran ditolak"
                        else -> "Menunggu verifikasi"
                    }
                    val iconRes = when {
                        isApproved -> R.drawable.check
                        isFailed -> R.drawable.close
                        else -> R.drawable.clock
                    }
                    val iconTint = when {
                        isApproved -> colors.statusSuccess
                        isFailed -> colors.statusError
                        else -> colors.statusWarning
                    }
                    val headline = when {
                        isApproved -> "Pembayaran diterima."
                        isFailed -> "Pembayaran belum\nberhasil."
                        else -> "Bukti pembayaran dikirim."
                    }
                    val description = when {
                        isApproved -> "Slot ${transaction.categoryName ?: registration?.categoryName ?: "event"} terkonfirmasi dan race pass otomatis tersimpan."
                        isFailed -> "Transaksi tidak disetujui atau kedaluwarsa. Periksa status di website atau hubungi penyelenggara."
                        else -> "Pembayaran sedang menunggu konfirmasi admin. Race pass akan aktif setelah disetujui."
                    }

                    EventCard(color = cardColor) {
                        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                            EventIcon(iconRes, 64, iconTint)
                            EventStatusBadge(badgeLabel, statusTone)
                            EventTitle(headline)
                            EventText(description, color = iconTint)
                        }
                    }

                    val eventTitle = transaction.eventName ?: registration?.event?.name ?: "Event Jatrilrun"
                    val categoryLabel = transaction.categoryName
                        ?: registration?.categoryName
                        ?: registration?.category?.type?.name
                        ?: ""
                    val locationLabel = registration?.event?.startLocation.orEmpty()
                    val runnerName = transaction.runnerName.orEmpty()
                    val bibNumber = registration?.bibNumber.orEmpty()

                    EventPanel {
                        EventText(eventTitle, JatrilrunTheme.typography.subheading)
                        val metaLine = listOf(categoryLabel, locationLabel)
                            .filter { it.isNotBlank() }
                            .joinToString(" · ")
                        if (metaLine.isNotBlank()) EventBody(metaLine)
                        val runnerLine = listOfNotNull(
                            runnerName.takeIf { it.isNotBlank() },
                            bibNumber.takeIf { it.isNotBlank() }?.let { "BIB $it" }
                        ).joinToString(" · ")
                        if (runnerLine.isNotBlank()) EventText(runnerLine, JatrilrunTheme.typography.label)
                        EventText(
                            "Total pembayaran ${rupiah(amountInt)}",
                            JatrilrunTheme.typography.subheading,
                            colors.textBrand
                        )
                        EventStatusBadge(badgeLabel, statusTone)
                    }

                    EventPanel("Detail transaksi") {
                        HorizontalDivider(color = colors.border)
                        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                            EventIcon(R.drawable.wallet, tint = colors.textBrand)
                            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                EventCaption("Referensi transaksi")
                                EventText(transaction.id)
                            }
                        }
                        val methodLabel = when (transaction.method) {
                            "QRIS" -> "QRIS"
                            "TRANSFER_BANK" -> "Transfer Bank"
                            else -> transaction.method.orEmpty()
                        }
                        val detailCaption = listOfNotNull(
                            methodLabel.takeIf { it.isNotBlank() },
                            transaction.status?.let { "Status: $it" }
                        ).joinToString(" · ")
                        if (detailCaption.isNotBlank()) EventCaption(detailCaption)
                    }

                    EventAction("Cek status pembayaran", { viewModel.refresh() }, secondary = true)
                }
            }
        }
    }
}

private fun generatePaymentQrBitmap(content: String, sizePx: Int): ImageBitmap? = runCatching {
    val hints = mapOf(EncodeHintType.MARGIN to 1)
    val matrix = QRCodeWriter().encode(content, BarcodeFormat.QR_CODE, sizePx, sizePx, hints)
    val pixels = IntArray(sizePx * sizePx)
    for (y in 0 until sizePx) {
        val offset = y * sizePx
        for (x in 0 until sizePx) {
            pixels[offset + x] = if (matrix.get(x, y)) AndroidColor.BLACK else AndroidColor.WHITE
        }
    }
    Bitmap.createBitmap(sizePx, sizePx, Bitmap.Config.ARGB_8888).apply {
        setPixels(pixels, 0, sizePx, 0, 0, sizePx, sizePx)
    }.asImageBitmap()
}.getOrNull()
