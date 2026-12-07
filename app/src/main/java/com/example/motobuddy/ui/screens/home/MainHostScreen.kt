package com.example.motobuddy.ui.screens.home

import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Explore
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.SmartToy
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.navigation.NavController
import com.example.motobuddy.ui.components.moto3DCarouselItem
import com.example.motobuddy.ui.screens.maintenance.MechanicAssistantScreen
import com.example.motobuddy.ui.screens.profile.MyProfileScreen
import com.example.motobuddy.ui.screens.tripplanning.TripPlanningScreen
import com.example.motobuddy.ui.theme.*
import kotlinx.coroutines.launch

private data class NavTabConfig(
    val index: Int,
    val label: String,
    val icon: ImageVector
)

private val MAIN_NAV_TABS = listOf(
    NavTabConfig(0, "Home", Icons.Default.Home),
    NavTabConfig(1, "Explore", Icons.Default.Explore),
    NavTabConfig(2, "Mechanic", Icons.Default.SmartToy),
    NavTabConfig(3, "Profile", Icons.Default.Person)
)

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun MainHostScreen(navController: NavController) {
    val pagerState = rememberPagerState(pageCount = { MAIN_NAV_TABS.size })
    val coroutineScope = rememberCoroutineScope()

    val navItemColors = NavigationBarItemDefaults.colors(
        selectedIconColor = MidnightNavy,
        selectedTextColor = VibrantOrange,
        unselectedIconColor = TextSecondary,
        unselectedTextColor = TextSecondary,
        indicatorColor = Color.Transparent
    )

    Scaffold(
        containerColor = MidnightNavy,
        bottomBar = {
            Surface(
                color = DarkGraphite,
                shadowElevation = 12.dp
            ) {
                Column {
                    HorizontalDivider(color = DividerBorderColor, thickness = 1.dp)
                    NavigationBar(
                        containerColor = DarkGraphite,
                        contentColor = TextPrimary,
                        tonalElevation = 0.dp
                    ) {
                        MAIN_NAV_TABS.forEach { tab ->
                            val isSelected = pagerState.currentPage == tab.index
                            val iconScale by animateFloatAsState(
                                targetValue = if (isSelected) 1.18f else 1f,
                                animationSpec = spring(
                                    dampingRatio = Spring.DampingRatioMediumBouncy,
                                    stiffness = Spring.StiffnessMediumLow
                                ),
                                label = "navScale_${tab.index}"
                            )
                            val iconLift by animateDpAsState(
                                targetValue = if (isSelected) (-4).dp else 0.dp,
                                animationSpec = spring(
                                    dampingRatio = Spring.DampingRatioMediumBouncy,
                                    stiffness = Spring.StiffnessMediumLow
                                ),
                                label = "navLift_${tab.index}"
                            )

                            NavigationBarItem(
                                selected = isSelected,
                                onClick = {
                                    coroutineScope.launch {
                                        pagerState.animateScrollToPage(tab.index)
                                    }
                                },
                                icon = {
                                    Box(
                                        modifier = Modifier
                                            .offset(y = iconLift)
                                            .graphicsLayer {
                                                scaleX = iconScale
                                                scaleY = iconScale
                                            }
                                            .then(
                                                if (isSelected) {
                                                    Modifier
                                                        .shadow(
                                                            elevation = 8.dp,
                                                            shape = RoundedCornerShape(14.dp),
                                                            ambientColor = VibrantOrange,
                                                            spotColor = VibrantOrange
                                                        )
                                                        .clip(RoundedCornerShape(14.dp))
                                                        .background(VibrantOrange)
                                                        .border(
                                                            1.dp,
                                                            OrangeLight.copy(alpha = 0.7f),
                                                            RoundedCornerShape(14.dp)
                                                        )
                                                        .padding(horizontal = 14.dp, vertical = 5.dp)
                                                } else {
                                                    Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                                                }
                                            ),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Icon(tab.icon, contentDescription = tab.label)
                                    }
                                },
                                label = {
                                    Text(
                                        tab.label,
                                        fontSize = 11.sp,
                                        fontWeight = if (isSelected) FontWeight.ExtraBold else FontWeight.Medium
                                    )
                                },
                                colors = navItemColors
                            )
                        }
                    }
                }
            }
        }
    ) { paddingValues ->
        Surface(
            modifier = Modifier
                .fillMaxSize()
                .padding(paddingValues),
            color = MidnightNavy
        ) {
            HorizontalPager(
                state = pagerState,
                modifier = Modifier.fillMaxSize()
            ) { page ->
                androidx.compose.foundation.layout.Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .moto3DCarouselItem(pagerState = pagerState, page = page, maxRotationY = 14f, minScale = 0.94f)
                ) {
                    when (page) {
                        0 -> DashboardScreen(navController)
                        1 -> TripPlanningScreen(navController)
                        2 -> MechanicAssistantScreen(navController)
                        3 -> MyProfileScreen(navController)
                    }
                }
            }
        }
    }
}
