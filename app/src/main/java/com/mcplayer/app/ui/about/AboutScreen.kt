package com.mcplayer.app.ui.about

import androidx.annotation.StringRes
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.mcplayer.app.BuildConfig
import com.mcplayer.app.R
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** A license text that ships inside the app (in app/src/main/assets/licenses). */
enum class OpenSourceLicense(val assetPath: String, @param:StringRes val nameRes: Int) {
    Lgpl21("licenses/lgpl-2.1.txt", R.string.license_lgpl_name),
    Apache2("licenses/apache-2.0.txt", R.string.license_apache_name),
}

/** One open-source project MC Player uses. */
data class OpenSourceProject(
    @param:StringRes val titleRes: Int,
    @param:StringRes val bodyRes: Int,
    val license: OpenSourceLicense,
)

/** The projects listed on the About screen. FFmpeg's notice is required by its license (LGPL). */
val openSourceProjects = listOf(
    OpenSourceProject(R.string.license_ffmpeg_title, R.string.license_ffmpeg_body, OpenSourceLicense.Lgpl21),
    OpenSourceProject(R.string.license_media3_title, R.string.license_media3_body, OpenSourceLicense.Apache2),
    OpenSourceProject(R.string.license_androidx_title, R.string.license_androidx_body, OpenSourceLicense.Apache2),
    OpenSourceProject(R.string.license_kotlin_title, R.string.license_kotlin_body, OpenSourceLicense.Apache2),
    OpenSourceProject(R.string.license_coil_title, R.string.license_coil_body, OpenSourceLicense.Apache2),
)

/** "About MC Player": version, and the open-source projects the app uses with their licenses. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AboutScreen(onBack: () -> Unit, onLicenseClick: (OpenSourceLicense) -> Unit) {
    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(stringResource(R.string.action_about)) },
                navigationIcon = { BackButton(onBack) },
            )
        },
    ) { innerPadding ->
        LazyColumn(
            contentPadding = PaddingValues(
                start = 16.dp,
                end = 16.dp,
                top = innerPadding.calculateTopPadding() + 8.dp,
                bottom = innerPadding.calculateBottomPadding() + 24.dp,
            ),
            verticalArrangement = Arrangement.spacedBy(12.dp),
            modifier = Modifier.fillMaxSize(),
        ) {
            item { AppHeader() }
            item {
                Column(Modifier.padding(top = 12.dp)) {
                    Text(stringResource(R.string.about_licenses), style = MaterialTheme.typography.titleMedium)
                    Text(
                        stringResource(R.string.about_licenses_intro),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
            items(openSourceProjects, key = { it.titleRes }) { project ->
                ProjectCard(project, onClick = { onLicenseClick(project.license) })
            }
        }
    }
}

@Composable
private fun AppHeader() {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 16.dp),
    ) {
        Image(painterResource(R.drawable.mc_logo), contentDescription = null, modifier = Modifier.size(88.dp))
        Spacer(Modifier.size(12.dp))
        Text(stringResource(R.string.app_name), style = MaterialTheme.typography.headlineSmall)
        Text(
            stringResource(R.string.about_version, BuildConfig.VERSION_NAME),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Spacer(Modifier.size(8.dp))
        Text(
            stringResource(R.string.about_tagline),
            style = MaterialTheme.typography.bodyMedium,
            textAlign = TextAlign.Center,
        )
    }
}

@Composable
private fun ProjectCard(project: OpenSourceProject, onClick: () -> Unit) {
    Card(
        onClick = onClick,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(Modifier.padding(16.dp)) {
            Text(stringResource(project.titleRes), style = MaterialTheme.typography.titleSmall)
            Spacer(Modifier.size(4.dp))
            Text(
                stringResource(project.bodyRes),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            AssistChip(onClick = onClick, label = { Text(stringResource(project.license.nameRes)) })
        }
    }
}

/** Shows the full text of one license. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LicenseTextScreen(license: OpenSourceLicense, onBack: () -> Unit) {
    val context = LocalContext.current
    // Read the text from the app's assets in the background (the LGPL is 26 KB).
    val paragraphs by produceState<List<String>?>(initialValue = null, license) {
        value = withContext(Dispatchers.IO) {
            context.assets.open(license.assetPath).bufferedReader().use { it.readText() }
                .split(Regex("\\n\\s*\\n"))
                .map { it.trimEnd() }
                .filter { it.isNotBlank() }
        }
    }
    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(stringResource(license.nameRes)) },
                navigationIcon = { BackButton(onBack) },
            )
        },
    ) { innerPadding ->
        val text = paragraphs
        if (text == null) {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center,
                modifier = Modifier.fillMaxSize(),
            ) { CircularProgressIndicator() }
        } else {
            LazyColumn(
                contentPadding = PaddingValues(
                    start = 16.dp,
                    end = 16.dp,
                    top = innerPadding.calculateTopPadding(),
                    bottom = innerPadding.calculateBottomPadding() + 24.dp,
                ),
                verticalArrangement = Arrangement.spacedBy(12.dp),
                modifier = Modifier.fillMaxSize(),
            ) {
                items(text) { paragraph ->
                    Text(paragraph, style = MaterialTheme.typography.bodySmall, fontFamily = FontFamily.Monospace)
                }
            }
        }
    }
}

@Composable
private fun BackButton(onBack: () -> Unit) {
    IconButton(onClick = onBack) {
        Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = stringResource(R.string.action_back))
    }
}
