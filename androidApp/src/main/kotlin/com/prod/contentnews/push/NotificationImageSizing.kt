package com.prod.contentnews.push

/** BitmapFactory's default sample size is zero; use a positive power of two. */
internal fun notificationImageSampleSize(width: Int, height: Int): Int {
    require(width > 0 && height > 0)
    var sampleSize = 1
    while (maxOf(width, height) / sampleSize > 1200) {
        sampleSize *= 2
    }
    return sampleSize
}
