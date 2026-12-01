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
val AgarthaIcons.VisibilityOff: ImageVector
  get() {
    if (_visibilityOff != null) {
      return _visibilityOff!!
    }
    _visibilityOff =
      ImageVector.Builder(
          name = "visibility_off",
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
            moveTo(15.175f, 8.325f)
            quadToRelative(0.725f, 0.725f, 1.062f, 1.65f)
            reflectiveQuadToRelative(0.237f, 1.9f)
            quadToRelative(0f, 0.375f, -0.275f, 0.637f)
            reflectiveQuadTo(15.55f, 12.775f)
            quadToRelative(-0.375f, 0f, -0.637f, -0.263f)
            reflectiveQuadTo(14.65f, 11.875f)
            quadToRelative(0.125f, -0.65f, -0.075f, -1.25f)
            reflectiveQuadToRelative(-0.625f, -1.025f)
            quadToRelative(-0.425f, -0.425f, -1.025f, -0.65f)
            reflectiveQuadToRelative(-1.275f, -0.1f)
            quadToRelative(-0.375f, 0f, -0.637f, -0.275f)
            reflectiveQuadTo(10.75f, 7.925f)
            quadToRelative(0f, -0.375f, 0.263f, -0.637f)
            reflectiveQuadTo(11.65f, 7.025f)
            quadToRelative(0.95f, -0.1f, 1.875f, 0.237f)
            reflectiveQuadToRelative(1.65f, 1.062f)
            close()
            moveToRelative(-3.175f, -2.325f)
            quadToRelative(-0.475f, 0f, -0.925f, 0.037f)
            reflectiveQuadToRelative(-0.9f, 0.138f)
            quadToRelative(-0.425f, 0.075f, -0.762f, -0.125f)
            reflectiveQuadTo(8.95f, 5.45f)
            quadToRelative(-0.125f, -0.4f, 0.087f, -0.775f)
            reflectiveQuadToRelative(0.613f, -0.45f)
            quadToRelative(0.575f, -0.125f, 1.163f, -0.175f)
            reflectiveQuadToRelative(1.188f, -0.05f)
            quadToRelative(3.425f, 0f, 6.263f, 1.8f)
            reflectiveQuadTo(22.6f, 10.65f)
            quadToRelative(0.1f, 0.2f, 0.15f, 0.412f)
            reflectiveQuadToRelative(0.05f, 0.438f)
            quadToRelative(0f, 0.225f, -0.037f, 0.438f)
            reflectiveQuadTo(22.625f, 12.35f)
            quadToRelative(-0.45f, 1f, -1.113f, 1.875f)
            reflectiveQuadTo(20.05f, 15.825f)
            quadToRelative(-0.3f, 0.275f, -0.7f, 0.225f)
            reflectiveQuadToRelative(-0.65f, -0.4f)
            quadToRelative(-0.25f, -0.35f, -0.212f, -0.762f)
            reflectiveQuadTo(18.825f, 14.2f)
            quadToRelative(0.6f, -0.575f, 1.1f, -1.25f)
            reflectiveQuadToRelative(0.875f, -1.45f)
            quadToRelative(-1.25f, -2.525f, -3.612f, -4.013f)
            reflectiveQuadTo(12f, 6f)
            close()
            moveToRelative(0f, 13f)
            quadToRelative(-3.35f, 0f, -6.125f, -1.812f)
            reflectiveQuadTo(1.5f, 12.425f)
            quadToRelative(-0.125f, -0.2f, -0.188f, -0.438f)
            reflectiveQuadTo(1.25f, 11.5f)
            quadToRelative(0f, -0.25f, 0.05f, -0.475f)
            reflectiveQuadToRelative(0.175f, -0.45f)
            quadToRelative(0.5f, -1f, 1.163f, -1.913f)
            reflectiveQuadTo(4.15f, 7f)
            lineToRelative(-2.075f, -2.1f)
            quadToRelative(-0.275f, -0.3f, -0.263f, -0.713f)
            reflectiveQuadTo(2.1f, 3.5f)
            quadToRelative(0.275f, -0.275f, 0.7f, -0.275f)
            reflectiveQuadToRelative(0.7f, 0.275f)
            lineToRelative(17f, 17f)
            quadToRelative(0.275f, 0.275f, 0.287f, 0.688f)
            reflectiveQuadTo(20.5f, 21.9f)
            quadToRelative(-0.275f, 0.275f, -0.7f, 0.275f)
            reflectiveQuadToRelative(-0.7f, -0.275f)
            lineTo(15.6f, 18.45f)
            quadToRelative(-0.875f, 0.275f, -1.775f, 0.412f)
            reflectiveQuadToRelative(-1.825f, 0.138f)
            close()
            moveTo(5.55f, 8.4f)
            quadToRelative(-0.725f, 0.65f, -1.325f, 1.425f)
            reflectiveQuadToRelative(-1.025f, 1.675f)
            quadToRelative(1.25f, 2.525f, 3.612f, 4.013f)
            reflectiveQuadTo(12f, 17f)
            quadToRelative(0.5f, 0f, 0.975f, -0.062f)
            reflectiveQuadToRelative(0.975f, -0.138f)
            lineToRelative(-0.9f, -0.95f)
            quadToRelative(-0.275f, 0.075f, -0.525f, 0.113f)
            reflectiveQuadToRelative(-0.525f, 0.037f)
            quadToRelative(-1.875f, 0f, -3.188f, -1.312f)
            reflectiveQuadTo(7.5f, 11.5f)
            quadToRelative(0f, -0.275f, 0.037f, -0.525f)
            reflectiveQuadToRelative(0.113f, -0.525f)
            lineToRelative(-2.1f, -2.05f)
            close()
            moveToRelative(7.975f, 2.325f)
            close()
            moveToRelative(-3.775f, 1.875f)
            close()
          }
        }
        .build()
    return _visibilityOff!!
  }

private var _visibilityOff: ImageVector? = null
