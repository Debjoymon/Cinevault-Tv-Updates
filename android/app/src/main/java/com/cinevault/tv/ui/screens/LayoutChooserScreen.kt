package com.cinevault.tv.ui.screens

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Movie
import androidx.compose.material.icons.filled.Smartphone
import androidx.compose.material.icons.filled.Tv
import androidx.compose.material3.Icon
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.cinevault.tv.ui.components.CineInteractiveSurface
import com.cinevault.tv.ui.theme.AppLayoutMode
import com.cinevault.tv.ui.theme.CineAccentRed
import com.cinevault.tv.ui.theme.CineBorder
import com.cinevault.tv.ui.theme.CineCard
import com.cinevault.tv.ui.theme.CineObsidian
import com.cinevault.tv.ui.theme.CineSurface
import com.cinevault.tv.ui.theme.CineTextPrimary
import com.cinevault.tv.ui.theme.CineTextSecondary

@Composable
fun LayoutChooserScreen(
    recommendedMode: AppLayoutMode,
    initialRememberChoice: Boolean,
    onSelectMode: (AppLayoutMode, Boolean) -> Unit
) {
    var rememberChoice by remember { mutableStateOf(initialRememberChoice) }
    val mobileFocusRequester = remember { FocusRequester() }
    val tvFocusRequester = remember { FocusRequester() }

    LaunchedEffect(recommendedMode) {
        runCatching {
            if (recommendedMode == AppLayoutMode.TV) {
                tvFocusRequester.requestFocus()
            } else {
                mobileFocusRequester.requestFocus()
            }
        }
    }

    BoxWithConstraints(
        modifier = Modifier
            .fillMaxSize()
            .background(CineObsidian)
            .background(
                Brush.radialGradient(
                    colors = listOf(CineAccentRed.copy(alpha = 0.16f), CineObsidian)
                )
            )
            .statusBarsPadding()
            .navigationBarsPadding()
    ) {
        val isWide = maxWidth >= 680.dp

        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = if (isWide) 48.dp else 20.dp, vertical = 28.dp)
        ) {
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .size(64.dp)
                    .clip(CircleShape)
                    .background(CineAccentRed.copy(alpha = 0.16f))
                    .border(1.dp, CineAccentRed.copy(alpha = 0.55f), CircleShape)
            ) {
                Icon(Icons.Default.Movie, contentDescription = null, tint = CineAccentRed, modifier = Modifier.size(32.dp))
            }

            Spacer(modifier = Modifier.height(16.dp))

            Text(
                text = "Choose Your CineVault Layout",
                color = CineTextPrimary,
                fontSize = if (isWide) 30.sp else 24.sp,
                fontFamily = FontFamily.Serif,
                fontWeight = FontWeight.Bold,
                textAlign = TextAlign.Center
            )

            Spacer(modifier = Modifier.height(8.dp))

            Text(
                text = "Pick touch-first controls for phones and tablets, or 10-foot D-pad navigation for Android TV. You can switch anytime in Settings.",
                color = CineTextSecondary,
                fontSize = 14.sp,
                textAlign = TextAlign.Center,
                modifier = Modifier.widthIn(max = 560.dp)
            )

            Spacer(modifier = Modifier.height(28.dp))

            if (isWide) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(22.dp),
                    modifier = Modifier.widthIn(max = 820.dp)
                ) {
                    LayoutOptionCard(
                        title = "Mobile Touch",
                        subtitle = "Bottom navigation bar, portrait & landscape rotation, tap & double-tap seek controls, and compact poster grids.",
                        icon = Icons.Default.Smartphone,
                        isRecommended = recommendedMode == AppLayoutMode.MOBILE,
                        onClick = { onSelectMode(AppLayoutMode.MOBILE, rememberChoice) },
                        modifier = Modifier
                            .weight(1f)
                            .focusRequester(mobileFocusRequester)
                    )
                    LayoutOptionCard(
                        title = "Android TV",
                        subtitle = "10-foot widescreen D-pad UI, collapsible navigation rail, luminous focus borders, and Watch Next home-screen sync.",
                        icon = Icons.Default.Tv,
                        isRecommended = recommendedMode == AppLayoutMode.TV,
                        onClick = { onSelectMode(AppLayoutMode.TV, rememberChoice) },
                        modifier = Modifier
                            .weight(1f)
                            .focusRequester(tvFocusRequester)
                    )
                }
            } else {
                Column(
                    verticalArrangement = Arrangement.spacedBy(16.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    LayoutOptionCard(
                        title = "Mobile Touch",
                        subtitle = "Bottom navigation bar, portrait & landscape rotation, tap & double-tap seek controls, and compact poster grids.",
                        icon = Icons.Default.Smartphone,
                        isRecommended = recommendedMode == AppLayoutMode.MOBILE,
                        onClick = { onSelectMode(AppLayoutMode.MOBILE, rememberChoice) },
                        modifier = Modifier
                            .fillMaxWidth()
                            .focusRequester(mobileFocusRequester)
                    )
                    LayoutOptionCard(
                        title = "Android TV",
                        subtitle = "10-foot widescreen D-pad UI, collapsible navigation rail, luminous focus borders, and Watch Next home-screen sync.",
                        icon = Icons.Default.Tv,
                        isRecommended = recommendedMode == AppLayoutMode.TV,
                        onClick = { onSelectMode(AppLayoutMode.TV, rememberChoice) },
                        modifier = Modifier
                            .fillMaxWidth()
                            .focusRequester(tvFocusRequester)
                    )
                }
            }

            Spacer(modifier = Modifier.height(22.dp))

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                modifier = Modifier
                    .clip(RoundedCornerShape(50))
                    .background(CineCard)
                    .border(1.dp, CineBorder, RoundedCornerShape(50))
                    .clickable { rememberChoice = !rememberChoice }
                    .padding(horizontal = 18.dp, vertical = 8.dp)
            ) {
                Text(
                    text = "Remember my choice on this device",
                    color = CineTextPrimary,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Medium
                )
                Switch(
                    checked = rememberChoice,
                    onCheckedChange = { rememberChoice = it },
                    colors = SwitchDefaults.colors(
                        checkedThumbColor = Color.White,
                        checkedTrackColor = CineAccentRed
                    )
                )
            }
        }
    }
}

@Composable
private fun LayoutOptionCard(
    title: String,
    subtitle: String,
    icon: ImageVector,
    isRecommended: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    var isFocused by remember { mutableStateOf(false) }
    val cardShape = RoundedCornerShape(20.dp)
    val borderColor by animateColorAsState(
        targetValue = when {
            isFocused -> Color.White
            isRecommended -> CineAccentRed.copy(alpha = 0.65f)
            else -> CineBorder
        },
        animationSpec = tween(durationMillis = 180),
        label = "layoutCardBorder"
    )
    val borderWidth by animateDpAsState(
        targetValue = if (isFocused) 2.5.dp else 1.2.dp,
        animationSpec = tween(durationMillis = 180),
        label = "layoutCardBorderWidth"
    )

    CineInteractiveSurface(
        onClick = onClick,
        shape = cardShape,
        containerColor = CineCard,
        focusedContainerColor = CineSurface,
        borderWidth = borderWidth,
        borderColor = borderColor,
        glowColor = Color.White,
        focusedScale = 1.04f,
        focusedElevation = 22.dp,
        cornerRadius = 20.dp,
        onFocusStateChange = { isFocused = it },
        modifier = modifier
    ) {
        Column(
            verticalArrangement = Arrangement.spacedBy(12.dp),
            modifier = Modifier.padding(24.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier.fillMaxWidth()
            ) {
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .size(48.dp)
                        .clip(RoundedCornerShape(14.dp))
                        .background(CineAccentRed.copy(alpha = 0.16f))
                ) {
                    Icon(icon, contentDescription = null, tint = CineAccentRed, modifier = Modifier.size(26.dp))
                }

                if (isRecommended) {
                    Text(
                        text = "RECOMMENDED",
                        color = Color.White,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier
                            .clip(RoundedCornerShape(50))
                            .background(CineAccentRed)
                            .padding(horizontal = 10.dp, vertical = 4.dp)
                    )
                }
            }

            Text(
                text = title,
                color = if (isFocused) Color.White else CineTextPrimary,
                fontSize = 20.sp,
                fontWeight = FontWeight.Bold
            )

            Text(
                text = subtitle,
                color = CineTextSecondary,
                fontSize = 13.sp,
                lineHeight = 19.sp
            )
        }
    }
}
