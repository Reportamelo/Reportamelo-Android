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
public val Road: ImageVector
  get() {
    if (_road != null) {
      return _road!!
    }
    _road =
      ImageVector.Builder(
          name = "Road",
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
            moveTo(4f, 20f)
            verticalLineTo(4f)
            horizontalLineTo(6f)
            verticalLineTo(20f)
            horizontalLineTo(4f)
            close()
            moveToRelative(7f, 0f)
            verticalLineTo(16f)
            horizontalLineToRelative(2f)
            verticalLineToRelative(4f)
            horizontalLineTo(11f)
            close()
            moveToRelative(7f, 0f)
            verticalLineTo(4f)
            horizontalLineToRelative(2f)
            verticalLineTo(20f)
            horizontalLineTo(18f)
            close()
            moveTo(11f, 14f)
            verticalLineTo(10f)
            horizontalLineToRelative(2f)
            verticalLineToRelative(4f)
            horizontalLineTo(11f)
            close()
            moveTo(11f, 8f)
            verticalLineTo(4f)
            horizontalLineToRelative(2f)
            verticalLineTo(8f)
            horizontalLineTo(11f)
            close()
          }
        }
        .build()
    return _road!!
  }

private var _road: ImageVector? = null
