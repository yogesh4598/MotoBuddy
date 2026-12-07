package com.example.motobuddy.ui.components

import androidx.annotation.DrawableRes
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Image
import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.motobuddy.ui.theme.*
import kotlinx.coroutines.delay
import kotlin.math.roundToInt

/**
 * Consistent metallic dark top bar with subtle bottom divider and optional subtitle/actions.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MotoTopBar(
    title: String,
    subtitle: String? = null,
    onBackClick: (() -> Unit)? = null,
    actions: @Composable RowScope.() -> Unit = {}
) {
    Column(modifier = Modifier.background(MidnightNavy)) {
        TopAppBar(
            title = {
                Column {
                    Text(
                        text = title,
                        color = TextPrimary,
                        fontWeight = FontWeight.Bold,
                        fontSize = 18.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    if (!subtitle.isNullOrBlank()) {
                        Text(
                            text = subtitle,
                            color = VibrantOrange,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            },
            colors = TopAppBarDefaults.topAppBarColors(
                containerColor = MidnightNavy,
                titleContentColor = TextPrimary
            ),
            navigationIcon = {
                if (onBackClick != null) {
                    IconButton(onClick = onBackClick) {
                        Box(
                            modifier = Modifier
                                .size(36.dp)
                                .clip(CircleShape)
                                .background(CardBackground)
                                .border(1.dp, DividerBorderColor, CircleShape),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                                contentDescription = "Back",
                                tint = TextPrimary,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                }
            },
            actions = actions
        )
        HorizontalDivider(color = SubtleBorderColor, thickness = 1.dp)
    }
}

/**
 * Full-bleed photographic banner card with dark scrim gradient for crisp typography readability.
 */
@Composable
fun MotoPhotoBanner(
    @DrawableRes imageRes: Int,
    badgeText: String,
    title: String,
    subtitle: String,
    modifier: Modifier = Modifier,
    height: Dp = 176.dp,
    badgeIcon: ImageVector? = null,
    accentColor: Color = VibrantOrange,
    onClick: (() -> Unit)? = null
) {
    val shape = RoundedCornerShape(20.dp)
    val interactionSource = remember { MutableInteractionSource() }
    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(height)
            .moto3DEntrance(initialRotationX = 12f)
            .moto3DPressTilt(interactionSource = interactionSource, enabled = onClick != null, maxTiltDeg = 4.5f)
            .clip(shape)
            .border(1.dp, DividerBorderColor, shape)
            .then(
                if (onClick != null) Modifier.clickable(interactionSource = interactionSource, indication = LocalIndication.current) { onClick() }
                else Modifier
            )
    ) {
        Image(
            painter = painterResource(id = imageRes),
            contentDescription = title,
            contentScale = ContentScale.Crop,
            modifier = Modifier.fillMaxSize()
        )
        // Multi-stop dark scrim for legible white text
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        colors = listOf(
                            MidnightNavy.copy(alpha = 0.25f),
                            MidnightNavy.copy(alpha = 0.55f),
                            MidnightNavy.copy(alpha = 0.94f)
                        )
                    )
                )
        )
        // Top accent badge
        Row(
            modifier = Modifier
                .align(Alignment.TopStart)
                .padding(14.dp)
                .clip(RoundedCornerShape(50))
                .background(MidnightNavy.copy(alpha = 0.82f))
                .border(1.dp, accentColor.copy(alpha = 0.6f), RoundedCornerShape(50))
                .padding(horizontal = 10.dp, vertical = 5.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (badgeIcon != null) {
                Icon(
                    imageVector = badgeIcon,
                    contentDescription = null,
                    tint = accentColor,
                    modifier = Modifier.size(13.dp)
                )
                Spacer(modifier = Modifier.width(6.dp))
            }
            Text(
                text = badgeText.uppercase(),
                color = TextPrimary,
                fontSize = 10.sp,
                fontWeight = FontWeight.Bold,
                letterSpacing = 1.1.sp
            )
        }

        Column(
            modifier = Modifier
                .align(Alignment.BottomStart)
                .padding(16.dp)
        ) {
            Text(
                text = title,
                color = TextPrimary,
                fontSize = 20.sp,
                fontWeight = FontWeight.ExtraBold,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
            Spacer(modifier = Modifier.height(3.dp))
            Text(
                text = subtitle,
                color = TextSecondary,
                fontSize = 12.sp,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

/**
 * Tactile 3D anodized metallic card with recessed depth shadow & top specular rim.
 */
@Composable
fun MotoCard(
    modifier: Modifier = Modifier,
    borderColor: Color = DividerBorderColor,
    containerColor: Color = CardBackground,
    onClick: (() -> Unit)? = null,
    content: @Composable ColumnScope.() -> Unit
) {
    val shape = RoundedCornerShape(20.dp)
    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()
    val pressOffset by animateFloatAsState(
        targetValue = if (onClick != null && isPressed) 1f else 0f,
        animationSpec = spring(dampingRatio = Spring.DampingRatioMediumBouncy),
        label = "card_press"
    )
    Box(
        modifier = modifier
            .fillMaxWidth()
            .moto3DEntrance(initialRotationX = 9f)
            .moto3DPressTilt(interactionSource = interactionSource, enabled = onClick != null, maxTiltDeg = 4.5f)
    ) {
        // 3D Bottom Plinth Lip
        Box(
            modifier = Modifier
                .matchParentSize()
                .padding(top = 4.dp)
                .clip(shape)
                .background(Color(0xFF05070B))
        )
        Surface(
            shape = shape,
            color = containerColor,
            border = BorderStroke(1.dp, borderColor),
            shadowElevation = 6.dp,
            modifier = Modifier
                .fillMaxWidth()
                .padding(bottom = 4.dp)
                .offset { IntOffset(0, (3.dp.toPx() * pressOffset).roundToInt()) }
                .then(
                    if (onClick != null) Modifier.clip(shape).clickable(interactionSource = interactionSource, indication = LocalIndication.current) { onClick() }
                    else Modifier
                )
        ) {
            Column(
                modifier = Modifier
                    .background(
                        Brush.verticalGradient(
                            colors = listOf(
                                Color.White.copy(alpha = 0.055f),
                                ElevatedCardBackground.copy(alpha = 0.25f),
                                Color.Transparent
                            )
                        )
                    )
                    .padding(16.dp),
                content = content
            )
        }
    }
}

/**
 * Consistent tracked section header with optional right-side action link.
 */
@Composable
fun MotoSectionHeader(
    title: String,
    modifier: Modifier = Modifier,
    actionText: String? = null,
    onActionClick: (() -> Unit)? = null
) {
    Row(
        modifier = modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(
                modifier = Modifier
                    .width(3.dp)
                    .height(14.dp)
                    .clip(RoundedCornerShape(2.dp))
                    .background(VibrantOrange)
            )
            Spacer(modifier = Modifier.width(8.dp))
            Text(
                text = title.uppercase(),
                color = TextSecondary,
                fontSize = 11.sp,
                fontWeight = FontWeight.Bold,
                letterSpacing = 1.3.sp
            )
        }
        if (actionText != null && onActionClick != null) {
            Text(
                text = actionText,
                color = VibrantOrange,
                fontSize = 12.sp,
                fontWeight = FontWeight.Bold,
                modifier = Modifier
                    .clip(RoundedCornerShape(8.dp))
                    .clickable { onActionClick() }
                    .padding(horizontal = 6.dp, vertical = 2.dp)
            )
        }
    }
}

/**
 * Primary high-contrast tactile 3D push-button with spring depression & specular sheen.
 */
@Composable
fun MotoPrimaryButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    icon: ImageVector? = null,
    enabled: Boolean = true,
    isLoading: Boolean = false,
    containerColor: Color = VibrantOrange,
    contentColor: Color = MidnightNavy
) {
    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()
    val isActive = enabled && !isLoading
    val pressProgress by animateFloatAsState(
        targetValue = if (isActive && isPressed) 1f else 0f,
        animationSpec = spring(dampingRatio = Spring.DampingRatioMediumBouncy, stiffness = Spring.StiffnessMediumLow),
        label = "btn_3d_push"
    )
    val shape = RoundedCornerShape(16.dp)
    val faceColor = if (isActive) containerColor else ElevatedCardBackground
    val baseEdgeColor = lerp(faceColor, Color.Black, 0.48f)
    val topLightColor = lerp(faceColor, Color.White, 0.24f)

    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(56.dp)
            .moto3DPressTilt(interactionSource = interactionSource, enabled = isActive, maxTiltDeg = 5f, scaleDown = 0.97f)
    ) {
        // 3D Bottom Bevel Base
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(top = 5.dp)
                .clip(shape)
                .background(baseEdgeColor)
        )
        // Tactile Depressing Surface
        Surface(
            onClick = onClick,
            enabled = isActive,
            interactionSource = interactionSource,
            shape = shape,
            color = faceColor,
            contentColor = if (isActive) contentColor else MutedText,
            border = BorderStroke(1.dp, if (isActive) topLightColor.copy(alpha = 0.7f) else SubtleBorderColor),
            modifier = Modifier
                .fillMaxWidth()
                .height(51.dp)
                .offset { IntOffset(0, (4.dp.toPx() * pressProgress).roundToInt()) }
        ) {
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        Brush.verticalGradient(
                            colors = listOf(topLightColor, faceColor)
                        )
                    )
                    .motoShimmerSweep(enabled = isActive, tint = Color.White, durationMs = 3000)
                    .padding(horizontal = 16.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.Center
            ) {
                if (isLoading) {
                    CircularProgressIndicator(
                        color = contentColor,
                        strokeWidth = 2.5.dp,
                        modifier = Modifier.size(20.dp)
                    )
                } else {
                    if (icon != null) {
                        Icon(
                            imageVector = icon,
                            contentDescription = null,
                            tint = if (isActive) contentColor else MutedText,
                            modifier = Modifier.size(19.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                    }
                    Text(
                        text = text,
                        fontWeight = FontWeight.ExtraBold,
                        fontSize = 14.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
    }
}

/**
 * Secondary metallic tactile 3D push-button with extruded dark bevel & glowing rim.
 */
@Composable
fun MotoSecondaryButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    icon: ImageVector? = null,
    enabled: Boolean = true,
    accentColor: Color = VibrantOrange
) {
    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()
    val pressProgress by animateFloatAsState(
        targetValue = if (enabled && isPressed) 1f else 0f,
        animationSpec = spring(dampingRatio = Spring.DampingRatioMediumBouncy, stiffness = Spring.StiffnessMediumLow),
        label = "sec_btn_3d_push"
    )
    val shape = RoundedCornerShape(16.dp)
    val lipColor = lerp(accentColor, Color.Black, 0.72f)

    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(54.dp)
            .moto3DPressTilt(interactionSource = interactionSource, enabled = enabled, maxTiltDeg = 4.5f, scaleDown = 0.975f)
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(top = 4.dp)
                .clip(shape)
                .background(lipColor)
        )
        Surface(
            onClick = onClick,
            enabled = enabled,
            interactionSource = interactionSource,
            shape = shape,
            color = DarkGraphite,
            contentColor = if (enabled) TextPrimary else MutedText,
            border = BorderStroke(1.dp, accentColor.copy(alpha = if (enabled) 0.65f else 0.2f)),
            modifier = Modifier
                .fillMaxWidth()
                .height(50.dp)
                .offset { IntOffset(0, (3.5.dp.toPx() * pressProgress).roundToInt()) }
        ) {
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        Brush.verticalGradient(
                            colors = listOf(accentColor.copy(alpha = 0.14f), DarkGraphite)
                        )
                    )
                    .padding(horizontal = 16.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.Center
            ) {
                if (icon != null) {
                    Icon(
                        imageVector = icon,
                        contentDescription = null,
                        tint = accentColor,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                }
                Text(
                    text = text,
                    fontWeight = FontWeight.Bold,
                    fontSize = 14.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

/**
 * Styled metallic text field for forms, search, and chat inputs.
 */
@Composable
fun MotoTextField(
    value: String,
    onValueChange: (String) -> Unit,
    label: String,
    modifier: Modifier = Modifier,
    placeholder: String? = null,
    leadingIcon: ImageVector? = null,
    trailingIcon: @Composable (() -> Unit)? = null,
    enabled: Boolean = true,
    singleLine: Boolean = true,
    visualTransformation: VisualTransformation = VisualTransformation.None,
    keyboardOptions: KeyboardOptions = KeyboardOptions.Default,
    accentColor: Color = VibrantOrange
) {
    OutlinedTextField(
        value = value,
        onValueChange = onValueChange,
        enabled = enabled,
        singleLine = singleLine,
        label = { Text(label, color = TextSecondary, fontSize = 12.sp) },
        placeholder = placeholder?.let { { Text(it, color = MutedText, fontSize = 13.sp) } },
        leadingIcon = leadingIcon?.let {
            { Icon(imageVector = it, contentDescription = label, tint = accentColor, modifier = Modifier.size(20.dp)) }
        },
        trailingIcon = trailingIcon,
        visualTransformation = visualTransformation,
        keyboardOptions = keyboardOptions,
        colors = OutlinedTextFieldDefaults.colors(
            focusedBorderColor = accentColor,
            unfocusedBorderColor = DividerBorderColor,
            disabledBorderColor = SubtleBorderColor,
            focusedTextColor = TextPrimary,
            unfocusedTextColor = TextPrimary,
            disabledTextColor = MutedText,
            focusedContainerColor = CardBackground,
            unfocusedContainerColor = CardBackground,
            disabledContainerColor = DarkGraphite,
            cursorColor = accentColor
        ),
        shape = RoundedCornerShape(14.dp),
        modifier = modifier.fillMaxWidth()
    )
}

/**
 * Telemetry-style 3D stat tile for speed, distance, fuel cost, odometer, etc.
 */
@Composable
fun MotoStatTile(
    label: String,
    value: String,
    modifier: Modifier = Modifier,
    icon: ImageVector? = null,
    valueColor: Color = TextPrimary,
    accentColor: Color = VibrantOrange
) {
    val shape = RoundedCornerShape(16.dp)
    Box(modifier = modifier.moto3DEntrance(initialRotationX = 8f)) {
        Box(
            modifier = Modifier
                .matchParentSize()
                .padding(top = 3.dp)
                .clip(shape)
                .background(Color(0xFF05070B))
        )
        Surface(
            shape = shape,
            color = DarkGraphite,
            border = BorderStroke(1.dp, accentColor.copy(alpha = 0.28f)),
            modifier = Modifier
                .fillMaxWidth()
                .padding(bottom = 3.dp)
        ) {
            Column(
                modifier = Modifier
                    .background(
                        Brush.verticalGradient(
                            colors = listOf(accentColor.copy(alpha = 0.10f), Color.Transparent)
                        )
                    )
                    .padding(12.dp)
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    if (icon != null) {
                        Icon(
                            imageVector = icon,
                            contentDescription = label,
                            tint = accentColor,
                            modifier = Modifier.size(14.dp)
                        )
                        Spacer(modifier = Modifier.width(5.dp))
                    }
                    Text(
                        text = label.uppercase(),
                        color = TextSecondary,
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = 0.8.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = value,
                    color = valueColor,
                    fontSize = 17.sp,
                    fontWeight = FontWeight.ExtraBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

data class MotoSlideItem(
    val badge: String,
    val title: String,
    val subtitle: String,
    val metricValue: String = "",
    val icon: ImageVector,
    val accentColor: Color,
    val actionLabel: String = "Open",
    val onClick: (() -> Unit)? = null
)

/**
 * Interactive animated 3D Coverflow slide deck usable across any MotoBuddy screen.
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun MotoSlideDeck(
    slides: List<MotoSlideItem>,
    modifier: Modifier = Modifier,
    autoAdvanceMs: Long = 4500L
) {
    if (slides.isEmpty()) return
    val pagerState = rememberPagerState(pageCount = { slides.size })

    LaunchedEffect(slides.size, autoAdvanceMs) {
        if (autoAdvanceMs <= 0L || slides.size <= 1) return@LaunchedEffect
        while (true) {
            delay(autoAdvanceMs)
            if (!pagerState.isScrollInProgress) {
                val next = (pagerState.currentPage + 1) % slides.size
                pagerState.animateScrollToPage(
                    page = next,
                    animationSpec = tween(durationMillis = 520, easing = FastOutSlowInEasing)
                )
            }
        }
    }

    Column(modifier = modifier.fillMaxWidth()) {
        HorizontalPager(
            state = pagerState,
            pageSpacing = 12.dp,
            modifier = Modifier.fillMaxWidth()
        ) { page ->
            val slide = slides[page]
            val interactionSource = remember { MutableInteractionSource() }
            val isPressed by interactionSource.collectIsPressedAsState()
            val pressShift by animateFloatAsState(
                targetValue = if (slide.onClick != null && isPressed) 1f else 0f,
                animationSpec = spring(dampingRatio = Spring.DampingRatioMediumBouncy),
                label = "slide_push"
            )
            val shape = RoundedCornerShape(20.dp)
            val baseLip = lerp(slide.accentColor, Color.Black, 0.72f)

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .moto3DCarouselItem(pagerState = pagerState, page = page, maxRotationY = 16f, minScale = 0.92f)
                    .moto3DPressTilt(interactionSource = interactionSource, enabled = slide.onClick != null, maxTiltDeg = 4.5f)
            ) {
                Box(
                    modifier = Modifier
                        .matchParentSize()
                        .padding(top = 5.dp)
                        .clip(shape)
                        .background(baseLip)
                )
                Surface(
                    shape = shape,
                    color = CardBackground,
                    border = BorderStroke(1.dp, slide.accentColor.copy(alpha = 0.55f)),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(bottom = 5.dp)
                        .offset { IntOffset(0, (3.5.dp.toPx() * pressShift).roundToInt()) }
                        .then(
                            if (slide.onClick != null) Modifier.clip(shape).clickable(interactionSource = interactionSource, indication = LocalIndication.current) { slide.onClick.invoke() }
                            else Modifier
                        )
                ) {
                    Column(
                        modifier = Modifier
                            .background(
                                Brush.linearGradient(
                                    colors = listOf(
                                        slide.accentColor.copy(alpha = 0.18f),
                                        CardBackground,
                                        DarkGraphite
                                    )
                                )
                            )
                            .motoShimmerSweep(enabled = page == pagerState.currentPage, tint = slide.accentColor, durationMs = 3400)
                            .padding(16.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier
                                    .clip(RoundedCornerShape(50))
                                    .background(slide.accentColor.copy(alpha = 0.16f))
                                    .border(1.dp, slide.accentColor.copy(alpha = 0.45f), RoundedCornerShape(50))
                                    .padding(horizontal = 10.dp, vertical = 4.dp)
                            ) {
                                Icon(slide.icon, contentDescription = null, tint = slide.accentColor, modifier = Modifier.size(13.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    text = slide.badge.uppercase(),
                                    color = slide.accentColor,
                                    fontSize = 10.sp,
                                    fontWeight = FontWeight.ExtraBold,
                                    letterSpacing = 1.sp
                                )
                            }
                            if (slide.metricValue.isNotBlank()) {
                                Text(
                                    text = slide.metricValue,
                                    color = TextPrimary,
                                    fontSize = 14.sp,
                                    fontWeight = FontWeight.ExtraBold
                                )
                            }
                        }
                        Spacer(modifier = Modifier.height(10.dp))
                        Text(
                            text = slide.title,
                            color = TextPrimary,
                            fontSize = 17.sp,
                            fontWeight = FontWeight.ExtraBold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = slide.subtitle,
                                color = TextSecondary,
                                fontSize = 12.sp,
                                lineHeight = 17.sp,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f)
                            )
                            if (slide.onClick != null) {
                                Spacer(modifier = Modifier.width(10.dp))
                                Box(
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(10.dp))
                                        .background(slide.accentColor)
                                        .padding(horizontal = 10.dp, vertical = 6.dp)
                                ) {
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Text(
                                            text = slide.actionLabel,
                                            color = MidnightNavy,
                                            fontSize = 11.sp,
                                            fontWeight = FontWeight.ExtraBold
                                        )
                                        Icon(
                                            imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                                            contentDescription = null,
                                            tint = MidnightNavy,
                                            modifier = Modifier.size(14.dp)
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        if (slides.size > 1) {
            Spacer(modifier = Modifier.height(10.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.Center,
                verticalAlignment = Alignment.CenterVertically
            ) {
                repeat(slides.size) { index ->
                    val selected = pagerState.currentPage == index
                    val widthDp by animateDpAsState(
                        targetValue = if (selected) 24.dp else 7.dp,
                        animationSpec = spring(dampingRatio = Spring.DampingRatioMediumBouncy),
                        label = "dot_w"
                    )
                    Box(
                        modifier = Modifier
                            .padding(horizontal = 3.dp)
                            .height(6.dp)
                            .width(widthDp)
                            .clip(RoundedCornerShape(50))
                            .background(if (selected) slides[pagerState.currentPage].accentColor else DividerBorderColor)
                    )
                }
            }
        }
    }
}

/**
 * Reusable empty / error / loading state card.
 */
@Composable
fun MotoStatusCard(
    icon: ImageVector,
    title: String,
    message: String,
    accentColor: Color = VibrantOrange,
    modifier: Modifier = Modifier,
    actionLabel: String? = null,
    onActionClick: (() -> Unit)? = null
) {
    MotoCard(
        modifier = modifier,
        borderColor = accentColor.copy(alpha = 0.45f)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 8.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Box(
                modifier = Modifier
                    .size(52.dp)
                    .clip(CircleShape)
                    .background(accentColor.copy(alpha = 0.14f))
                    .border(1.dp, accentColor.copy(alpha = 0.5f), CircleShape),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = title,
                    tint = accentColor,
                    modifier = Modifier.size(26.dp)
                )
            }
            Spacer(modifier = Modifier.height(12.dp))
            Text(
                text = title,
                color = TextPrimary,
                fontSize = 16.sp,
                fontWeight = FontWeight.Bold
            )
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = message,
                color = TextSecondary,
                fontSize = 12.sp
            )
            if (actionLabel != null && onActionClick != null) {
                Spacer(modifier = Modifier.height(16.dp))
                MotoPrimaryButton(
                    text = actionLabel,
                    onClick = onActionClick,
                    containerColor = accentColor,
                    modifier = Modifier.height(44.dp)
                )
            }
        }
    }
}
