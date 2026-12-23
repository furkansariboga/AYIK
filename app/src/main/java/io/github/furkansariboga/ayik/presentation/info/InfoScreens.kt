/*
    AYIK - Abstinence Clock
    Copyright (C) 2026  Furkan Sarıboğa
    Licensed under GPL v3 — see LICENSE file.
*/
package io.github.furkansariboga.ayik.presentation.info

import android.content.Intent
import androidx.core.net.toUri
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import io.github.furkansariboga.ayik.R

private const val URL_FIND_HELPLINE = "https://findahelpline.com"
private const val URL_WHO = "https://www.who.int"
const val URL_SOURCE_CODE = "https://github.com/furkansariboga/AYIK"

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun InfoScaffold(title: String, onBack: () -> Unit, content: @Composable ColumnScope.() -> Unit) {
    Scaffold(topBar = {
        TopAppBar(
            title = { Text(title, fontWeight = FontWeight.SemiBold) },
            navigationIcon = { IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, stringResource(R.string.cancel)) } }
        )
    }) { padding ->
        Column(
            modifier = Modifier.fillMaxSize().padding(padding).verticalScroll(rememberScrollState()).padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
            content = content
        )
    }
}

@Composable
private fun LinkCard(title: String, desc: String, onClick: () -> Unit) {
    Card(modifier = Modifier.fillMaxWidth().clickable { onClick() }) {
        Row(modifier = Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                Text(desc, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Icon(Icons.AutoMirrored.Filled.ArrowForward, null, Modifier.size(20.dp), tint = MaterialTheme.colorScheme.primary)
        }
    }
}

@Composable
fun HelpResourcesScreen(onBack: () -> Unit) {
    val context = LocalContext.current
    val open: (String) -> Unit = { url -> runCatching { context.startActivity(Intent(Intent.ACTION_VIEW, url.toUri())) } }
    InfoScaffold(stringResource(R.string.help_resources), onBack) {
        Text(stringResource(R.string.help_resources_intro), style = MaterialTheme.typography.bodyMedium)
        Card(modifier = Modifier.fillMaxWidth(), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.errorContainer)) {
            Text(stringResource(R.string.help_emergency_note), modifier = Modifier.padding(16.dp), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onErrorContainer)
        }
        Card(modifier = Modifier.fillMaxWidth()) {
            Column(Modifier.padding(16.dp)) {
                Text(stringResource(R.string.help_find_help_title), style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                Text(stringResource(R.string.help_find_help_desc), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
        LinkCard(stringResource(R.string.help_intl_title), stringResource(R.string.help_intl_desc)) { open(URL_FIND_HELPLINE) }
        LinkCard(stringResource(R.string.help_who_title), stringResource(R.string.help_who_desc)) { open(URL_WHO) }
        Spacer(Modifier.height(4.dp))
        Text(stringResource(R.string.about_disclaimer), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@Composable
fun PrivacyPolicyScreen(onBack: () -> Unit) {
    InfoScaffold(stringResource(R.string.privacy_policy), onBack) {
        Text(PRIVACY_POLICY_TEXT, style = MaterialTheme.typography.bodyMedium)
    }
}

@Composable
fun TermsScreen(onBack: () -> Unit) {
    InfoScaffold(stringResource(R.string.terms_of_use), onBack) {
        Text(TERMS_TEXT, style = MaterialTheme.typography.bodyMedium)
    }
}

@Composable
fun LicensesScreen(onBack: () -> Unit) {
    InfoScaffold(stringResource(R.string.open_source_licenses), onBack) {
        Text(LICENSES_TEXT, style = MaterialTheme.typography.bodyMedium)
    }
}

private val PRIVACY_POLICY_TEXT = """
AYIK — Privacy Policy

AYIK is a private, on-device self-tracking tool. It is not a medical product and does not provide medical advice, diagnosis, or treatment.

What we collect: Nothing is collected by the developer. All data you enter — trackers, dates, journal notes, urge entries, optional cost/time figures, milestones and rest tokens — is stored only in this app's private storage on your device.

How it is used: Your data is used solely to display your trackers, statistics, widgets and notifications on this device. It is never transmitted to the developer or any third party.

Backups: If you use Android's system backup, your tracking database may be included in your device's backup. The app's encrypted lock settings are excluded from backup. You may also export your data to a file you control; that file is yours to manage.

Permissions: Notifications (to show milestone alerts) and biometric authentication (optional app lock) only.

Your control: You can delete any tracker (which deletes its history) or uninstall the app to remove all data. You can export your data at any time.

Contact: See the project's source repository for contact details.

This policy may be updated; significant changes will be reflected in the app.
""".trimIndent()

private val TERMS_TEXT = """
AYIK — Terms of Use

By using AYIK you agree to the following.

1. Not medical advice. AYIK is a self-tracking tool only. It does not provide medical, clinical, psychological, or therapeutic advice, diagnosis, or treatment. It is not a substitute for professional care. Always consult a physician or other qualified health provider for any questions about a medical condition or addiction, and never disregard or delay professional advice because of something tracked in this app.

2. No warranty. The software is provided "as is", without warranty of any kind, express or implied, including but not limited to merchantability or fitness for a particular purpose.

3. Limitation of liability. To the maximum extent permitted by law, the authors and copyright holders shall not be liable for any claim, damages, or other liability (including data loss or incorrect calculations) arising from or in connection with the software or its use.

4. Acceptable use. Use the app for lawful, personal self-tracking purposes only.

5. Licensing. AYIK is free software distributed under the GNU General Public License v3. See the Open-source licenses section.

If you do not agree with these terms, please do not use the app.
""".trimIndent()

private val LICENSES_TEXT = """
AYIK is free software licensed under the GNU General Public License version 3 (GPL-3.0). You may redistribute and/or modify it under those terms. It is distributed in the hope that it will be useful, but WITHOUT ANY WARRANTY. A copy of the license ships with the source code.

AYIK was inspired by the now-unmaintained "Sobriety" project, also licensed under the GPL.

Third-party libraries used by AYIK are licensed by their respective owners, primarily under the Apache License 2.0:
• AndroidX Core, AppCompat, Lifecycle, Activity
• Jetpack Compose & Material 3
• AndroidX Navigation
• Dagger Hilt
• AndroidX Room
• AndroidX Glance (App Widgets)
• AndroidX WorkManager
• AndroidX DataStore
• AndroidX Biometric
• AndroidX Security Crypto
• Kotlin & Kotlin Coroutines (Apache 2.0 / Kotlin license)

Full license texts are available from each project's source repository.
""".trimIndent()
