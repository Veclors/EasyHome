package com.example.ui

import android.graphics.Bitmap
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.InstalledApp
import com.example.data.LauncherUiState
import com.example.data.PickerFilter

@Composable
fun AppPickerSheet(
    state: LauncherUiState,
    onClose: () -> Unit,
    onSearchQueryChange: (String) -> Unit,
    onFilterChange: (PickerFilter) -> Unit,
    onToggleApp: (InstalledApp) -> Unit,
    getCachedIcon: (String, Boolean) -> Bitmap?,
    loadIcon: suspend (String, String, Boolean) -> Bitmap?,
) {
    BackHandler(onBack = onClose)

    val pinnedKeys = remember(state.pinnedApps) {
        state.pinnedApps.mapTo(HashSet()) { it.componentKey }
    }

    val addedCount by remember(state.installedApps, pinnedKeys) {
        derivedStateOf { state.installedApps.count { it.componentKey in pinnedKeys } }
    }

    val filteredApps by remember(state.installedApps, state.searchQuery, state.pickerFilter, pinnedKeys) {
        derivedStateOf {
            val query = state.searchQuery.trim()
            state.installedApps.filter { app ->
                val matchesFilter = when (state.pickerFilter) {
                    PickerFilter.ALL -> true
                    PickerFilter.ADDED -> app.componentKey in pinnedKeys
                }
                val matchesQuery = query.isEmpty() || app.label.contains(query, ignoreCase = true)
                matchesFilter && matchesQuery
            }
        }
    }

    Surface(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background),
        color = MaterialTheme.colorScheme.background,
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .windowInsetsPadding(WindowInsets.statusBars)
                .imePadding(),
            contentAlignment = Alignment.TopCenter,
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .widthIn(max = 640.dp),
            ) {
                // Top Bar
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Text(
                        text = stringResource(R.string.picker_title),
                        style = MaterialTheme.typography.headlineMedium,
                        color = MaterialTheme.colorScheme.onBackground,
                        modifier = Modifier.padding(start = 6.dp),
                    )
                    IconButton(
                        onClick = onClose,
                        modifier = Modifier.testTag("picker_close_button"),
                    ) {
                        Icon(
                            painter = painterResource(R.drawable.ic_close),
                            contentDescription = stringResource(R.string.picker_close_cd),
                            modifier = Modifier.size(26.dp),
                        )
                    }
                }

                // Search Bar
                OutlinedTextField(
                    value = state.searchQuery,
                    onValueChange = onSearchQueryChange,
                    singleLine = true,
                    placeholder = {
                        Text(
                            text = stringResource(R.string.picker_search_hint),
                            style = MaterialTheme.typography.bodyLarge,
                        )
                    },
                    leadingIcon = {
                        Icon(
                            painter = painterResource(R.drawable.ic_search),
                            contentDescription = null,
                        )
                    },
                    trailingIcon = {
                        if (state.searchQuery.isNotEmpty()) {
                            IconButton(
                                onClick = { onSearchQueryChange("") },
                                modifier = Modifier.testTag("picker_clear_search_button"),
                            ) {
                                Icon(
                                    painter = painterResource(R.drawable.ic_close),
                                    contentDescription = stringResource(R.string.picker_clear_search_cd),
                                )
                            }
                        }
                    },
                    shape = RoundedCornerShape(18.dp),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedContainerColor = MaterialTheme.colorScheme.surface,
                        unfocusedContainerColor = MaterialTheme.colorScheme.surface,
                        focusedBorderColor = MaterialTheme.colorScheme.primary,
                        unfocusedBorderColor = MaterialTheme.colorScheme.outline,
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp)
                        .testTag("picker_search_input"),
                )

                Spacer(modifier = Modifier.height(10.dp))

                // Filter Chips
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    FilterChip(
                        selected = state.pickerFilter == PickerFilter.ALL,
                        onClick = { onFilterChange(PickerFilter.ALL) },
                        label = {
                            Text(
                                text = stringResource(R.string.picker_filter_all, state.installedApps.size),
                                style = MaterialTheme.typography.labelLarge,
                            )
                        },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                            selectedLabelColor = MaterialTheme.colorScheme.onPrimaryContainer,
                        ),
                        modifier = Modifier
                            .height(48.dp)
                            .testTag("picker_filter_all"),
                    )
                    FilterChip(
                        selected = state.pickerFilter == PickerFilter.ADDED,
                        onClick = { onFilterChange(PickerFilter.ADDED) },
                        label = {
                            Text(
                                text = stringResource(R.string.picker_filter_added, addedCount),
                                style = MaterialTheme.typography.labelLarge,
                            )
                        },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                            selectedLabelColor = MaterialTheme.colorScheme.onPrimaryContainer,
                        ),
                        modifier = Modifier
                            .height(48.dp)
                            .testTag("picker_filter_added"),
                    )
                }

                Spacer(modifier = Modifier.height(8.dp))

                // Installed Apps List
                Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
                    when {
                        state.isLoadingInstalled -> {
                            Column(
                                modifier = Modifier.align(Alignment.Center),
                                horizontalAlignment = Alignment.CenterHorizontally,
                            ) {
                                CircularProgressIndicator(color = MaterialTheme.colorScheme.primary)
                                Spacer(modifier = Modifier.height(14.dp))
                                Text(
                                    text = stringResource(R.string.picker_loading),
                                    style = MaterialTheme.typography.bodyLarge,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }

                        filteredApps.isEmpty() -> {
                            val emptyText = when {
                                state.installedApps.isEmpty() -> stringResource(R.string.picker_empty_installed)
                                state.searchQuery.isNotBlank() -> stringResource(
                                    R.string.picker_empty_search,
                                    state.searchQuery.trim(),
                                )
                                else -> stringResource(R.string.picker_empty_added)
                            }
                            Text(
                                text = emptyText,
                                style = MaterialTheme.typography.bodyLarge,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                textAlign = TextAlign.Center,
                                modifier = Modifier
                                    .align(Alignment.Center)
                                    .padding(32.dp),
                            )
                        }

                        else -> {
                            LazyColumn(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .testTag("picker_apps_list"),
                                contentPadding = PaddingValues(
                                    start = 16.dp,
                                    end = 16.dp,
                                    top = 4.dp,
                                    bottom = 16.dp,
                                ),
                                verticalArrangement = Arrangement.spacedBy(10.dp),
                            ) {
                                items(
                                    items = filteredApps,
                                    key = { it.componentKey },
                                ) { app ->
                                    val isAdded = app.componentKey in pinnedKeys
                                    PickerAppRow(
                                        app = app,
                                        isAdded = isAdded,
                                        cacheVersion = state.iconCacheVersion,
                                        onToggle = { onToggleApp(app) },
                                        getCachedIcon = getCachedIcon,
                                        loadIcon = loadIcon,
                                    )
                                }
                            }
                        }
                    }
                }

                // Sticky Bottom Done Bar
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    color = MaterialTheme.colorScheme.surface,
                    shadowElevation = 4.dp,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .windowInsetsPadding(WindowInsets.navigationBars)
                            .padding(horizontal = 16.dp, vertical = 12.dp),
                    ) {
                        Button(
                            onClick = onClose,
                            shape = RoundedCornerShape(18.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(54.dp)
                                .testTag("picker_done_button"),
                        ) {
                            Text(
                                text = stringResource(R.string.picker_done),
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun PickerAppRow(
    app: InstalledApp,
    isAdded: Boolean,
    cacheVersion: Int,
    onToggle: () -> Unit,
    getCachedIcon: (String, Boolean) -> Bitmap?,
    loadIcon: suspend (String, String, Boolean) -> Bitmap?,
) {
    val toggleCd = if (isAdded) {
        stringResource(R.string.picker_btn_remove_cd, app.label)
    } else {
        stringResource(R.string.picker_btn_add_cd, app.label)
    }

    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(20.dp))
            .clickable(onClick = onToggle)
            .semantics { contentDescription = toggleCd }
            .testTag("picker_row_${app.packageName}"),
        shape = RoundedCornerShape(20.dp),
        color = if (isAdded) {
            MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.5f)
        } else {
            MaterialTheme.colorScheme.surface
        },
        border = BorderStroke(
            width = 1.dp,
            color = if (isAdded) {
                MaterialTheme.colorScheme.primary.copy(alpha = 0.45f)
            } else {
                MaterialTheme.colorScheme.outline
            },
        ),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            AppIconImage(
                packageName = app.packageName,
                activityName = app.activityName,
                label = app.label,
                cacheVersion = cacheVersion,
                forPicker = true,
                getCached = getCachedIcon,
                loadIcon = loadIcon,
                modifier = Modifier.size(48.dp),
            )
            Spacer(modifier = Modifier.width(14.dp))
            Text(
                text = app.label,
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f),
            )
            Spacer(modifier = Modifier.width(10.dp))
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = if (isAdded) {
                    MaterialTheme.colorScheme.primary
                } else {
                    MaterialTheme.colorScheme.primaryContainer
                },
                modifier = Modifier.height(48.dp),
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    Icon(
                        painter = painterResource(if (isAdded) R.drawable.ic_check else R.drawable.ic_add),
                        contentDescription = null,
                        tint = if (isAdded) {
                            MaterialTheme.colorScheme.onPrimary
                        } else {
                            MaterialTheme.colorScheme.onPrimaryContainer
                        },
                        modifier = Modifier.size(20.dp),
                    )
                    Text(
                        text = if (isAdded) {
                            stringResource(R.string.picker_btn_added)
                        } else {
                            stringResource(R.string.picker_btn_add)
                        },
                        style = MaterialTheme.typography.labelLarge,
                        color = if (isAdded) {
                            MaterialTheme.colorScheme.onPrimary
                        } else {
                            MaterialTheme.colorScheme.onPrimaryContainer
                        },
                    )
                }
            }
        }
    }
}
