package com.brewledger.app.ui.components

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.path
import androidx.compose.ui.unit.dp

/**
 * Custom 24dp Material-style espresso portafilter icon (basket + spout + handle).
 */
val PortafilterIcon: ImageVector by lazy {
    ImageVector.Builder(
        name = "Portafilter",
        defaultWidth = 24.dp,
        defaultHeight = 24.dp,
        viewportWidth = 24f,
        viewportHeight = 24f
    ).apply {
        // Basket rim
        path(fill = SolidColor(Color.Black)) {
            moveTo(2.5f, 7f)
            horizontalLineTo(12.5f)
            arcTo(1f, 1f, 0f, isMoreThanHalf = false, isPositiveArc = true, 13.5f, 8f)
            verticalLineTo(9.2f)
            horizontalLineTo(1.5f)
            verticalLineTo(8f)
            arcTo(1f, 1f, 0f, isMoreThanHalf = false, isPositiveArc = true, 2.5f, 7f)
            close()
        }
        // Basket body
        path(fill = SolidColor(Color.Black)) {
            moveTo(2.6f, 10f)
            horizontalLineTo(12.4f)
            lineTo(11.6f, 14.2f)
            arcTo(2.4f, 2.4f, 0f, isMoreThanHalf = false, isPositiveArc = true, 9.25f, 16.2f)
            horizontalLineTo(5.75f)
            arcTo(2.4f, 2.4f, 0f, isMoreThanHalf = false, isPositiveArc = true, 3.4f, 14.2f)
            close()
        }
        // Double spout
        path(fill = SolidColor(Color.Black)) {
            moveTo(6.6f, 16.4f)
            horizontalLineTo(8.4f)
            verticalLineTo(17.8f)
            lineTo(10.1f, 19.3f)
            arcTo(0.8f, 0.8f, 0f, isMoreThanHalf = false, isPositiveArc = true, 9.0f, 20.5f)
            lineTo(7.5f, 19.2f)
            lineTo(6.0f, 20.5f)
            arcTo(0.8f, 0.8f, 0f, isMoreThanHalf = false, isPositiveArc = true, 4.9f, 19.3f)
            lineTo(6.6f, 17.8f)
            close()
        }
        // Handle shaft + grip
        path(fill = SolidColor(Color.Black)) {
            moveTo(12.6f, 10.6f)
            lineTo(20.8f, 9.6f)
            arcTo(1.6f, 1.6f, 0f, isMoreThanHalf = false, isPositiveArc = true, 22.5f, 11.2f)
            verticalLineTo(11.8f)
            arcTo(1.6f, 1.6f, 0f, isMoreThanHalf = false, isPositiveArc = true, 20.8f, 13.4f)
            lineTo(12.3f, 12.7f)
            close()
        }
    }.build()
}

/**
 * Custom 24dp Material-style roasted coffee beans icon (two angled beans with center crease).
 */
val CoffeeBeansIcon: ImageVector by lazy {
    ImageVector.Builder(
        name = "CoffeeBeans",
        defaultWidth = 24.dp,
        defaultHeight = 24.dp,
        viewportWidth = 24f,
        viewportHeight = 24f
    ).apply {
        // Left bean (upper-left oval with S-crease carved via two halves)
        path(fill = SolidColor(Color.Black)) {
            moveTo(9.4f, 3.3f)
            curveTo(6.3f, 3.0f, 3.6f, 5.7f, 3.5f, 9.4f)
            curveTo(3.4f, 12.1f, 4.7f, 14.3f, 6.7f, 15.1f)
            curveTo(6.9f, 12.6f, 8.0f, 10.3f, 8.1f, 8.2f)
            curveTo(8.2f, 6.4f, 8.7f, 4.7f, 9.4f, 3.3f)
            close()
        }
        path(fill = SolidColor(Color.Black)) {
            moveTo(10.8f, 3.8f)
            curveTo(10.1f, 5.1f, 9.6f, 6.7f, 9.5f, 8.4f)
            curveTo(9.4f, 10.6f, 8.3f, 12.8f, 8.1f, 15.3f)
            curveTo(10.8f, 15.1f, 13.1f, 12.5f, 13.2f, 9.1f)
            curveTo(13.3f, 6.6f, 12.3f, 4.7f, 10.8f, 3.8f)
            close()
        }
        // Right bean (lower-right oval with S-crease carved via two halves)
        path(fill = SolidColor(Color.Black)) {
            moveTo(18.6f, 9.4f)
            curveTo(16.1f, 8.6f, 13.0f, 10.3f, 11.8f, 13.4f)
            curveTo(10.8f, 16.0f, 11.4f, 18.7f, 13.1f, 20.1f)
            curveTo(14.0f, 17.8f, 15.6f, 16.0f, 16.5f, 13.9f)
            curveTo(17.1f, 12.3f, 17.8f, 10.7f, 18.6f, 9.4f)
            close()
        }
        path(fill = SolidColor(Color.Black)) {
            moveTo(19.8f, 10.3f)
            curveTo(19.0f, 11.5f, 18.4f, 12.9f, 17.8f, 14.4f)
            curveTo(16.9f, 16.6f, 15.3f, 18.4f, 14.5f, 20.6f)
            curveTo(17.1f, 21.1f, 19.8f, 19.3f, 20.9f, 16.4f)
            curveTo(21.7f, 14.1f, 21.2f, 11.7f, 19.8f, 10.3f)
            close()
        }
    }.build()
}

/**
 * Custom 24dp architectural house icon for Home brews.
 */
val HomeLogoIcon: ImageVector by lazy {
    ImageVector.Builder(
        name = "HomeLogo",
        defaultWidth = 24.dp,
        defaultHeight = 24.dp,
        viewportWidth = 24f,
        viewportHeight = 24f
    ).apply {
        // Roof + body with clean doorway cutout
        path(fill = SolidColor(Color.Black)) {
            moveTo(12f, 3.2f)
            lineTo(2.5f, 11.2f)
            arcTo(0.9f, 0.9f, 0f, isMoreThanHalf = false, isPositiveArc = false, 3.1f, 12.8f)
            horizontalLineTo(5f)
            verticalLineTo(19.6f)
            arcTo(1.4f, 1.4f, 0f, isMoreThanHalf = false, isPositiveArc = false, 6.4f, 21f)
            horizontalLineTo(10f)
            verticalLineTo(15.2f)
            arcTo(1.2f, 1.2f, 0f, isMoreThanHalf = false, isPositiveArc = true, 11.2f, 14f)
            horizontalLineTo(12.8f)
            arcTo(1.2f, 1.2f, 0f, isMoreThanHalf = false, isPositiveArc = true, 14f, 15.2f)
            verticalLineTo(21f)
            horizontalLineTo(17.6f)
            arcTo(1.4f, 1.4f, 0f, isMoreThanHalf = false, isPositiveArc = false, 19f, 19.6f)
            verticalLineTo(12.8f)
            horizontalLineTo(20.9f)
            arcTo(0.9f, 0.9f, 0f, isMoreThanHalf = false, isPositiveArc = false, 21.5f, 11.2f)
            close()
        }
    }.build()
}

/**
 * Custom 24dp coffee shop storefront icon (awning + cafe facade).
 */
val CoffeeShopLogoIcon: ImageVector by lazy {
    ImageVector.Builder(
        name = "CoffeeShopLogo",
        defaultWidth = 24.dp,
        defaultHeight = 24.dp,
        viewportWidth = 24f,
        viewportHeight = 24f
    ).apply {
        // Top awning bar
        path(fill = SolidColor(Color.Black)) {
            moveTo(4f, 4f)
            horizontalLineTo(20f)
            lineTo(21.5f, 9.2f)
            arcTo(2.3f, 2.3f, 0f, isMoreThanHalf = false, isPositiveArc = true, 19.3f, 12f)
            arcTo(2.4f, 2.4f, 0f, isMoreThanHalf = false, isPositiveArc = true, 17f, 10.4f)
            arcTo(2.4f, 2.4f, 0f, isMoreThanHalf = false, isPositiveArc = true, 14.6f, 12f)
            arcTo(2.4f, 2.4f, 0f, isMoreThanHalf = false, isPositiveArc = true, 12f, 10.4f)
            arcTo(2.4f, 2.4f, 0f, isMoreThanHalf = false, isPositiveArc = true, 9.4f, 12f)
            arcTo(2.4f, 2.4f, 0f, isMoreThanHalf = false, isPositiveArc = true, 7f, 10.4f)
            arcTo(2.4f, 2.4f, 0f, isMoreThanHalf = false, isPositiveArc = true, 4.7f, 12f)
            arcTo(2.3f, 2.3f, 0f, isMoreThanHalf = false, isPositiveArc = true, 2.5f, 9.2f)
            close()
        }
        // Storefront walls with window & door
        path(fill = SolidColor(Color.Black)) {
            moveTo(4.5f, 13.4f)
            horizontalLineTo(19.5f)
            verticalLineTo(19.5f)
            horizontalLineTo(21f)
            verticalLineTo(21f)
            horizontalLineTo(3f)
            verticalLineTo(19.5f)
            horizontalLineTo(4.5f)
            close()
            // Window cutout (counter-clockwise)
            moveTo(6.5f, 15f)
            verticalLineTo(18f)
            horizontalLineTo(11.5f)
            verticalLineTo(15f)
            close()
            // Door cutout
            moveTo(14f, 15f)
            verticalLineTo(19.5f)
            horizontalLineTo(17.5f)
            verticalLineTo(15f)
            close()
        }
    }.build()
}

/**
 * Custom 24dp geometric Meticulous "M" monogram logo.
 */
val MeticulousLogoIcon: ImageVector by lazy {
    ImageVector.Builder(
        name = "MeticulousLogo",
        defaultWidth = 24.dp,
        defaultHeight = 24.dp,
        viewportWidth = 24f,
        viewportHeight = 24f
    ).apply {
        // Bold architectural geometric "M" monogram
        path(fill = SolidColor(Color.Black)) {
            moveTo(3f, 19.5f)
            verticalLineTo(4.5f)
            horizontalLineTo(6.4f)
            lineTo(12f, 13.4f)
            lineTo(17.6f, 4.5f)
            horizontalLineTo(21f)
            verticalLineTo(19.5f)
            horizontalLineTo(17.8f)
            verticalLineTo(10.1f)
            lineTo(13.1f, 17.5f)
            horizontalLineTo(10.9f)
            lineTo(6.2f, 10.1f)
            verticalLineTo(19.5f)
            close()
        }
    }.build()
}

/**
 * Custom 24dp bold Tare/Zero scale icon: crisp "0" over a scale platform bar.
 */
val TareScaleIcon: ImageVector by lazy {
    ImageVector.Builder(
        name = "TareScale",
        defaultWidth = 24.dp,
        defaultHeight = 24.dp,
        viewportWidth = 24f,
        viewportHeight = 24f
    ).apply {
        // Bold "0" ring (outer + inner cutout)
        path(fill = SolidColor(Color.Black)) {
            moveTo(12f, 3f)
            curveTo(8.3f, 3f, 6f, 5.7f, 6f, 9.5f)
            curveTo(6f, 13.3f, 8.3f, 16f, 12f, 16f)
            curveTo(15.7f, 16f, 18f, 13.3f, 18f, 9.5f)
            curveTo(18f, 5.7f, 15.7f, 3f, 12f, 3f)
            close()
            // Inner oval cutout (counter-clockwise)
            moveTo(12f, 5.6f)
            curveTo(14.1f, 5.6f, 15.3f, 7.1f, 15.3f, 9.5f)
            curveTo(15.3f, 11.9f, 14.1f, 13.4f, 12f, 13.4f)
            curveTo(9.9f, 13.4f, 8.7f, 11.9f, 8.7f, 9.5f)
            curveTo(8.7f, 7.1f, 9.9f, 5.6f, 12f, 5.6f)
            close()
        }
        // Scale base tray bar underneath
        path(fill = SolidColor(Color.Black)) {
            moveTo(4f, 18.2f)
            horizontalLineTo(20f)
            arcTo(1.2f, 1.2f, 0f, isMoreThanHalf = false, isPositiveArc = true, 21.2f, 19.4f)
            verticalLineTo(19.6f)
            arcTo(1.2f, 1.2f, 0f, isMoreThanHalf = false, isPositiveArc = true, 20f, 20.8f)
            horizontalLineTo(4f)
            arcTo(1.2f, 1.2f, 0f, isMoreThanHalf = false, isPositiveArc = true, 2.8f, 19.6f)
            verticalLineTo(19.4f)
            arcTo(1.2f, 1.2f, 0f, isMoreThanHalf = false, isPositiveArc = true, 4f, 18.2f)
            close()
        }
    }.build()
}

/**
 * Custom 24dp "Dose In" icon: downward arrow feeding into a portafilter/dosing basket.
 */
val DoseInIcon: ImageVector by lazy {
    ImageVector.Builder(
        name = "DoseIn",
        defaultWidth = 24.dp,
        defaultHeight = 24.dp,
        viewportWidth = 24f,
        viewportHeight = 24f
    ).apply {
        // Downward arrow into basket
        path(fill = SolidColor(Color.Black)) {
            moveTo(10.8f, 2.5f)
            horizontalLineTo(13.2f)
            verticalLineTo(9.2f)
            horizontalLineTo(16.2f)
            lineTo(12f, 13.8f)
            lineTo(7.8f, 9.2f)
            horizontalLineTo(10.8f)
            close()
        }
        // Dosing basket / cup rim + tapered body
        path(fill = SolidColor(Color.Black)) {
            moveTo(3.5f, 13.5f)
            horizontalLineTo(6.2f)
            lineTo(7.1f, 18.2f)
            horizontalLineTo(16.9f)
            lineTo(17.8f, 13.5f)
            horizontalLineTo(20.5f)
            lineTo(19.3f, 19.3f)
            arcTo(2f, 2f, 0f, isMoreThanHalf = false, isPositiveArc = true, 17.3f, 21f)
            horizontalLineTo(6.7f)
            arcTo(2f, 2f, 0f, isMoreThanHalf = false, isPositiveArc = true, 4.7f, 19.3f)
            close()
        }
    }.build()
}
