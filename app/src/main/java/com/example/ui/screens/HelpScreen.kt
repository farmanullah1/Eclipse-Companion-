package com.example.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.ui.components.EclipseFilterBar
import com.example.ui.components.EclipseFilterChip
import com.example.ui.components.EclipseMinimalCard
import com.example.ui.components.EclipseScreenScaffold
import com.example.ui.components.EclipseSpacing
import com.example.ui.components.eclipseOutlinedTextFieldColors
import com.example.viewmodel.AppScreen
import com.example.viewmodel.MainViewModel

private enum class HelpCategory(val label: String) {
    ALL("All"),
    AUDIO("Audio & ANC"),
    POWER("Battery & Pairing"),
    CARE("Care & Assist")
}

private data class HelpTopic(
    val title: String,
    val body: String,
    val category: HelpCategory
)

@Composable
fun HelpScreen(
    viewModel: MainViewModel,
    modifier: Modifier = Modifier
) {
    val scrollState = rememberScrollState()
    var query by rememberSaveable { mutableStateOf("") }
    var selectedCategory by rememberSaveable { mutableStateOf(HelpCategory.ALL) }

    val hwTitle = stringResource(R.string.help_hw_title)
    val hwBody = stringResource(R.string.help_hw_body)
    val ancTitle = stringResource(R.string.help_anc_title)
    val ancBody = stringResource(R.string.help_anc_body)
    val pairTitle = stringResource(R.string.help_pair_title)
    val pairBody = stringResource(R.string.help_pair_body)
    val caseTitle = stringResource(R.string.help_case_title)
    val caseBody = stringResource(R.string.help_case_body)
    val assistTitle = stringResource(R.string.help_assist_title)
    val assistBody = stringResource(R.string.help_assist_body)
    val privacyBody = stringResource(R.string.assist_privacy)
    val cleanTitle = stringResource(R.string.help_clean_title)
    val cleanBody = stringResource(R.string.help_clean_body)

    val topics = remember(
        hwTitle, hwBody, ancTitle, ancBody, pairTitle, pairBody,
        caseTitle, caseBody, assistTitle, assistBody, privacyBody, cleanTitle, cleanBody
    ) {
        listOf(
            HelpTopic(hwTitle, hwBody, HelpCategory.AUDIO),
            HelpTopic(ancTitle, ancBody, HelpCategory.AUDIO),
            HelpTopic(pairTitle, pairBody, HelpCategory.POWER),
            HelpTopic(caseTitle, caseBody, HelpCategory.POWER),
            HelpTopic(assistTitle, assistBody, HelpCategory.CARE),
            HelpTopic("Zero-Cloud Privacy Guarantee", privacyBody, HelpCategory.CARE),
            HelpTopic(cleanTitle, cleanBody, HelpCategory.CARE)
        )
    }

    val trimmedQuery = query.trim()
    val filteredTopics = remember(topics, trimmedQuery, selectedCategory) {
        topics.filter { topic ->
            val categoryMatch = selectedCategory == HelpCategory.ALL || topic.category == selectedCategory
            val queryMatch = trimmedQuery.isEmpty() ||
                topic.title.contains(trimmedQuery, ignoreCase = true) ||
                topic.body.contains(trimmedQuery, ignoreCase = true)
            categoryMatch && queryMatch
        }
    }

    EclipseScreenScaffold(
        title = stringResource(R.string.title_help),
        onBack = { viewModel.navigateTo(AppScreen.HOME) },
        scrollState = scrollState,
        modifier = modifier.testTag("help_screen")
    ) {
        OutlinedTextField(
            value = query,
            onValueChange = { query = it },
            singleLine = true,
            leadingIcon = {
                Icon(
                    imageVector = Icons.Default.Search,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary
                )
            },
            trailingIcon = {
                if (query.isNotEmpty()) {
                    IconButton(
                        onClick = { query = "" },
                        modifier = Modifier.minimumInteractiveComponentSize()
                    ) {
                        Icon(
                            imageVector = Icons.Default.Close,
                            contentDescription = "Clear search",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            },
            placeholder = {
                Text(
                    text = stringResource(R.string.help_search_hint),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            },
            colors = eclipseOutlinedTextFieldColors(),
            shape = RoundedCornerShape(EclipseSpacing.ControlRadius),
            modifier = Modifier
                .fillMaxWidth()
                .testTag("help_search_input")
        )

        EclipseFilterBar(scrollable = true) {
            HelpCategory.entries.forEach { cat ->
                EclipseFilterChip(
                    label = cat.label,
                    selected = selectedCategory == cat,
                    onClick = { selectedCategory = cat },
                    showCheckWhenSelected = true,
                    testTag = "help_filter_${cat.name.lowercase()}"
                )
            }
        }

        BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
            val isWide = maxWidth >= 600.dp

            if (filteredTopics.isEmpty()) {
                EclipseMinimalCard {
                    Text(
                        text = stringResource(R.string.help_empty_results),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            } else if (isWide) {
                val left = filteredTopics.filterIndexed { idx, _ -> idx % 2 == 0 }
                val right = filteredTopics.filterIndexed { idx, _ -> idx % 2 == 1 }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(EclipseSpacing.ElementGap),
                    verticalAlignment = Alignment.Top
                ) {
                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(EclipseSpacing.ElementGap)
                    ) {
                        left.forEach { HelpCard(title = it.title, body = it.body) }
                    }
                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(EclipseSpacing.ElementGap)
                    ) {
                        right.forEach { HelpCard(title = it.title, body = it.body) }
                    }
                }
            } else {
                Column(verticalArrangement = Arrangement.spacedBy(EclipseSpacing.ElementGap)) {
                    filteredTopics.forEach { HelpCard(title = it.title, body = it.body) }
                }
            }
        }
    }
}

@Composable
private fun HelpCard(
    title: String,
    body: String
) {
    EclipseMinimalCard {
        Text(
            text = title,
            style = MaterialTheme.typography.titleSmall,
            color = MaterialTheme.colorScheme.primary
        )
        Spacer(modifier = Modifier.height(6.dp))
        Text(
            text = body,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}
