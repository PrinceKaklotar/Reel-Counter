package com.prince.reelcounter.tracking

/**
 * Registry of supported short-form video host applications.
 */
object SupportedApps {
    const val INSTAGRAM_PACKAGE = "com.instagram.android"
    const val YOUTUBE_PACKAGE = "com.google.android.youtube"
    const val FACEBOOK_PACKAGE = "com.facebook.katana"

    val supportedPackages: Set<String> = setOf(
        INSTAGRAM_PACKAGE,
        YOUTUBE_PACKAGE,
        FACEBOOK_PACKAGE
    )

    fun isSupported(packageName: String?): Boolean {
        return !packageName.isNullOrBlank() && packageName in supportedPackages
    }
}
