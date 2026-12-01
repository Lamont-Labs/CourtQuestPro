package com.courtquestpro

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.listSaver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.*
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

private val cardFavoritesSaver = listSaver<Set<PlayerCardStyle>, String>(
    save = { styles -> styles.map { it.name } },
    restore = { names -> PlayerCardStyle.entries.filterTo(mutableSetOf()) { it.name in names } }
)

@Composable
internal fun PlayerCardStudio(save: SaveState, onSaveJersey: (String,String,JerseyDesign)->Boolean, onBack: () -> Unit, initialUniform: Boolean = false) {
    val context = LocalContext.current
    val initial = remember { PlayerCardSelection.identity(context) }
    var style by rememberSaveable { mutableStateOf(initial.style) }
    var favorites by rememberSaveable(stateSaver = cardFavoritesSaver) { mutableStateOf(initial.favorites) }
    var favoritesOnly by rememberSaveable { mutableStateOf(false) }
    var showingBack by rememberSaveable { mutableStateOf(false) }
    val allEditions = rememberLazyListState()
    val favoriteEditions = rememberLazyListState()
    val inspectorScroll = rememberScrollState()
    var discard by rememberSaveable { mutableStateOf(false) }
    var menu by remember { mutableStateOf(false) }
    var reading by rememberSaveable { mutableStateOf(false) }
    var editingUniform by rememberSaveable { mutableStateOf(initialUniform) }
    var saving by remember { mutableStateOf(false) }
    var saveStatus by remember { mutableStateOf("idle") }
    var error by remember { mutableStateOf(false) }
    val identity = initial.copy(style = style, favorites = favorites)
    val jersey = save.playerJersey
    val record = remember(save) { PlayerCardRecord.from(save) }
    val dirty = identity != initial
    val scope = rememberCoroutineScope()
    fun close() { if (!saving) { if (dirty) discard=true else onBack() } }
    fun commit() {
        if (saving) return
        saving = true
        error = false
        saveStatus = "saving"
        scope.launch {
            try {
                val success=withContext(Dispatchers.IO) { PlayerCardSelection.persist(context,identity) }
                if (success) {
                    PlayerCardSelection.notifySaved()
                    saveStatus="saved";saving=false;onBack();saveStatus="back-requested"
                } else {saveStatus="failed";saving=false;error=true}
            } catch (cancelled:kotlinx.coroutines.CancellationException) {
                throw cancelled
            } catch (_:Exception) {
                saveStatus="failed";saving=false;error=true
            }
        }
    }
    if(editingUniform) {
        BackHandler { editingUniform=false }
        CourtJerseyStudio(
            jersey, onSave=onSaveJersey, onBack={editingUniform=false}, showCardStudioTabs=true
        )
        return
    }
    BackHandler { close() }
    if(reading) PlayerRecordDialog(save.playerName,record){reading=false}
    if(discard) AlertDialog(onDismissRequest={discard=false},title={Text("Save card changes?")},
        confirmButton={TextButton({discard=false;commit()}){Text("Save & exit")}},
        dismissButton={Column {
            TextButton(onBack,Modifier.testTag("player-card-discard")){Text("Discard card edits")}
            TextButton({discard=false}){Text("Keep editing")}
        }})
    BoxWithConstraints(Modifier.fillMaxSize().background(CourtQuestDesign.background).testTag("player-card-studio-screen")) {
        Spacer(Modifier.size(1.dp).testTag("player-card-save-state-$saveStatus"))
        val wide=maxWidth>maxHeight && maxWidth>=540.dp
        val large=LocalDensity.current.fontScale>1.4f
        val studioTitle = if (large || maxWidth < 410.dp) "Studio" else "Card & Uniform Studio"
        val controlsReserve = if (large) 388.dp else 350.dp
        val stageHeight = minOf(maxHeight * .54f, maxHeight - controlsReserve).coerceIn(128.dp, 540.dp)
        Column(Modifier.fillMaxSize().padding(horizontal=10.dp)) {
            Row(Modifier.fillMaxWidth().heightIn(min=52.dp),verticalAlignment=Alignment.CenterVertically) {
                IconButton({close()},Modifier.testTag("player-card-close")) {
                    Icon(Icons.AutoMirrored.Filled.ArrowBack,"Close Card Studio",tint=CourtQuestDesign.textPrimary)
                }
                Column(Modifier.weight(1f)) {
                    Text(studioTitle,style=MaterialTheme.typography.titleLarge,
                        color=CourtQuestDesign.textPrimary,maxLines=1,overflow=TextOverflow.Ellipsis,
                        modifier=Modifier.semantics{heading()})
                    if(dirty) Text("Unsaved",style=MaterialTheme.typography.labelSmall,color=CourtQuestDesign.accent,
                        modifier=Modifier.testTag("card-unsaved"))
                }
                TextButton({commit()},enabled=!saving,modifier=Modifier.heightIn(min=48.dp).testTag("player-card-save")) {
                    Text(if(saving)"Saving…" else "Save",modifier=Modifier.testTag(if(saving)"player-card-saving" else "player-card-save-label"))
                }
                Box {
                    IconButton({menu=true},Modifier.testTag("card-menu")) {
                        Icon(Icons.Default.MoreVert,"Card options",tint=CourtQuestDesign.textPrimary)
                    }
                    DropdownMenu(menu,{menu=false}) {
                        DropdownMenuItem(text={Text("Read player statistics")},onClick={menu=false;reading=true})
                        DropdownMenuItem(text={Text("Restore default edition")},onClick={
                            menu = false
                            style = PlayerCardIdentity().style
                            showingBack = false
                        },modifier=Modifier.testTag("card-reset-all"))
                    }
                }
            }
            CardStudioWorkflowTabs(
                selected="CARD",
                onSelect={ selected -> if (!saving && selected == "UNIFORM") editingUniform = true },
                modifier=Modifier.fillMaxWidth().padding(bottom=8.dp)
            )
            val preview:@Composable (Modifier)->Unit={ mod ->
                BoxWithConstraints(mod,contentAlignment=Alignment.Center) {
                    val width = minOf(maxWidth, maxHeight * PLAYER_CARD_ASPECT_RATIO)
                    CourtPlayerCard(
                        jersey, save.playerName, style, Modifier.width(width),
                        record = record, showingBack = showingBack, onFlip = { showingBack = !showingBack }
                    )
                }
            }
            val inspector:@Composable (Modifier)->Unit={ mod ->
                Column(
                    mod.verticalScroll(inspectorScroll).testTag("player-card-inspector").padding(vertical = 6.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    CardFaceControls(showingBack, { showingBack = it }, Modifier.align(Alignment.CenterHorizontally))
                    CardEditionPicker(
                        selected = style,
                        equipped = initial.style,
                        favorites = favorites,
                        favoritesOnly = favoritesOnly,
                        listState = if (favoritesOnly) favoriteEditions else allEditions,
                        enabled = !saving,
                        onFilter = { favoritesOnly = it },
                        onFavorite = { add -> favorites = if (add) favorites + style else favorites - style },
                        onSelect = { edition ->
                            if (edition != style) {
                                style = edition
                                showingBack = false
                            }
                        }
                    )
                }
            }
            if(wide) Row(Modifier.fillMaxWidth().weight(1f),horizontalArrangement=Arrangement.spacedBy(12.dp)) {
                preview(Modifier.weight(.46f).fillMaxHeight());inspector(Modifier.weight(.54f).fillMaxHeight())
            } else {
                preview(Modifier.fillMaxWidth().height(stageHeight))
                inspector(Modifier.fillMaxWidth().weight(1f))
            }
            if(error) Text("Save failed. Your edits are still here.",color=MaterialTheme.colorScheme.error,
                modifier=Modifier.semantics{liveRegion=LiveRegionMode.Polite}.testTag("player-card-save-error"))
        }
    }
}

@Composable
internal fun CardStudioWorkflowTabs(selected: String, onSelect: (String) -> Unit, modifier: Modifier = Modifier) {
    CourtQuestSegmentRail(
        labels=listOf("CARD","UNIFORM"),
        selected=selected,
        onSelect=onSelect,
        modifier=modifier,
        tagKeys=listOf("player-card-tab-card","player-card-tab-uniform"),
        reflowAtLargeText=false
    )
}
