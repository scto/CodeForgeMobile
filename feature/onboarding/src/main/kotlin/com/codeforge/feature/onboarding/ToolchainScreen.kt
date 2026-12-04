/**
 * Modul: :feature:onboarding
 * @author Thomas Schmid
 *
 * Onboarding-Schritt vor dem Terminal: Auswahl der Entwicklungsumgebung als Optionskarten (UI3) –
 * Android-SDK 36/37, OpenJDK 17/21/25, NDK r27–r30 oder überspringen, CMake 3.22.1/3.31.6/4.1.2 oder überspringen.
 * Die Auswahl geht als `codeforge-env setup …` ins Terminal.
 */
package com.codeforge.feature.onboarding

import android.content.res.Configuration
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Android
import androidx.compose.material.icons.filled.Build
import androidx.compose.material.icons.filled.Coffee
import androidx.compose.material.icons.filled.DeveloperBoard
import androidx.compose.material.icons.filled.Terminal
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.codeforge.core.datastore.proto.ThemeConfig
import com.codeforge.core.datastore.proto.ThemeMode
import com.codeforge.core.designsystem.CodeForgeTheme
import com.codeforge.core.domain.repository.SdkSetupOptions
import com.codeforge.core.resources.R
import com.codeforge.core.resources.stringRes
import com.codeforge.ui3.CfColors
import com.codeforge.ui3.CfOptionSection
import com.codeforge.ui3.CfPrimaryButton
import com.codeforge.ui3.CfRadioOption
import com.codeforge.ui3.CfSize
import com.codeforge.ui3.CfSpace

/** Eine Option: Wert, Titel, Beschreibung (String-Ressource). */
private data class Option(val value: String, val title: String, val description: Int)

private val ANDROID = listOf(
    Option("37", "Android 37", R.string.onboarding_toolchain_android_37),
    Option("36", "Android 36", R.string.onboarding_toolchain_android_36),
)
private val JDK = listOf(
    Option("17", "OpenJDK 17", R.string.onboarding_toolchain_jdk_17),
    Option("21", "OpenJDK 21", R.string.onboarding_toolchain_jdk_21),
    Option("25", "OpenJDK 25", R.string.onboarding_toolchain_jdk_25),
)
private val NDK = listOf(
    Option("r27", "NDK 27", R.string.onboarding_toolchain_ndk_27),
    Option("r28", "NDK 28", R.string.onboarding_toolchain_ndk_28),
    Option("r29", "NDK 29", R.string.onboarding_toolchain_ndk_29),
    Option("r30", "NDK 30", R.string.onboarding_toolchain_ndk_30),
)
private val CMAKE = listOf(
    Option("3.22.1", "CMake 3.22.1", R.string.onboarding_toolchain_cmake_3221),
    Option("3.31.6", "CMake 3.31.6", R.string.onboarding_toolchain_cmake_3316),
    Option(SdkSetupOptions.DEFAULT_CMAKE, "CMake 4.1.2", R.string.onboarding_toolchain_cmake_412),
)

/** Auswahl der Entwicklungsumgebung; [onInstall] startet Bootstrap und danach das Terminal mit der Auswahl. */
@Composable
fun ToolchainScreen(
    choice: ToolchainChoice,
    onChange: (ToolchainChoice) -> Unit,
    onInstall: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val default = remember { ToolchainChoice() }
    val command = remember(choice) { choice.toOptions().toCommand() }
    Column(modifier.fillMaxSize().background(CfColors.canvas)) {
        Column(
            modifier = Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(CfSpace.L),
            verticalArrangement = Arrangement.spacedBy(CfSpace.M),
        ) {
            Text(stringRes(R.string.onboarding_toolchain_title), style = MaterialTheme.typography.titleLarge)
            Text(stringRes(R.string.onboarding_toolchain_text), style = MaterialTheme.typography.bodyMedium, color = CfColors.textSecondary)
            OptionGroup(
                icon = Icons.Filled.Android,
                title = stringRes(R.string.onboarding_toolchain_android),
                subtitle = stringRes(R.string.onboarding_toolchain_android_sub),
                options = ANDROID,
                selected = choice.android,
                recommended = default.android,
                onSelect = { onChange(choice.copy(android = it)) },
            )
            OptionGroup(
                icon = Icons.Filled.Coffee,
                title = stringRes(R.string.onboarding_toolchain_jdk_title),
                subtitle = stringRes(R.string.onboarding_toolchain_jdk_sub),
                options = JDK,
                selected = choice.jdk,
                recommended = default.jdk,
                onSelect = { onChange(choice.copy(jdk = it)) },
            )
            OptionGroup(
                icon = Icons.Filled.DeveloperBoard,
                title = stringRes(R.string.onboarding_toolchain_ndk_title),
                subtitle = stringRes(R.string.onboarding_toolchain_ndk_sub),
                options = NDK + Option(SdkSetupOptions.SKIP, stringRes(R.string.onboarding_toolchain_ndk_skip), R.string.onboarding_toolchain_ndk_skip_desc),
                selected = choice.ndk,
                recommended = default.ndk,
                onSelect = { onChange(choice.copy(ndk = it)) },
            )
            OptionGroup(
                icon = Icons.Filled.Build,
                title = stringRes(R.string.onboarding_toolchain_cmake_title),
                subtitle = stringRes(R.string.onboarding_toolchain_cmake_sub),
                options = CMAKE + Option(SdkSetupOptions.SKIP, stringRes(R.string.onboarding_toolchain_cmake_skip), R.string.onboarding_toolchain_cmake_skip_desc),
                selected = choice.cmake,
                recommended = default.cmake,
                onSelect = { onChange(choice.copy(cmake = it)) },
            )
            CfOptionSection(
                icon = Icons.Filled.Terminal,
                title = stringRes(R.string.onboarding_toolchain_command),
                subtitle = "codeforge-env",
            ) {
                Text(
                    command,
                    style = MaterialTheme.typography.bodySmall,
                    fontFamily = FontFamily.Monospace,
                    color = CfColors.blueprint,
                    modifier = Modifier.fillMaxWidth().background(CfColors.canvas).padding(CfSpace.M),
                )
            }
        }
        HorizontalDivider(thickness = CfSize.Hairline, color = CfColors.border)
        CfPrimaryButton(
            text = stringRes(R.string.onboarding_toolchain_install),
            onClick = onInstall,
            modifier = Modifier.fillMaxWidth().background(CfColors.panel).padding(CfSpace.L).heightIn(min = BUTTON_HEIGHT.dp),
        )
    }
}

@Composable
private fun OptionGroup(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    title: String,
    subtitle: String,
    options: List<Option>,
    selected: String,
    recommended: String,
    onSelect: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    CfOptionSection(icon = icon, title = title, subtitle = subtitle, modifier = modifier) {
        options.forEach { option ->
            CfRadioOption(
                title = option.title,
                description = stringRes(option.description),
                selected = option.value == selected,
                onClick = { onSelect(option.value) },
                badge = if (option.value == recommended) stringRes(R.string.onboarding_toolchain_recommended_badge) else null,
            )
        }
    }
}

private const val BUTTON_HEIGHT = 40

@Preview(name = "Toolchain - Light", showBackground = true, uiMode = Configuration.UI_MODE_NIGHT_NO)
@Composable
private fun ToolchainLightPreview() {
    CodeForgeTheme(themeState = ThemeConfig.newBuilder().setMode(ThemeMode.LIGHT).build()) {
        Surface { ToolchainScreen(ToolchainChoice(), {}, {}) }
    }
}

@Preview(name = "Toolchain - Dark", showBackground = true, uiMode = Configuration.UI_MODE_NIGHT_YES)
@Composable
private fun ToolchainDarkPreview() {
    CodeForgeTheme(themeState = ThemeConfig.newBuilder().setMode(ThemeMode.DARK).build()) {
        Surface { ToolchainScreen(ToolchainChoice(android = "36", jdk = "17", ndk = SdkSetupOptions.SKIP), {}, {}) }
    }
}
