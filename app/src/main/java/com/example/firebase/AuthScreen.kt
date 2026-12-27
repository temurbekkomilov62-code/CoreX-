package com.example.firebase

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.slideInVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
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
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.CloudDone
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.Movie
import androidx.compose.material.icons.rounded.VerifiedUser
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import kotlinx.coroutines.Job
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.credentials.CredentialManager
import com.example.ui.components.CoreXOrbCanvas
import com.example.ui.theme.CoreXBrandTokens
import com.example.ui.theme.SparkCyan
import com.example.ui.theme.SparkTeal
import com.example.ui.theme.SparkTerracotta
import com.example.ui.theme.SparkViolet
import kotlinx.coroutines.delay
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

private data class BentoAuthCapability(
    val title: String,
    val subtitle: String,
    val icon: ImageVector,
    val accent: Color
)

@Composable
fun AuthScreen(
    onAuthSuccess: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember(context) { CredentialManager.create(context) }

    var isLoading by remember { mutableStateOf(false) }
    var isCheckingAuto by remember { mutableStateOf(true) }
    var errorMessage by remember { mutableStateOf<String?>(null) }
    var copiedError by remember { mutableStateOf(false) }
    var autoSignInJob by remember { mutableStateOf<Job?>(null) }

    // Staggered 2027 entrance visibility flags
    var showHero by remember { mutableStateOf(false) }
    var showBento by remember { mutableStateOf(false) }
    var showCta by remember { mutableStateOf(false) }

    LaunchedEffect(Unit) {
        showHero = true
        delay(110)
        showBento = true
        delay(110)
        showCta = true
    }

    LaunchedEffect(Unit) {
        autoSignInJob = attemptAutoSignIn(
            context = context,
            credentialManager = credentialManager,
            onAuthSuccess = {
                isCheckingAuto = false
                onAuthSuccess()
            },
            onUnauthenticated = {
                isCheckingAuto = false
            },
            scope = scope
        )
    }

    // Continuous 2027 Aurora Mesh animation
    val ambientTransition = rememberInfiniteTransition(label = "AuthAurora2027")
    val driftPhase by ambientTransition.animateFloat(
        initialValue = 0f,
        targetValue = (2f * PI).toFloat(),
        animationSpec = infiniteRepeatable(
            animation = tween(14000, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "AuroraDrift"
    )
    val shimmerSweep by ambientTransition.animateFloat(
        initialValue = -0.3f,
        targetValue = 1.3f,
        animationSpec = infiniteRepeatable(
            animation = tween(3200, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "CtaShimmer"
    )
    val livePulse by ambientTransition.animateFloat(
        initialValue = 0.55f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(1300, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "StatusPulse"
    )

    val bgSurface = MaterialTheme.colorScheme.background
    val cardSurface = MaterialTheme.colorScheme.surfaceContainerLow
    val subtleOutline = MaterialTheme.colorScheme.outlineVariant

    val capabilities = remember {
        listOf(
            BentoAuthCapability(
                title = "Bulutli Xotira",
                subtitle = "Real-vaqt sinxron",
                icon = Icons.Rounded.CloudDone,
                accent = SparkCyan
            ),
            BentoAuthCapability(
                title = "Multi-Model AI",
                subtitle = "Gemini · Claude · GPT",
                icon = Icons.Rounded.AutoAwesome,
                accent = SparkViolet
            ),
            BentoAuthCapability(
                title = "Media Studio",
                subtitle = "Rasm, PDF & MP4",
                icon = Icons.Rounded.Movie,
                accent = SparkTerracotta
            ),
            BentoAuthCapability(
                title = "Ovoz & SkyDive",
                subtitle = "O'zbekcha jonli ovoz",
                icon = Icons.Rounded.GraphicEq,
                accent = SparkTeal
            )
        )
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(bgSurface)
            .drawBehind {
                val w = size.width
                val h = size.height
                // Drifting 2027 radial nebula fields
                val orb1Center = Offset(
                    x = w * (0.22f + 0.10f * cos(driftPhase)),
                    y = h * (0.16f + 0.05f * sin(driftPhase))
                )
                val orb2Center = Offset(
                    x = w * (0.82f + 0.08f * sin(driftPhase * 0.8f)),
                    y = h * (0.34f + 0.07f * cos(driftPhase * 0.8f))
                )
                val orb3Center = Offset(
                    x = w * (0.50f + 0.12f * cos(driftPhase * 0.6f + 1.4f)),
                    y = h * (0.84f + 0.05f * sin(driftPhase * 0.6f))
                )

                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(SparkCyan.copy(alpha = 0.17f), Color.Transparent),
                        center = orb1Center,
                        radius = w * 0.72f
                    ),
                    radius = w * 0.72f,
                    center = orb1Center
                )
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(SparkViolet.copy(alpha = 0.16f), Color.Transparent),
                        center = orb2Center,
                        radius = w * 0.68f
                    ),
                    radius = w * 0.68f,
                    center = orb2Center
                )
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(SparkTerracotta.copy(alpha = 0.12f), Color.Transparent),
                        center = orb3Center,
                        radius = w * 0.62f
                    ),
                    radius = w * 0.62f,
                    center = orb3Center
                )

                // Minimal spatial grid nodes
                val step = 52.dp.toPx()
                val cols = (w / step).toInt()
                val rows = (h / step).toInt().coerceAtMost(14)
                for (r in 1..rows) {
                    for (c in 1..cols) {
                        val alpha = 0.05f + 0.04f * sin(driftPhase + r * 0.6f + c * 0.4f)
                        drawCircle(
                            color = SparkCyan.copy(alpha = alpha.coerceIn(0.02f, 0.11f)),
                            radius = 1.4.dp.toPx(),
                            center = Offset(c * step, r * step)
                        )
                    }
                }
            }
            .statusBarsPadding()
            .navigationBarsPadding(),
        contentAlignment = Alignment.Center
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 22.dp, vertical = 18.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            Spacer(modifier = Modifier.height(6.dp))

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 460.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                AnimatedVisibility(
                    visible = showHero,
                    enter = fadeIn(tween(420)) + slideInVertically(
                        animationSpec = spring(
                            dampingRatio = Spring.DampingRatioLowBouncy,
                            stiffness = Spring.StiffnessMediumLow
                        )
                    ) { -it / 3 }
                ) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        // Top 2027 Editorial Pill
                        Surface(
                            shape = CircleShape,
                            color = cardSurface.copy(alpha = 0.85f),
                            border = BorderStroke(
                                1.dp,
                                Brush.horizontalGradient(
                                    listOf(
                                        SparkCyan.copy(alpha = 0.45f),
                                        SparkViolet.copy(alpha = 0.45f),
                                        SparkTerracotta.copy(alpha = 0.45f)
                                    )
                                )
                            )
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(8.dp)
                                        .clip(CircleShape)
                                        .background(SparkTeal.copy(alpha = livePulse))
                                )
                                Text(
                                    text = "COREX OS • 2027 EDITION",
                                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                            }
                        }

                        CoreXOrbCanvas(
                            orbSize = 148.dp,
                            isActive = isLoading || isCheckingAuto
                        )

                        val brandHeadline = buildAnnotatedString {
                            withStyle(
                                SpanStyle(
                                    brush = Brush.linearGradient(
                                        listOf(SparkCyan, SparkViolet, SparkTerracotta)
                                    )
                                )
                            ) {
                                append("CoreX")
                            }
                            append(" AI & Bulut")
                        }

                        Text(
                            text = brandHeadline,
                            style = MaterialTheme.typography.displaySmall.copy(fontWeight = FontWeight.Bold),
                            color = MaterialTheme.colorScheme.onSurface,
                            textAlign = TextAlign.Center
                        )

                        Text(
                            text = "Gemini, Claude va Perplexity kuchlari bitta makonda. Suhbatlar, xotira va media yaratishni bulutda davom ettiring.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            textAlign = TextAlign.Center,
                            modifier = Modifier.padding(horizontal = 6.dp)
                        )
                    }
                }

                // 2x2 Frosted Bento Grid
                AnimatedVisibility(
                    visible = showBento,
                    enter = fadeIn(tween(460)) + slideInVertically(
                        animationSpec = spring(
                            dampingRatio = Spring.DampingRatioLowBouncy,
                            stiffness = Spring.StiffnessMediumLow
                        )
                    ) { it / 3 }
                ) {
                    Column(
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        capabilities.chunked(2).forEach { rowItems ->
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                rowItems.forEach { item ->
                                    AuthBentoCard(
                                        item = item,
                                        surfaceColor = cardSurface.copy(alpha = 0.88f),
                                        borderColor = subtleOutline,
                                        modifier = Modifier.weight(1f)
                                    )
                                }
                            }
                        }
                    }
                }

                errorMessage?.let { msg ->
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = MaterialTheme.colorScheme.errorContainer,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.error.copy(alpha = 0.35f)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            verticalAlignment = Alignment.Top,
                            modifier = Modifier.padding(start = 14.dp, top = 8.dp, bottom = 8.dp, end = 4.dp)
                        ) {
                            Text(
                                text = msg,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onErrorContainer,
                                modifier = Modifier
                                    .weight(1f)
                                    .padding(vertical = 6.dp)
                            )
                            IconButton(
                                onClick = {
                                    val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                                    cm.setPrimaryClip(ClipData.newPlainText("CoreX Auth Error", msg))
                                    copiedError = true
                                },
                                modifier = Modifier.testTag("copy_auth_error_button")
                            ) {
                                Icon(
                                    imageVector = if (copiedError) Icons.Rounded.Check else Icons.Rounded.ContentCopy,
                                    contentDescription = "Xatolikni nusxalash",
                                    tint = MaterialTheme.colorScheme.onErrorContainer,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        }
                    }
                }

                AnimatedVisibility(
                    visible = showCta,
                    enter = fadeIn(tween(460)) + slideInVertically(
                        animationSpec = spring(
                            dampingRatio = Spring.DampingRatioLowBouncy,
                            stiffness = Spring.StiffnessMediumLow
                        )
                    ) { it / 2 }
                ) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        val interactionSource = remember { MutableInteractionSource() }
                        val isPressed by interactionSource.collectIsPressedAsState()
                        val ctaScale by animateFloatAsState(
                            targetValue = if (isPressed) 0.97f else 1f,
                            animationSpec = spring(stiffness = Spring.StiffnessMedium),
                            label = "GoogleBtnScale"
                        )
                        val ctaBrush = CoreXBrandTokens.ctaBrush()

                        Surface(
                            shape = CircleShape,
                            color = Color.Transparent,
                            border = BorderStroke(
                                width = 1.5.dp,
                                brush = Brush.linearGradient(
                                    colors = listOf(
                                        SparkCyan.copy(alpha = 0.85f),
                                        SparkViolet.copy(alpha = 0.9f),
                                        SparkTerracotta.copy(alpha = 0.85f)
                                    ),
                                    start = Offset(shimmerSweep * 400f, 0f),
                                    end = Offset(shimmerSweep * 400f + 300f, 120f)
                                )
                            ),
                            shadowElevation = 8.dp,
                            modifier = Modifier
                                .fillMaxWidth()
                                .graphicsLayer {
                                    scaleX = ctaScale
                                    scaleY = ctaScale
                                }
                        ) {
                            Button(
                                onClick = {
                                    autoSignInJob?.cancel()
                                    autoSignInJob = null
                                    isCheckingAuto = false
                                    copiedError = false
                                    errorMessage = null
                                    isLoading = true
                                    onGoogleSignInClicked(
                                        context = context,
                                        credentialManager = credentialManager,
                                        onAuthSuccess = {
                                            isLoading = false
                                            onAuthSuccess()
                                        },
                                        onAuthError = { msg ->
                                            isLoading = false
                                            errorMessage = msg
                                        },
                                        scope = scope,
                                        onAuthCancelled = {
                                            isLoading = false
                                        }
                                    )
                                },
                                enabled = !isLoading,
                                interactionSource = interactionSource,
                                shape = CircleShape,
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = Color.Transparent,
                                    contentColor = Color.White
                                ),
                                contentPadding = PaddingValues(0.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(min = 56.dp)
                                    .testTag("google_sign_in_button")
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .heightIn(min = 56.dp)
                                        .clip(CircleShape)
                                        .background(ctaBrush)
                                        .padding(horizontal = 20.dp, vertical = 12.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.Center
                                ) {
                                    if (isLoading || isCheckingAuto) {
                                        CircularProgressIndicator(
                                            modifier = Modifier.size(20.dp),
                                            color = Color.White,
                                            strokeWidth = 2.dp
                                        )
                                        Spacer(modifier = Modifier.size(10.dp))
                                        Text(
                                            text = if (isCheckingAuto) "Hisob tekshirilmoqda..." else "Google orqali kirilmoqda...",
                                            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                                            color = Color.White
                                        )
                                    } else {
                                        Box(
                                            modifier = Modifier
                                                .size(28.dp)
                                                .clip(CircleShape)
                                                .background(Color.White),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            GoogleColorGMark(modifier = Modifier.size(16.dp))
                                        }
                                        Spacer(modifier = Modifier.size(12.dp))
                                        Text(
                                            text = "Sign in with Google",
                                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                            color = Color.White
                                        )
                                    }
                                }
                            }
                        }

                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.VerifiedUser,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(14.dp)
                            )
                            Text(
                                text = "Shaxsiy ma'lumotlar shifrlangan va faqat sizga tegishli",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                textAlign = TextAlign.Center
                            )
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(6.dp))
        }
    }
}

@Composable
private fun AuthBentoCard(
    item: BentoAuthCapability,
    surfaceColor: Color,
    borderColor: Color,
    modifier: Modifier = Modifier
) {
    Surface(
        shape = RoundedCornerShape(18.dp),
        color = surfaceColor,
        border = BorderStroke(1.dp, borderColor),
        tonalElevation = 1.dp,
        modifier = modifier.heightIn(min = 90.dp)
    ) {
        Column(
            modifier = Modifier.padding(13.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(32.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(item.accent.copy(alpha = 0.16f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = item.icon,
                    contentDescription = null,
                    tint = item.accent,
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

@Composable
private fun GoogleColorGMark(modifier: Modifier = Modifier) {
    Canvas(modifier = modifier) {
        val stroke = size.minDimension * 0.21f
        val inset = stroke / 2f
        val arcSize = Size(size.width - stroke, size.height - stroke)
        val topLeft = Offset(inset, inset)

        // Google 4-color ring arcs
        drawArc(
            color = Color(0xFFEA4335), // Red
            startAngle = 215f,
            sweepAngle = 105f,
            useCenter = false,
            topLeft = topLeft,
            size = arcSize,
            style = Stroke(width = stroke, cap = StrokeCap.Butt)
        )
        drawArc(
            color = Color(0xFFFBBC05), // Yellow
            startAngle = 145f,
            sweepAngle = 72f,
            useCenter = false,
            topLeft = topLeft,
            size = arcSize,
            style = Stroke(width = stroke, cap = StrokeCap.Butt)
        )
        drawArc(
            color = Color(0xFF34A853), // Green
            startAngle = 42f,
            sweepAngle = 105f,
            useCenter = false,
            topLeft = topLeft,
            size = arcSize,
            style = Stroke(width = stroke, cap = StrokeCap.Butt)
        )
        drawArc(
            color = Color(0xFF4285F4), // Blue
            startAngle = -5f,
            sweepAngle = 50f,
            useCenter = false,
            topLeft = topLeft,
            size = arcSize,
            style = Stroke(width = stroke, cap = StrokeCap.Butt)
        )
        // Blue horizontal crossbar of 'G'
        drawLine(
            color = Color(0xFF4285F4),
            start = Offset(size.width * 0.50f, size.height * 0.50f),
            end = Offset(size.width - inset, size.height * 0.50f),
            strokeWidth = stroke,
            cap = StrokeCap.Round
        )
    }
}
