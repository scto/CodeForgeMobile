// Modul: :feature:onboarding
package com.codeforge.feature.onboarding

import androidx.annotation.StringRes
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Memory
import androidx.compose.material.icons.filled.Terminal
import androidx.compose.material3.Checkbox
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.codeforge.core.resources.R
import com.codeforge.core.resources.stringRes
import com.codeforge.ui3.CfBadge
import com.codeforge.ui3.CfCard
import com.codeforge.ui3.CfColors
import com.codeforge.ui3.CfPrimaryButton
import com.codeforge.ui3.CfRadius
import com.codeforge.ui3.CfSpace
import kotlinx.coroutines.launch

/** Begrüßung: Datenschutz (Zustimmung Pflicht), Einführung, Linux-Wahl, „Alles bereit“; unten Farbwahl. */
@Composable
internal fun WelcomeScreen(
    state: OnboardingUiState,
    onEvent: (OnboardingUiEvent) -> Unit,
    modifier: Modifier = Modifier,
) {
    val pages = WelcomePage.entries
    val pager = rememberPagerState(initialPage = state.page.ordinal) { pages.size }
    val scope = rememberCoroutineScope()
    LaunchedEffect(pager.currentPage) { onEvent(OnboardingUiEvent.PageChanged(pages[pager.currentPage])) }
    // Ohne Zustimmung bleibt die Begrüßung auf der Datenschutzseite.
    LaunchedEffect(state.privacyAccepted) { if (!state.privacyAccepted && pager.currentPage != 0) pager.scrollToPage(0) }
    val last = pager.currentPage == pages.lastIndex

    Column(modifier.fillMaxSize()) {
        WelcomeTopBar(showSkip = !last, enabled = state.privacyAccepted) { onEvent(OnboardingUiEvent.WelcomeFinished) }
        HorizontalPager(
            state = pager,
            modifier = Modifier.weight(1f).fillMaxWidth(),
            userScrollEnabled = state.privacyAccepted,
        ) { index -> WelcomePageContent(pages[index], state.linux, onEvent) }
        WelcomeBottom(
            state = state,
            page = pages[pager.currentPage],
            index = pager.currentPage,
            count = pages.size,
            onEvent = onEvent,
            onNext = {
                if (last) {
                    onEvent(OnboardingUiEvent.WelcomeFinished)
                } else {
                    scope.launch { pager.animateScrollToPage(pager.currentPage + 1) }
                }
            },
        )
    }
}

@Composable
private fun WelcomeTopBar(showSkip: Boolean, enabled: Boolean, onSkip: () -> Unit) {
    Row(Modifier.fillMaxWidth().padding(horizontal = CfSpace.S), verticalAlignment = Alignment.CenterVertically) {
        LanguagePicker()
        Spacer(Modifier.weight(1f))
        if (showSkip) TextButton(onClick = onSkip, enabled = enabled) { Text(stringRes(R.string.ob_skip)) }
    }
}

@Composable
private fun WelcomePageContent(page: WelcomePage, linux: LinuxEnvironment, onEvent: (OnboardingUiEvent) -> Unit) {
    when (page) {
        WelcomePage.PRIVACY -> PrivacyPage()
        WelcomePage.WELCOME -> HeroPage(
            Icons.Filled.Bolt, R.string.ob_welcome_title, R.string.ob_welcome_text,
            listOf(R.string.ob_welcome_p1, R.string.ob_welcome_p2, R.string.ob_welcome_p3),
        )
        WelcomePage.TERMINAL -> HeroPage(
            Icons.Filled.Terminal, R.string.ob_terminal_title, R.string.ob_terminal_text,
            listOf(R.string.ob_terminal_p1, R.string.ob_terminal_p2, R.string.ob_terminal_p3, R.string.ob_terminal_p4),
        )
        WelcomePage.AGENT -> HeroPage(
            Icons.Filled.AutoAwesome, R.string.ob_agent_title, R.string.ob_agent_text,
            listOf(R.string.ob_agent_p1, R.string.ob_agent_p2, R.string.ob_agent_p3, R.string.ob_agent_p4),
        )
        WelcomePage.BUILD -> HeroPage(
            Icons.Filled.Memory, R.string.ob_build_title, R.string.ob_build_text,
            listOf(R.string.ob_build_p1, R.string.ob_build_p2, R.string.ob_build_p3, R.string.ob_build_p4),
        )
        WelcomePage.LINUX -> LinuxPage(linux) { onEvent(OnboardingUiEvent.LinuxSelected(it)) }
        WelcomePage.READY -> HeroPage(
            Icons.Filled.Folder, R.string.ob_ready_title, R.string.ob_ready_text,
            listOf(R.string.ob_ready_p1, R.string.ob_ready_p2, R.string.ob_ready_p3),
        )
    }
}

@Composable
private fun WelcomeBottom(
    state: OnboardingUiState,
    page: WelcomePage,
    index: Int,
    count: Int,
    onEvent: (OnboardingUiEvent) -> Unit,
    onNext: () -> Unit,
) {
    Column(
        Modifier.fillMaxWidth().padding(horizontal = CfSpace.L, vertical = CfSpace.M),
        verticalArrangement = Arrangement.spacedBy(CfSpace.M),
    ) {
        if (page == WelcomePage.PRIVACY) PrivacyCheckbox(state.privacyAccepted) { onEvent(OnboardingUiEvent.PrivacyAccepted(it)) }
        ThemeChips(state.theme, { onEvent(OnboardingUiEvent.ThemeSelected(it)) })
        PageDots(count, index)
        val label = when {
            !state.privacyAccepted -> R.string.ob_privacy_tick
            index == count - 1 -> R.string.ob_get_started
            else -> R.string.ob_next
        }
        CfPrimaryButton(stringRes(label), onNext, Modifier.fillMaxWidth(), enabled = state.privacyAccepted)
    }
}

@Composable
private fun PrivacyCheckbox(accepted: Boolean, onChange: (Boolean) -> Unit) {
    Row(
        Modifier.fillMaxWidth().toggleable(value = accepted, role = Role.Checkbox, onValueChange = onChange),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Checkbox(checked = accepted, onCheckedChange = null)
        Spacer(Modifier.size(CfSpace.S))
        Text(stringRes(R.string.ob_privacy_agree), style = MaterialTheme.typography.bodyMedium)
    }
}

// Datenschutzerklärung in Abschnitten.
@Composable
private fun PrivacyPage() {
    LazyColumn(
        Modifier.fillMaxSize().padding(horizontal = CfSpace.L),
        verticalArrangement = Arrangement.spacedBy(CfSpace.M),
    ) {
        item {
            Column(verticalArrangement = Arrangement.spacedBy(CfSpace.Xs)) {
                Text(stringRes(R.string.ob_privacy_title), style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.SemiBold)
                Text(stringRes(R.string.ob_privacy_version), style = MaterialTheme.typography.labelSmall, color = CfColors.textSecondary)
                Text(stringRes(R.string.ob_privacy_intro), style = MaterialTheme.typography.bodyMedium)
            }
        }
        listOf(
            R.string.ob_privacy_short_t to R.string.ob_privacy_short,
            R.string.ob_privacy_nocollect_t to R.string.ob_privacy_nocollect,
            R.string.ob_privacy_local_t to R.string.ob_privacy_local,
            R.string.ob_privacy_network_t to R.string.ob_privacy_network,
            R.string.ob_privacy_perms_t to R.string.ob_privacy_perms,
            R.string.ob_privacy_contact_t to R.string.ob_privacy_contact,
        ).forEach { (title, body) ->
            item(key = title) {
                CfCard(Modifier.fillMaxWidth()) {
                    Text(stringRes(title), style = MaterialTheme.typography.titleSmall)
                    Spacer(Modifier.size(CfSpace.Xs))
                    Text(stringRes(body), style = MaterialTheme.typography.bodySmall, color = CfColors.textSecondary)
                }
            }
        }
    }
}

// Einführungsseite mit großem Symbol und Punkten.
@Composable
private fun HeroPage(icon: ImageVector, @StringRes title: Int, @StringRes text: Int, points: List<Int>) {
    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = CfSpace.Xl),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        HeroIcon(icon)
        Spacer(Modifier.size(CfSpace.Xl))
        Text(stringRes(title), style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.SemiBold)
        Spacer(Modifier.size(CfSpace.S))
        Text(
            stringRes(text),
            style = MaterialTheme.typography.bodyMedium,
            color = CfColors.textSecondary,
            textAlign = androidx.compose.ui.text.style.TextAlign.Center,
        )
        Spacer(Modifier.size(CfSpace.Xl))
        Column(verticalArrangement = Arrangement.spacedBy(CfSpace.M)) { points.forEach { CheckLine(stringRes(it)) } }
    }
}

// Wahl der Linux-Umgebung: Termux (verfügbar), Ubuntu (PRoot, in Vorbereitung).
@Composable
private fun LinuxPage(selected: LinuxEnvironment, onSelect: (LinuxEnvironment) -> Unit) {
    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = CfSpace.L),
        verticalArrangement = Arrangement.spacedBy(CfSpace.M),
    ) {
        StepHeader(Icons.Filled.Terminal, stringRes(R.string.ob_linux_title), stringRes(R.string.ob_linux_text))
        LinuxCard(
            title = stringRes(R.string.ob_linux_termux),
            badge = stringRes(R.string.ob_recommended),
            text = stringRes(R.string.ob_linux_termux_text),
            meta = stringRes(R.string.ob_linux_termux_meta),
            selected = selected == LinuxEnvironment.TERMUX,
            enabled = true,
            onClick = { onSelect(LinuxEnvironment.TERMUX) },
        )
        LinuxCard(
            title = stringRes(R.string.ob_linux_ubuntu),
            badge = stringRes(R.string.ob_beta),
            text = stringRes(R.string.ob_linux_ubuntu_text),
            meta = stringRes(R.string.ob_linux_ubuntu_meta),
            selected = selected == LinuxEnvironment.UBUNTU,
            enabled = true,
            onClick = { onSelect(LinuxEnvironment.UBUNTU) },
        )
        Text(stringRes(R.string.ob_linux_hint), style = MaterialTheme.typography.bodySmall, color = CfColors.textSecondary)
    }
}

@Composable
private fun LinuxCardMark(selected: Boolean, enabled: Boolean) {
    when {
        selected -> Icon(Icons.Filled.CheckCircle, null, Modifier.size(18.dp), tint = CfColors.brand)
        !enabled -> Icon(Icons.Filled.Lock, null, Modifier.size(16.dp), tint = CfColors.textSecondary)
    }
}

@Composable
private fun LinuxCard(
    title: String,
    badge: String,
    text: String,
    meta: String,
    selected: Boolean,
    enabled: Boolean,
    onClick: () -> Unit,
) {
    val shape = androidx.compose.foundation.shape.RoundedCornerShape(CfRadius.Card)
    val border = if (selected) BorderStroke(2.dp, CfColors.brand) else BorderStroke(0.dp, CfColors.border)
    val titleColor = if (enabled) CfColors.text else CfColors.textSecondary
    CfCard(
        modifier = Modifier.fillMaxWidth().border(border, shape).clickable(enabled = enabled, role = Role.RadioButton, onClick = onClick),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                title,
                style = MaterialTheme.typography.titleSmall,
                color = titleColor,
                modifier = Modifier.weight(1f),
            )
            CfBadge(badge, if (enabled) CfColors.success else CfColors.textSecondary)
            Spacer(Modifier.size(CfSpace.S))
            LinuxCardMark(selected, enabled)
        }
        Spacer(Modifier.size(CfSpace.Xs))
        Text(text, style = MaterialTheme.typography.bodySmall, color = CfColors.textSecondary)
        Spacer(Modifier.size(CfSpace.Xs))
        Text(meta, style = MaterialTheme.typography.labelSmall, color = CfColors.textSecondary)
    }
}
