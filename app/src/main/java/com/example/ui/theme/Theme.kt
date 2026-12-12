package com.example.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp

data class DiagnosticSemanticColors(
  val healthy: Color,
  val healthyContainer: Color,
  val onHealthyContainer: Color,
  val warning: Color,
  val warningContainer: Color,
  val onWarningContainer: Color,
  val critical: Color,
  val criticalContainer: Color,
  val onCriticalContainer: Color,
  val telemetry: Color,
  val panelBorder: Color,
)

private val DarkSemanticColors =
  DiagnosticSemanticColors(
    healthy = EmeraldHealthy,
    healthyContainer = EmeraldContainerDark,
    onHealthyContainer = OnEmeraldContainerDark,
    warning = AmberDiagnostic,
    warningContainer = AmberContainerDark,
    onWarningContainer = OnAmberContainerDark,
    critical = CrimsonFault,
    criticalContainer = CrimsonContainerDark,
    onCriticalContainer = OnCrimsonContainerDark,
    telemetry = CyanTelemetry,
    panelBorder = CockpitOutline,
  )

private val LightSemanticColors =
  DiagnosticSemanticColors(
    healthy = EmeraldTertiaryLight,
    healthyContainer = EmeraldContainerLight,
    onHealthyContainer = OnEmeraldContainerLight,
    warning = AmberSecondaryLight,
    warningContainer = AmberContainerLight,
    onWarningContainer = OnAmberContainerLight,
    critical = CrimsonFaultLight,
    criticalContainer = CrimsonContainerLight,
    onCriticalContainer = OnCrimsonContainerLight,
    telemetry = CyanPrimaryLight,
    panelBorder = GarageOutlineLight,
  )

val LocalDiagnosticColors = staticCompositionLocalOf { DarkSemanticColors }

private val DarkColorScheme =
  darkColorScheme(
    primary = CyanTelemetry,
    onPrimary = Color(0xFF002026),
    primaryContainer = CyanContainerDark,
    onPrimaryContainer = OnCyanContainerDark,
    secondary = AmberDiagnostic,
    onSecondary = Color(0xFF2B1B00),
    secondaryContainer = AmberContainerDark,
    onSecondaryContainer = OnAmberContainerDark,
    tertiary = EmeraldHealthy,
    onTertiary = Color(0xFF002611),
    tertiaryContainer = EmeraldContainerDark,
    onTertiaryContainer = OnEmeraldContainerDark,
    error = CrimsonFault,
    onError = Color(0xFF330000),
    errorContainer = CrimsonContainerDark,
    onErrorContainer = OnCrimsonContainerDark,
    background = ObsidianBg,
    onBackground = TextPrimaryDark,
    surface = CockpitSurface,
    onSurface = TextPrimaryDark,
    surfaceVariant = CockpitSurfaceElevated,
    onSurfaceVariant = TextSecondaryDark,
    outline = CockpitOutline,
  )

private val LightColorScheme =
  lightColorScheme(
    primary = CyanPrimaryLight,
    onPrimary = Color.White,
    primaryContainer = CyanContainerLight,
    onPrimaryContainer = OnCyanContainerLight,
    secondary = AmberSecondaryLight,
    onSecondary = Color.White,
    secondaryContainer = AmberContainerLight,
    onSecondaryContainer = OnAmberContainerLight,
    tertiary = EmeraldTertiaryLight,
    onTertiary = Color.White,
    tertiaryContainer = EmeraldContainerLight,
    onTertiaryContainer = OnEmeraldContainerLight,
    error = CrimsonFaultLight,
    onError = Color.White,
    errorContainer = CrimsonContainerLight,
    onErrorContainer = OnCrimsonContainerLight,
    background = GarageBgLight,
    onBackground = TextPrimaryLight,
    surface = GarageSurfaceLight,
    onSurface = TextPrimaryLight,
    surfaceVariant = GarageSurfaceElevatedLight,
    onSurfaceVariant = TextSecondaryLight,
    outline = GarageOutlineLight,
  )

private val AutoDoctorShapes =
  Shapes(
    small = RoundedCornerShape(8.dp),
    medium = RoundedCornerShape(14.dp),
    large = RoundedCornerShape(20.dp),
  )

@Composable
fun AutoDoctorTheme(
  darkTheme: Boolean = true,
  isArabic: Boolean = false,
  content: @Composable () -> Unit,
) {
  val colorScheme = if (darkTheme) DarkColorScheme else LightColorScheme
  val semanticColors = if (darkTheme) DarkSemanticColors else LightSemanticColors
  val layoutDirection = if (isArabic) LayoutDirection.Rtl else LayoutDirection.Ltr

  CompositionLocalProvider(
    LocalDiagnosticColors provides semanticColors,
    LocalLayoutDirection provides layoutDirection,
  ) {
    MaterialTheme(
      colorScheme = colorScheme,
      typography = createAutoDoctorTypography(isArabic),
      shapes = AutoDoctorShapes,
      content = content,
    )
  }
}
