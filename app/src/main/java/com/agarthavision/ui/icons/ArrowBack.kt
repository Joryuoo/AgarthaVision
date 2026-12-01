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
val AgarthaIcons.ArrowBack: ImageVector
  get() {
    if (_arrowBack != null) {
      return _arrowBack!!
    }
    _arrowBack =
      ImageVector.Builder(
          name = "arrow_back",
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
            moveTo(7.825f, 13f)
            lineToRelative(4.9f, 4.9f)
            quadToRelative(0.3f, 0.3f, 0.287f, 0.7f)
            reflectiveQuadTo(12.7f, 19.3f)
            quadToRelative(-0.3f, 0.275f, -0.7f, 0.287f)
            reflectiveQuadTo(11.3f, 19.3f)
            lineTo(4.7f, 12.7f)
            quadToRelative(-0.15f, -0.15f, -0.212f, -0.325f)
            reflectiveQuadToRelative(-0.062f, -0.375f)
            quadToRelative(0f, -0.2f, 0.062f, -0.375f)
            reflectiveQuadToRelative(0.212f, -0.325f)
            lineToRelative(6.6f, -6.6f)
            quadToRelative(0.275f, -0.275f, 0.688f, -0.275f)
            reflectiveQuadToRelative(0.713f, 0.275f)
            quadToRelative(0.3f, 0.3f, 0.3f, 0.713f)
            reflectiveQuadTo(12.7f, 6.125f)
            lineTo(7.825f, 11f)
            horizontalLineToRelative(11.175f)
            quadToRelative(0.425f, 0f, 0.713f, 0.287f)
            reflectiveQuadTo(20f, 12f)
            quadToRelative(0f, 0.425f, -0.287f, 0.713f)
            reflectiveQuadTo(19f, 13f)
            horizontalLineTo(7.825f)
            close()
          }
        }
        .build()
    return _arrowBack!!
  }

private var _arrowBack: ImageVector? = null
