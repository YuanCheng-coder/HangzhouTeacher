package com.hzedu.recruit.ui

import android.app.Application
import android.util.Log
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.hzedu.recruit.data.Commute
import com.hzedu.recruit.data.CommuteLocator
import com.hzedu.recruit.data.NoticeRepository
import com.hzedu.recruit.data.SettingsStore
import com.hzedu.recruit.model.Employment
import com.hzedu.recruit.model.Notice
import com.hzedu.recruit.remind.ReminderScheduler
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withContext
import java.util.concurrent.ExecutorService
import java.util.concurrent.Executors
import java.util.concurrent.RejectedExecutionException
import java.util.concurrent.atomic.AtomicInteger

data class UiState(
    val loading: Boolean = true,
    val refreshing: Boolean = false,
    val notices: List<Notice> = emptyList(),
    val errors: List<String> = emptyList(),
    val syncedAt: Long? = null,
    val employment: Employment? = null,
    val district: String? = null,
    val query: String = "",
    val thisYearOnly: Boolean = true,
    val signingOnly: Boolean = false,
    val closingSoonOnly: Boolean = false,
    val reminderHour: Int = 8,
    val reminderMinute: Int = 0,
    val reminderEnabled: Boolean = true,
    val homeAddress: String = "",
    val locating: Boolean = false,
    val addressError: String? = null,
    val commutes: Map<String, Commute> = emptyMap(),
    val favoriteUrls: List<String> = emptyList(),
    val sortByDistance: Boolean = false,
    val followedSubjects: Set<String> = emptySet(),
    val followedDistricts: Set<String> = emptySet(),
)

class RecruitViewModel(app: Application) : AndroidViewModel(app) {
    private val repository = NoticeRepository(app)
    private val settings = SettingsStore(app)
    private val locator = CommuteLocator(app)
    private val summaryGeneration = AtomicInteger(0)
    private val summaryExecutor: ExecutorService = Executors.newSingleThreadExecutor { task ->
        Thread(task, "hz-summary").apply { isDaemon = true }
    }
    private var refreshJob: Job? = null

    private val _state = MutableStateFlow(
        UiState(
            reminderHour = settings.hour,
            reminderMinute = settings.minute,
            reminderEnabled = settings.reminderEnabled,
            homeAddress = settings.homeAddress,
            favoriteUrls = settings.favoriteUrls,
            followedSubjects = settings.subjects,
            followedDistricts = settings.districts,
        ),
    )
    val state: StateFlow<UiState> = _state.asStateFlow()

    init {
        viewModelScope.launch {
            val cached = repository.load()
            val syncedAt = settings.lastSyncAt.takeIf { it > 0L }
            _state.update { it.copy(loading = cached.isEmpty(), notices = cached, syncedAt = syncedAt) }
            remeasure(cached)
            refresh()
            launch(Dispatchers.IO) { ReminderScheduler.ensure(app) }
        }
    }

    fun refresh() {
        stopSummaries()
        refreshJob?.cancel()
        refreshJob = viewModelScope.launch {
            _state.update { it.copy(refreshing = true, loading = it.notices.isEmpty()) }
            try {
                val report = repository.sync()
                _state.update {
                    it.copy(
                        loading = false,
                        refreshing = false,
                        notices = report.notices,
                        errors = report.errors,
                        syncedAt = report.syncedAt,
                    )
                }
                remeasure(report.notices)
            } catch (error: CancellationException) {
                throw error
            } catch (error: Exception) {
                Log.e("HzRecruit", "sync", error)
                _state.update { it.copy(loading = false, refreshing = false) }
            }
            if (isActive && !summaryExecutor.isShutdown) startSummaries()
        }
    }

    override fun onCleared() {
        summaryGeneration.incrementAndGet()
        summaryExecutor.shutdownNow()
        super.onCleared()
    }

    private fun stopSummaries() {
        summaryGeneration.incrementAndGet()
    }

    private fun startSummaries() {
        val generation = summaryGeneration.incrementAndGet()
        try {
            summaryExecutor.execute {
                if (generation != summaryGeneration.get()) return@execute
                try {
                    val llmError = runBlocking {
                        repository.summarizePending(
                            active = {
                                generation == summaryGeneration.get() &&
                                    !Thread.currentThread().isInterrupted
                            },
                        ) { notice ->
                            _state.update { state ->
                                state.copy(
                                    notices = state.notices.map { current ->
                                        if (current.url == notice.url) notice else current
                                    },
                                )
                            }
                        }
                    }
                    if (generation != summaryGeneration.get() || llmError.isNullOrBlank()) return@execute
                    _state.update { state ->
                        if (llmError in state.errors) state else state.copy(errors = state.errors + llmError)
                    }
                } catch (error: InterruptedException) {
                    Thread.currentThread().interrupt()
                } catch (error: Exception) {
                    Log.e("HzRecruit", "summary", error)
                }
            }
        } catch (_: RejectedExecutionException) {
            // ViewModel.onCleared already shut the thread down.
        }
    }

    fun setEmployment(value: Employment?) {
        _state.update {
            it.copy(
                employment = if (it.employment == value) null else value,
                signingOnly = false,
                closingSoonOnly = false,
            )
        }
    }

    fun focusEmployment(value: Employment) {
        _state.update { it.copy(employment = value, signingOnly = false, closingSoonOnly = false) }
    }

    fun focusSigning() {
        _state.update { it.copy(signingOnly = true, employment = null, closingSoonOnly = false) }
    }

    fun showAll() {
        _state.update { it.copy(employment = null, signingOnly = false, closingSoonOnly = false) }
    }

    fun setDistrict(value: String?) {
        _state.update { it.copy(district = if (it.district == value) null else value) }
    }

    fun setQuery(value: String) {
        _state.update { it.copy(query = value) }
    }

    fun toggleYear() {
        _state.update { it.copy(thisYearOnly = !it.thisYearOnly) }
    }

    fun toggleSigning() {
        _state.update {
            it.copy(
                signingOnly = !it.signingOnly,
                employment = if (!it.signingOnly) null else it.employment,
                closingSoonOnly = false,
            )
        }
    }

    fun toggleClosingSoon() {
        _state.update {
            val enable = !it.closingSoonOnly
            it.copy(
                closingSoonOnly = enable,
                signingOnly = false,
                employment = if (enable) null else it.employment,
            )
        }
    }

    fun setFollowedSubjects(value: Set<String>) {
        settings.subjects = value
        _state.update { it.copy(followedSubjects = value) }
    }

    fun setFollowedDistricts(value: Set<String>) {
        settings.districts = value
        _state.update { it.copy(followedDistricts = value) }
    }

    fun toggleFavorite(url: String) {
        val current = _state.value.favoriteUrls
        val next = if (url in current) current.filterNot { it == url } else listOf(url) + current
        settings.favoriteUrls = next
        _state.update { it.copy(favoriteUrls = next) }
    }

    fun toggleDistanceSort() {
        _state.update { state ->
            if (state.homeAddress.isBlank()) state.copy(sortByDistance = false)
            else state.copy(sortByDistance = !state.sortByDistance)
        }
    }

    fun setReminderTime(hour: Int, minute: Int) {
        settings.hour = hour
        settings.minute = minute
        settings.reminderEnabled = true
        _state.update {
            it.copy(reminderHour = hour, reminderMinute = minute, reminderEnabled = true)
        }
        val app = getApplication<Application>()
        viewModelScope.launch(Dispatchers.IO) { ReminderScheduler.reschedule(app) }
    }

    fun setReminderEnabled(enabled: Boolean) {
        settings.reminderEnabled = enabled
        _state.update { it.copy(reminderEnabled = enabled) }
        val app = getApplication<Application>()
        viewModelScope.launch(Dispatchers.IO) { ReminderScheduler.reschedule(app) }
    }

    fun saveHomeAddress(raw: String) {
        val text = raw.trim()
        viewModelScope.launch {
            if (text.isEmpty()) {
                settings.clearHome()
                _state.update {
                    it.copy(
                        homeAddress = "",
                        commutes = emptyMap(),
                        locating = false,
                        addressError = null,
                        sortByDistance = false,
                    )
                }
                return@launch
            }
            _state.update { it.copy(locating = true, addressError = null) }
            val geo = withContext(Dispatchers.IO) { locator.locateAddress(text) }
            if (geo == null) {
                _state.update {
                    it.copy(locating = false, addressError = "没有定位到这个地址，加上区和路名会更准确")
                }
                return@launch
            }
            settings.saveHome(text, geo)
            val commutes = withContext(Dispatchers.IO) { locator.measure(geo, _state.value.notices) }
            _state.update {
                it.copy(homeAddress = text, commutes = commutes, locating = false, addressError = null)
            }
        }
    }

    fun useCurrentAddress() {
        if (_state.value.locating) return
        _state.update { it.copy(locating = true, addressError = null) }
        viewModelScope.launch {
            val found = withContext(Dispatchers.IO) { locator.locateHere() }
            if (found == null) {
                _state.update { it.copy(locating = false, addressError = "没有拿到当前位置") }
                return@launch
            }
            val (text, geo) = found
            settings.saveHome(text, geo)
            val commutes = withContext(Dispatchers.IO) { locator.measure(geo, _state.value.notices) }
            _state.update {
                it.copy(homeAddress = text, commutes = commutes, locating = false, addressError = null)
            }
        }
    }

    private fun remeasure(notices: List<Notice>) {
        val home = settings.homeGeo() ?: return
        viewModelScope.launch {
            _state.update { it.copy(locating = true) }
            val commutes = withContext(Dispatchers.IO) { locator.measure(home, notices) }
            _state.update { it.copy(commutes = commutes, locating = false) }
        }
    }
}
