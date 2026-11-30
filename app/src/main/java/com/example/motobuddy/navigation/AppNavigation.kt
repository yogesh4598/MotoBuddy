package com.example.motobuddy.navigation

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalContext
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import androidx.navigation.NavHostController
import com.example.motobuddy.MotoBuddyScreen
import com.example.motobuddy.data.local.AuthManager
import com.example.motobuddy.ui.screens.home.*
import com.example.motobuddy.ui.screens.maintenance.*
import com.example.motobuddy.ui.screens.onboarding.*
import com.example.motobuddy.ui.screens.profile.*
import com.example.motobuddy.ui.screens.safety.*
import com.example.motobuddy.ui.screens.tripplanning.*

@Composable
fun AppNavigation(navController: NavHostController = rememberNavController()) {
    val context = LocalContext.current
    val authManager = remember { AuthManager(context) }
    val startDestination = remember {
        if (authManager.isLoggedIn()) Screen.MainHost.route else Screen.Login.route
    }

    NavHost(
        navController = navController,
        startDestination = startDestination,
        enterTransition = {
            slideInHorizontally(
                initialOffsetX = { it / 3 },
                animationSpec = tween(320, easing = FastOutSlowInEasing)
            ) + scaleIn(
                initialScale = 0.92f,
                animationSpec = tween(320, easing = FastOutSlowInEasing)
            ) + fadeIn(animationSpec = tween(260))
        },
        exitTransition = {
            slideOutHorizontally(
                targetOffsetX = { -it / 4 },
                animationSpec = tween(300, easing = FastOutSlowInEasing)
            ) + scaleOut(
                targetScale = 0.92f,
                animationSpec = tween(300, easing = FastOutSlowInEasing)
            ) + fadeOut(animationSpec = tween(240))
        },
        popEnterTransition = {
            slideInHorizontally(
                initialOffsetX = { -it / 3 },
                animationSpec = tween(320, easing = FastOutSlowInEasing)
            ) + scaleIn(
                initialScale = 0.92f,
                animationSpec = tween(320, easing = FastOutSlowInEasing)
            ) + fadeIn(animationSpec = tween(260))
        },
        popExitTransition = {
            slideOutHorizontally(
                targetOffsetX = { it / 3 },
                animationSpec = tween(300, easing = FastOutSlowInEasing)
            ) + scaleOut(
                targetScale = 0.90f,
                animationSpec = tween(300, easing = FastOutSlowInEasing)
            ) + fadeOut(animationSpec = tween(240))
        }
    ) {
        composable(Screen.MotoBuddyLanding.route) {
            MotoBuddyScreen(navController = navController)
        }
        composable(Screen.Splash.route) { SplashScreen(navController) }
        composable(Screen.Welcome.route) { WelcomeScreen(navController) }
        composable(Screen.Onboarding.route) { OnboardingScreen(navController) }
        composable(Screen.Login.route) { LoginScreen(navController) }
        composable(Screen.Register.route) { RegisterScreen(navController) }
        composable(Screen.ForgotPassword.route) { ForgotPasswordScreen(navController) }
        composable(Screen.UserProfileSetup.route) { UserProfileSetupScreen(navController) }

        composable(Screen.MainHost.route) { MainHostScreen(navController) }

        composable(Screen.Dashboard.route) { DashboardScreen(navController) }
        composable(Screen.Notification.route) { NotificationScreen(navController) }
        composable(Screen.Search.route) { SearchScreen(navController) }
        composable(Screen.Settings.route) { SettingsScreen(navController) }

        composable(Screen.TripPlanning.route) { TripPlanningScreen(navController) }
        composable(Screen.RouteSelection.route) { RouteSelectionScreen(navController) }
        composable(Screen.RouteDetails.route) { RouteDetailsScreen(navController) }
        composable(Screen.LiveNavigation.route) { LiveNavigationScreen(navController) }
        composable(Screen.TripSummary.route) { TripSummaryScreen(navController) }
        composable(Screen.ScenicRoutes.route) { ScenicRoutesScreen(navController) }
        composable(Screen.TouristPlaces.route) { TouristPlacesScreen(navController) }
        composable(Screen.TripHistory.route) { TripHistoryScreen(navController) }
        composable(Screen.FuelCostCalculator.route) { FuelCostCalculatorScreen(navController) }
        composable(Screen.WeatherRoadConditions.route) { WeatherRoadConditionsScreen(navController) }

        composable(Screen.AiFeaturesHub.route) { AiFeaturesHubScreen(navController) }
        composable(Screen.MechanicAssistant.route) { MechanicAssistantScreen(navController) }
        composable(Screen.Chatbot.route) { ChatbotScreen(navController) }
        composable(Screen.BikeDiagnostics.route) { BikeDiagnosticsScreen(navController) }
        composable(Screen.MaintenanceSchedule.route) { MaintenanceScheduleScreen(navController) }
        composable(Screen.ServiceHistory.route) { ServiceHistoryScreen(navController) }
        composable(Screen.NearbyRepairShops.route) { NearbyRepairShopsScreen(navController) }
        composable(Screen.RepairShopDetails.route) { RepairShopDetailsScreen(navController) }
        composable(Screen.NearbyPetrolPumps.route) { NearbyPetrolPumpsScreen(navController) }

        composable(Screen.Safety.route) { SafetyScreen(navController) }
        composable(Screen.EmergencySOS.route) { EmergencySOSScreen(navController) }
        composable(Screen.EmergencyContacts.route) { EmergencyContactsScreen(navController) }
        composable(Screen.AccidentAssistance.route) { AccidentAssistanceScreen(navController) }
        composable(Screen.NearbyHospitals.route) { NearbyHospitalsScreen(navController) }
        composable(Screen.BikeDocuments.route) { BikeDocumentsScreen(navController) }

        composable(Screen.MyProfile.route) { MyProfileScreen(navController) }
        composable(Screen.EditProfile.route) { EditProfileScreen(navController) }
        composable(Screen.MyBike.route) { MyBikeScreen(navController) }
        composable(Screen.Achievements.route) { AchievementsScreen(navController) }
        composable(Screen.AppPreferences.route) { AppPreferencesScreen(navController) }
        composable(Screen.About.route) { AboutScreen(navController) }
    }
}
