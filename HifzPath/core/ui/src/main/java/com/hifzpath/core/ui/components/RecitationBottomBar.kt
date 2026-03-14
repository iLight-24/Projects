package com.hifzpath.core.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.*
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.AutoStories
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.draw.scale
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.IntrinsicMeasurable
import androidx.compose.ui.layout.IntrinsicMeasureScope
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.layout.Measurable
import androidx.compose.ui.layout.MeasurePolicy
import androidx.compose.ui.layout.MeasureResult
import androidx.compose.ui.layout.MeasureScope
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.dp
import com.hifzpath.core.model.SurahInfo
import com.hifzpath.core.ui.theme.*
import com.hifzpath.core.ui.R

/**
 * Bottom action bar matching the web app's fixed bottom bar.
 *
 * Layout: 
 * - Top: Surah and Ayah selection dropdowns
 * - Bottom: [ < Prev ]  [ 🎙 Record ]  [ ↩ Reset ]  [ Next > ]  [ 📖 Mushaf ]
 *
 * Features:
 * - Glassmorphism background (translucent surface)
 * - Large center record button with pulse animation when recording
 * - Vertical dividers between button groups
 * - Green mushaf icon button on the right
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun RecitationBottomBar(
    isListening: Boolean,
    isComplete: Boolean,
    surahList: List<SurahInfo>,
    selectedSurahNumber: Int,
    selectedAyahNumber: Int,
    ayahCount: Int,
    onSurahSelected: (Int) -> Unit,
    onAyahSelected: (Int) -> Unit,
    onPrevious: () -> Unit,
    onRecord: () -> Unit,
    onReset: () -> Unit,
    onNext: () -> Unit,
    onMushaf: () -> Unit,
    modifier: Modifier = Modifier
) {
    val isArabic = LocalConfiguration.current.locales[0].language == "ar"
    var surahExpanded by remember { mutableStateOf(false) }
    var ayahExpanded by remember { mutableStateOf(false) }

    val infiniteTransition = rememberInfiniteTransition(label = "record_pulse")
    val pulseScale by infiniteTransition.animateFloat(
        initialValue = 1f,
        targetValue = if (isListening) 1.08f else 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(1500, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "record_scale"
    )
    val glowAlpha by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = if (isListening) 0.4f else 0f,
        animationSpec = infiniteRepeatable(
            animation = tween(1500, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "record_glow"
    )

    val recordBgColor by animateColorAsState(
        targetValue = if (isListening) ErrorColor else Primary,
        label = "record_color"
    )

    Surface(
        modifier = modifier
            .fillMaxWidth()
            .shadow(
                elevation = 24.dp,
                spotColor = Primary.copy(alpha = 0.2f),
                ambientColor = Primary.copy(alpha = 0.1f)
            ),
        color = MaterialTheme.colorScheme.surface.copy(alpha = 0.95f),
        tonalElevation = 0.dp,
    ) {
        Column(modifier = Modifier
            .fillMaxWidth()
        ) {
            // Top border line
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(1.dp)
                    .background(
                        brush = Brush.horizontalGradient(
                            colors = listOf(
                                Color.Transparent,
                                Primary.copy(alpha = 0.2f),
                                Color.Transparent
                            )
                        )
                    )
            )

            // ── Dropdowns Row ──
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 4.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                // Surah dropdown
                Column(modifier = Modifier.weight(1.5f)) {
                    ExposedDropdownMenuBox(
                        expanded = surahExpanded,
                        onExpandedChange = { surahExpanded = it }
                    ) {
                        StyledDropdownField(
                            value = surahList.find { it.number == selectedSurahNumber }?.let {
                                if (isArabic) it.name else it.englishName
                            } ?: "$selectedSurahNumber.",
                            expanded = surahExpanded,
                            modifier = Modifier.menuAnchor()
                        )
                        ExposedDropdownMenu(
                            expanded = surahExpanded,
                            onDismissRequest = { surahExpanded = false },
                            modifier = Modifier.background(MaterialTheme.colorScheme.surface)
                        ) {
                            val listState = rememberLazyListState()
                            LaunchedEffect(surahExpanded) {
                                if (surahExpanded) {
                                    val index = surahList.indexOfFirst { it.number == selectedSurahNumber }
                                    if (index >= 0) {
                                        listState.scrollToItem(index)
                                    }
                                }
                            }
                            NonIntrinsicBox(modifier = Modifier.heightIn(max = 300.dp)) {
                                LazyColumn(
                                    state = listState,
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    items(surahList, key = { it.number }) { surah ->
                                        val primaryName = if (isArabic) surah.name else surah.englishName
                                        val secondaryName = if (isArabic) surah.englishName else surah.name
                                        DropdownMenuItem(
                                            text = {
                                                Row(
                                                    modifier = Modifier.fillMaxWidth(),
                                                    horizontalArrangement = Arrangement.SpaceBetween,
                                                    verticalAlignment = Alignment.CenterVertically
                                                ) {
                                                    Text(
                                                        text = "${surah.number}. $primaryName",
                                                        style = MaterialTheme.typography.bodyMedium.copy(
                                                            fontWeight = if (surah.number == selectedSurahNumber) FontWeight.Bold else FontWeight.Normal,
                                                            color = if (surah.number == selectedSurahNumber) Primary else MaterialTheme.colorScheme.onSurface
                                                        )
                                                    )
                                                    Text(
                                                        text = secondaryName,
                                                        style = MaterialTheme.typography.bodySmall,
                                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                                    )
                                                }
                                            },
                                            onClick = {
                                                onSurahSelected(surah.number)
                                                surahExpanded = false
                                            },
                                            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp)
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                // Ayah dropdown
                Column(modifier = Modifier.weight(1f)) {
                    ExposedDropdownMenuBox(
                        expanded = ayahExpanded,
                        onExpandedChange = { ayahExpanded = it }
                    ) {
                        StyledDropdownField(
                            value = stringResource(R.string.ayah_number, selectedAyahNumber),
                            expanded = ayahExpanded,
                            modifier = Modifier.menuAnchor()
                        )
                        ExposedDropdownMenu(
                            expanded = ayahExpanded,
                            onDismissRequest = { ayahExpanded = false },
                            modifier = Modifier.background(MaterialTheme.colorScheme.surface)
                        ) {
                            val listState = rememberLazyListState()
                            LaunchedEffect(ayahExpanded) {
                                if (ayahExpanded) {
                                    val index = selectedAyahNumber - 1
                                    if (index >= 0) {
                                        listState.scrollToItem(index)
                                    }
                                }
                            }
                            NonIntrinsicBox(modifier = Modifier.heightIn(max = 300.dp)) {
                                LazyColumn(
                                    state = listState,
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    items(ayahCount, key = { it }) { index ->
                                        val num = index + 1
                                        DropdownMenuItem(
                                            text = {
                                                Text(
                                                    text = stringResource(R.string.ayah_number, num),
                                                    style = MaterialTheme.typography.bodyMedium.copy(
                                                        fontWeight = if (num == selectedAyahNumber) FontWeight.Bold else FontWeight.Normal,
                                                        color = if (num == selectedAyahNumber) Primary else MaterialTheme.colorScheme.onSurface
                                                    )
                                                )
                                            },
                                            onClick = {
                                                onAyahSelected(num)
                                                ayahExpanded = false
                                            },
                                            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp)
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
            
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp)
                    .padding(top = 2.dp, bottom = 4.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                // ── Previous button ──
                BottomBarIconButton(
                    onClick = onPrevious,
                    containerColor = MaterialTheme.colorScheme.surfaceContainerLowest,
                    borderColor = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f)
                ) {
                    Icon(
                        Icons.AutoMirrored.Filled.ArrowBack,
                        contentDescription = stringResource(R.string.previous_ayah),
                        tint = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.size(24.dp)
                    )
                }

                // ── Reset button ──
                BottomBarIconButton(
                    onClick = onReset,
                    containerColor = MaterialTheme.colorScheme.surfaceContainerLowest,
                    borderColor = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f)
                ) {
                    Icon(
                        Icons.Default.Refresh,
                        contentDescription = stringResource(R.string.reset),
                        tint = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.size(24.dp)
                    )
                }

                // ── Record button (large, center) ──
                Box(contentAlignment = Alignment.Center) {
                    // Glow ring when recording
                    if (isListening) {
                        Box(
                            modifier = Modifier
                                .size(84.dp)
                                .background(
                                    color = ErrorColor.copy(alpha = glowAlpha),
                                    shape = CircleShape
                                )
                        )
                    }
                    Box(
                        modifier = Modifier
                            .size(72.dp)
                            .scale(pulseScale)
                            .shadow(
                                elevation = if (isListening) 12.dp else 8.dp,
                                shape = CircleShape,
                                spotColor = if (isListening) ErrorColor else Primary,
                                ambientColor = if (isListening) ErrorColor else Primary
                            )
                            .clip(CircleShape)
                            .background(
                                brush = if (isListening) {
                                    Brush.linearGradient(listOf(ErrorColor, Color(0xFFFF6B6B)))
                                } else {
                                    Brush.linearGradient(listOf(PrimaryLight, Primary))
                                }
                            )
                            .border(
                                width = 2.dp,
                                color = MaterialTheme.colorScheme.surface.copy(alpha = 0.5f),
                                shape = CircleShape
                            )
                            .clickable(onClick = onRecord),
                        contentAlignment = Alignment.Center
                    ) {
                        if (isListening) {
                            // Pulsing white dot when recording
                            val dotScale by infiniteTransition.animateFloat(
                                initialValue = 1f,
                                targetValue = 1.3f,
                                animationSpec = infiniteRepeatable(
                                    animation = tween(1000, easing = FastOutSlowInEasing),
                                    repeatMode = RepeatMode.Reverse
                                ),
                                label = "dot_pulse"
                            )
                            Box(
                                modifier = Modifier
                                    .size(20.dp)
                                    .scale(dotScale)
                                    .background(Color.White, CircleShape)
                            )
                        } else {
                            Icon(
                                Icons.Default.Mic,
                                contentDescription = stringResource(R.string.start_recording),
                                tint = Color.White,
                                modifier = Modifier.size(32.dp)
                            )
                        }
                    }
                }

                // ── Next button ──
                BottomBarIconButton(
                    onClick = onNext,
                    containerColor = MaterialTheme.colorScheme.surfaceContainerLowest,
                    borderColor = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f)
                ) {
                    Icon(
                        Icons.AutoMirrored.Filled.ArrowForward,
                        contentDescription = stringResource(R.string.next_ayah),
                        tint = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.size(24.dp)
                    )
                }

                // ── Mushaf button (green accent) ──
                BottomBarIconButton(
                    onClick = onMushaf,
                    containerColor = Primary.copy(alpha = 0.1f),
                    borderColor = Primary.copy(alpha = 0.3f)
                ) {
                    Icon(
                        Icons.Default.AutoStories,
                        contentDescription = stringResource(R.string.mushaf_view),
                        tint = Primary,
                        modifier = Modifier.size(24.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun BottomBarIconButton(
    onClick: () -> Unit,
    containerColor: Color,
    borderColor: Color,
    content: @Composable () -> Unit
) {
    Box(
        modifier = Modifier
            .size(52.dp)
            .clip(CircleShape)
            .background(containerColor)
            .border(1.dp, borderColor, CircleShape)
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        content()
    }
}

/**
 * Custom styled dropdown field matching the web app's select elements.
 * Height 44dp, 8dp rounded corners, custom arrow.
 */
@Composable
private fun StyledDropdownField(
    value: String,
    expanded: Boolean,
    modifier: Modifier = Modifier
) {
    val rotation by animateFloatAsState(targetValue = if (expanded) 180f else 0f, label = "arrow_rotation")
    
    Surface(
        modifier = modifier
            .fillMaxWidth()
            .height(44.dp),
        shape = RoundedCornerShape(16.dp),
        color = if (expanded) Primary.copy(alpha = 0.05f) else MaterialTheme.colorScheme.surfaceContainerLowest,
        border = BorderStroke(
            width = if (expanded) 1.5.dp else 1.dp,
            color = if (expanded) Primary else MaterialTheme.colorScheme.outlineVariant
        )
    ) {
        Row(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 16.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = value,
                style = MaterialTheme.typography.bodyMedium.copy(
                    fontWeight = FontWeight.Medium,
                    color = if (expanded) Primary else MaterialTheme.colorScheme.onSurface
                ),
                maxLines = 1
            )
            Icon(
                Icons.Default.KeyboardArrowDown,
                contentDescription = stringResource(R.string.expand),
                tint = if (expanded) Primary else MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier
                    .size(20.dp)
                    .rotate(rotation)
            )
        }
    }
}

/**
 * A custom layout that blocks intrinsic measurements.
 * This is required because ExposedDropdownMenu asks for intrinsic measurements,
 * and LazyColumn throws an IllegalStateException if asked for them.
 */
@Composable
private fun NonIntrinsicBox(
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit
) {
    Layout(
        content = content,
        modifier = modifier,
        measurePolicy = object : MeasurePolicy {
            override fun MeasureScope.measure(
                measurables: List<Measurable>,
                constraints: Constraints
            ): MeasureResult {
                val placeable = measurables.firstOrNull()?.measure(constraints)
                return layout(placeable?.width ?: 0, placeable?.height ?: 0) {
                    placeable?.placeRelative(0, 0)
                }
            }

            override fun IntrinsicMeasureScope.minIntrinsicWidth(
                measurables: List<IntrinsicMeasurable>,
                height: Int
            ) = 0

            override fun IntrinsicMeasureScope.maxIntrinsicWidth(
                measurables: List<IntrinsicMeasurable>,
                height: Int
            ) = 0

            override fun IntrinsicMeasureScope.minIntrinsicHeight(
                measurables: List<IntrinsicMeasurable>,
                width: Int
            ) = 0

            override fun IntrinsicMeasureScope.maxIntrinsicHeight(
                measurables: List<IntrinsicMeasurable>,
                width: Int
            ) = 0
        }
    )
}
