package com.maxrave.simpmusic.ui.icon

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathFillType
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.path
import androidx.compose.ui.unit.dp

@Suppress("CheckReturnValue")
val SimpIcons.FitnessCenter: ImageVector
  get() {
    if (_FitnessCenter != null) {
      return _FitnessCenter!!
    }
    _FitnessCenter =
      ImageVector.Builder(
          name = "FitnessCenter",
          defaultWidth = 24.dp,
          defaultHeight = 24.dp,
          viewportWidth = 24f,
          viewportHeight = 24f,
        )
        .apply {
          path(
            fill = SolidColor(Color.Black),
            fillAlpha = 1f,
            stroke = null,
            strokeAlpha = 1f,
            strokeLineWidth = 1f,
            strokeLineCap = StrokeCap.Butt,
            strokeLineJoin = StrokeJoin.Bevel,
            strokeLineMiter = 1f,
            pathFillType = PathFillType.Companion.NonZero,
          ) {
            moveTo(7.05f, 8.45f)
            lineTo(4.2f, 11.3f)
            quadTo(3.93f, 11.58f, 3.51f, 11.59f)
            reflectiveQuadTo(2.8f, 11.3f)
            quadTo(2.53f, 11.02f, 2.51f, 10.61f)
            reflectiveQuadTo(2.78f, 9.9f)
            lineTo(3.5f, 9.15f)
            lineTo(2.8f, 8.45f)
            quadTo(2.5f, 8.15f, 2.5f, 7.75f)
            reflectiveQuadTo(2.8f, 7.05f)
            lineTo(4.2f, 5.65f)
            lineTo(3.48f, 4.9f)
            quadTo(3.2f, 4.63f, 3.2f, 4.21f)
            reflectiveQuadTo(3.5f, 3.5f)
            quadTo(3.78f, 3.22f, 4.19f, 3.21f)
            reflectiveQuadTo(4.9f, 3.47f)
            lineTo(5.65f, 4.2f)
            lineTo(7.05f, 2.8f)
            quadTo(7.35f, 2.5f, 7.75f, 2.5f)
            reflectiveQuadToRelative(0.7f, 0.3f)
            lineToRelative(0.7f, 0.7f)
            lineTo(9.9f, 2.77f)
            quadTo(10.18f, 2.5f, 10.59f, 2.5f)
            reflectiveQuadTo(11.3f, 2.8f)
            quadToRelative(0.28f, 0.28f, 0.28f, 0.7f)
            quadToRelative(0f, 0.42f, -0.28f, 0.7f)
            lineTo(8.45f, 7.05f)
            lineToRelative(8.5f, 8.5f)
            lineTo(19.8f, 12.7f)
            quadToRelative(0.28f, -0.28f, 0.69f, -0.29f)
            reflectiveQuadTo(21.2f, 12.7f)
            quadToRelative(0.27f, 0.28f, 0.29f, 0.69f)
            reflectiveQuadTo(21.23f, 14.1f)
            lineTo(20.5f, 14.85f)
            lineToRelative(0.7f, 0.7f)
            quadToRelative(0.3f, 0.3f, 0.3f, 0.7f)
            reflectiveQuadToRelative(-0.3f, 0.7f)
            lineToRelative(-1.4f, 1.4f)
            lineToRelative(0.73f, 0.75f)
            quadToRelative(0.27f, 0.27f, 0.27f, 0.69f)
            reflectiveQuadTo(20.5f, 20.5f)
            quadToRelative(-0.27f, 0.27f, -0.69f, 0.29f)
            reflectiveQuadTo(19.1f, 20.53f)
            lineTo(18.35f, 19.8f)
            lineToRelative(-1.4f, 1.4f)
            quadToRelative(-0.3f, 0.3f, -0.7f, 0.3f)
            reflectiveQuadToRelative(-0.7f, -0.3f)
            lineToRelative(-0.7f, -0.7f)
            lineTo(14.1f, 21.23f)
            quadTo(13.83f, 21.5f, 13.41f, 21.5f)
            reflectiveQuadTo(12.7f, 21.2f)
            quadTo(12.43f, 20.93f, 12.43f, 20.5f)
            reflectiveQuadTo(12.7f, 19.8f)
            lineToRelative(2.85f, -2.85f)
            lineTo(7.05f, 8.45f)
            close()
          }
        }
        .buildSimpIcon()
    return _FitnessCenter!!
  }

private var _FitnessCenter: ImageVector? = null
