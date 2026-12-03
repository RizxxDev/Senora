package com.sonara.music.ui.search

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import com.sonara.music.domain.model.SourceType
import com.sonara.music.domain.model.Track
import com.sonara.music.ui.SearchUiState
import com.sonara.music.ui.components.EmptyStateCard
import com.sonara.music.ui.components.SectionHeader
import com.sonara.music.ui.components.TrackRowItem

@Composable
fun SearchScreen(
    state: SearchUiState,
    localTracks: List<Track>,
    recentSearches: List<String>,
    activeTrackId: String?,
    nestedScrollConnection: NestedScrollConnection,
    onQueryChange: (String) -> Unit,
    onSearchSubmit: (String?) -> Unit,
    onSelectSource: (SourceType?) -> Unit,
    onPlayTrack: (Track, List<Track>) -> Unit,
    onOpenTrackMenu: (Track) -> Unit
) {
    val instantLocalMatches = remember(state.query, localTracks) {
        val q = state.query.trim()
        if (q.length < 2) emptyList()
        else localTracks.filter {
            it.title.contains(q, ignoreCase = true) ||
                it.artist.contains(q, ignoreCase = true) ||
                it.album.contains(q, ignoreCase = true)
        }.take(8)
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(top = 14.dp)
    ) {
        Text(
            text = "Cari Musik",
            style = MaterialTheme.typography.headlineMedium,
            fontWeight = FontWeight.Bold,
            modifier = Modifier.padding(horizontal = 16.dp)
        )
        Spacer(Modifier.height(12.dp))

        OutlinedTextField(
            value = state.query,
            onValueChange = onQueryChange,
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp),
            placeholder = { Text("Judul lagu, artis, FLAC, remix...") },
            leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null) },
            trailingIcon = {
                if (state.query.isNotEmpty()) {
                    IconButton(onClick = { onQueryChange("") }) {
                        Icon(Icons.Rounded.Close, contentDescription = "Hapus")
                    }
                }
            },
            singleLine = true,
            shape = RoundedCornerShape(28.dp),
            colors = OutlinedTextFieldDefaults.colors(
                focusedContainerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                unfocusedContainerColor = MaterialTheme.colorScheme.surfaceContainerLow,
                focusedBorderColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.65f),
                unfocusedBorderColor = Color.Transparent
            ),
            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
            keyboardActions = KeyboardActions(onSearch = { onSearchSubmit(null) })
        )

        Spacer(Modifier.height(10.dp))

        val filterOptions = listOf<Pair<SourceType?, String>>(
            null to "Semua",
            SourceType.LOCAL to "Lokal",
            SourceType.YOUTUBE to "YouTube",
            SourceType.SOUNDCLOUD to "SoundCloud",
            SourceType.BANDCAMP to "Bandcamp"
        )
        LazyRow(
            contentPadding = PaddingValues(horizontal = 16.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            items(filterOptions) { (src, label) ->
                FilterChip(
                    selected = state.selectedSource == src,
                    onClick = { onSelectSource(src) },
                    label = { Text(label) }
                )
            }
        }

        Spacer(Modifier.height(10.dp))

        when {
            state.isLoading -> {
                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        CircularProgressIndicator()
                        Spacer(Modifier.height(10.dp))
                        Text(
                            text = "Mencari di sumber musik...",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }

            state.error != null -> {
                Text(
                    text = state.error,
                    color = MaterialTheme.colorScheme.error,
                    style = MaterialTheme.typography.bodyMedium,
                    modifier = Modifier.padding(horizontal = 16.dp)
                )
            }

            state.results.isEmpty() && state.query.isBlank() -> {
                Column(modifier = Modifier.padding(horizontal = 16.dp)) {
                    if (recentSearches.isNotEmpty()) {
                        Text(
                            text = "Pencarian Terakhir",
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Spacer(Modifier.height(8.dp))
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            items(recentSearches) { item ->
                                AssistChip(
                                    onClick = { onSearchSubmit(item) },
                                    label = { Text(item) },
                                    leadingIcon = { Icon(Icons.Rounded.History, contentDescription = null) }
                                )
                            }
                        }
                        Spacer(Modifier.height(18.dp))
                    }
                    EmptyStateCard(
                        title = "Jelajahi Koleksi & Streaming",
                        subtitle = "Cari lagu MP3/FLAC lokal di HP, YouTube/YT Music, SoundCloud, dan Bandcamp sekaligus."
                    )
                }
            }

            state.results.isEmpty() -> {
                LazyColumn(
                    modifier = Modifier.nestedScroll(nestedScrollConnection),
                    contentPadding = PaddingValues(start = 8.dp, end = 8.dp, bottom = 180.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    item {
                        Box(modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)) {
                            Button(
                                onClick = { onSearchSubmit(null) },
                                modifier = Modifier.fillMaxWidth(),
                                shape = RoundedCornerShape(16.dp)
                            ) {
                                Icon(Icons.Rounded.Search, contentDescription = null)
                                Spacer(Modifier.height(0.dp).padding(horizontal = 4.dp))
                                Text("Cari \"${state.query}\" di semua sumber")
                            }
                        }
                    }
                    if (instantLocalMatches.isNotEmpty()) {
                        item {
                            SectionHeader(
                                title = "Saran Lokal (${instantLocalMatches.size})",
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp)
                            )
                        }
                        items(instantLocalMatches, key = { "instant_${it.id}" }) { track ->
                            TrackRowItem(
                                track = track,
                                isActive = track.id == activeTrackId,
                                onClick = { onPlayTrack(track, instantLocalMatches) },
                                onMoreClick = { onOpenTrackMenu(track) }
                            )
                        }
                    }
                }
            }

            else -> {
                LazyColumn(
                    modifier = Modifier.nestedScroll(nestedScrollConnection),
                    verticalArrangement = Arrangement.spacedBy(2.dp),
                    contentPadding = PaddingValues(start = 8.dp, end = 8.dp, bottom = 180.dp)
                ) {
                    items(state.results, key = { it.id }) { track ->
                        TrackRowItem(
                            track = track,
                            isActive = track.id == activeTrackId,
                            onClick = { onPlayTrack(track, state.results) },
                            onMoreClick = { onOpenTrackMenu(track) }
                        )
                    }
                }
            }
        }
    }
}
