package com.prod.contentnews.push

import org.junit.Assert.assertEquals
import org.junit.Test

class NotificationImageSizingTest {
    @Test fun normalNotificationImageUsesPositiveSampleSize() {
        assertEquals(1, notificationImageSampleSize(1200, 800))
        assertEquals(1, notificationImageSampleSize(640, 480))
    }

    @Test fun largeImagesAreDownsampledInBothOrientations() {
        assertEquals(4, notificationImageSampleSize(4000, 3000))
        assertEquals(4, notificationImageSampleSize(3000, 4000))
        assertEquals(8, notificationImageSampleSize(8000, 100))
    }

    @Test fun extremeDimensionsCannotOverflowIntoZero() {
        assertEquals(2097152, notificationImageSampleSize(Int.MAX_VALUE, 1))
    }

    @Test(expected = IllegalArgumentException::class)
    fun invalidImageBoundsAreRejected() {
        notificationImageSampleSize(0, 800)
    }
}
