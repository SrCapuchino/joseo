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
val SimpIcons.Spa: ImageVector
  get() {
    if (_Spa != null) {
      return _Spa!!
    }
    _Spa =
      ImageVector.Builder(
          name = "Spa",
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
            moveTo(11.85f, 21.93f)
            quadTo(7.5f, 21.28f, 4.95f, 18.56f)
            reflectiveQuadTo(2.05f, 11.18f)
            quadTo(2.03f, 10.9f, 2.11f, 10.69f)
            reflectiveQuadTo(2.35f, 10.33f)
            reflectiveQuadTo(2.71f, 10.1f)
            quadTo(2.93f, 10.02f, 3.18f, 10.07f)
            quadToRelative(4.57f, 0.63f, 7.05f, 3.53f)
            reflectiveQuadToRelative(2.75f, 7.25f)
            quadTo(13f, 21.08f, 12.91f, 21.29f)
            reflectiveQuadToRelative(-0.26f, 0.36f)
            quadTo(12.5f, 21.8f, 12.29f, 21.89f)
            reflectiveQuadToRelative(-0.44f, 0.04f)
            close()
            moveTo(12f, 12.63f)
            quadTo(11.65f, 12.08f, 10.39f, 11.01f)
            reflectiveQuadTo(8.25f, 9.6f)
            quadTo(8.45f, 8.35f, 9.26f, 6.44f)
            quadTo(10.08f, 4.52f, 11.2f, 2.97f)
            quadToRelative(0.15f, -0.2f, 0.36f, -0.3f)
            quadTo(11.78f, 2.57f, 12f, 2.57f)
            reflectiveQuadToRelative(0.43f, 0.1f)
            reflectiveQuadTo(12.78f, 3f)
            quadToRelative(1.13f, 1.57f, 1.96f, 3.45f)
            reflectiveQuadTo(15.75f, 9.6f)
            quadToRelative(-0.97f, 0.45f, -2.17f, 1.46f)
            reflectiveQuadTo(12f, 12.63f)
            close()
            moveToRelative(2.95f, 8.57f)
            quadTo(14.9f, 19.68f, 14.49f, 17.74f)
            reflectiveQuadTo(13.2f, 14.4f)
            quadToRelative(1.07f, -1.65f, 3.19f, -2.85f)
            reflectiveQuadToRelative(4.46f, -1.47f)
            quadToRelative(0.25f, -0.05f, 0.45f, 0.04f)
            reflectiveQuadToRelative(0.35f, 0.24f)
            reflectiveQuadToRelative(0.24f, 0.35f)
            reflectiveQuadToRelative(0.06f, 0.45f)
            quadToRelative(-0.2f, 4.03f, -2.19f, 6.54f)
            reflectiveQuadTo(14.95f, 21.2f)
            close()
          }
        }
        .buildSimpIcon()
    return _Spa!!
  }

private var _Spa: ImageVector? = null
