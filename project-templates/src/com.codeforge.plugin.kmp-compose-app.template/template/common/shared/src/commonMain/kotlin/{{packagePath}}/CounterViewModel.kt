package {{packageName}}

import androidx.compose.runtime.Immutable
import androidx.lifecycle.ViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

/** Zustand des Startbildschirms. */
@Immutable
data class HomeUiState(
    val greeting: String = "",
    val count: Int = 0,
    val showDetails: Boolean = false,
)

/** Aktionen des Startbildschirms. */
sealed interface HomeEvent {
    data object Increment : HomeEvent
    data object Reset : HomeEvent
    data object ToggleDetails : HomeEvent
}

/** Gemeinsames ViewModel für alle Plattformen (MVI mit StateFlow). */
class HomeViewModel(greeting: Greeting = Greeting()) : ViewModel() {
    private val _state = MutableStateFlow(HomeUiState(greeting = greeting.greet()))
    val state: StateFlow<HomeUiState> = _state.asStateFlow()

    fun onEvent(event: HomeEvent) {
        when (event) {
            HomeEvent.Increment -> _state.update { it.copy(count = it.count + 1) }
            HomeEvent.Reset -> _state.update { it.copy(count = 0) }
            HomeEvent.ToggleDetails -> _state.update { it.copy(showDetails = !it.showDetails) }
        }
    }
}
