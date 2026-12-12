package com.example.ui.components

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Science
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.core.i18n.LocalAppStrings
import com.example.ui.theme.LocalDiagnosticColors
import com.example.ui.theme.MonoFontFamily
import kotlin.math.cos
import kotlin.math.sin

@Composable
fun DemoModeBanner(modifier: Modifier = Modifier) {
  val strings = LocalAppStrings.current
  val sem = LocalDiagnosticColors.current
  Surface(
    modifier =
      modifier
        .fillMaxWidth()
        .border(1.dp, sem.warning.copy(alpha = 0.7f), RoundedCornerShape(12.dp)),
    color = sem.warningContainer,
    shape = RoundedCornerShape(12.dp),
  ) {
    Row(
      modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
      verticalAlignment = Alignment.CenterVertically,
    ) {
      Icon(
        imageVector = Icons.Filled.Science,
        contentDescription = strings.demoBannerTitle,
        tint = sem.warning,
        modifier = Modifier.size(22.dp),
      )
      Spacer(Modifier.width(10.dp))
      Column(modifier = Modifier.weight(1f)) {
        Text(
          text = strings.demoBannerTitle,
          style = MaterialTheme.typography.labelLarge,
          color = sem.onWarningContainer,
          fontWeight = FontWeight.Bold,
        )
        Text(
          text = strings.demoBannerBody,
          style = MaterialTheme.typography.bodyMedium,
          color = sem.onWarningContainer.copy(alpha = 0.9f),
        )
      }
    }
  }
}

@Composable
fun AutomotiveGauge(
  label: String,
  value: Double?,
  unit: String,
  minValue: Double,
  maxValue: Double,
  accentColor: Color,
  decimals: Int = 0,
  modifier: Modifier = Modifier,
) {
  val strings = LocalAppStrings.current
  val sem = LocalDiagnosticColors.current
  val trackColor = MaterialTheme.colorScheme.outline.copy(alpha = 0.4f)
  val rawFraction =
    if (value == null || maxValue <= minValue) 0f
    else ((value - minValue) / (maxValue - minValue)).toFloat().coerceIn(0f, 1f)
  val animatedFraction by animateFloatAsState(targetValue = rawFraction, animationSpec = spring(), label = "gauge")

  Surface(
    modifier =
      modifier.border(1.dp, sem.panelBorder.copy(alpha = 0.65f), RoundedCornerShape(16.dp)),
    color = MaterialTheme.colorScheme.surface,
    shape = RoundedCornerShape(16.dp),
    tonalElevation = 2.dp,
  ) {
    Box(
      modifier = Modifier.padding(14.dp),
      contentAlignment = Alignment.Center,
    ) {
      Canvas(modifier = Modifier.size(132.dp)) {
        val strokeWidth = 11.dp.toPx()
        val inset = strokeWidth / 2f + 6.dp.toPx()
        val arcSize = Size(size.width - inset * 2, size.height - inset * 2)
        val topLeft = Offset(inset, inset)
        val startAngle = 135f
        val sweepMax = 270f

        drawArc(
          color = trackColor,
          startAngle = startAngle,
          sweepAngle = sweepMax,
          useCenter = false,
          topLeft = topLeft,
          size = arcSize,
          style = Stroke(width = strokeWidth, cap = StrokeCap.Round),
        )

        if (value != null && animatedFraction > 0f) {
          drawArc(
            brush =
              Brush.sweepGradient(
                listOf(accentColor.copy(alpha = 0.65f), accentColor, accentColor)
              ),
            startAngle = startAngle,
            sweepAngle = sweepMax * animatedFraction,
            useCenter = false,
            topLeft = topLeft,
            size = arcSize,
            style = Stroke(width = strokeWidth, cap = StrokeCap.Round),
          )
        }

        // Subtle radial tick marks
        val center = Offset(size.width / 2f, size.height / 2f)
        val outerR = (size.minDimension / 2f) - 2.dp.toPx()
        val innerR = outerR - 5.dp.toPx()
        for (i in 0..8) {
          val deg = startAngle + (sweepMax * (i / 8f))
          val rad = Math.toRadians(deg.toDouble())
          drawLine(
            color = trackColor,
            start = Offset(center.x + (innerR * cos(rad)).toFloat(), center.y + (innerR * sin(rad)).toFloat()),
            end = Offset(center.x + (outerR * cos(rad)).toFloat(), center.y + (outerR * sin(rad)).toFloat()),
            strokeWidth = 1.5.dp.toPx(),
          )
        }
      }

      Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(
          text =
            if (value == null) strings.notAvailable
            else String.format(java.util.Locale.US, "%.${decimals}f", value),
          fontFamily = MonoFontFamily,
          fontSize = if (value == null) 16.sp else 23.sp,
          fontWeight = FontWeight.Bold,
          color = if (value == null) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.onSurface,
        )
        Text(
          text = unit,
          style = MaterialTheme.typography.labelSmall,
          color = accentColor,
        )
        Spacer(Modifier.height(4.dp))
        Text(
          text = label,
          style = MaterialTheme.typography.labelSmall,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
          maxLines = 1,
          overflow = TextOverflow.Ellipsis,
        )
      }
    }
  }
}

@Composable
fun TelemetryLineChart(
  points: List<Pair<Long, Double>>,
  lineColor: Color,
  unit: String,
  modifier: Modifier = Modifier,
) {
  val gridColor = MaterialTheme.colorScheme.outline.copy(alpha = 0.35f)
  val strings = LocalAppStrings.current

  if (points.size < 2) {
    Box(
      modifier =
        modifier
          .fillMaxWidth()
          .height(92.dp)
          .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.35f), RoundedCornerShape(10.dp)),
      contentAlignment = Alignment.Center,
    ) {
      Text(
        text = strings.notAvailable,
        style = MaterialTheme.typography.labelSmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
      )
    }
    return
  }

  val values = points.map { it.second }
  val minV = values.minOrNull() ?: 0.0
  val maxV = values.maxOrNull() ?: 1.0
  val span = (maxV - minV).let { if (it < 0.001) 1.0 else it }

  Box(
    modifier =
      modifier
        .fillMaxWidth()
        .height(96.dp)
        .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.35f), RoundedCornerShape(10.dp))
        .padding(8.dp),
  ) {
    Canvas(modifier = Modifier.fillMaxSize()) {
      val w = size.width
      val h = size.height
      // Horizontal reference lines
      for (i in 0..2) {
        val y = h * (i / 2f)
        drawLine(color = gridColor, start = Offset(0f, y), end = Offset(w, y), strokeWidth = 1.dp.toPx())
      }

      val path = Path()
      val fillPath = Path()
      val count = values.size
      values.forEachIndexed { idx, v ->
        val x = if (count <= 1) 0f else (idx.toFloat() / (count - 1)) * w
        val norm = ((v - minV) / span).toFloat().coerceIn(0f, 1f)
        val y = h - (norm * (h - 6f)) - 3f
        if (idx == 0) {
          path.moveTo(x, y)
          fillPath.moveTo(x, h)
          fillPath.lineTo(x, y)
        } else {
          path.lineTo(x, y)
          fillPath.lineTo(x, y)
        }
      }
      fillPath.lineTo(w, h)
      fillPath.close()

      drawPath(
        path = fillPath,
        brush = Brush.verticalGradient(listOf(lineColor.copy(alpha = 0.28f), Color.Transparent)),
      )
      drawPath(
        path = path,
        color = lineColor,
        style = Stroke(width = 2.2.dp.toPx(), cap = StrokeCap.Round),
      )
    }

    Row(
      modifier = Modifier.fillMaxWidth().align(Alignment.TopStart),
      horizontalArrangement = Arrangement.SpaceBetween,
    ) {
      Text(
        text = "${String.format(java.util.Locale.US, "%.1f", maxV)} $unit",
        fontFamily = MonoFontFamily,
        fontSize = 10.sp,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
      )
      Text(
        text = "${String.format(java.util.Locale.US, "%.1f", minV)} $unit",
        fontFamily = MonoFontFamily,
        fontSize = 10.sp,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
      )
    }
  }
}

@Composable
fun StatusPill(
  text: String,
  dotColor: Color,
  containerColor: Color,
  contentColor: Color,
  modifier: Modifier = Modifier,
) {
  Surface(
    modifier = modifier,
    color = containerColor,
    shape = RoundedCornerShape(50),
  ) {
    Row(
      modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
      verticalAlignment = Alignment.CenterVertically,
    ) {
      Box(modifier = Modifier.size(8.dp).background(dotColor, CircleShape))
      Spacer(Modifier.width(6.dp))
      Text(
        text = text,
        style = MaterialTheme.typography.labelSmall,
        color = contentColor,
        fontWeight = FontWeight.SemiBold,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
      )
    }
  }
}
