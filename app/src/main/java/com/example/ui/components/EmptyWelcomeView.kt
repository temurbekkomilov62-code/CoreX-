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
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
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
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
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
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.ProjectEntity
import com.example.ui.theme.SparkCyan
import com.example.ui.theme.SparkTeal
import com.example.ui.theme.SparkTerracotta
import com.example.ui.theme.SparkViolet
import kotlinx.coroutines.delay

private enum class WelcomeFocus(
    val label: String,
    val icon: ImageVector
) {
    ALL("Hammasi", Icons.Rounded.AutoAwesome),
    STUDIO("Rasm, Fayl, Video", Icons.Rounded.Movie),
    SEARCH("Tahlil & Qidiruv", Icons.Rounded.TravelExplore),
    CODE("Kod & HTML", Icons.Rounded.Code),
    DEVICE("Qurilma (Ultron)", Icons.Rounded.Build),
    VISION("Rasm & PDF", Icons.Rounded.ImageSearch)
}

private data class StarterPrompt(
    val focus: WelcomeFocus,
    val title: String,
    val subtitle: String,
    val prompt: String,
    val icon: ImageVector,
    val accentTint: @Composable () -> Color
)

private val starterPrompts = listOf(
    StarterPrompt(
        focus = WelcomeFocus.STUDIO,
        title = "Rasm yaratish (Kalitsiz)",
        subtitle = "AI rasm chizib chatda va Galereyada saqlash",
        prompt = "Toshkentning zamonaviy kechki manzarasi va neon chiroqlar bilan bezatilgan futuristik ko'cha rasmini chizib ber.",
        icon = Icons.Rounded.Image,
        accentTint = { MaterialTheme.colorScheme.primary }
    ),
    StarterPrompt(
        focus = WelcomeFocus.STUDIO,
        title = "PDF / Word fayl yaratish",
        subtitle = "Yuklab olinadigan tayyor PDF yoki .doc hujjat",
        prompt = "Biznes loyiha rejasi haqida 1 sahifalik chiroyli PDF fayl yaratib yuklab ber.",
        icon = Icons.Rounded.Description,
        accentTint = { MaterialTheme.colorScheme.secondary }
    ),
    StarterPrompt(
        focus = WelcomeFocus.STUDIO,
        title = "MP4 Video yaratish",
        subtitle = "Sahnali animatsion MP4 video tayyorlash",
        prompt = "Sun'iy intellektning 3 ta asosiy foydasi haqida 3 sahnali qisqa MP4 video yaratib ber.",
        icon = Icons.Rounded.Movie,
        accentTint = { MaterialTheme.colorScheme.tertiary }
    ),
    StarterPrompt(
        focus = WelcomeFocus.DEVICE,
        title = "Qurilma va taymer",
        subtitle = "Batareya, xotira va 5 daqiqalik taymer",
        prompt = "Telefonim batareyasi, bo'sh xotirasi va vaqtini tekshir, keyin 5 daqiqalik taymer o'rnatib ber.",
        icon = Icons.Rounded.Alarm,
        accentTint = { MaterialTheme.colorScheme.primary }
    ),
    StarterPrompt(
        focus = WelcomeFocus.CODE,
        title = "Jonli HTML ilova",
        subtitle = "Interaktiv Pomodoro taymer artefakti",
        prompt = "Chiroyli va zamonaviy Pomodoro taymer veb-ilovasini bitta HTML fayl ko'rinishida yarat va uni HTML Artefakt sifatida saqla.",
        icon = Icons.Rounded.Code,
        accentTint = { MaterialTheme.colorScheme.tertiary }
    ),
    StarterPrompt(
        focus = WelcomeFocus.VISION,
        title = "Rasm, PDF & kod tahlili",
        subtitle = "Skrinshot yoki hujjatdan tezkor xulosa",
        prompt = "Men rasm, skrinshot, PDF yoki kod fayli yuborsam qanday tahlil qilib bera olasan? Qisqa aytib ber.",
        icon = Icons.Rounded.ImageSearch,
        accentTint = { MaterialTheme.colorScheme.secondary }
    ),
    StarterPrompt(
        focus = WelcomeFocus.SEARCH,
        title = "Chuqur tahlil va reja",
        subtitle = "Aniq tuzilgan javob va checklist artefakti",
        prompt = "Bugungi ishlarim uchun 6 bandli unumdorlik checklist Artefakti yarat va samarali ishlash bo'yicha maslahat ber.",
        icon = Icons.Rounded.School,
        accentTint = { MaterialTheme.colorScheme.primary }
    ),
    StarterPrompt(
        focus = WelcomeFocus.SEARCH,
        title = "Taqqoslash va faktlar",
        subtitle = "Murakkab mavzuni sodda jadvalda tushuntir",
        prompt = "Android ilova yaratishda Jetpack Compose va XML farqlarini aniq jadval va misollar bilan tushuntirib ber.",
        icon = Icons.Rounded.TravelExplore,
        accentTint = { MaterialTheme.colorScheme.secondary }
    ),
    StarterPrompt(
        focus = WelcomeFocus.CODE,
        title = "Kotlin kod arxitektori",
        subtitle = "Toza MVVM yoki algorithm kod artefakti",
        prompt = "Kotlin tilida toza va zamonaviy valyuta konvertori funksiyasini yozib, kod Artefakti sifatida saqlab ber.",
        icon = Icons.Rounded.Description,
        accentTint = { MaterialTheme.colorScheme.tertiary }
    ),
    StarterPrompt(
        focus = WelcomeFocus.DEVICE,
        title = "Ilovalar va Sozlamalar",
        subtitle = "Wi-Fi, Bluetooth yoki ilovalarni ochish",
        prompt = "Telefonimda o'rnatilgan asosiy ilovalarni ko'rib ber va agar kerak bo'lsa Wi-Fi sozlamasini ochishga tayyor tur.",
        icon = Icons.Rounded.Build,
        accentTint = { MaterialTheme.colorScheme.primary }
    ),
    StarterPrompt(
        focus = WelcomeFocus.VISION,
        title = "Hujjatdan asosiy fikr",
        subtitle = "PDF ma'ruzalar va shartnomalar sharhi",
        prompt = "PDF yoki matnli fayl biriktirsam undan qanday qilib asosiy tezislar va topshiriqlar ro'yxatini ajratib berasan?",
        icon = Icons.Rounded.Psychology,
        accentTint = { MaterialTheme.colorScheme.secondary }
    )
)

@Composable
fun EmptyWelcomeView(
    activeProject: ProjectEntity?,
    onStarterClick: (String) -> Unit,
    onOpenToolsClick: () -> Unit,
    onOpenProvidersClick: () -> Unit = {},
    activeModelLabel: String = "",
    morningBriefingTime: String = "08:00",
    latestBriefingText: String = "",
    isBriefingLoading: Boolean = false,
    onRefreshBriefing: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    var selectedFocus by remember { mutableStateOf(WelcomeFocus.ALL) }
    var visibleHero by remember { mutableStateOf(false) }
    var visibleGrid by remember { mutableStateOf(false) }

    LaunchedEffect(Unit) {
        visibleHero = true
        delay(80)
        visibleGrid = true
    }

    val pulseTransition = rememberInfiniteTransition(label = "WelcomeHalo")
    val haloBreath by pulseTransition.animateFloat(
        initialValue = 0.85f,
        targetValue = 1.15f,
        animationSpec = infiniteRepeatable(
            animation = tween(2600, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "HaloBreath"
    )

    val visiblePrompts = remember(selectedFocus) {
        if (selectedFocus == WelcomeFocus.ALL) {
            starterPrompts.take(4)
        } else {
            starterPrompts.filter { it.focus == selectedFocus }
        }
    }

    Column(
        modifier = modifier
            .verticalScroll(rememberScrollState())
            .drawBehind {
                // Soft Gemini/Perplexity ambient aura behind top hero
                val auraCenter = Offset(size.width * 0.5f, 130.dp.toPx())
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(
                            SparkCyan.copy(alpha = 0.11f * haloBreath),
                            SparkViolet.copy(alpha = 0.08f),
                            Color.Transparent
                        ),
                        center = auraCenter,
                        radius = size.width * 0.65f
                    ),
                    radius = size.width * 0.65f,
                    center = auraCenter
                )
            }
            .padding(horizontal = 20.dp, vertical = 14.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        // Active Provider & Tools Pill Row (Perplexity / Gemini 2027 header pills)
        Row(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (activeModelLabel.isNotBlank()) {
                Surface(
                    shape = CircleShape,
                    color = MaterialTheme.colorScheme.surfaceContainerLow.copy(alpha = 0.92f),
                    border = BorderStroke(
                        1.dp,
                        Brush.horizontalGradient(
                            listOf(
                                SparkCyan.copy(alpha = 0.35f),
                                SparkViolet.copy(alpha = 0.35f)
                            )
                        )
                    ),
                    onClick = onOpenProvidersClick,
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .testTag("welcome_model_pill")
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(7.dp)
                                .clip(CircleShape)
                                .background(SparkTeal)
                        )
                        Text(
                            text = activeModelLabel,
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }

            Surface(
                shape = CircleShape,
                color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.55f),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                onClick = onOpenToolsClick,
                modifier = Modifier
                    .heightIn(min = 48.dp)
                    .testTag("welcome_tools_pill")
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Build,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.secondary,
                        modifier = Modifier.size(15.dp)
                    )
                    Text(
                        text = "Vositalar",
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.onSecondaryContainer
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(14.dp))

        AnimatedVisibility(
            visible = visibleHero,
            enter = fadeIn(tween(360)) + slideInVertically(
                animationSpec = spring(
                    dampingRatio = Spring.DampingRatioLowBouncy,
                    stiffness = Spring.StiffnessMediumLow
                )
            ) { -it / 4 }
        ) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                CoreXOrbCanvas(orbSize = 134.dp)

                Spacer(modifier = Modifier.height(12.dp))

                val greetingTitle = activeProject?.takeIf { !it.isBuiltIn }?.name
                    ?: "Nimani bilmoqchisiz?"
                val headlineStyle: TextStyle = MaterialTheme.typography.headlineMedium.copy(
                    fontWeight = FontWeight.Bold,
                    brush = Brush.linearGradient(
                        listOf(
                            MaterialTheme.colorScheme.onSurface,
                            MaterialTheme.colorScheme.primary,
                            MaterialTheme.colorScheme.tertiary
                        )
                    )
                )
                Text(
                    text = greetingTitle,
                    style = headlineStyle,
                    textAlign = TextAlign.Center,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )

                Spacer(modifier = Modifier.height(6.dp))

                Text(
                    text = activeProject?.takeIf { !it.isBuiltIn }?.description
                        ?: "Qidiruv, kod, tahlil, rasm, fayl, video va ilova amallari — barchasi bir joyda",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center,
                    maxLines = 2
                )
            }
        }

        Spacer(modifier = Modifier.height(16.dp))

        // Daily Smart Briefing Card (Editorial Claude-inspired strip)
        Surface(
            shape = RoundedCornerShape(20.dp),
            color = MaterialTheme.colorScheme.surfaceContainerLow.copy(alpha = 0.94f),
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
            tonalElevation = 1.dp,
            modifier = Modifier
                .fillMaxWidth()
                .testTag("home_daily_briefing_card")
        ) {
            Row(modifier = Modifier.fillMaxWidth()) {
                Box(
                    modifier = Modifier
                        .width(4.dp)
                        .height(74.dp)
                        .padding(vertical = 12.dp)
                        .clip(CircleShape)
                        .background(Brush.verticalGradient(listOf(SparkTerracotta, SparkViolet)))
                )
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .padding(start = 10.dp, end = 14.dp, top = 12.dp, bottom = 12.dp),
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
                                    .size(38.dp)
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.72f)),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.WbSunny,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                            Column {
                                Text(
                                    text = "Kunlik brifing • $morningBriefingTime",
                                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold)
                                )
                                Text(
                                    text = if (latestBriefingText.isBlank()) {
                                        "Ob-havo, Taqvim, Gmail va rejalar"
                                    } else {
                                        "Bugungi xulosa tayyor"
                                    },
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
                                Icon(
                                    imageVector = Icons.Rounded.Refresh,
                                    contentDescription = null,
                                    modifier = Modifier.size(16.dp)
                                )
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
                            maxLines = 5,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(14.dp))

        // Perplexity-inspired Focus Mode Chips
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            WelcomeFocus.entries.forEach { focus ->
                val isSelected = selectedFocus == focus
                FilterChip(
                    selected = isSelected,
                    onClick = { selectedFocus = focus },
                    leadingIcon = {
                        Icon(
                            imageVector = focus.icon,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp)
                        )
                    },
                    label = {
                        Text(
                            text = focus.label,
                            style = MaterialTheme.typography.labelMedium
                        )
                    },
                    shape = CircleShape,
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                        selectedLabelColor = MaterialTheme.colorScheme.onPrimaryContainer,
                        selectedLeadingIconColor = MaterialTheme.colorScheme.primary
                    ),
                    modifier = Modifier.testTag("focus_chip_${focus.name}")
                )
            }
        }

        Spacer(modifier = Modifier.height(10.dp))

        AnimatedVisibility(
            visible = visibleGrid,
            enter = fadeIn(tween(380)) + slideInVertically(
                animationSpec = spring(
                    dampingRatio = Spring.DampingRatioLowBouncy,
                    stiffness = Spring.StiffnessMediumLow
                )
            ) { it / 4 }
        ) {
            AnimatedContent(
                targetState = visiblePrompts,
                transitionSpec = {
                    fadeIn(tween(200)) togetherWith fadeOut(tween(140))
                },
                label = "StarterPromptsTransition"
            ) { items ->
                BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
                    val twoColumns = maxWidth >= 340.dp
                    if (twoColumns) {
                        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            items.chunked(2).forEachIndexed { rowIdx, rowItems ->
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    rowItems.forEachIndexed { colIdx, item ->
                                        val globalIdx = rowIdx * 2 + colIdx
                                        StarterBentoCard(
                                            item = item,
                                            onClick = { onStarterClick(item.prompt) },
                                            modifier = Modifier
                                                .weight(1f)
                                                .testTag("starter_card_$globalIdx")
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
                            items.forEachIndexed { idx, item ->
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
            }
        }

        Spacer(modifier = Modifier.height(12.dp))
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
        border = BorderStroke(
            width = 1.dp,
            brush = Brush.linearGradient(
                listOf(
                    accent.copy(alpha = 0.28f),
                    MaterialTheme.colorScheme.outlineVariant
                )
            )
        ),
        tonalElevation = 1.dp,
        modifier = modifier
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
            }
            .heightIn(min = 112.dp)
            .clip(RoundedCornerShape(20.dp))
            .clickable(
                interactionSource = interactionSource,
                indication = androidx.compose.material3.ripple(),
                onClick = onClick
            )
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .size(34.dp)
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
                Icon(
                    imageVector = Icons.AutoMirrored.Rounded.ArrowForward,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.55f),
                    modifier = Modifier.size(15.dp)
                )
            }
            Spacer(modifier = Modifier.height(10.dp))
            Text(
                text = item.title,
                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Spacer(modifier = Modifier.height(2.dp))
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
