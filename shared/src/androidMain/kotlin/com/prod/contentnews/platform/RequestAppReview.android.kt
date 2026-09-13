package com.prod.contentnews.platform

import com.google.android.play.core.review.ReviewManagerFactory

actual fun requestAppReview() {
    val activity = AndroidAppContext.currentActivity()
    if (activity == null) {
        openAppStoreListing()
        return
    }
    val manager = ReviewManagerFactory.create(activity)
    manager.requestReviewFlow()
        .addOnCompleteListener { task ->
            if (!task.isSuccessful) {
                openAppStoreListing()
                return@addOnCompleteListener
            }
            val reviewInfo = task.result ?: run {
                openAppStoreListing()
                return@addOnCompleteListener
            }
            manager.launchReviewFlow(activity, reviewInfo)
        }
}
