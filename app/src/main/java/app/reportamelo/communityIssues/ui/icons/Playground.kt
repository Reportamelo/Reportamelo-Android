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
public val Playground: ImageVector
  get() {
    if (_playground != null) {
      return _playground!!
    }
    _playground =
      ImageVector.Builder(
          name = "Playground",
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
            moveTo(1f, 21f)
            verticalLineTo(19f)
            horizontalLineTo(2.05f)
            lineTo(2.93f, 5.88f)
            quadTo(2.98f, 5.07f, 3.55f, 4.54f)
            reflectiveQuadTo(4.93f, 4f)
            horizontalLineToRelative(6.13f)
            quadToRelative(0.8f, 0f, 1.38f, 0.54f)
            reflectiveQuadToRelative(0.63f, 1.34f)
            lineTo(13.95f, 19f)
            horizontalLineTo(18f)
            verticalLineTo(12.85f)
            quadTo(16.7f, 12.5f, 15.85f, 11.45f)
            reflectiveQuadTo(15f, 9f)
            quadTo(15f, 8.15f, 15.33f, 7.41f)
            quadToRelative(0.32f, -0.74f, 0.9f, -1.29f)
            quadTo(16.1f, 5.85f, 16.05f, 5.57f)
            reflectiveQuadTo(16f, 5f)
            quadTo(16f, 3.75f, 16.88f, 2.88f)
            reflectiveQuadTo(19f, 2f)
            reflectiveQuadToRelative(2.13f, 0.88f)
            reflectiveQuadTo(22f, 5f)
            quadToRelative(0f, 0.3f, -0.05f, 0.57f)
            reflectiveQuadTo(21.78f, 6.13f)
            quadToRelative(0.57f, 0.55f, 0.9f, 1.29f)
            reflectiveQuadTo(23f, 9f)
            quadToRelative(0f, 1.4f, -0.85f, 2.45f)
            reflectiveQuadTo(20f, 12.85f)
            verticalLineTo(19f)
            horizontalLineToRelative(3f)
            verticalLineToRelative(2f)
            horizontalLineTo(1f)
            close()
            moveTo(4.08f, 19f)
            horizontalLineToRelative(7.85f)
            lineTo(11.05f, 6f)
            horizontalLineToRelative(-0.8f)
            verticalLineToRelative(9f)
            horizontalLineTo(11f)
            verticalLineToRelative(2f)
            horizontalLineTo(5f)
            verticalLineTo(15f)
            horizontalLineTo(5.75f)
            verticalLineTo(6f)
            horizontalLineTo(4.95f)
            lineTo(4.08f, 19f)
            close()
            moveTo(7.25f, 15f)
            horizontalLineToRelative(1.5f)
            verticalLineTo(6f)
            horizontalLineTo(7.25f)
            verticalLineToRelative(9f)
            close()
            moveTo(19f, 11f)
            quadToRelative(0.83f, 0f, 1.41f, -0.59f)
            reflectiveQuadTo(21f, 9f)
            quadTo(21f, 8.3f, 20.68f, 7.93f)
            reflectiveQuadTo(20f, 7.2f)
            verticalLineTo(5f)
            quadTo(20f, 4.57f, 19.71f, 4.29f)
            reflectiveQuadTo(19f, 4f)
            reflectiveQuadTo(18.29f, 4.29f)
            reflectiveQuadTo(18f, 5f)
            verticalLineTo(7.2f)
            quadTo(17.65f, 7.55f, 17.33f, 7.93f)
            reflectiveQuadTo(17f, 9f)
            quadToRelative(0f, 0.82f, 0.59f, 1.41f)
            reflectiveQuadTo(19f, 11f)
            close()
            moveTo(19f, 9f)
            close()
          }
        }
        .build()
    return _playground!!
  }

private var _playground: ImageVector? = null
