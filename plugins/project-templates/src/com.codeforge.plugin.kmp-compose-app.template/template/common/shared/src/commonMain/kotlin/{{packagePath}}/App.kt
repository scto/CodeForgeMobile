package {{packageName}}

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeContentPadding
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.compose.ui.tooling.preview.Preview

private val Brand = Color(0xFF6366F1)
private val Accent = Color(0xFF06B6D4)

/** Einstieg der gemeinsamen Oberfläche – wird von Android, Desktop, Web und iOS aufgerufen. */
@Composable
@Preview
fun App(modifier: Modifier = Modifier, viewModel: HomeViewModel = viewModel { HomeViewModel() }) {
    val colors = if (isSystemInDarkTheme()) {
        darkColorScheme(primary = Brand, secondary = Accent)
    } else {
        lightColorScheme(primary = Brand, secondary = Accent)
    }
    MaterialTheme(colorScheme = colors) {
        Surface(modifier = modifier.fillMaxSize()) {
            val state by viewModel.state.collectAsStateWithLifecycle()
            HomeScreen(state = state, onEvent = viewModel::onEvent)
        }
    }
}

/** Zustandsloser Startbildschirm. */
@Composable
fun HomeScreen(state: HomeUiState, onEvent: (HomeEvent) -> Unit, modifier: Modifier = Modifier) {
    Column(
        modifier = modifier.fillMaxSize().safeContentPadding().padding(24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(16.dp, Alignment.CenterVertically),
    ) {
        Text("{{projectName}}", style = MaterialTheme.typography.headlineMedium)
        Text(state.greeting, style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.primary)
        Text("${state.count}", style = MaterialTheme.typography.displayLarge)
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Button(onClick = { onEvent(HomeEvent.Increment) }) { Text("+1") }
            OutlinedButton(onClick = { onEvent(HomeEvent.Reset) }) { Text("Reset") }
        }
        OutlinedButton(onClick = { onEvent(HomeEvent.ToggleDetails) }) {
            Text(if (state.showDetails) "Hide details" else "Show details")
        }
        AnimatedVisibility(state.showDetails) {
            Card {
                Text(
                    "Shared UI with Compose Multiplatform: this screen and its ViewModel live in :shared/commonMain.",
                    modifier = Modifier.padding(16.dp),
                )
            }
        }
    }
}
