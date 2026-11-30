package com.example.motobuddy.ui.screens.home

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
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
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Modifier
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

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun MainHostScreen(navController: NavController) {
    val pagerState = rememberPagerState(pageCount = { 4 })
    val coroutineScope = rememberCoroutineScope()

    val navItemColors = NavigationBarItemDefaults.colors(
        selectedIconColor = VibrantOrange,
        selectedTextColor = VibrantOrange,
        unselectedIconColor = TextSecondary,
        unselectedTextColor = TextSecondary,
        indicatorColor = VibrantOrange.copy(alpha = 0.16f)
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
                        NavigationBarItem(
                            selected = pagerState.currentPage == 0,
                            onClick = { coroutineScope.launch { pagerState.animateScrollToPage(0) } },
                            icon = { Icon(Icons.Default.Home, contentDescription = "Home") },
                            label = {
                                Text(
                                    "Home",
                                    fontSize = 11.sp,
                                    fontWeight = if (pagerState.currentPage == 0) FontWeight.Bold else FontWeight.Medium
                                )
                            },
                            colors = navItemColors
                        )
                        NavigationBarItem(
                            selected = pagerState.currentPage == 1,
                            onClick = { coroutineScope.launch { pagerState.animateScrollToPage(1) } },
                            icon = { Icon(Icons.Default.Explore, contentDescription = "Explore") },
                            label = {
                                Text(
                                    "Explore",
                                    fontSize = 11.sp,
                                    fontWeight = if (pagerState.currentPage == 1) FontWeight.Bold else FontWeight.Medium
                                )
                            },
                            colors = navItemColors
                        )
                        NavigationBarItem(
                            selected = pagerState.currentPage == 2,
                            onClick = { coroutineScope.launch { pagerState.animateScrollToPage(2) } },
                            icon = { Icon(Icons.Default.SmartToy, contentDescription = "Mechanic") },
                            label = {
                                Text(
                                    "Mechanic",
                                    fontSize = 11.sp,
                                    fontWeight = if (pagerState.currentPage == 2) FontWeight.Bold else FontWeight.Medium
                                )
                            },
                            colors = navItemColors
                        )
                        NavigationBarItem(
                            selected = pagerState.currentPage == 3,
                            onClick = { coroutineScope.launch { pagerState.animateScrollToPage(3) } },
                            icon = { Icon(Icons.Default.Person, contentDescription = "Profile") },
                            label = {
                                Text(
                                    "Profile",
                                    fontSize = 11.sp,
                                    fontWeight = if (pagerState.currentPage == 3) FontWeight.Bold else FontWeight.Medium
                                )
                            },
                            colors = navItemColors
                        )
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
