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
val AgarthaIcons.Visibility: ImageVector
  get() {
    if (_visibility != null) {
      return _visibility!!
    }
    _visibility =
      ImageVector.Builder(
          name = "visibility",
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
            moveTo(12f, 16f)
            quadToRelative(1.875f, 0f, 3.188f, -1.312f)
            reflectiveQuadTo(16.5f, 11.5f)
            quadToRelative(0f, -1.875f, -1.312f, -3.188f)
            reflectiveQuadTo(12f, 7f)
            quadToRelative(-1.875f, 0f, -3.188f, 1.312f)
            reflectiveQuadTo(7.5f, 11.5f)
            quadToRelative(0f, 1.875f, 1.312f, 3.188f)
            reflectiveQuadTo(12f, 16f)
            close()
            moveToRelative(0f, -1.8f)
            quadToRelative(-1.125f, 0f, -1.913f, -0.787f)
            reflectiveQuadTo(9.3f, 11.5f)
            quadToRelative(0f, -1.125f, 0.787f, -1.913f)
            reflectiveQuadTo(12f, 8.8f)
            quadToRelative(1.125f, 0f, 1.913f, 0.787f)
            reflectiveQuadTo(14.7f, 11.5f)
            quadToRelative(0f, 1.125f, -0.787f, 1.913f)
            reflectiveQuadTo(12f, 14.2f)
            close()
            moveToRelative(0f, 4.8f)
            quadToRelative(-3.35f, 0f, -6.112f, -1.8f)
            reflectiveQuadTo(1.525f, 12.45f)
            quadToRelative(-0.125f, -0.225f, -0.188f, -0.463f)
            reflectiveQuadTo(1.275f, 11.5f)
            quadToRelative(0f, -0.25f, 0.062f, -0.487f)
            reflectiveQuadTo(1.525f, 10.55f)
            quadToRelative(1.6f, -2.95f, 4.362f, -4.75f)
            reflectiveQuadTo(12f, 4f)
            quadToRelative(3.35f, 0f, 6.112f, 1.8f)
            reflectiveQuadTo(22.475f, 10.55f)
            quadToRelative(0.125f, 0.225f, 0.188f, 0.463f)
            reflectiveQuadTo(22.725f, 11.5f)
            quadToRelative(0f, 0.25f, -0.062f, 0.487f)
            reflectiveQuadTo(22.475f, 12.45f)
            quadToRelative(-1.6f, 2.95f, -4.362f, 4.75f)
            reflectiveQuadTo(12f, 19f)
            close()
            moveToRelative(0f, -7.5f)
            close()
            moveToRelative(0f, 5.5f)
            quadToRelative(2.825f, 0f, 5.188f, -1.488f)
            reflectiveQuadTo(20.8f, 11.5f)
            quadToRelative(-1.25f, -2.525f, -3.612f, -4.013f)
            reflectiveQuadTo(12f, 6f)
            quadToRelative(-2.825f, 0f, -5.188f, 1.488f)
            reflectiveQuadTo(3.2f, 11.5f)
            quadToRelative(1.25f, 2.525f, 3.612f, 4.013f)
            reflectiveQuadTo(12f, 17f)
            close()
          }
        }
        .build()
    return _visibility!!
  }

private var _visibility: ImageVector? = null
