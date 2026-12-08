package com.example.jatrilrun.ui.challenge.components

import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.*
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.*
import androidx.compose.ui.draw.*
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.*
import com.example.jatrilrun.ui.theme.*
import com.example.jatrilrun.ui.challenge.model.RunEvent

@Composable
fun ChallengeHeader(title: String, onBack: () -> Unit, modifier: Modifier = Modifier) {
    Row(modifier.fillMaxWidth().height(64.dp).background(JrWhite).padding(horizontal = JrDimens.ScreenMargin), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(JrSpacing.S12)) {
        Box(Modifier.size(44.dp).clip(JrShapes.Pill).background(JatrilrunTheme.colors.backgroundPrimary).clickable(onClick = onBack), contentAlignment = Alignment.Center) {
            // Replace with your existing back icon drawable, if available.
            Text("‹", style = JatrilrunTheme.typography.heading, color = JatrilrunTheme.colors.textPrimary)
        }
        Text(title, style = JatrilrunTheme.typography.subheading, color = JatrilrunTheme.colors.textPrimary)
    }
}

@Composable
fun ChallengeSearchField(value: String, onValueChange: (String) -> Unit, modifier: Modifier = Modifier, placeholder: String = "Cari event atau kota", readOnly: Boolean = false, onClick: (() -> Unit)? = null) {
    Row(modifier.height(JrDimens.ControlHeight).clip(JrShapes.Medium).background(JatrilrunTheme.colors.backgroundSubtle).border(JrDimens.BorderWidth, JrBorder, JrShapes.Medium).then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier).padding(horizontal = JrSpacing.S16), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(JrSpacing.S12)) {
        // Swap this glyph with the search icon already present in your project.
        Text("⌕", style = JatrilrunTheme.typography.heading, color = JatrilrunTheme.colors.textSecondary)
        BasicTextField(value = value, onValueChange = onValueChange, readOnly = readOnly, singleLine = true, textStyle = JatrilrunTheme.typography.body.copy(color = JatrilrunTheme.colors.textPrimary), modifier = Modifier.weight(1f), decorationBox = { inner -> Box { if (value.isEmpty()) Text(placeholder, style = JatrilrunTheme.typography.body, color = JatrilrunTheme.colors.textSecondary); inner() } })
    }
}

@Composable
fun ChallengeFilterChip(label: String, selected: Boolean, onClick: () -> Unit, modifier: Modifier = Modifier) {
    val colors = JatrilrunTheme.colors
    Box(modifier.height(44.dp).clip(JrShapes.Pill).background(if (selected) colors.secondaryAccent else colors.backgroundPrimary).border(1.dp, if (selected) colors.actionPrimary else JrBorder, JrShapes.Pill).clickable(onClick = onClick).padding(horizontal = JrSpacing.S12), contentAlignment = Alignment.Center) {
        Text(label, style = JatrilrunTheme.typography.label, color = if (selected) colors.textBrand else colors.textSecondary, maxLines = 1)
    }
}

@Composable
fun ChallengeStatusBadge(label: String = "Pendaftaran buka", isOpen: Boolean = true) {
    Box(Modifier.clip(JrShapes.Pill).background(if (isOpen) JrPeach else JrSand).padding(horizontal = JrSpacing.S8, vertical = 6.dp)) {
        Text(if (isOpen) label else "Pendaftaran penuh", style = JatrilrunTheme.typography.caption, color = if (isOpen) JrTextBrand else JrTextSecondary)
    }
}

@Composable
fun ChallengeEventCard(event: RunEvent, onClick: (RunEvent) -> Unit, modifier: Modifier = Modifier, featured: Boolean = true, showBadge: Boolean = true, mediaHeight: Dp = 168.dp) {
    val base = modifier.fillMaxWidth().shadow(JrElevation.Card, JrShapes.Large).clip(JrShapes.Large).background(JrWhite).border(1.dp, JrBorder.copy(alpha = .65f), JrShapes.Large).clickable { onClick(event) }
    if (featured) {
        Column(base) {
            Image(painterResource(event.image), contentDescription = "Foto ${event.title}", modifier = Modifier.fillMaxWidth().height(mediaHeight).clip(JrShapes.Medium), contentScale = ContentScale.Crop)
            Column(Modifier.padding(JrSpacing.S16), verticalArrangement = Arrangement.spacedBy(JrSpacing.S8)) {
                if (showBadge) ChallengeStatusBadge(isOpen = event.registrationOpen)
                Text(event.title, style = JatrilrunTheme.typography.subheading, color = JrBlack)
                Text(event.dateLocation, style = JatrilrunTheme.typography.caption, color = JrTextSecondary)
                Text(event.distances, style = JatrilrunTheme.typography.caption, color = JrTextSecondary)
                Text(event.price, style = JatrilrunTheme.typography.label, color = JrTextBrand)
            }
        }
    } else {
        Row(base.height(130.dp), verticalAlignment = Alignment.CenterVertically) {
            Image(painterResource(event.image), contentDescription = null, modifier = Modifier.width(118.dp).fillMaxHeight(), contentScale = ContentScale.Crop)
            Column(Modifier.weight(1f).padding(JrSpacing.S12), verticalArrangement = Arrangement.spacedBy(JrSpacing.S4)) {
                Text(event.title, style = JatrilrunTheme.typography.label, maxLines = 2, overflow = TextOverflow.Ellipsis, color = JrBlack)
                Text(event.dateLocation, style = JatrilrunTheme.typography.caption, maxLines = 1, overflow = TextOverflow.Ellipsis, color = JrTextSecondary)
                Text(event.distances, style = JatrilrunTheme.typography.caption, maxLines = 1, color = JrTextSecondary)
                Text(event.price, style = JatrilrunTheme.typography.caption, color = JrTextBrand)
            }
        }
    }
}

@Composable
fun ChallengeSectionHeading(title: String, action: String? = null, onAction: () -> Unit = {}) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
        Text(title, style = JatrilrunTheme.typography.subheading, color = JrBlack)
        if (action != null) Box(Modifier.defaultMinSize(minHeight = 44.dp).clickable(onClick = onAction), contentAlignment = Alignment.Center) { Text(action, style = JatrilrunTheme.typography.label, color = JrTextBrand) }
    }
}

@Composable
fun ChallengeActionButton(text: String, onClick: () -> Unit, primary: Boolean = true, modifier: Modifier = Modifier) {
    Box(modifier.fillMaxWidth().height(JrDimens.ControlHeight).clip(JrShapes.Medium).background(if (primary) JrOrange else JrSurface).clickable(onClick = onClick), contentAlignment = Alignment.Center) {
        Text(text, style = JatrilrunTheme.typography.label, color = if (primary) JrWhite else JrTextBrand)
    }
}

@Composable
fun ChallengeSurfaceCard(modifier: Modifier = Modifier, content: @Composable ColumnScope.() -> Unit) {
    Column(modifier.fillMaxWidth().shadow(JrElevation.Card, JrShapes.Large).clip(JrShapes.Large).background(JrWhite).border(1.dp, JrBorder.copy(alpha = .65f), JrShapes.Large).padding(JrSpacing.S16), verticalArrangement = Arrangement.spacedBy(JrSpacing.S12), content = content)
}
