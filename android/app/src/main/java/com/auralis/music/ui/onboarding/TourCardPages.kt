package com.auralis.music.ui.onboarding

import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import com.auralis.music.ui.components.AuralisSwitch
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.clickable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.auralis.music.ui.theme.LocalReducedMotion

internal const val AULY_GITHUB_URL = "https://github.com/nztools-rehan/Aulymusiic"
internal const val AULY_LICENSE_URL = "$AULY_GITHUB_URL/blob/main/LICENSE"
internal const val AULY_ISSUES_URL = "$AULY_GITHUB_URL/issues"


/** Trailing control of a tour card: a chevron for links, a switch for permissions, or nothing. */
internal sealed interface TourCardTrailing {
    data object Chevron : TourCardTrailing
    data object None : TourCardTrailing
    data class Toggle(val checked: Boolean) : TourCardTrailing
}

internal data class TourCard(
    val icon: ImageVector,
    val tile: Color,
    val title: String,
    val subtitle: String,
    val trailing: TourCardTrailing = TourCardTrailing.Chevron,
    val onClick: (() -> Unit)? = null,
)

/** Pastel icon tiles; their icons use a dark tint of the same hue. */
internal object TourTiles {
    val Yellow = Color(0xFFFFF09A)
    val Blue = Color(0xFF7FD3FF)
    val Indigo = Color(0xFFB8BFFF)
    val Pink = Color(0xFFFFA8E4)
    val Coral = Color(0xFFFFB2A6)
    val Orange = Color(0xFFFFB37A)
    val Green = Color(0xFF8EDF94)
    val Lavender = Color(0xFFC9B8FF)
}

/** A grouped list: large outer corners, tight joins between cards. */
@Composable
internal fun TourCardList(cards: List<TourCard>, ink: Color, modifier: Modifier = Modifier, footer: String? = null) {
    LazyColumn(modifier, verticalArrangement = Arrangement.spacedBy(3.dp), contentPadding = PaddingValues(vertical = 8.dp)) {
        itemsIndexed(cards, key = { _, card -> card.title }) { index, card ->
            val top = if (index == 0) 24.dp else 6.dp
            val bottom = if (index == cards.lastIndex) 24.dp else 6.dp
            TourCardRow(card, ink, RoundedCornerShape(top, top, bottom, bottom))
        }
        if (footer != null) item {
            Text(footer, color = ink.copy(alpha = .5f), fontSize = 12.sp, lineHeight = 18.sp,
                modifier = Modifier.padding(horizontal = 6.dp, vertical = 12.dp))
        }
    }
}

@Composable
private fun TourCardRow(card: TourCard, ink: Color, shape: RoundedCornerShape) {
    val interactions = remember { MutableInteractionSource() }
    val pressed by interactions.collectIsPressedAsState()
    val reduced = LocalReducedMotion.current
    val haptic = LocalHapticFeedback.current
    val scale by animateFloatAsState(if (pressed && !reduced) .97f else 1f,
        animationSpec = if (reduced) snap() else spring(dampingRatio = if (pressed) .8f else .5f, stiffness = 500f), label = "tour card press")
    val click = card.onClick
    val trailing = card.trailing
    val interactive = when {
        click == null -> Modifier
        trailing is TourCardTrailing.Toggle -> Modifier.toggleable(trailing.checked, interactions, null, role = Role.Switch) {
            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove); click()
        }
        else -> Modifier.clickable(interactions, null, role = Role.Button) {
            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove); click()
        }
    }
    Row(Modifier.fillMaxWidth().graphicsLayer { scaleX = scale; scaleY = scale }.clip(shape)
        .background(ink.copy(alpha = if (pressed) .11f else .075f)).then(interactive)
        .padding(horizontal = 16.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(16.dp)) {
        Box(Modifier.size(50.dp).clip(RoundedCornerShape(15.dp)).background(card.tile), contentAlignment = Alignment.Center) {
            Icon(card.icon, null, tint = darkTint(card.tile), modifier = Modifier.size(26.dp))
        }
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(card.title, color = ink, fontSize = 16.sp, fontWeight = FontWeight.SemiBold)
            Text(card.subtitle, color = ink.copy(alpha = .62f), fontSize = 13.sp, lineHeight = 18.sp)
        }
        when (trailing) {
            TourCardTrailing.Chevron -> Icon(Icons.AutoMirrored.Rounded.KeyboardArrowRight, null, tint = ink.copy(alpha = .7f), modifier = Modifier.size(24.dp))
            is TourCardTrailing.Toggle -> AuralisSwitch(
                trailing.checked, onCheckedChange = null, accent = card.tile,
                foreground = ink, interactionSource = interactions, enabled = click != null
            )
            TourCardTrailing.None -> Unit
        }
    }
}

private fun darkTint(tile: Color): Color = Color(
    red = tile.red * .32f, green = tile.green * .28f, blue = tile.blue * .3f, alpha = 1f)

internal fun Context.openTourLink(url: String) {
    runCatching {
        startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
    }
}

/** Fitur utama AulyMusic. */
@Composable
internal fun TourFeaturesPage(ink: Color, modifier: Modifier = Modifier) {
    val context = LocalContext.current
    val cards = remember(context) {
        listOf(
            TourCard(Icons.Rounded.FormatAlignCenter, TourTiles.Pink, "Lirik tersinkron",
                "Ikuti lirik lagu dengan sinkronisasi yang nyaman.", TourCardTrailing.None),
            TourCard(Icons.Rounded.Download, TourTiles.Green, "Putar offline",
                "Unduh lagu atau playlist, lalu putar kapan saja tanpa internet.", TourCardTrailing.None),
            TourCard(Icons.Rounded.Hd, TourTiles.Orange, "Kualitas audio",
                "Pilih kualitas streaming dan unduhan sesuai perangkatmu.", TourCardTrailing.None),
            TourCard(Icons.Rounded.Update, TourTiles.Blue, "Pembaruan AulyMusic",
                "Dapatkan fitur dan perbaikan terbaru dari AulyMusic.", TourCardTrailing.None),
            TourCard(Icons.Rounded.Gavel, TourTiles.Indigo, "Lisensi",
                "GNU General Public Lisensi v3.0", TourCardTrailing.None),
            TourCard(Icons.Rounded.Code, TourTiles.Lavender, "Kode sumber",
                "Repositori resmi AulyMusic.", TourCardTrailing.None),
        )
    }
    TourCardList(cards, ink, modifier)
}

/** Hubungi pengembang dan lihat proyek AulyMusic. */
@Composable
internal fun TourCommunityPage(ink: Color, modifier: Modifier = Modifier) {
    val context = LocalContext.current
    val cards = remember(context) {
        listOf(
            TourCard(Icons.Rounded.Star, TourTiles.Yellow, "Star on Kode sumber",
                "Lihat kode sumber dan perkembangan aplikasi.") { context.openTourLink(AULY_GITHUB_URL) },
            TourCard(Icons.Rounded.Forum, TourTiles.Indigo, "Laporkan masalah",
                "Kirim laporan bug atau usulan fitur.") { context.openTourLink(AULY_ISSUES_URL) },
            TourCard(Icons.Rounded.Code, TourTiles.Coral, "Pengembang",
                "Dikembangkan oleh Rayhan Dev.", TourCardTrailing.None),
        )
    }
    TourCardList(cards, ink, modifier,
        footer = "AulyMusic dikembangkan oleh Rayhan Dev.")
}
