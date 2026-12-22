package dev.samuelba.apps.core.barcode

/** Where the scanner's viewfinder sits in an upright camera frame, as fractions of its width and height. */
internal const val VIEWFINDER_CENTER_X = 0.5f
internal const val VIEWFINDER_CENTER_Y = 0.42f

/** Squared distance from a point in an upright frame to the viewfinder centre, in frame fractions. */
internal fun distanceToViewfinder(x: Float, y: Float, frameWidth: Int, frameHeight: Int): Float {
    val dx = x / frameWidth - VIEWFINDER_CENTER_X
    val dy = y / frameHeight - VIEWFINDER_CENTER_Y
    return dx * dx + dy * dy
}
