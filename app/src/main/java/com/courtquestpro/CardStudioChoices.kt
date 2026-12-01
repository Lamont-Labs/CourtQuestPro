package com.courtquestpro

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.outlined.StarBorder
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconToggleButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import java.util.Locale

@Composable
internal fun CardEditionPicker(
    selected: PlayerCardStyle,
    equipped: PlayerCardStyle,
    favorites: Set<PlayerCardStyle>,
    favoritesOnly: Boolean,
    listState: LazyListState,
    enabled: Boolean,
    onFilter: (Boolean) -> Unit,
    onFavorite: (Boolean) -> Unit,
    onSelect: (PlayerCardStyle) -> Unit
) {
    val isFavorite = selected in favorites
    val visibleEditions = if (favoritesOnly) PlayerCardStyle.entries.filter { it in favorites } else PlayerCardStyle.entries
    Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f).padding(start = 4.dp)) {
                Text(
                    selected.label, color = CourtQuestDesign.textPrimary,
                    style = MaterialTheme.typography.titleSmall, modifier = Modifier.semantics { heading() }
                )
                Text(
                    if (selected == equipped) "On player profile" else "Edition preview",
                    color = CourtQuestDesign.textSecondary, style = MaterialTheme.typography.labelSmall
                )
            }
            IconToggleButton(
                checked = isFavorite,
                onCheckedChange = onFavorite,
                enabled = enabled,
                modifier = Modifier.size(48.dp).testTag("player-card-favorite")
            ) {
                Icon(
                    if (isFavorite) Icons.Filled.Star else Icons.Outlined.StarBorder,
                    contentDescription = if (isFavorite) "Remove ${selected.label} from favorites" else "Favorite ${selected.label}",
                    tint = if (isFavorite) CourtQuestDesign.accent else CourtQuestDesign.textSecondary
                )
            }
        }

        if (visibleEditions.isEmpty()) {
            Text(
                "Favorite an edition to find it here.",
                color = CourtQuestDesign.textSecondary,
                style = MaterialTheme.typography.bodyMedium,
                modifier = Modifier.padding(8.dp)
            )
        } else {
            LazyRow(
                Modifier.fillMaxWidth().selectableGroup().testTag("player-card-style-rail"),
                state = listState,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                contentPadding = PaddingValues(horizontal = 3.dp, vertical = 2.dp)
            ) {
                items(visibleEditions, key = { it.name }) { edition ->
                    CardEditionOption(
                        edition, edition == selected, edition == equipped,
                        edition in favorites, enabled, onSelect
                    )
                }
            }
        }
        FilterChip(
            selected = favoritesOnly,
            onClick = { onFilter(!favoritesOnly) },
            enabled = enabled,
            label = { Text("Favorites") },
            modifier = Modifier.heightIn(min = 48.dp).testTag("player-card-favorites-filter")
        )
    }
}

@Composable
private fun CardEditionOption(
    edition: PlayerCardStyle,
    selected: Boolean,
    equipped: Boolean,
    favorite: Boolean,
    enabled: Boolean,
    onSelect: (PlayerCardStyle) -> Unit
) {
    val shape = RoundedCornerShape(11.dp)
    Column(
        Modifier.width(109.dp).heightIn(min = 96.dp)
            .clip(shape)
            .background(if (selected) CourtQuestDesign.warmSurface else CourtQuestDesign.surface)
            .border(if (selected) 1.5.dp else 1.dp, if (selected) edition.metal else CourtQuestDesign.border, shape)
            .selectable(selected, enabled = enabled, role = Role.RadioButton) { onSelect(edition) }
            .semantics {
                val markers = listOfNotNull("On player profile".takeIf { equipped }, "Favorite".takeIf { favorite })
                if (markers.isNotEmpty()) stateDescription = markers.joinToString()
            }
            .testTag("player-card-style-${edition.name.lowercase(Locale.ROOT)}")
            .padding(horizontal = 6.dp, vertical = 7.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(5.dp)
    ) {
        Box(Modifier.fillMaxWidth().height(64.dp), contentAlignment = Alignment.Center) {
            CardEditionThumbnail(
                edition,
                Modifier.height(64.dp).aspectRatio(PLAYER_CARD_ASPECT_RATIO)
                    .clip(RoundedCornerShape(4.dp)).testTag("card-sample")
            )
            if (selected) Icon(
                Icons.Default.CheckCircle, null, Modifier.align(Alignment.TopEnd).size(17.dp), tint = edition.metal
            )
            if (favorite) Icon(
                Icons.Default.Star, null, Modifier.align(Alignment.TopStart).size(16.dp), tint = CourtQuestDesign.accent
            )
        }
        Text(
            edition.label, style = MaterialTheme.typography.labelSmall,
            color = if (selected) CourtQuestDesign.textPrimary else CourtQuestDesign.textSecondary,
            textAlign = TextAlign.Center
        )
    }
}
