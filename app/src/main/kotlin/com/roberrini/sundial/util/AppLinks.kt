package com.roberrini.sundial.util

import android.content.Context
import android.content.Intent
import android.widget.Toast
import androidx.core.net.toUri
import com.roberrini.sundial.BuildConfig
import com.roberrini.sundial.R

/**
 * The two ways out of the app: its listing, and its mailbox. They live here rather
 * than on a screen because the home page's footer and the settings screen both offer
 * them, and because the fallbacks are the interesting part.
 */
object AppLinks {

    private const val FEEDBACK_ADDRESS = "contact@roberrini.com"

    fun rate(context: Context) {
        val market = Intent(Intent.ACTION_VIEW, "market://details?id=${context.packageName}".toUri())
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        if (market.resolveActivity(context.packageManager) != null) {
            context.startActivity(market)
            return
        }
        // No Play Store app (an emulator, a sideload): the web listing does the same job.
        val web = Intent(
            Intent.ACTION_VIEW,
            "https://play.google.com/store/apps/details?id=${context.packageName}".toUri(),
        ).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        if (web.resolveActivity(context.packageManager) != null) context.startActivity(web)
        else Toast.makeText(context, R.string.store_none, Toast.LENGTH_SHORT).show()
    }

    /**
     * A mail draft to the app's address, with the version prefilled: a bug report that
     * says which build it came from is worth a good deal more than one that doesn't.
     */
    fun feedback(context: Context) {
        val intent = Intent(Intent.ACTION_SENDTO, "mailto:$FEEDBACK_ADDRESS".toUri())
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            .putExtra(
                Intent.EXTRA_SUBJECT,
                context.getString(R.string.feedback_subject, BuildConfig.VERSION_NAME),
            )
        if (intent.resolveActivity(context.packageManager) != null) context.startActivity(intent)
        else Toast.makeText(context, R.string.feedback_none, Toast.LENGTH_LONG).show()
    }
}
