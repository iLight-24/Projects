package com.hifzpath.feature.azkar

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.hifzpath.core.ui.components.*
import com.hifzpath.core.ui.theme.*

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AzkarScreen(
    onNavigate: (String) -> Unit = {},
    viewModel: AzkarViewModel = hiltViewModel()
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()

    PageBackground {
        Scaffold(
            topBar = {
                val topBarState by viewModel.topBarStateProvider.state.collectAsStateWithLifecycle()
                HifzPathTopBar(
                    topBarState = topBarState,
                    title = stringResource(R.string.azkar_title),
                    subtitle = stringResource(R.string.azkar_today),
                    onProfileClick = { onNavigate("profile") }
                )
            },
            containerColor = Color.Transparent
        ) { padding ->
            if (uiState.isLoading) {
                Box(Modifier.fillMaxSize().padding(padding), Alignment.Center) {
                    CircularProgressIndicator(color = MaterialTheme.colorScheme.primary)
                }
                return@Scaffold
            }

            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(padding),
                verticalArrangement = Arrangement.spacedBy(10.dp),
                contentPadding = PaddingValues(16.dp)
            ) {
                if (uiState.azkar.isNotEmpty()) {
                    item {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            SectionHeader(title = stringResource(R.string.azkar_today))
                            Text(
                                text = "${uiState.totalCompleted} / ${uiState.azkar.size}",
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = FontWeight.Medium,
                                color = Secondary
                            )
                        }
                    }
                }

                itemsIndexed(
                    uiState.azkar,
                    key = { _, it -> it.id }
                ) { index, zikr ->
                    StaggeredAnimatedItem(index = index) {
                        ZikrCard(
                            text = zikr.text,
                            category = zikr.category,
                            repeat = zikr.repeat,
                            currentCount = zikr.currentCount,
                            isComplete = zikr.isComplete,
                            onTap = { viewModel.incrementZikr(zikr.id) }
                        )
                    }
                }

                if (uiState.azkar.isNotEmpty()) {
                    item {
                        Spacer(Modifier.height(8.dp))
                        IslamicPatternDivider()
                    }
                }
            }
        }
    }
}

@Composable
private fun ZikrCard(
    text: String,
    category: String,
    repeat: Int,
    currentCount: Int,
    isComplete: Boolean,
    onTap: () -> Unit
) {
    HifzPathCard(
        modifier = Modifier.fillMaxWidth(),
        onClick = onTap
    ) {
        Column {
            // Category badge
            Surface(
                shape = MaterialTheme.shapes.small,
                color = Primary.copy(alpha = 0.12f)
            ) {
                Text(
                    text = category,
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.Medium,
                    color = Primary
                )
            }

            Spacer(Modifier.height(10.dp))

            // Arabic text
            Text(
                text = text,
                style = MaterialTheme.arabicTypography.ayahText.copy(
                    textDirection = TextDirection.Rtl,
                    lineHeight = 38.sp
                ),
                modifier = Modifier.fillMaxWidth()
            )

            Spacer(Modifier.height(14.dp))

            // Counter section
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                // Counter circle with progress ring
                CounterCircle(
                    count = currentCount,
                    maxCount = repeat,
                    onClick = onTap,
                    size = 48.dp
                )

                // Text counter
                Text(
                    text = "$currentCount / $repeat",
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.Medium,
                    color = if (isComplete) Primary
                           else MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}
