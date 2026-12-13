package app.reportamelo.communityIssues.ui.icons

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathFillType
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.path
import androidx.compose.ui.unit.dp

// Material Symbols Outlined (opsz 24, wght 400, FILL 0, GRAD 0): not in material-icons-extended
@Suppress("CheckReturnValue")
public val WaterEc: ImageVector
  get() {
    if (_water_ec != null) {
      return _water_ec!!
    }
    _water_ec =
      ImageVector.Builder(
          name = "WaterEc",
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
            moveTo(11f, 18f)
            horizontalLineToRelative(1f)
            lineToRelative(4f, -6f)
            horizontalLineTo(13f)
            verticalLineTo(8f)
            horizontalLineTo(12f)
            lineTo(8f, 14f)
            horizontalLineToRelative(3f)
            verticalLineToRelative(4f)
            close()
            moveTo(6.29f, 19.65f)
            quadTo(4f, 17.3f, 4f, 13.8f)
            quadTo(4f, 11.3f, 5.99f, 8.36f)
            quadTo(7.98f, 5.43f, 12f, 2f)
            quadToRelative(4.03f, 3.43f, 6.01f, 6.36f)
            reflectiveQuadTo(20f, 13.8f)
            quadToRelative(0f, 3.5f, -2.29f, 5.85f)
            reflectiveQuadTo(12f, 22f)
            quadTo(8.58f, 22f, 6.29f, 19.65f)
            close()
            moveTo(16.3f, 18.24f)
            quadTo(18f, 16.48f, 18f, 13.8f)
            quadTo(18f, 11.98f, 16.49f, 9.67f)
            quadTo(14.98f, 7.38f, 12f, 4.65f)
            quadTo(9.03f, 7.38f, 7.51f, 9.67f)
            quadTo(6f, 11.98f, 6f, 13.8f)
            quadToRelative(0f, 2.68f, 1.7f, 4.44f)
            reflectiveQuadTo(12f, 20f)
            reflectiveQuadToRelative(4.3f, -1.76f)
            close()
            moveTo(12f, 12f)
            close()
          }
        }
        .build()
    return _water_ec!!
  }

private var _water_ec: ImageVector? = null
