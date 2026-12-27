package com.example.ui.components

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Alarm
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Build
import androidx.compose.material.icons.rounded.Code
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material.icons.rounded.Image
import androidx.compose.material.icons.rounded.ImageSearch
import androidx.compose.material.icons.rounded.Movie
import androidx.compose.material.icons.rounded.Psychology
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.School
import androidx.compose.material.icons.rounded.TravelExplore
import androidx.compose.material.icons.rounded.WbSunny
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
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
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.ProjectEntity
import com.example.ui.theme.SparkCyan
import com.example.ui.theme.SparkTerracotta
import com.example.ui.theme.SparkViolet
import kotlinx.coroutines.delay

private enum class HomePillMode(val label: String) {
    CHAT("Chat"),
    TASKS("Vazifa"),
    STUDIO("Studio")
}

private data class StarterPrompt(
    val category: HomePillMode,
    val title: String,
    val subtitle: String,
    val prompt: String,
    val icon: ImageVector,
    val accentTint: @Composable () -> Color
)

private val homeStarterPrompts = listOf(
    StarterPrompt(
        category = HomePillMode.STUDIO,
        title = "Rasm yaratish",
        subtitle = "AI rasm chizib Galereyada saqlash",
        prompt = "Toshkentning zamonaviy kechki manzarasi va neon chiroqlar bilan bezatilgan futuristik ko'cha rasmini chizib ber.",
        icon = Icons.Rounded.Image,
        accentTint = { MaterialTheme.colorScheme.primary }
    ),
    StarterPrompt(
        category = HomePillMode.STUDIO,
        title = "PDF / Word fayl",
        subtitle = "Tayyor hujjat yaratib yuklab olish",
        prompt = "Biznes loyiha rejasi haqida 1 sahifalik chiroyli PDF fayl yaratib yuklab ber.",
        icon = Icons.Rounded.Description,
        accentTint = { MaterialTheme.colorScheme.secondary }
    ),
    StarterPrompt(
        category = HomePillMode.STUDIO,
        title = "MP4 Video yasash",
        subtitle = "Sahnali animatsion MP4 video",
        prompt = "Sun'iy intellektning 3 ta asosiy foydasi haqida 3 sahnali qisqa MP4 video yaratib ber.",
        icon = Icons.Rounded.Movie,
        accentTint = { MaterialTheme.colorScheme.tertiary }
    ),
    StarterPrompt(
        category = HomePillMode.STUDIO,
        title = "HTML veb-ilova",
        subtitle = "Jonli Pomodoro taymer artefakti",
        prompt = "Chiroyli va zamonaviy Pomodoro taymer veb-ilovasini bitta HTML fayl ko'rinishida yarat va uni HTML Artefakt sifatida saqla.",
        icon = Icons.Rounded.Code,
        accentTint = { MaterialTheme.colorScheme.primary }
    ),
    StarterPrompt(
        category = HomePillMode.TASKS,
        title = "Qurilma va taymer",
        subtitle = "Batareya, xotira va 5 daq taymer",
        prompt = "Telefonim batareyasi, bo'sh xotirasi va vaqtini tekshir, keyin 5 daqiqalik taymer o'rnatib ber.",
        icon = Icons.Rounded.Alarm,
        accentTint = { MaterialTheme.colorScheme.primary }
    ),
    StarterPrompt(
        category = HomePillMode.TASKS,
        title = "Kunlik checklist",
        subtitle = "6 bandli unumdorlik rejasi",
        prompt = "Bugungi ishlarim uchun 6 bandli unumdorlik checklist Artefakti yarat va samarali ishlash bo'yicha maslahat ber.",
        icon = Icons.Rounded.School,
        accentTint = { MaterialTheme.colorScheme.secondary }
    ),
    StarterPrompt(
        category = HomePillMode.TASKS,
        title = "Chuqur taqqoslash",
        subtitle = "Murakkab mavzuni jadvalda ko'rish",
        prompt = "Android ilova yaratishda Jetpack Compose va XML farqlarini aniq jadval va misollar bilan tushuntirib ber.",
        icon = Icons.Rounded.TravelExplore,
        accentTint = { MaterialTheme.colorScheme.tertiary }
    ),
    StarterPrompt(
        category = HomePillMode.TASKS,
        title = "Rasm & PDF tahlili",
        subtitle = "Skrinshot yoki hujjatdan xulosa",
        prompt = "Men rasm, skrinshot, PDF yoki kod fayli yuborsam qanday tahlil qilib bera olasan? Qisqa aytib ber.",
        icon = Icons.Rounded.ImageSearch,
        accentTint = { MaterialTheme.colorScheme.secondary }
    )
)

@Composable
fun EmptyWelcomeView(
    activeProject: ProjectEntity?,
    onStarterClick: (String) -> Unit,
    onOpenToolsClick: () -> Unit,
    onOpenProvidersClick: () -> Unit = {},
    accountDisplayName: String = "",
    activeModelLabel: String = "",
    morningBriefingTime: String = "08:00",
    latestBriefingText: String = "",
    isBriefingLoading: Boolean = false,
    onRefreshBriefing: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    var selectedMode by remember { mutableStateOf(HomePillMode.CHAT) }
    var heroVisible by remember { mutableStateOf(false) }

    LaunchedEffect(Unit) {
        delay(40)
        heroVisible = true
    }

    val firstName = remember(accountDisplayName) {
        accountDisplayName
            .trim()
            .split(" ")
            .firstOrNull { it.isNotBlank() }
            ?.takeIf { !it.equals("CoreX", ignoreCase = true) }
            ?: ""
    }

    val pulseTransition = rememberInfiniteTransition(label = "GeminiSparkGlow")
    val sparkScale by pulseTransition.animateFloat(
        initialValue = 0.94f,
        targetValue = 1.06f,
        animationSpec = infiniteRepeatable(
            animation = tween(2400, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "SparkScale"
    )

    Column(
        modifier = modifier
            .fillMaxSize()
            .drawBehind {
                // Soft Gemini bottom sky-blue ambient glow rising behind composer
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(
                            Color(0xFF60A5FA).copy(alpha = 0.17f),
                            SparkViolet.copy(alpha = 0.08f),
                            Color.Transparent
                        ),
                        center = Offset(size.width * 0.5f, size.height * 0.96f),
                        radius = size.width * 0.85f
                    ),
                    radius = size.width * 0.85f,
                    center = Offset(size.width * 0.5f, size.height * 0.96f)
                )
            }
            .padding(horizontal = 20.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        // Centered spacious Gemini / Claude Greeting Hero
        Box(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth(),
            contentAlignment = Alignment.Center
        ) {
            AnimatedContent(
                targetState = selectedMode,
                transitionSpec = {
                    fadeIn(tween(220)) togetherWith fadeOut(tween(150))
                },
                label = "HomeModeTransition"
            ) { mode ->
                if (mode == HomePillMode.CHAT) {
                    androidx.compose.animation.AnimatedVisibility(
                        visible = heroVisible,
                        enter = fadeIn(tween(380)) + slideInVertically(
                            animationSpec = spring(
                                dampingRatio = Spring.DampingRatioLowBouncy,
                                stiffness = Spring.StiffnessMediumLow
                            )
                        ) { it / 8 }
                    ) {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(16.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 12.dp)
                        ) {
                            GeminiFourPointSpark(
                                modifier = Modifier
                                    .size(46.dp)
                                    .graphicsLayer {
                                        scaleX = sparkScale
                                        scaleY = sparkScale
                                    }
                            )

                            val greeting = when {
                                activeProject != null && !activeProject.isBuiltIn -> activeProject.name
                                firstName.isNotBlank() -> "Salom, $firstName!\nNima gaplar?"
                                else -> "Salom!\nNimani bilmoqchisiz?"
                            }

                            Text(
                                text = greeting,
                                style = MaterialTheme.typography.displaySmall.copy(
                                    fontWeight = FontWeight.Medium
                                ),
                                color = MaterialTheme.colorScheme.onSurface,
                                textAlign = TextAlign.Center
                            )

                            // Compact unobtrusive status pill (Claude-style Free / Model picker)
                            if (activeModelLabel.isNotBlank()) {
                                Surface(
                                    shape = CircleShape,
                                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                                    onClick = onOpenProvidersClick,
                                    modifier = Modifier
                                        .heightIn(min = 48.dp)
                                        .testTag("welcome_model_pill")
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.AutoAwesome,
                                            contentDescription = null,
                                            tint = MaterialTheme.colorScheme.primary,
                                            modifier = Modifier.size(15.dp)
                                        )
                                        Text(
                                            text = activeModelLabel,
                                            style = MaterialTheme.typography.labelLarge,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                }
                            }
                        }
                    }
                } else {
                    val modePrompts = remember(mode) {
                        homeStarterPrompts.filter { it.category == mode }
                    }
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .verticalScroll(rememberScrollState())
                            .padding(vertical = 12.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        if (mode == HomePillMode.TASKS) {
                            DailyBriefingCompactCard(
                                morningBriefingTime = morningBriefingTime,
                                latestBriefingText = latestBriefingText,
                                isBriefingLoading = isBriefingLoading,
                                onRefreshBriefing = onRefreshBriefing
                            )
                        }

                        BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
                            val twoColumns = maxWidth >= 320.dp
                            if (twoColumns) {
                                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                    modePrompts.chunked(2).forEachIndexed { rIdx, rowItems ->
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                                        ) {
                                            rowItems.forEachIndexed { cIdx, item ->
                                                val idx = rIdx * 2 + cIdx
                                                StarterBentoCard(
                                                    item = item,
                                                    onClick = { onStarterClick(item.prompt) },
                                                    modifier = Modifier
                                                        .weight(1f)
                                                        .testTag("starter_card_$idx")
                                                )
                                            }
                                            if (rowItems.size == 1) {
                                                Spacer(modifier = Modifier.weight(1f))
                                            }
                                        }
                                    }
                                }
                            } else {
                                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                    modePrompts.forEachIndexed { idx, item ->
                                        StarterBentoCard(
                                            item = item,
                                            onClick = { onStarterClick(item.prompt) },
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .testTag("starter_card_$idx")
                                        )
                                    }
                                }
                            }
                        }

                        // Shortcut to full tools list
                        Surface(
                            shape = CircleShape,
                            color = MaterialTheme.colorScheme.surfaceContainerLow,
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                            onClick = onOpenToolsClick,
                            modifier = Modifier
                                .align(Alignment.CenterHorizontally)
                                .heightIn(min = 48.dp)
                                .testTag("welcome_tools_pill")
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Build,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(16.dp)
                                )
                                Text(
                                    text = "Barcha vositalarni ko'rish",
                                    style = MaterialTheme.typography.labelLarge
                                )
                            }
                        }
                    }
                }
            }
        }

        // Gemini-style Pill Toggle directly above the Floating Composer ("Chat | Vazifa | Studio")
        Row(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.padding(bottom = 8.dp)
        ) {
            HomePillMode.entries.forEach { mode ->
                val isSelected = selectedMode == mode
                Surface(
                    onClick = { selectedMode = mode },
                    shape = CircleShape,
                    color = if (isSelected) {
                        MaterialTheme.colorScheme.surface
                    } else {
                        Color.Transparent
                    },
                    shadowElevation = if (isSelected) 2.dp else 0.dp,
                    border = if (isSelected) {
                        BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f))
                    } else null,
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .testTag("focus_chip_${mode.name}")
                ) {
                    Box(
                        modifier = Modifier.padding(horizontal = 18.dp, vertical = 10.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = mode.label,
                            style = MaterialTheme.typography.labelLarge.copy(
                                fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Medium
                            ),
                            color = if (isSelected) {
                                MaterialTheme.colorScheme.onSurface
                            } else {
                                MaterialTheme.colorScheme.onSurfaceVariant
                            }
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun GeminiFourPointSpark(modifier: Modifier = Modifier) {
    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        val cx = w / 2f
        val cy = h / 2f
        val path = Path().apply {
            moveTo(cx, 0f)
            quadraticTo(cx, cy, w, cy)
            quadraticTo(cx, cy, cx, h)
            quadraticTo(cx, cy, 0f, cy)
            quadraticTo(cx, cy, cx, 0f)
            close()
        }
        drawPath(
            path = path,
            brush = Brush.linearGradient(
                colors = listOf(
                    Color(0xFF4285F4), // Blue
                    Color(0xFF34A853), // Green
                    Color(0xFFFBBC05), // Amber
                    Color(0xFFEA4335)  // Red/Terracotta
                ),
                start = Offset(w, 0f),
                end = Offset(0f, h)
            )
        )
    }
}

@Composable
private fun DailyBriefingCompactCard(
    morningBriefingTime: String,
    latestBriefingText: String,
    isBriefingLoading: Boolean,
    onRefreshBriefing: () -> Unit
) {
    Surface(
        shape = RoundedCornerShape(22.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("home_daily_briefing_card")
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Box(
                        modifier = Modifier
                            .size(36.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .background(MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.72f)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.WbSunny,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(19.dp)
                        )
                    }
                    Column {
                        Text(
                            text = "Kunlik brifing • $morningBriefingTime",
                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold)
                        )
                        Text(
                            text = if (latestBriefingText.isBlank()) "Ob-havo, Taqvim, Gmail" else "Bugungi xulosa tayyor",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                OutlinedButton(
                    onClick = onRefreshBriefing,
                    enabled = !isBriefingLoading,
                    shape = CircleShape,
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .testTag("refresh_briefing_button")
                ) {
                    if (isBriefingLoading) {
                        CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp)
                    } else {
                        Icon(Icons.Rounded.Refresh, contentDescription = null, modifier = Modifier.size(16.dp))
                    }
                    Spacer(modifier = Modifier.size(6.dp))
                    Text("Yangilash")
                }
            }

            if (latestBriefingText.isNotBlank()) {
                Text(
                    text = latestBriefingText,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 4,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

@Composable
private fun StarterBentoCard(
    item: StarterPrompt,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val accent = item.accentTint()
    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (isPressed) 0.965f else 1f,
        animationSpec = spring(stiffness = Spring.StiffnessMedium),
        label = "BentoPressScale"
    )

    Surface(
        shape = RoundedCornerShape(20.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = modifier
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
            }
            .heightIn(min = 104.dp)
            .clip(RoundedCornerShape(20.dp))
            .clickable(
                interactionSource = interactionSource,
                indication = androidx.compose.material3.ripple(),
                onClick = onClick
            )
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(32.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(accent.copy(alpha = 0.14f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = item.icon,
                    contentDescription = null,
                    tint = accent,
                    modifier = Modifier.size(18.dp)
                )
            }
            Text(
                text = item.title,
                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = item.subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}
