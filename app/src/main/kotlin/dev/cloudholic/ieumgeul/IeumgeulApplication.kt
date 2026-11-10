package dev.cloudholic.ieumgeul

import android.app.Application
import com.google.android.material.color.DynamicColors

/** Applies Material You dynamic color to all activities (default theme). */
class IeumgeulApplication : Application() {

    override fun onCreate() {
        super.onCreate()
        DynamicColors.applyToActivitiesIfAvailable(this)
    }
}