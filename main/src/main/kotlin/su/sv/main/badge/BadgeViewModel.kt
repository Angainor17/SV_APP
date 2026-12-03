package su.sv.main.badge

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

/**
 * ViewModel для управления состоянием бейджей в навигации.
 */
@HiltViewModel
class BadgeViewModel @Inject constructor(
    private val badgeManager: BadgeManager,
) : ViewModel() {

    val showWikiBadge: StateFlow<Boolean> = badgeManager.wikiVisited
        .map { visited -> !visited }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.Eagerly,
            initialValue = false,
        )

    /**
     * Отметить Wiki как посещённый (скрыть бейдж).
     */
    fun markWikiAsVisited() {
        viewModelScope.launch {
            badgeManager.markWikiAsVisited()
        }
    }
}
