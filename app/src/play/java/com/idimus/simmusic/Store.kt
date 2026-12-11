package com.idimus.simmusic

import android.app.Activity
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Handler
import android.os.Looper
import com.google.android.play.core.review.ReviewManagerFactory
import java.time.LocalDate

/** Google Play build: rating prompt and store link. */
object Store {
    const val canRate = true

    private const val MIN_DAYS_INSTALLED = 7
    private const val MIN_ACTIVE_DAYS = 5
    private const val SETTLE_MS = 2500L

    private val handler = Handler(Looper.getMainLooper())

    /**
     * Called on every resume. Counts distinct days of use and, once the user has had the app for a
     * week and used it on enough days, asks Play for the review sheet a single time. Play may
     * still decide not to show it (it rate-limits), and never says whether the user rated.
     */
    fun onResume(activity: Activity, isIdle: () -> Boolean) {
        val prefs = activity.getSharedPreferences("review", Context.MODE_PRIVATE)
        if (prefs.getBoolean("asked", false)) return
        val today = LocalDate.now().toEpochDay()
        if (prefs.getLong("last_day", -1) != today) {
            prefs.edit().putLong("last_day", today).putInt("active_days", prefs.getInt("active_days", 0) + 1).apply()
        }
        val installed = activity.packageManager.getPackageInfo(activity.packageName, 0).firstInstallTime
        val days = (System.currentTimeMillis() - installed) / 86_400_000L
        if (days < MIN_DAYS_INSTALLED || prefs.getInt("active_days", 0) < MIN_ACTIVE_DAYS) return
        handler.removeCallbacksAndMessages(null)
        // Wait for the screen to settle so the sheet never lands on the user's next tap.
        handler.postDelayed({
            if (activity.isFinishing || !activity.hasWindowFocus() || !isIdle()) return@postDelayed
            val manager = ReviewManagerFactory.create(activity)
            manager.requestReviewFlow().addOnSuccessListener { info ->
                prefs.edit().putBoolean("asked", true).apply()
                manager.launchReviewFlow(activity, info)
            }
        }, SETTLE_MS)
    }

    fun onPause() = handler.removeCallbacksAndMessages(null)

    fun openListing(context: Context) {
        val id = context.packageName
        val market = Intent(Intent.ACTION_VIEW, Uri.parse("market://details?id=$id")).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        runCatching { context.startActivity(market) }.onFailure {
            context.startActivity(
                Intent(Intent.ACTION_VIEW, Uri.parse("https://play.google.com/store/apps/details?id=$id"))
                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
            )
        }
    }
}
