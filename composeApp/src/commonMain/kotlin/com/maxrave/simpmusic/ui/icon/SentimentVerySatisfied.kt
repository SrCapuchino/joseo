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
val SimpIcons.SentimentVerySatisfied: ImageVector
  get() {
    if (_SentimentVerySatisfied != null) {
      return _SentimentVerySatisfied!!
    }
    _SentimentVerySatisfied =
      ImageVector.Builder(
          name = "SentimentVerySatisfied",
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
            moveTo(12f, 17.5f)
            quadToRelative(1.45f, 0f, 2.68f, -0.7f)
            reflectiveQuadToRelative(1.98f, -1.9f)
            quadTo(16.8f, 14.6f, 16.63f, 14.3f)
            reflectiveQuadTo(16.1f, 14f)
            horizontalLineTo(7.9f)
            quadTo(7.55f, 14f, 7.38f, 14.3f)
            reflectiveQuadTo(7.35f, 14.9f)
            quadToRelative(0.75f, 1.2f, 1.99f, 1.9f)
            reflectiveQuadTo(12f, 17.5f)
            close()
            moveTo(8.9f, 9.95f)
            lineToRelative(0.53f, 0.53f)
            quadTo(9.65f, 10.7f, 9.95f, 10.7f)
            reflectiveQuadToRelative(0.53f, -0.22f)
            reflectiveQuadTo(10.69f, 9.95f)
            reflectiveQuadTo(10.48f, 9.42f)
            lineTo(9.6f, 8.52f)
            quadTo(9.3f, 8.23f, 8.89f, 8.23f)
            reflectiveQuadTo(8.18f, 8.52f)
            lineToRelative(-0.9f, 0.9f)
            quadTo(7.05f, 9.65f, 7.05f, 9.95f)
            reflectiveQuadToRelative(0.22f, 0.53f)
            quadToRelative(0.2f, 0.2f, 0.51f, 0.21f)
            reflectiveQuadTo(8.33f, 10.5f)
            lineTo(8.9f, 9.95f)
            close()
            moveToRelative(6.2f, 0f)
            lineToRelative(0.57f, 0.55f)
            quadToRelative(0.22f, 0.2f, 0.52f, 0.2f)
            reflectiveQuadToRelative(0.53f, -0.22f)
            reflectiveQuadTo(16.95f, 9.95f)
            reflectiveQuadTo(16.73f, 9.42f)
            lineToRelative(-0.9f, -0.9f)
            quadToRelative(-0.3f, -0.3f, -0.71f, -0.3f)
            reflectiveQuadTo(14.4f, 8.52f)
            lineToRelative(-0.9f, 0.9f)
            quadTo(13.3f, 9.65f, 13.3f, 9.95f)
            reflectiveQuadToRelative(0.22f, 0.53f)
            reflectiveQuadToRelative(0.53f, 0.22f)
            reflectiveQuadToRelative(0.53f, -0.22f)
            lineTo(15.1f, 9.95f)
            close()
            moveToRelative(-7f, 11.26f)
            quadTo(6.28f, 20.43f, 4.93f, 19.08f)
            quadTo(3.58f, 17.73f, 2.79f, 15.9f)
            reflectiveQuadTo(2f, 12f)
            quadTo(2f, 9.92f, 2.79f, 8.1f)
            quadTo(3.58f, 6.27f, 4.93f, 4.93f)
            quadTo(6.28f, 3.57f, 8.1f, 2.79f)
            quadTo(9.93f, 2f, 12f, 2f)
            reflectiveQuadToRelative(3.9f, 0.79f)
            reflectiveQuadToRelative(3.17f, 2.14f)
            quadToRelative(1.35f, 1.35f, 2.14f, 3.17f)
            quadTo(22f, 9.92f, 22f, 12f)
            reflectiveQuadToRelative(-0.79f, 3.9f)
            reflectiveQuadToRelative(-2.14f, 3.17f)
            quadToRelative(-1.35f, 1.35f, -3.17f, 2.14f)
            reflectiveQuadTo(12f, 22f)
            quadTo(9.93f, 22f, 8.1f, 21.21f)
            close()
          }
        }
        .buildSimpIcon()
    return _SentimentVerySatisfied!!
  }

private var _SentimentVerySatisfied: ImageVector? = null
