package com.example.motobuddy

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.navigation.NavController
import androidx.navigation.compose.rememberNavController
import com.example.motobuddy.data.local.AuthManager
import com.example.motobuddy.data.remote.ApiConstants
import com.example.motobuddy.navigation.AppNavigation
import com.example.motobuddy.navigation.Screen
import com.example.motobuddy.ui.theme.*
import org.maplibre.android.MapLibre

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        // Initialize API host auto-detection & MapLibre Native SDK for Android
        ApiConstants.init(applicationContext)
        MapLibre.getInstance(this)

        setContent {
            MotoBuddyTheme {
                val navController = rememberNavController()

                Surface(
                    modifier = Modifier.fillMaxSize(),
                    color = MaterialTheme.colorScheme.background
                ) {
                    AppNavigation(navController)
                }
            }
        }
    }
}

@Composable
fun MotoBuddyScreen(navController: NavController? = null) {
    val context = LocalContext.current
    val authManager = androidx.compose.runtime.remember { AuthManager(context) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    colors = listOf(CarbonBlack, MidnightNavy, DarkGraphite)
                )
            )
            .statusBarsPadding()
            .navigationBarsPadding()
            .padding(horizontal = 24.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Spacer(modifier = Modifier.height(28.dp))

        // Top Kicker Pill
        Surface(
            shape = RoundedCornerShape(50),
            color = CardBackground,
            border = BorderStroke(1.dp, VibrantOrange.copy(alpha = 0.5f))
        ) {
            Text(
                text = "YOUR NEXT CHAPTER STARTS HERE",
                color = VibrantOrange,
                fontSize = 10.sp,
                letterSpacing = 1.6.sp,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp)
            )
        }

        Spacer(modifier = Modifier.height(24.dp))

        // Main Hero Photo Card with Overlapping Emblem Button
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(390.dp)
        ) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .clip(RoundedCornerShape(28.dp))
                    .border(1.dp, DividerBorderColor, RoundedCornerShape(28.dp))
            ) {
                Image(
                    painter = painterResource(id = R.drawable.img_hero_adventure_ride),
                    contentDescription = "Adventure Motorcycle Landscape",
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize()
                )
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(
                            Brush.verticalGradient(
                                colors = listOf(
                                    Color.Transparent,
                                    MidnightNavy.copy(alpha = 0.35f),
                                    MidnightNavy.copy(alpha = 0.88f)
                                )
                            )
                        )
                )
            }

            // Overlapping Action Button
            Box(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .offset(y = 32.dp)
                    .size(74.dp)
                    .clip(RoundedCornerShape(24.dp))
                    .background(
                        Brush.linearGradient(
                            colors = listOf(OrangeLight, VibrantOrange, OrangeDeep)
                        )
                    )
                    .border(2.dp, MidnightNavy, RoundedCornerShape(24.dp))
                    .clickable {
                        val target = if (authManager.isLoggedIn()) Screen.MainHost.route else Screen.Login.route
                        navController?.navigate(target)
                    },
                contentAlignment = Alignment.Center
            ) {
                // Creative Helmet & Wrench Logo
                Canvas(modifier = Modifier.size(36.dp).align(Alignment.Center)) {
                    val w = size.width
                    val h = size.height
                    val cX = w / 2
                    val cY = h / 2

                    rotate(45f, pivot = Offset(cX, cY)) {
                        drawRoundRect(
                            color = MidnightNavy,
                            topLeft = Offset(w * 0.4f, h * 0.15f),
                            size = Size(w * 0.2f, h * 0.7f),
                            cornerRadius = CornerRadius(w * 0.1f, w * 0.1f)
                        )
                        drawArc(
                            color = MidnightNavy,
                            startAngle = 135f,
                            sweepAngle = 270f,
                            useCenter = false,
                            topLeft = Offset(w * 0.25f, h * 0.05f),
                            size = Size(w * 0.5f, h * 0.3f),
                            style = Stroke(width = w * 0.12f, cap = StrokeCap.Round)
                        )
                        drawCircle(
                            color = MidnightNavy,
                            radius = w * 0.2f,
                            center = Offset(w * 0.5f, h * 0.85f),
                            style = Stroke(width = w * 0.12f)
                        )
                    }

                    val hR = w * 0.35f
                    drawArc(
                        color = Color.White,
                        startAngle = 150f,
                        sweepAngle = 220f,
                        useCenter = true,
                        topLeft = Offset(cX - hR * 1.1f, cY - hR * 0.8f),
                        size = Size(hR * 2.2f, hR * 2.2f)
                    )
                    drawRoundRect(
                        color = Color.White,
                        topLeft = Offset(cX - hR * 1.1f, cY + hR * 0.2f),
                        size = Size(hR * 1.8f, hR * 0.6f),
                        cornerRadius = CornerRadius(hR * 0.3f, hR * 0.3f)
                    )
                    drawRoundRect(
                        color = MidnightNavy,
                        topLeft = Offset(cX - hR * 0.1f, cY - hR * 0.3f),
                        size = Size(hR * 1.4f, hR * 0.7f),
                        cornerRadius = CornerRadius(hR * 0.2f, hR * 0.4f)
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(56.dp))

        // Main App Title
        Text(
            text = "MotoBuddy",
            color = TextPrimary,
            fontSize = 40.sp,
            fontWeight = FontWeight.ExtraBold,
            letterSpacing = (-0.5).sp
        )

        Spacer(modifier = Modifier.height(6.dp))

        // Subtitle
        Text(
            text = "Ride Smarter. Explore Further.",
            color = TextSecondary,
            fontSize = 15.sp
        )

        Spacer(modifier = Modifier.height(20.dp))

        // Category Text
        Text(
            text = "PLAN  |  RIDE  |  CARE",
            color = ElectricCyan,
            fontSize = 11.sp,
            letterSpacing = 2.sp,
            fontWeight = FontWeight.Bold
        )

        Spacer(modifier = Modifier.height(28.dp))

        // Stylized Route Line
        Canvas(
            modifier = Modifier
                .width(180.dp)
                .height(34.dp)
        ) {
            val path = Path().apply {
                moveTo(0f, size.height * 0.9f)
                lineTo(size.width * 0.3f, size.height * 0.9f)
                cubicTo(
                    size.width * 0.4f, size.height * 0.9f,
                    size.width * 0.45f, 0f,
                    size.width * 0.55f, 0f
                )
                cubicTo(
                    size.width * 0.6f, 0f,
                    size.width * 0.65f, size.height * 0.4f,
                    size.width * 0.75f, size.height * 0.4f
                )
                cubicTo(
                    size.width * 0.8f, size.height * 0.4f,
                    size.width * 0.85f, 0f,
                    size.width * 0.9f, 0f
                )
                lineTo(size.width, 0f)
            }

            drawPath(
                path = path,
                color = VibrantOrange,
                style = Stroke(
                    width = 2.5.dp.toPx(),
                    cap = StrokeCap.Round,
                    join = StrokeJoin.Round
                )
            )
        }
    }
}

@Preview(showBackground = true)
@Composable
fun PreviewMotoBuddyScreen() {
    MotoBuddyTheme {
        MotoBuddyScreen()
    }
}
