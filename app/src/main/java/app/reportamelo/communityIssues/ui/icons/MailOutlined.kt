package app.reportamelo.communityIssues.ui.icons

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathFillType
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.path
import androidx.compose.ui.unit.dp

/**
 * Material Symbols Outlined "mail" (opsz 24, wght 200, FILL 0, GRAD 0), from
 * https://fonts.gstatic.com/render/v1/Material+Symbols+Outlined/24dp/mail.kt?var=opsz,wght,FILL,GRAD@24,200,0,0
 * The fill is tinted by [androidx.compose.material3.Icon].
 */
val MailOutlined: ImageVector by lazy {
    ImageVector.Builder(
        name = "mail",
        defaultWidth = 24.dp,
        defaultHeight = 24.dp,
        viewportWidth = 24f,
        viewportHeight = 24f
    ).apply {
        path(
            fill = SolidColor(Color.Black),
            fillAlpha = 1f,
            stroke = null,
            strokeAlpha = 1f,
            strokeLineWidth = 1f,
            strokeLineCap = StrokeCap.Butt,
            strokeLineJoin = StrokeJoin.Bevel,
            strokeLineMiter = 1f,
            pathFillType = PathFillType.NonZero
        ) {
            moveTo(4.62f, 19f)
            quadTo(3.92f, 19f, 3.46f, 18.54f)
            reflectiveQuadTo(3f, 17.38f)
            verticalLineTo(6.62f)
            quadTo(3f, 5.92f, 3.46f, 5.46f)
            reflectiveQuadTo(4.62f, 5f)
            horizontalLineTo(19.38f)
            quadToRelative(0.69f, 0f, 1.15f, 0.46f)
            reflectiveQuadTo(21f, 6.62f)
            verticalLineTo(17.38f)
            quadToRelative(0f, 0.69f, -0.46f, 1.15f)
            reflectiveQuadTo(19.38f, 19f)
            horizontalLineTo(4.62f)
            close()
            moveTo(12f, 12.12f)
            lineTo(4f, 6.88f)
            verticalLineToRelative(10.5f)
            quadToRelative(0f, 0.27f, 0.17f, 0.44f)
            reflectiveQuadTo(4.62f, 18f)
            horizontalLineTo(19.38f)
            quadToRelative(0.27f, 0f, 0.44f, -0.17f)
            reflectiveQuadTo(20f, 17.38f)
            verticalLineTo(6.88f)
            lineToRelative(-8f, 5.23f)
            close()
            moveTo(12f, 11f)
            lineTo(19.69f, 6f)
            horizontalLineTo(4.31f)
            lineTo(12f, 11f)
            close()
            moveTo(4f, 6.88f)
            verticalLineTo(6f)
            verticalLineTo(6.88f)
            verticalLineToRelative(10.5f)
            quadToRelative(0f, 0.27f, 0.17f, 0.44f)
            reflectiveQuadTo(4.62f, 18f)
            horizontalLineTo(4f)
            quadToRelative(0f, 0f, 0f, -0.17f)
            reflectiveQuadTo(4f, 17.38f)
            verticalLineTo(6.88f)
            close()
        }
    }.build()
}
