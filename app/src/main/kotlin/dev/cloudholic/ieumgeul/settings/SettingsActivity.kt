package dev.cloudholic.ieumgeul.settings

import android.content.Intent
import android.os.Bundle
import android.provider.Settings
import android.view.ViewGroup
import android.widget.LinearLayout
import androidx.appcompat.app.AppCompatActivity
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.isNotEmpty
import com.google.android.material.divider.MaterialDivider
import dev.cloudholic.ieumgeul.IeumgeulApplication
import dev.cloudholic.ieumgeul.R
import dev.cloudholic.ieumgeul.data.AppSettings
import dev.cloudholic.ieumgeul.data.SettingsRepository
import dev.cloudholic.ieumgeul.databinding.ActivitySettingsBinding
import dev.cloudholic.ieumgeul.model.FlickSensitivity
import dev.cloudholic.ieumgeul.model.KeyboardOffset
import dev.cloudholic.ieumgeul.model.KeyboardScale
import dev.cloudholic.ieumgeul.model.KeySoundTheme
import dev.cloudholic.ieumgeul.model.KeyVibrationLevel
import dev.cloudholic.ieumgeul.model.PortraitEnglishVariant
import dev.cloudholic.ieumgeul.model.PortraitHangulVariant
import dev.cloudholic.ieumgeul.model.PortraitNumberVariant
import dev.cloudholic.ieumgeul.model.PreviewMode
import dev.cloudholic.ieumgeul.model.ThemePreset
import dev.cloudholic.ieumgeul.model.UtilityRowOrder

/** Launcher entry and settings host. */
class SettingsActivity : AppCompatActivity() {

    private lateinit var binding: ActivitySettingsBinding
    private lateinit var repository: SettingsRepository
    private var appSettings = AppSettings()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivitySettingsBinding.inflate(layoutInflater)
        setContentView(binding.root)

        ViewCompat.setOnApplyWindowInsetsListener(binding.settingsScroll) { view, insets ->
            val bars = insets.getInsets(
                WindowInsetsCompat.Type.systemBars() or WindowInsetsCompat.Type.displayCutout()
            )
            view.setPadding(bars.left, bars.top, bars.right, bars.bottom)
            WindowInsetsCompat.CONSUMED
        }

        repository = SettingsRepository(this)
        appSettings = repository.snapshot()
        bindRows()

        binding.systemKeyboardRow.setOnClickListener {
            startActivity(Intent(Settings.ACTION_INPUT_METHOD_SETTINGS))
        }
    }

    private fun bindRows() {
        val general = binding.sectionGeneral
        val sound = binding.sectionSound
        val layout = binding.sectionLayout

        addChoiceRow(general, R.string.settings_item_theme, R.array.settings_theme_labels,
            ThemePreset.entries.indexOf(appSettings.themePreset)) { index ->
            updateSettings { it.copy(themePreset = ThemePreset.entries[index]) }
            IeumgeulApplication.applyNightMode(appSettings.themePreset)
        }
        addSwitchRow(general, R.string.settings_item_jongseong_flick,
            appSettings.jongseongFlickEnabled) { checked ->
            updateSettings { it.copy(jongseongFlickEnabled = checked) }
        }
        addSwitchRow(general, R.string.settings_item_cheonjiin_vowel_key,
            appSettings.cheonjiinVowelKey) { checked ->
            updateSettings { it.copy(cheonjiinVowelKey = checked) }
        }
        addSwitchRow(general, R.string.settings_item_diagonal_flick,
            appSettings.diagonalFlickEnabled) { checked ->
            updateSettings { it.copy(diagonalFlickEnabled = checked) }
        }
        addSwitchRow(general, R.string.settings_item_qwerty_flick,
            appSettings.qwertyFlickEnabled) { checked ->
            updateSettings { it.copy(qwertyFlickEnabled = checked) }
        }
        addSwitchRow(general, R.string.settings_item_auto_restore,
            appSettings.autoRestoreHangul) { checked ->
            updateSettings { it.copy(autoRestoreHangul = checked) }
        }
        addChoiceRow(general, R.string.settings_item_preview, R.array.settings_preview_labels,
            PreviewMode.entries.indexOf(appSettings.previewMode)) { index ->
            updateSettings { it.copy(previewMode = PreviewMode.entries[index]) }
        }
        addChoiceRow(general, R.string.settings_item_sensitivity, R.array.settings_sensitivity_labels,
            FlickSensitivity.entries.indexOf(appSettings.flickSensitivity)) { index ->
            updateSettings { it.copy(flickSensitivity = FlickSensitivity.entries[index]) }
        }

        addChoiceRow(sound, R.string.settings_item_vibration, R.array.settings_vibration_labels,
            KeyVibrationLevel.entries.indexOf(appSettings.feedback.vibrationLevel)) { index ->
            updateSettings { s ->
                s.copy(feedback = s.feedback.copy(vibrationLevel = KeyVibrationLevel.entries[index]))
            }
        }
        addChoiceRow(sound, R.string.settings_item_sound_volume, R.array.settings_volume_labels,
            appSettings.feedback.soundVolumePercent / 10) { index ->
            updateSettings { s ->
                s.copy(feedback = s.feedback.copy(soundVolumePercent = index * 10))
            }
        }
        addSwitchRow(sound, R.string.settings_item_press_sound,
            appSettings.feedback.keyPressSound) { checked ->
            updateSettings { s -> s.copy(feedback = s.feedback.copy(keyPressSound = checked)) }
        }
        addSwitchRow(sound, R.string.settings_item_flick_sound,
            appSettings.feedback.keyFlickSound) { checked ->
            updateSettings { s -> s.copy(feedback = s.feedback.copy(keyFlickSound = checked)) }
        }
        addChoiceRow(sound, R.string.settings_item_sound_theme, R.array.settings_sound_theme_labels,
            KeySoundTheme.entries.indexOf(appSettings.feedback.soundTheme)) { index ->
            updateSettings { s ->
                s.copy(feedback = s.feedback.copy(soundTheme = KeySoundTheme.entries[index]))
            }
        }

        addChoiceRow(layout, R.string.settings_item_hangul_variant, R.array.settings_hangul_variant_labels,
            PortraitHangulVariant.entries.indexOf(appSettings.hangulVariant)) { index ->
            updateSettings { it.copy(hangulVariant = PortraitHangulVariant.entries[index]) }
        }
        addChoiceRow(layout, R.string.settings_item_english_variant, R.array.settings_english_variant_labels,
            PortraitEnglishVariant.entries.indexOf(appSettings.englishVariant)) { index ->
            updateSettings { it.copy(englishVariant = PortraitEnglishVariant.entries[index]) }
        }
        addChoiceRow(layout, R.string.settings_item_number_variant, R.array.settings_number_variant_labels,
            PortraitNumberVariant.entries.indexOf(appSettings.numberVariant)) { index ->
            updateSettings { it.copy(numberVariant = PortraitNumberVariant.entries[index]) }
        }
        addChoiceRow(layout, R.string.settings_item_menu_order, R.array.settings_menu_order_labels,
            UtilityRowOrder.entries.indexOf(appSettings.utilityRowOrder)) { index ->
            updateSettings { it.copy(utilityRowOrder = UtilityRowOrder.entries[index]) }
        }
        addChoiceRow(layout, R.string.settings_item_scale, R.array.settings_scale_labels,
            KeyboardScale.entries.indexOf(appSettings.keyboardScale)) { index ->
            updateSettings { it.copy(keyboardScale = KeyboardScale.entries[index]) }
        }
        addChoiceRow(layout, R.string.settings_item_offset, R.array.settings_offset_labels,
            KeyboardOffset.entries.indexOf(appSettings.keyboardOffset)) { index ->
            updateSettings { it.copy(keyboardOffset = KeyboardOffset.entries[index]) }
        }
    }

    private fun updateSettings(transform: (AppSettings) -> AppSettings) {
        appSettings = transform(appSettings)
        repository.save(appSettings)
    }

    private fun addSwitchRow(
        container: LinearLayout,
        titleRes: Int,
        checked: Boolean,
        onChange: (Boolean) -> Unit,
    ): SwitchSettingRow {
        if (container.isNotEmpty()) container.addView(MaterialDivider(this))
        return SwitchSettingRow(this).also {
            it.configure(titleRes, checked)
            it.onCheckedChange = onChange
            container.addView(it, LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT,
            ))
        }
    }

    private fun addChoiceRow(
        container: LinearLayout,
        titleRes: Int,
        labelsRes: Int,
        selectedIndex: Int,
        onSelect: (Int) -> Unit,
    ): ChoiceSettingRow {
        if (container.isNotEmpty()) container.addView(MaterialDivider(this))
        return ChoiceSettingRow(this).also {
            it.configure(titleRes, resources.getStringArray(labelsRes).toList(), selectedIndex)
            it.onSelect = onSelect
            container.addView(it, LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT,
            ))
        }
    }
}