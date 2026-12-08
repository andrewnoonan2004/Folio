package com.droid.folio.ui.reader

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.Remove
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.input.pointer.PointerIcon
import androidx.compose.ui.input.pointer.pointerHoverIcon
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.droid.folio.data.ReaderFontFamily
import com.droid.folio.data.ReaderSettings
import com.droid.folio.data.ReadingLayoutMode
import com.droid.folio.ui.components.FolioTooltipIconButton
import com.droid.folio.ui.theme.PageTheme
import com.droid.folio.ui.theme.resolvePagePalette
import kotlin.math.roundToInt

/**
 * Minimalist Material 3 Expressive reading appearance panel:
 * 8 calibrated page color modes, dynamic wallpaper accent toggle, typography, and layout controls.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun AppearancePanelContent(
    settings: ReaderSettings,
    onSelectPageTheme: (PageTheme) -> Unit,
    onToggleDynamicAccent: (Boolean) -> Unit,
    onSelectFontFamily: (ReaderFontFamily) -> Unit,
    onSelectLayoutMode: (ReadingLayoutMode) -> Unit,
    onFontSizeChange: (Float) -> Unit,
    onLineHeightChange: (Float) -> Unit,
    onMarginChange: (Float) -> Unit,
    onJustifiedChange: (Boolean) -> Unit,
    onClose: (() -> Unit)? = null,
    modifier: Modifier = Modifier,
) {
    val systemDark = isSystemInDarkTheme()
    val colorScheme = MaterialTheme.colorScheme

    Column(
        modifier = modifier
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp, vertical = 16.dp),
        verticalArrangement = Arrangement.spacedBy(18.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = "Appearance",
                style = MaterialTheme.typography.titleLarge,
                modifier = Modifier.weight(1f),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            if (onClose != null) {
                FolioTooltipIconButton(
                    tooltip = "Close appearance",
                    icon = Icons.Outlined.Close,
                    contentDescription = "Close appearance",
                    onClick = onClose,
                )
            }
        }

        // Page color swatches
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text(
                text = "Page Color",
                style = MaterialTheme.typography.labelLarge,
                color = colorScheme.onSurfaceVariant,
            )
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                PageTheme.entries.forEach { theme ->
                    val palette = resolvePagePalette(theme, colorScheme, systemDark)
                    val selected = settings.pageTheme == theme
                    val interaction = remember { MutableInteractionSource() }

                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(4.dp),
                        modifier = Modifier
                            .clip(RoundedCornerShape(14.dp))
                            .clickable(
                                interactionSource = interaction,
                                indication = null,
                                role = Role.RadioButton,
                                onClick = { onSelectPageTheme(theme) },
                            )
                            .minimumInteractiveComponentSize()
                            .defaultMinSize(minWidth = 64.dp, minHeight = 64.dp)
                            .pointerHoverIcon(PointerIcon.Hand)
                            .padding(4.dp)
                            .semantics { contentDescription = "Page color ${theme.displayName}" },
                    ) {
                        Surface(
                            modifier = Modifier.size(48.dp),
                            shape = CircleShape,
                            color = palette.background,
                            border = BorderStroke(
                                width = if (selected) 3.dp else 1.dp,
                                color = if (selected) colorScheme.primary else colorScheme.outlineVariant,
                            ),
                            tonalElevation = if (selected) 4.dp else 0.dp,
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                if (selected) {
                                    Icon(
                                        imageVector = Icons.Outlined.Check,
                                        contentDescription = null,
                                        tint = colorScheme.primary,
                                        modifier = Modifier.size(18.dp),
                                    )
                                } else {
                                    Text(
                                        text = "Aa",
                                        style = MaterialTheme.typography.titleMedium,
                                        color = palette.onBackground,
                                        fontWeight = FontWeight.Medium,
                                    )
                                }
                            }
                        }
                        Text(
                            text = theme.shortLabel,
                            style = MaterialTheme.typography.labelMedium,
                            color = if (selected) colorScheme.primary else colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            softWrap = false,
                        )
                    }
                }
            }
        }

        // Dynamic wallpaper accent toggle
        Surface(
            shape = RoundedCornerShape(16.dp),
            color = colorScheme.surfaceContainerHigh,
            modifier = Modifier
                .fillMaxWidth()
                .defaultMinSize(minHeight = 56.dp)
                .clip(RoundedCornerShape(16.dp))
                .toggleable(
                    value = settings.useDynamicWallpaperAccent,
                    role = Role.Switch,
                    onValueChange = onToggleDynamicAccent,
                )
                .pointerHoverIcon(PointerIcon.Hand),
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Wallpaper Accent Colors",
                        style = MaterialTheme.typography.titleMedium,
                    )
                    Text(
                        text = "Adapt Material 3 accents to your wallpaper",
                        style = MaterialTheme.typography.bodyMedium,
                        color = colorScheme.onSurfaceVariant,
                    )
                }
                Spacer(Modifier.width(12.dp))
                Switch(
                    checked = settings.useDynamicWallpaperAccent,
                    onCheckedChange = null,
                )
            }
        }

        // Reading layout mode
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(
                text = "Reading Layout",
                style = MaterialTheme.typography.labelLarge,
                color = colorScheme.onSurfaceVariant,
            )
            SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                ReadingLayoutMode.entries.forEachIndexed { idx, mode ->
                    SegmentedButton(
                        selected = settings.readingLayoutMode == mode,
                        onClick = { onSelectLayoutMode(mode) },
                        shape = SegmentedButtonDefaults.itemShape(
                            index = idx,
                            count = ReadingLayoutMode.entries.size,
                        ),
                        modifier = Modifier.defaultMinSize(minHeight = 48.dp),
                    ) {
                        Text(
                            text = mode.label,
                            maxLines = 1,
                            softWrap = false,
                        )
                    }
                }
            }
        }

        // Font family
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(
                text = "Typeface",
                style = MaterialTheme.typography.labelLarge,
                color = colorScheme.onSurfaceVariant,
            )
            SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                ReaderFontFamily.entries.forEachIndexed { idx, family ->
                    val composeFamily = when (family) {
                        ReaderFontFamily.SERIF -> FontFamily.Serif
                        ReaderFontFamily.SANS_SERIF -> FontFamily.SansSerif
                        ReaderFontFamily.MONOSPACE -> FontFamily.Monospace
                    }
                    SegmentedButton(
                        selected = settings.fontFamily == family,
                        onClick = { onSelectFontFamily(family) },
                        shape = SegmentedButtonDefaults.itemShape(
                            index = idx,
                            count = ReaderFontFamily.entries.size,
                        ),
                        modifier = Modifier.defaultMinSize(minHeight = 48.dp),
                    ) {
                        Text(
                            text = family.label,
                            fontFamily = composeFamily,
                            maxLines = 1,
                            softWrap = false,
                        )
                    }
                }
            }
        }

        // Font size stepper + slider
        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = "Text Size",
                    style = MaterialTheme.typography.labelLarge,
                    color = colorScheme.onSurfaceVariant,
                    modifier = Modifier.weight(1f),
                )
                FolioTooltipIconButton(
                    tooltip = "Decrease font size",
                    icon = Icons.Outlined.Remove,
                    contentDescription = "Decrease font size",
                    onClick = { onFontSizeChange((settings.fontSizeSp - 1f).coerceAtLeast(14f)) },
                )
                Text(
                    text = "${settings.fontSizeSp.roundToInt()} sp",
                    style = MaterialTheme.typography.labelLarge.copy(fontFeatureSettings = "tnum"),
                    modifier = Modifier.padding(horizontal = 6.dp),
                )
                FolioTooltipIconButton(
                    tooltip = "Increase font size",
                    icon = Icons.Outlined.Add,
                    contentDescription = "Increase font size",
                    onClick = { onFontSizeChange((settings.fontSizeSp + 1f).coerceAtMost(30f)) },
                )
            }
            Slider(
                value = settings.fontSizeSp,
                onValueChange = onFontSizeChange,
                valueRange = 14f..30f,
            )
        }

        // Line spacing
        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = "Line Spacing",
                    style = MaterialTheme.typography.labelLarge,
                    color = colorScheme.onSurfaceVariant,
                    modifier = Modifier.weight(1f),
                )
                Text(
                    text = String.format("%.2fx", settings.lineHeightMultiplier),
                    style = MaterialTheme.typography.labelLarge.copy(fontFeatureSettings = "tnum"),
                )
            }
            Slider(
                value = settings.lineHeightMultiplier,
                onValueChange = onLineHeightChange,
                valueRange = 1.2f..2.0f,
            )
        }

        // Margins
        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = "Page Margins",
                    style = MaterialTheme.typography.labelLarge,
                    color = colorScheme.onSurfaceVariant,
                    modifier = Modifier.weight(1f),
                )
                Text(
                    text = "${settings.horizontalMarginDp.roundToInt()} dp",
                    style = MaterialTheme.typography.labelLarge.copy(fontFeatureSettings = "tnum"),
                )
            }
            Slider(
                value = settings.horizontalMarginDp,
                onValueChange = onMarginChange,
                valueRange = 16f..72f,
            )
        }

        // Justify toggle
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .defaultMinSize(minHeight = 52.dp)
                .clip(RoundedCornerShape(12.dp))
                .toggleable(
                    value = settings.textJustified,
                    role = Role.Switch,
                    onValueChange = onJustifiedChange,
                )
                .pointerHoverIcon(PointerIcon.Hand)
                .padding(horizontal = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = "Justify Paragraphs",
                style = MaterialTheme.typography.bodyLarge,
                modifier = Modifier.weight(1f),
            )
            Switch(
                checked = settings.textJustified,
                onCheckedChange = null,
            )
        }
    }
}
