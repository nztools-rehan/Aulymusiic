package com.auralis.music.ui.onboarding

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.*
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.waitForUpOrCancellation
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.pager.*
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.unit.IntSize
import com.auralis.music.data.datastore.*
import com.auralis.music.data.network.YouTubeLocales
import com.auralis.music.domain.model.*
import com.auralis.music.ui.components.EqualizerBars
import com.auralis.music.ui.theme.LocalReducedMotion
import com.auralis.music.ui.theme.effectiveForDrawing
import com.auralis.music.ui.screens.wrapped.WrappedBackground
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlin.math.abs

/** Interactive first-launch tour, using the actual player and lyric views for its demos. */
@Composable
fun AppTour(
    homeUiState: com.auralis.music.ui.viewmodel.HomeUiState = com.auralis.music.ui.viewmodel.HomeUiState(),
    onFinish: () -> Unit
) {
    val context = LocalContext.current
    val appearanceStore = remember { AppearanceSettingsDataStore(context) }
    val settingsStore = remember { SettingsDataStore(context) }
    val contentStore = remember { ContentSettingsDataStore(context) }
    val appearance by appearanceStore.settingsFlow.collectAsState(AppearanceSettings())
    // Previews draw exactly what the app draws: reduced effects / battery saver swap the player
    // background and blurs there, so the raw saved settings showed a background the player no longer uses.
    val drawnAppearance = appearance.effectiveForDrawing()
    val settings by settingsStore.settingsFlow.collectAsState(PlayerSettings())
    val content by contentStore.settingsFlow.collectAsState(ContentSettings())
    val scope = rememberCoroutineScope()
    val pager = rememberPagerState { 10 }
    val reduced = LocalReducedMotion.current
    val pageCaches = remember { mutableMapOf<Int, TourPageRenderCache>() }
    var navigationJob by remember { mutableStateOf<Job?>(null) }
    val intro = rememberTourIntroAnimation { pager.isScrollInProgress }
    fun moveTo(page: Int) {
        if (pager.isScrollInProgress || navigationJob?.isActive == true) return
        navigationJob = scope.launch {
            if (reduced) pager.scrollToPage(page)
            else {
                pageCaches[pager.settledPage]?.capture()
                pager.animateScrollToPage(page, animationSpec = tween(360, easing = FastOutSlowInEasing))
            }
        }
    }
    // currentPage flips at the midpoint of a swipe. Reading it in this composition
    // rebuilt all the heavy previews exactly when both pages were on screen.
    val hasPreviousPage by remember { derivedStateOf { pager.settledPage > 0 } }
    val isLastPage by remember { derivedStateOf { pager.settledPage == pager.pageCount - 1 } }
    androidx.activity.compose.BackHandler(enabled = hasPreviousPage) { moveTo(pager.settledPage - 1) }
    val ink = Color(0xFFF0F2F7)
    val accent = Color(0xFF8B7CFF)
    val titles = listOf("Mulai perjalanan musikmu.", "Putar musik tanpa ribet.", "Atur pengalaman mendengarkan.", "Tampilan yang jadi ciri khasmu.", "Suara yang pas untuk harimu.", "Lirik mengikuti irama.", "Dengarkan bersama teman.", "Kontrol sesuai keinginanmu.", "Lebih dari sekadar pemutar musik.", "Atur wilayah penemuan musik.")
    val hints = listOf("Ruang musik yang dirancang mengikuti selera dan kebiasaanmu.", "Kenali pemutar, antrean, dan kontrol musik.", "Pilih gaya pemutar yang paling nyaman digunakan.", "Atur tampilan AulyMusic sesuai seleramu.", "Sesuaikan kualitas audio dengan koneksi internet.", "Nikmati lirik yang mengikuti lagu.", "Buat sesi mendengarkan bersama teman.", "Aktifkan hanya izin dan fitur yang kamu perlukan.", "Simpan favorit dan temukan kembali musik pilihanmu.", "Wilayah dan bahasa menentukan rekomendasi awal.")
    TourBackdrop {
        // Capture the same usable window as the full player, before tour chrome takes space.
        // Insets are consumed here once, so the embedded players cannot subtract them again.
        BoxWithConstraints(Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding()) {
        val playerViewport = IntSize(constraints.maxWidth, constraints.maxHeight)
        Column(Modifier.fillMaxSize().graphicsLayer { alpha = intro.alpha }) {
            Row(Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) { Text("AULY", color = Color.White, letterSpacing = 5.sp, fontSize = 17.sp, fontWeight = FontWeight.Black); Text("MUSIKMU. RUANGMU.", color = accent, letterSpacing = 1.4.sp, fontSize = 9.sp, fontWeight = FontWeight.Bold) }
                TourTouchButton("Lewati panduan", false, accent, ink, Modifier.width(90.dp).height(38.dp), onFinish)
            }
            // Retain all ten pages: even permission checks and locale controls can
            // otherwise enter the lazy composition window halfway through a slide.
            Box(Modifier.weight(1f)) {
            HorizontalPager(state = pager, pageSpacing = 0.dp, beyondViewportPageCount = 9,
                flingBehavior = PagerDefaults.flingBehavior(pager, snapAnimationSpec = if (reduced) snap() else tween(360, easing = FastOutSlowInEasing)),
                modifier = Modifier.fillMaxSize().pointerInput(pager) {
                    // Observe the real touch down without consuming it or delaying the
                    // pager's touch-slop/velocity handling, including child controls.
                    awaitEachGesture {
                        awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
                        if (!pager.isScrollInProgress) {
                            pageCaches[pager.currentPage]?.let { cache -> scope.launch { cache.capture() } }
                        }
                        waitForUpOrCancellation(pass = PointerEventPass.Initial)
                    }
                }) { page ->
                val pageLayer = androidx.compose.ui.graphics.rememberGraphicsLayer()
                val pageCache = remember(page, pageLayer) { TourPageRenderCache(page, pageLayer) }
                DisposableEffect(pageCache) {
                    pageCaches[page] = pageCache
                    onDispose { pageCaches.remove(page); pageCache.clear() }
                }
                val nearby by remember(pager, page) { derivedStateOf { abs(pager.settledPage - page) <= 2 } }
                LaunchedEffect(pageCache, nearby, appearance, settings, content, homeUiState, playerViewport) {
                    if (nearby || !pageCache.hasImage) {
                        // Prepare unseen pages during the intro, then retain one valid
                        // image per page so quick/reversed drags never expose an empty layer.
                        if (!nearby) delay(300L + page * 60L)
                        snapshotFlow { pager.isScrollInProgress }.first { !it }
                        pageCache.capture(afterDraw = true)
                    } else pageCache.clear(keepImage = true)
                }
                val active by remember(pager, page) {
                    derivedStateOf { pager.settledPage == page && !pager.isScrollInProgress }
                }
                CompositionLocalProvider(com.auralis.music.ui.theme.LocalPreviewMotionActive provides active) {
                Column(Modifier.fillMaxSize().graphicsLayer().then(pageCache.modifier(isScrolling = { pager.isScrollInProgress }, isNearby = { abs((pager.currentPage - page) + pager.currentPageOffsetFraction) < 1.001f })).padding(horizontal = 22.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                    Spacer(Modifier.height(12.dp))
                    Text("PENGATURAN AULY  /  ${page + 1} DARI 10", fontSize = 10.sp, letterSpacing = 2.sp, fontWeight = FontWeight.Bold, color = accent, modifier = Modifier.fillMaxWidth().padding(bottom = 10.dp))
                    Text(titles[page], fontSize = 30.sp, lineHeight = 34.sp, fontWeight = FontWeight.ExtraBold, color = ink, textAlign = TextAlign.Start, modifier = Modifier.fillMaxWidth())
                    Text(hints[page], color = ink.copy(alpha = .66f), fontSize = 14.sp, textAlign = TextAlign.Start, lineHeight = 20.sp, modifier = Modifier.fillMaxWidth().padding(top = 8.dp, bottom = 14.dp))
                    Box(Modifier.fillMaxWidth().weight(1f), contentAlignment = Alignment.Center) {
                        when (page) {
                            0 -> TourIntroLogo(intro, Modifier.size(208.dp))
                            1 -> TourPlayerPreview(drawnAppearance, active, playerViewport, Modifier.fillMaxSize())
                            2 -> {
                                val themePreview = com.auralis.music.ui.screens.rememberThemePreview(appearance)
                                com.auralis.music.ui.screens.ThemePreviewCard(themePreview, Modifier.fillMaxWidth().height(170.dp))
                            }
                            3 -> TourLiquidGlassPreview(appearance, active, playerViewport, Modifier.fillMaxSize(), homeUiState)
                            4 -> Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                EqualizerBars(isPlaying = active, modifier = Modifier.size(160.dp).graphicsLayer(), color = accent, smoothMotion = true)
                                val qualityDescription = when (settings.audioQuality) {
                                    AudioQuality.HIGH, AudioQuality.AUTO -> "Best available audio\nBitrate varies by song and source"
                                    else -> settings.audioQuality.description
                                }
                                Text(qualityDescription, color = ink.copy(alpha = .65f), fontSize = 13.sp, textAlign = TextAlign.Center, modifier = Modifier.padding(top = 26.dp))
                            }
                            5 -> TourLyricsPreview(drawnAppearance, active, Modifier.fillMaxSize())
                            6 -> TourFeaturesPage(ink, Modifier.fillMaxSize())
                            7 -> TourPermissionsPage(accent, ink, Modifier.fillMaxSize())
                            8 -> TourCommunityPage(ink, Modifier.fillMaxSize())
                            else -> Icon(Icons.Rounded.Public, null, tint = accent, modifier = Modifier.size(140.dp))
                        }
                    }
                    Spacer(Modifier.height(16.dp))
                    when(page) {
                        1 -> {
                            TourChoices(PlayerDesign.entries.map { it.displayName }, appearance.playerDesign, accent, ink, columns = 3, label = {
                                when (it) { "Old player" -> "Pemutar klasik"; "New player" -> "Pemutar baru"; "Immersive player" -> "Pemutar imersif"; else -> it }
                            }) { value -> scope.launch {
                                appearanceStore.updateSettings(appearance.copy(playerDesign = value, newPlayerDesign = value != "Old player"))
                            } }
                        }
                        2 -> {
                            val themeKeys = listOf("Dark Mode", "Pure AMOLED Black")
                            val selectedTheme = if (appearance.appTheme.equals("Pure AMOLED Black", true) || appearance.appTheme.equals("AMOLED", true)) "Pure AMOLED Black" else "Dark Mode"
                            TourChoices(themeKeys, selectedTheme, accent, ink, columns = 2,
                                label = { if (it == "Dark Mode") "Gelap" else "Hitam AMOLED" }) { value ->
                                scope.launch { appearanceStore.updateSettings(appearance.copy(appTheme = value)) }
                            }
                        }
                        3 -> TourChoices(listOf("Solid (default)", "Glass", "Frost", "Light Glass"),
                            when {
                                !appearance.liquidGlass -> "Solid (default)"
                                appearance.lightGlass -> "Light Glass"
                                appearance.frostGlass -> "Frost"
                                else -> "Glass"
                            },
                            accent, ink, columns = 2, label = { when (it) {
                                "Solid (default)" -> "Solid (bawaan)"; "Glass" -> "Kaca"; "Frost" -> "Buram"; "Light Glass" -> "Kaca terang"; else -> it
                            } }) { value ->
                            scope.launch {
                                appearanceStore.updateSettings(appearance.copy(
                                    liquidGlass = value != "Solid (default)",
                                    frostGlass = value == "Frost",
                                    lightGlass = value == "Light Glass"
                                ))
                            }
                        }
                        4 -> TourChoices(AudioQuality.entries.map { it.displayName }, settings.audioQuality.displayName, accent, ink, columns = 2,
                            label = { value -> when (AudioQuality.entries.first { it.displayName == value }.name.lowercase().replace("_", " ")) { "low" -> "Rendah"; "medium" -> "Sedang"; "high" -> "Tinggi"; "very high" -> "Sangat tinggi"; "auto" -> "Otomatis"; else -> value } }) { value -> scope.launch { settingsStore.setAudioQuality(AudioQuality.entries.first { it.displayName == value }) } }
                        5 -> TourChoices(LyricsAnimationMode.entries.map { it.displayName }, appearance.lyricsAnimation, accent, ink, columns = 4,
                            label = { when (it) {
                                "None" -> "Nonaktif"; "Fade" -> "Memudar"; "Apple Music (Letter by Letter)" -> "Per huruf"
                                "Spicy Lyrics" -> "Lirik Spicy"; "Auly Flow" -> "Auly Flow"; else -> it
                            } }) { value -> scope.launch { appearanceStore.updateSettings(appearance.copy(lyricsAnimation = value)) } }
                        9 -> {
                            LocaleChoice("Wilayah musik", YouTubeLocales.countries, content.contentCountry, accent, ink) { value -> scope.launch { contentStore.update { it.copy(contentCountry = value) } } }
                            Spacer(Modifier.height(8.dp))
                            LocaleChoice("Bahasa konten", YouTubeLocales.languages, content.contentLanguage, accent, ink) { value -> scope.launch { contentStore.update { it.copy(contentLanguage = value) } } }
                        }
                    }
                    Spacer(Modifier.height(8.dp))
                }
            }
            }
            }
            Column(Modifier.fillMaxWidth().padding(horizontal = 22.dp, vertical = 12.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                    repeat(pager.pageCount) { index ->
                        Box(Modifier.weight(1f).height(3.dp).graphicsLayer {
                            val proximity = (1f - abs((pager.currentPage - index) + pager.currentPageOffsetFraction)).coerceIn(0f, 1f)
                            alpha = .18f + .82f * proximity
                            scaleY = if (proximity > .5f) 1.8f else 1f
                        }.clip(RoundedCornerShape(4.dp)).background(if (index <= pager.settledPage) accent else ink.copy(alpha = .22f)))
                    }
                }
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    if (hasPreviousPage) TourTouchButton("Kembali", false, accent, ink, Modifier.weight(1f).height(48.dp)) { moveTo(pager.settledPage - 1) }
                    TourTouchButton(if (isLastPage) "Mulai dengarkan  →" else "Lanjutkan  →", true, accent, ink, Modifier.weight(if (hasPreviousPage) 1.5f else 1f).height(50.dp)) {
                        if (isLastPage) onFinish() else moveTo(pager.settledPage + 1)
                    }
                }
            }
        }
        }
    }
}

/** Shared press/release spring so every tour control responds while the finger is down. */
@Composable
internal fun TourTouchButton(text: String, selected: Boolean, accent: Color, ink: Color,
    modifier: Modifier = Modifier, onClick: () -> Unit) {
    val interactions = remember { MutableInteractionSource() }
    val pressed by interactions.collectIsPressedAsState()
    val reduced = LocalReducedMotion.current
    val haptic = LocalHapticFeedback.current
    val scale by animateFloatAsState(if (pressed && !reduced) .93f else 1f,
        animationSpec = if (reduced) snap() else spring(dampingRatio = if (pressed) .8f else .48f, stiffness = 450f), label = "tour press")
    val rotation by animateFloatAsState(if (pressed && !reduced) -1.4f else 0f,
        animationSpec = if (reduced) snap() else spring(dampingRatio = .42f, stiffness = 400f), label = "tour wobble")
    val fill by animateColorAsState(if (selected) accent else ink.copy(alpha = .05f), tween(if (reduced) 0 else 180), label = "tour selection")
    val corner by animateDpAsState(if (selected) 7.dp else 25.dp,
        animationSpec = if (reduced) snap() else spring(dampingRatio = .78f, stiffness = 300f), label = "tour selection shape")
    val shape = RoundedCornerShape(corner)
    Box(modifier.graphicsLayer { scaleX = scale; scaleY = scale; rotationZ = rotation }
        .clip(shape).background(fill).border(1.dp, if (selected) accent else ink.copy(alpha = .14f), shape)
        .selectable(selected = selected, interactionSource = interactions, indication = null, role = Role.Button,
            onClick = { haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove); onClick() })
        .padding(horizontal = 6.dp, vertical = 6.dp), contentAlignment = Alignment.Center) {
        Text(text, color = if (selected) Color(0xFF21192C) else ink, fontSize = 11.sp,
            lineHeight = 14.sp, fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium, textAlign = TextAlign.Center, maxLines = 2)
    }
}

@Composable
private fun TourChoices(values: List<String>, selected: String, accent: Color, ink: Color,
    columns: Int, label: (String) -> String = { it }, onSelect: (String) -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(7.dp), modifier = Modifier.fillMaxWidth()) {
        values.chunked(columns).forEach { row ->
            Row(horizontalArrangement = Arrangement.spacedBy(7.dp)) {
                row.forEach { value -> TourTouchButton(label(value), value == selected, accent, ink, Modifier.weight(1f).height(47.dp)) { onSelect(value) } }
                repeat(columns - row.size) { Spacer(Modifier.weight(1f)) }
            }
        }
    }
}

@Composable
private fun LocaleChoice(label: String, choices: Map<String, String>, selected: String, accent: Color, ink: Color, onSelect: (String) -> Unit) {
    var open by remember { mutableStateOf(false) }
    TourTouchButton("$label: ${choices[selected] ?: "Bawaan (Indonesia)"}", false, accent, ink, Modifier.fillMaxWidth().height(46.dp)) { open = true }
    if (open) AlertDialog(onDismissRequest = { open = false }, title = { Text(label) }, text = {
        androidx.compose.foundation.lazy.LazyColumn(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            item { TourTouchButton("Bawaan (Indonesia)", selected == if (label == "Wilayah musik") "ID" else "id", accent, MaterialTheme.colorScheme.onSurface, Modifier.fillMaxWidth().height(44.dp)) { onSelect(if (label == "Wilayah musik") "ID" else "id"); open = false } }
            choices.forEach { (code, name) -> item(key = code) { TourTouchButton(name, code == selected, accent, MaterialTheme.colorScheme.onSurface, Modifier.fillMaxWidth().height(44.dp)) { onSelect(code); open = false } } }
        }
    }, confirmButton = { TourTouchButton("Tutup", false, accent, MaterialTheme.colorScheme.onSurface, Modifier.width(80.dp).height(40.dp)) { open = false } })
}
