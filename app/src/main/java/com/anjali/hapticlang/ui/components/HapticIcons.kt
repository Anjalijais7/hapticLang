package com.anjali.hapticlang.ui.components

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.path
import androidx.compose.ui.unit.dp

/**
 * Built-in 24dp Material-style ImageVectors requiring no external icon dependency.
 */
object HapticIcons {

    val Composer: ImageVector by lazy {
        vectorIcon("Composer") {
            // Equalizer / haptic pulse bars
            path(fill = SolidColor(Color.Black)) {
                moveTo(4f, 10f); horizontalLineTo(7f); verticalLineTo(14f); horizontalLineTo(4f); close()
                moveTo(9f, 5f); horizontalLineTo(12f); verticalLineTo(19f); horizontalLineTo(9f); close()
                moveTo(14f, 8f); horizontalLineTo(17f); verticalLineTo(16f); horizontalLineTo(14f); close()
                moveTo(19f, 11f); horizontalLineTo(21f); verticalLineTo(13f); horizontalLineTo(19f); close()
            }
        }
    }

    val Train: ImageVector by lazy {
        vectorIcon("Train") {
            // Open book silhouette
            path(
                fill = null,
                stroke = SolidColor(Color.Black),
                strokeLineWidth = 2f,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round
            ) {
                moveTo(12f, 6f)
                curveTo(10.2f, 4.8f, 7.2f, 4.5f, 3f, 5f)
                verticalLineTo(18f)
                curveTo(7.2f, 17.5f, 10.2f, 17.8f, 12f, 19f)
                curveTo(13.8f, 17.8f, 16.8f, 17.5f, 21f, 18f)
                verticalLineTo(5f)
                curveTo(16.8f, 4.5f, 13.8f, 4.8f, 12f, 6f)
                close()
                moveTo(12f, 6f)
                verticalLineTo(19f)
            }
        }
    }

    val Quiz: ImageVector by lazy {
        vectorIcon("Quiz") {
            // Concentric touch / target ring
            path(
                fill = null,
                stroke = SolidColor(Color.Black),
                strokeLineWidth = 2f
            ) {
                moveTo(12f, 3f)
                arcTo(9f, 9f, 0f, isMoreThanHalf = true, isPositiveArc = true, 11.99f, 3f)
                close()
                moveTo(12f, 7.5f)
                arcTo(4.5f, 4.5f, 0f, isMoreThanHalf = true, isPositiveArc = true, 11.99f, 7.5f)
                close()
            }
            path(fill = SolidColor(Color.Black)) {
                moveTo(12f, 10.5f)
                arcTo(1.5f, 1.5f, 0f, isMoreThanHalf = true, isPositiveArc = true, 11.99f, 10.5f)
                close()
            }
        }
    }

    val Results: ImageVector by lazy {
        vectorIcon("Results") {
            path(fill = SolidColor(Color.Black)) {
                moveTo(4f, 14f); horizontalLineTo(8f); verticalLineTo(20f); horizontalLineTo(4f); close()
                moveTo(10f, 6f); horizontalLineTo(14f); verticalLineTo(20f); horizontalLineTo(10f); close()
                moveTo(16f, 10f); horizontalLineTo(20f); verticalLineTo(20f); horizontalLineTo(16f); close()
            }
        }
    }

    val Settings: ImageVector by lazy {
        vectorIcon("Settings") {
            // Sliders / tuning icon
            path(
                fill = null,
                stroke = SolidColor(Color.Black),
                strokeLineWidth = 2f,
                strokeLineCap = StrokeCap.Round
            ) {
                moveTo(4f, 7f); horizontalLineTo(20f)
                moveTo(4f, 12f); horizontalLineTo(20f)
                moveTo(4f, 17f); horizontalLineTo(20f)
            }
            path(fill = SolidColor(Color.Black)) {
                moveTo(9f, 4.5f); horizontalLineTo(12f); verticalLineTo(9.5f); horizontalLineTo(9f); close()
                moveTo(14f, 9.5f); horizontalLineTo(17f); verticalLineTo(14.5f); horizontalLineTo(14f); close()
                moveTo(7f, 14.5f); horizontalLineTo(10f); verticalLineTo(19.5f); horizontalLineTo(7f); close()
            }
        }
    }

    val Play: ImageVector by lazy {
        vectorIcon("Play") {
            path(fill = SolidColor(Color.Black)) {
                moveTo(7f, 5f)
                lineTo(19f, 12f)
                lineTo(7f, 19f)
                close()
            }
        }
    }

    val Stop: ImageVector by lazy {
        vectorIcon("Stop") {
            path(fill = SolidColor(Color.Black)) {
                moveTo(6f, 6f)
                horizontalLineTo(18f)
                verticalLineTo(18f)
                horizontalLineTo(6f)
                close()
            }
        }
    }

    val Warning: ImageVector by lazy {
        vectorIcon("Warning") {
            path(
                fill = null,
                stroke = SolidColor(Color.Black),
                strokeLineWidth = 2f,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round
            ) {
                moveTo(12f, 3f)
                lineTo(21f, 19f)
                horizontalLineTo(3f)
                close()
                moveTo(12f, 9f)
                verticalLineTo(13.5f)
            }
            path(fill = SolidColor(Color.Black)) {
                moveTo(12f, 16.5f)
                arcTo(1f, 1f, 0f, isMoreThanHalf = true, isPositiveArc = true, 11.99f, 16.5f)
                close()
            }
        }
    }

    val Info: ImageVector by lazy {
        vectorIcon("Info") {
            path(
                fill = null,
                stroke = SolidColor(Color.Black),
                strokeLineWidth = 2f,
                strokeLineCap = StrokeCap.Round
            ) {
                moveTo(12f, 3f)
                arcTo(9f, 9f, 0f, isMoreThanHalf = true, isPositiveArc = true, 11.99f, 3f)
                close()
                moveTo(12f, 11f)
                verticalLineTo(16f)
            }
            path(fill = SolidColor(Color.Black)) {
                moveTo(12f, 7.5f)
                arcTo(1f, 1f, 0f, isMoreThanHalf = true, isPositiveArc = true, 11.99f, 7.5f)
                close()
            }
        }
    }

    val EmptyChart: ImageVector by lazy {
        vectorIcon("EmptyChart") {
            path(
                fill = null,
                stroke = SolidColor(Color.Black),
                strokeLineWidth = 2f,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round
            ) {
                moveTo(4f, 19f); horizontalLineTo(20f)
                moveTo(6f, 19f); verticalLineTo(13f); horizontalLineTo(9f); verticalLineTo(19f)
                moveTo(10.5f, 19f); verticalLineTo(8f); horizontalLineTo(13.5f); verticalLineTo(19f)
                moveTo(15f, 19f); verticalLineTo(11f); horizontalLineTo(18f); verticalLineTo(19f)
            }
        }
    }

    val History: ImageVector by lazy {
        vectorIcon("History") {
            path(
                fill = null,
                stroke = SolidColor(Color.Black),
                strokeLineWidth = 2f,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round
            ) {
                moveTo(4f, 12f)
                arcTo(8f, 8f, 0f, isMoreThanHalf = true, isPositiveArc = true, 6.4f, 17.6f)
                moveTo(4f, 7f); verticalLineTo(12f); horizontalLineTo(9f)
                moveTo(12f, 8f); verticalLineTo(12f); lineTo(15f, 14f)
            }
        }
    }

    private inline fun vectorIcon(
        name: String,
        block: ImageVector.Builder.() -> Unit
    ): ImageVector = ImageVector.Builder(
        name = name,
        defaultWidth = 24.dp,
        defaultHeight = 24.dp,
        viewportWidth = 24f,
        viewportHeight = 24f
    ).apply(block).build()
}
