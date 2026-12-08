package com.example.jatrilrun.ui.screens.tickets

import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.jatrilrun.data.remote.api.ApiService
import com.example.jatrilrun.data.remote.dto.RegistrationDto
import com.example.jatrilrun.data.remote.dto.TicketDto
import com.example.jatrilrun.ui.screens.event.*
import com.example.jatrilrun.ui.screens.racepass.RacePass
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Locale
import javax.inject.Inject

sealed interface ServerTicketsState {
    data object Loading : ServerTicketsState
    data object SignedOut : ServerTicketsState
    data class Ready(val registrations: List<RegistrationDto>) : ServerTicketsState
    data class Error(val message: String) : ServerTicketsState
}

@HiltViewModel
class ServerTicketsViewModel @Inject constructor(private val api: ApiService) : ViewModel() {
    private val _state = MutableStateFlow<ServerTicketsState>(ServerTicketsState.Loading)
    val state = _state.asStateFlow()
    private val _ticket = MutableStateFlow<TicketDto?>(null)
    val ticket = _ticket.asStateFlow()
    private val _ticketError = MutableStateFlow<String?>(null)
    val ticketError = _ticketError.asStateFlow()
    private val _loadingRegistrationId = MutableStateFlow<String?>(null)
    val loadingRegistrationId = _loadingRegistrationId.asStateFlow()

    init { reload() }

    fun reload() = viewModelScope.launch {
        _state.value = ServerTicketsState.Loading
        _state.value = try {
            val response = api.registrations()
            when {
                response.code() == 401 -> ServerTicketsState.SignedOut
                response.isSuccessful -> ServerTicketsState.Ready(response.body()?.data.orEmpty())
                else -> ServerTicketsState.Error("Server mengembalikan status ${response.code()}.")
            }
        } catch (error: Exception) {
            ServerTicketsState.Error(error.localizedMessage ?: "Tiket server gagal dimuat.")
        }
    }

    fun openTicket(registration: RegistrationDto, onLoaded: (RacePass) -> Unit = {}) = viewModelScope.launch {
        _ticketError.value = null
        _loadingRegistrationId.value = registration.id
        try {
            val response = api.ticket(registration.id)
            val data = response.body()?.data
            if (response.isSuccessful && data != null) {
                _ticket.value = data
                onLoaded(data.toRacePass(registration))
            } else {
                _ticketError.value = "Tiket belum tersedia (${response.code()})."
            }
        } catch (error: Exception) {
            _ticketError.value = error.localizedMessage ?: "Tiket gagal dimuat."
        } finally {
            _loadingRegistrationId.value = null
        }
    }
}

private fun TicketDto.toRacePass(registration: RegistrationDto): RacePass {
    val startDateRaw = registration.event?.startDate
    val parsedDate = startDateRaw?.let { raw ->
        runCatching { SimpleDateFormat("yyyy-MM-dd", Locale.ROOT).parse(raw.take(10)) }.getOrNull()
    }
    val locale = Locale.forLanguageTag("id-ID")
    val formattedDate = parsedDate?.let { SimpleDateFormat("d MMM yyyy", locale).format(it) }.orEmpty()
    val startTime = startDateRaw
        ?.takeIf { it.length >= 16 && it[10] == 'T' }
        ?.substring(11, 16)
        ?.replace(':', '.')
        ?.let { "$it WIB" }
        .orEmpty()
    val location = registration.event?.startLocation.orEmpty()

    return RacePass(
        eventTitle = eventName ?: registration.event?.name ?: "Race Pass",
        category = categoryName ?: registration.category?.type?.name.orEmpty(),
        date = formattedDate,
        startTime = startTime,
        participantName = runnerName ?: "Peserta",
        bibNumber = bibNumber ?: registration.bibNumber ?: "-",
        jersey = "",
        code = token ?: registrationId,
        raceKitSchedule = if (location.isNotBlank()) "Lokasi · $location" else "",
        raceKitVenue = "Tunjukkan QR ini saat pengambilan race kit & check-in.",
        location = location
    )
}

@Composable
internal fun ServerTicketsPanel(
    viewModel: ServerTicketsViewModel = hiltViewModel(),
    onOpenRacePass: (RacePass) -> Unit = {},
    onOpenPayment: (String) -> Unit = {}
) {
    val state by viewModel.state.collectAsState()
    val ticketError by viewModel.ticketError.collectAsState()
    val loadingId by viewModel.loadingRegistrationId.collectAsState()
    EventPanel("Pendaftaran di server") {
        when (val current = state) {
            ServerTicketsState.Loading -> EventCaption("Memuat pendaftaran dari server...")
            ServerTicketsState.SignedOut -> EventBody("Masuk dengan akun terverifikasi untuk melihat pendaftaran asli.")
            is ServerTicketsState.Error -> EventNotice("Gagal memuat pendaftaran", current.message, warning = true)
            is ServerTicketsState.Ready -> {
                if (current.registrations.isEmpty()) EventBody("Belum ada pendaftaran pada akun ini.")
                current.registrations.forEach { registration ->
                    val isLoading = loadingId == registration.id
                    val openPaymentScreen = !registration.status.equals("VERIFIED", ignoreCase = true)
                    EventAction(
                        if (isLoading) "Membuka race pass..."
                        else "${registration.event?.name ?: "Event"} · ${registration.status ?: "PENDING"}",
                        {
                            if (openPaymentScreen) onOpenPayment(registration.id)
                            else viewModel.openTicket(registration, onOpenRacePass)
                        },
                        enabled = !isLoading,
                        secondary = true
                    )
                }
            }
        }
        ticketError?.let { EventNotice("Tiket belum tersedia", it, warning = true) }
        EventAction("Muat ulang dari server", { viewModel.reload() }, secondary = true)
    }
}
