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
val AgarthaIcons.WifiOff: ImageVector
  get() {
    if (_wifiOff != null) {
      return _wifiOff!!
    }
    _wifiOff =
      ImageVector.Builder(
          name = "wifi_off",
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
            moveTo(19.05f, 21.9f)
            lineTo(10.35f, 13.15f)
            quadToRelative(-0.775f, 0.175f, -1.488f, 0.475f)
            reflectiveQuadTo(7.525f, 14.35f)
            quadToRelative(-0.525f, 0.35f, -1.163f, 0.362f)
            reflectiveQuadTo(5.3f, 14.275f)
            quadToRelative(-0.45f, -0.45f, -0.412f, -1.087f)
            reflectiveQuadTo(5.425f, 12.175f)
            quadToRelative(0.575f, -0.425f, 1.212f, -0.775f)
            reflectiveQuadToRelative(1.312f, -0.65f)
            lineToRelative(-2.25f, -2.25f)
            quadToRelative(-0.65f, 0.35f, -1.262f, 0.738f)
            reflectiveQuadTo(3.25f, 10.075f)
            quadToRelative(-0.5f, 0.4f, -1.137f, 0.4f)
            reflectiveQuadTo(1.05f, 10.025f)
            quadToRelative(-0.45f, -0.45f, -0.425f, -1.075f)
            reflectiveQuadToRelative(0.525f, -1.025f)
            quadToRelative(0.55f, -0.45f, 1.125f, -0.863f)
            reflectiveQuadToRelative(1.225f, -0.762f)
            lineToRelative(-1.4f, -1.4f)
            quadToRelative(-0.275f, -0.275f, -0.275f, -0.7f)
            reflectiveQuadToRelative(0.275f, -0.7f)
            quadToRelative(0.275f, -0.275f, 0.7f, -0.275f)
            reflectiveQuadToRelative(0.7f, 0.275f)
            lineToRelative(16.975f, 16.975f)
            quadToRelative(0.3f, 0.3f, 0.3f, 0.713f)
            reflectiveQuadTo(20.475f, 21.9f)
            quadToRelative(-0.3f, 0.275f, -0.713f, 0.287f)
            reflectiveQuadTo(19.05f, 21.9f)
            close()
            moveToRelative(-7.05f, -0.9f)
            quadToRelative(-1.05f, 0f, -1.775f, -0.738f)
            reflectiveQuadTo(9.5f, 18.5f)
            quadToRelative(0f, -1.05f, 0.725f, -1.775f)
            reflectiveQuadToRelative(1.775f, -0.725f)
            quadToRelative(1.05f, 0f, 1.775f, 0.725f)
            reflectiveQuadToRelative(0.725f, 1.775f)
            quadToRelative(0f, 1.025f, -0.725f, 1.762f)
            reflectiveQuadTo(12f, 21f)
            close()
            moveToRelative(6.825f, -6.875f)
            quadToRelative(-0.4f, 0.4f, -0.938f, 0.388f)
            reflectiveQuadTo(16.95f, 14.1f)
            lineToRelative(-0.25f, -0.25f)
            lineToRelative(-0.25f, -0.25f)
            lineToRelative(-2.4f, -2.4f)
            quadToRelative(-0.325f, -0.325f, -0.125f, -0.675f)
            reflectiveQuadToRelative(0.7f, -0.225f)
            quadToRelative(1.125f, 0.275f, 2.138f, 0.775f)
            reflectiveQuadToRelative(1.887f, 1.175f)
            quadToRelative(0.45f, 0.35f, 0.512f, 0.912f)
            reflectiveQuadTo(18.825f, 14.125f)
            close()
            moveToRelative(4.125f, -4.1f)
            quadToRelative(-0.425f, 0.45f, -1.05f, 0.463f)
            reflectiveQuadTo(20.775f, 10.1f)
            quadToRelative(-1.8f, -1.475f, -4.037f, -2.288f)
            reflectiveQuadTo(12f, 7f)
            quadToRelative(-0.525f, 0f, -1.012f, 0.037f)
            reflectiveQuadTo(10f, 7.15f)
            quadToRelative(-0.625f, 0.1f, -1.125f, -0.263f)
            reflectiveQuadTo(8.275f, 5.9f)
            quadToRelative(-0.1f, -0.625f, 0.275f, -1.125f)
            reflectiveQuadToRelative(1f, -0.6f)
            quadToRelative(0.6f, -0.1f, 1.212f, -0.138f)
            reflectiveQuadTo(12f, 4f)
            quadToRelative(3.125f, 0f, 5.888f, 1.038f)
            reflectiveQuadTo(22.85f, 7.9f)
            quadToRelative(0.5f, 0.425f, 0.525f, 1.05f)
            reflectiveQuadToRelative(-0.425f, 1.075f)
            close()
          }
        }
        .build()
    return _wifiOff!!
  }

private var _wifiOff: ImageVector? = null
