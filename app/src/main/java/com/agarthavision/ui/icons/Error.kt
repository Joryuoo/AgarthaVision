package com.agarthavision.ui.icons

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathFillType
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.path
import androidx.compose.ui.unit.dp

@Suppress("CheckReturnValue")
val AgarthaIcons.Error: ImageVector
  get() {
    if (_error != null) {
      return _error!!
    }
    _error =
      ImageVector.Builder(
          name = "error",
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
            moveTo(12f, 17f)
            quadToRelative(0.425f, 0f, 0.713f, -0.287f)
            reflectiveQuadTo(13f, 16f)
            quadToRelative(0f, -0.425f, -0.287f, -0.713f)
            reflectiveQuadTo(12f, 15f)
            quadToRelative(-0.425f, 0f, -0.713f, 0.287f)
            reflectiveQuadTo(11f, 16f)
            quadToRelative(0f, 0.425f, 0.287f, 0.713f)
            reflectiveQuadTo(12f, 17f)
            close()
            moveToRelative(0f, -4f)
            quadToRelative(0.425f, 0f, 0.713f, -0.287f)
            reflectiveQuadTo(13f, 12f)
            verticalLineToRelative(-4f)
            quadToRelative(0f, -0.425f, -0.287f, -0.713f)
            reflectiveQuadTo(12f, 7f)
            quadToRelative(-0.425f, 0f, -0.713f, 0.287f)
            reflectiveQuadTo(11f, 8f)
            verticalLineToRelative(4f)
            quadToRelative(0f, 0.425f, 0.287f, 0.713f)
            reflectiveQuadTo(12f, 13f)
            close()
            moveToRelative(0f, 9f)
            quadToRelative(-2.075f, 0f, -3.9f, -0.787f)
            reflectiveQuadTo(4.925f, 19.075f)
            quadToRelative(-1.35f, -1.35f, -2.138f, -3.175f)
            reflectiveQuadTo(2f, 12f)
            quadToRelative(0f, -2.075f, 0.787f, -3.9f)
            reflectiveQuadTo(4.925f, 4.925f)
            quadToRelative(1.35f, -1.35f, 3.175f, -2.138f)
            reflectiveQuadTo(12f, 2f)
            quadToRelative(2.075f, 0f, 3.9f, 0.787f)
            reflectiveQuadTo(19.075f, 4.925f)
            quadToRelative(1.35f, 1.35f, 2.138f, 3.175f)
            reflectiveQuadTo(22f, 12f)
            quadToRelative(0f, 2.075f, -0.787f, 3.9f)
            reflectiveQuadTo(19.075f, 19.075f)
            quadToRelative(-1.35f, 1.35f, -3.175f, 2.138f)
            reflectiveQuadTo(12f, 22f)
            close()
            moveToRelative(0f, -2f)
            quadToRelative(3.35f, 0f, 5.675f, -2.325f)
            reflectiveQuadToRelative(2.325f, -5.675f)
            quadToRelative(0f, -3.35f, -2.325f, -5.675f)
            reflectiveQuadToRelative(-5.675f, -2.325f)
            quadToRelative(-3.35f, 0f, -5.675f, 2.325f)
            reflectiveQuadToRelative(-2.325f, 5.675f)
            quadToRelative(0f, 3.35f, 2.325f, 5.675f)
            reflectiveQuadToRelative(5.675f, 2.325f)
            close()
            moveToRelative(0f, -8f)
            close()
          }
        }
        .build()
    return _error!!
  }

private var _error: ImageVector? = null
