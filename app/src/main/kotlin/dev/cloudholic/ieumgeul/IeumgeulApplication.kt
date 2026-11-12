package dev.cloudholic.ieumgeul

import android.app.Application
import androidx.appcompat.app.AppCompatDelegate
import com.google.android.material.color.DynamicColors
import dev.cloudholic.ieumgeul.data.SettingsRepository
import dev.cloudholic.ieumgeul.model.ThemePreset

/** Applies the stored theme mode and Material You dynamic color to all activities. */
class IeumgeulApplication : Application() {

    companion object {
        /** Pins the app brightness mode; call again after the theme setting changes. */
        fun applyNightMode(preset: ThemePreset) {
            AppCompatDelegate.setDefaultNightMode(
                when (preset) {
                    ThemePreset.SYSTEM_DYNAMIC -> AppCompatDelegate.MODE_NIGHT_FOLLOW_SYSTEM
                    ThemePreset.LIGHT -> AppCompatDelegate.MODE_NIGHT_NO
                    ThemePreset.DARK -> AppCompatDelegate.MODE_NIGHT_YES
                },
            )
        }
    }

    override fun onCreate() {
        super.onCreate()
        applyNightMode(SettingsRepository(this).snapshot().themePreset)
        DynamicColors.applyToActivitiesIfAvailable(this)
    }
}