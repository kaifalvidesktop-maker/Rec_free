package com.kaifalvi.recfree

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.FavoriteBorder
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import java.util.concurrent.TimeUnit

@OptIn(androidx.compose.foundation.ExperimentalFoundationApi::class)
@Composable
fun LibraryScreen(viewModel: LibraryViewModel = viewModel()) {
    val uiState by viewModel.uiState.collectAsState()
    val thumbnailProvider = remember { ThumbnailProvider(viewModel.getApplication()) }

    Column(Modifier.fillMaxWidth().padding(12.dp)) {
        OutlinedTextField(
            value = uiState.searchQuery,
            onValueChange = viewModel::onSearchQueryChanged,
            label = { Text("Search recordings") },
            modifier = Modifier.fillMaxWidth()
        )

        if (uiState.isLoading) {
            Text("Loading recordings…", modifier = Modifier.padding(16.dp))
            return@Column
        }

        val visible = viewModel.visibleItems()
        if (visible.isEmpty()) {
            Text("No recordings yet.", modifier = Modifier.padding(16.dp), color = TextSecondary)
            return@Column
        }

        LazyVerticalGrid(
            columns = GridCells.Fixed(2),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            items(visible, key = { it.uri }) { item ->
                val isSelected = item.uri in uiState.selectedUris
                Column(
                    modifier = Modifier
                        .combinedClickable(
                            onClick = { /* open player — wired in Phase 7 */ },
                            onLongClick = { viewModel.toggleSelection(item.uri) }
                        )
                        .background(if (isSelected) VioletDark else CardBg, RoundedCornerShape(10.dp))
                        .padding(6.dp)
                ) {
                    val bitmap = remember(item.uri) { thumbnailProvider.load(item.uri) }
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .aspectRatio(16f / 9f)
                            .clip(RoundedCornerShape(8.dp))
                            .background(BgSecondary)
                    ) {
                        bitmap?.let {
                            Image(
                                bitmap = it.asImageBitmap(),
                                contentDescription = item.displayName,
                                modifier = Modifier.fillMaxWidth()
                            )
                        }
                        Text(
                            text = formatDuration(item.durationMs),
                            color = TextPrimary,
                            modifier = Modifier
                                .align(Alignment.BottomEnd)
                                .background(androidx.compose.ui.graphics.Color.Black.copy(alpha = 0.6f))
                                .padding(horizontal = 4.dp, vertical = 2.dp)
                        )
                    }
                    Text(item.displayName, maxLines = 1, color = TextPrimary)
                    Column {
                        IconButton(onClick = { viewModel.toggleFavorite(item) }) {
                            Icon(
                                imageVector = if (item.isFavorite) Icons.Filled.Favorite else Icons.Filled.FavoriteBorder,
                                contentDescription = "Favorite",
                                tint = VioletLight
                            )
                        }
                    }
                }
            }
        }
    }
}

private fun formatDuration(ms: Long): String {
    val totalSeconds = TimeUnit.MILLISECONDS.toSeconds(ms)
    val minutes = totalSeconds / 60
    val seconds = totalSeconds % 60
    return String.format(java.util.Locale.US, "%02d:%02d", minutes, seconds)
}
