package dev.cloudholic.ieumgeul.settings

import android.content.ActivityNotFoundException
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Intent
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import android.view.ViewGroup
import android.widget.LinearLayout
import android.widget.Toast
import androidx.activity.enableEdgeToEdge
import androidx.appcompat.app.AppCompatActivity
import androidx.core.net.toUri
import androidx.core.view.isNotEmpty
import com.google.android.material.dialog.MaterialAlertDialogBuilder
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

    private lateinit var cheonjiinVowelRow: SwitchSettingRow
    private lateinit var soundVolumeRow: ChoiceSettingRow
    private lateinit var soundThemeRow: ChoiceSettingRow
    private lateinit var keyboardOffsetRow: ChoiceSettingRow

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        enableEdgeToEdge()
        binding = ActivitySettingsBinding.inflate(layoutInflater)
        setContentView(binding.root)
        binding.root.padForSystemBarsAndIme()

        repository = SettingsRepository(this)
        appSettings = repository.snapshot()
        bindRows()
        refreshDependentRows()

        binding.systemKeyboardRow.setOnClickListener {
            startActivity(Intent(Settings.ACTION_INPUT_METHOD_SETTINGS))
        }
    }

    private fun bindRows() {
        val general = binding.sectionGeneral
        val sound = binding.sectionSound
        val layout = binding.sectionLayout
        val help = binding.sectionHelp

        addChoiceRow(general, R.string.settings_item_theme, R.array.settings_theme_labels,
            ThemePreset.entries.indexOf(appSettings.themePreset)) { index ->
            updateSettings { it.copy(themePreset = ThemePreset.entries[index]) }
            IeumgeulApplication.applyNightMode(appSettings.themePreset)
        }
        addSwitchRow(general, R.string.settings_item_jongseong_flick,
            R.string.settings_summary_jongseong_flick, appSettings.jongseongFlickEnabled) { checked ->
            updateSettings { it.copy(jongseongFlickEnabled = checked) }
        }
        cheonjiinVowelRow = addSwitchRow(general, R.string.settings_item_cheonjiin_vowel_key,
            R.string.settings_summary_cheonjiin_vowel_key, appSettings.cheonjiinVowelKey) { checked ->
            updateSettings { it.copy(cheonjiinVowelKey = checked) }
        }
        addSwitchRow(general, R.string.settings_item_diagonal_flick,
            R.string.settings_summary_diagonal_flick, appSettings.diagonalFlickEnabled) { checked ->
            updateSettings { it.copy(diagonalFlickEnabled = checked) }
        }
        addSwitchRow(general, R.string.settings_item_qwerty_flick,
            R.string.settings_summary_qwerty_flick, appSettings.qwertyFlickEnabled) { checked ->
            updateSettings { it.copy(qwertyFlickEnabled = checked) }
        }
        addSwitchRow(general, R.string.settings_item_auto_restore,
            R.string.settings_summary_auto_restore, appSettings.autoRestoreHangul) { checked ->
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
        soundVolumeRow = addChoiceRow(sound, R.string.settings_item_sound_volume, R.array.settings_volume_labels,
            volumeIndexFor(appSettings.feedback.soundVolumePercent)) { index ->
            updateSettings { s ->
                s.copy(feedback = s.feedback.copy(soundVolumePercent = volumePercentFor(index)))
            }
        }
        addSwitchRow(sound, R.string.settings_item_press_sound,
            R.string.settings_summary_press_sound, appSettings.feedback.keyPressSound) { checked ->
            updateSettings { s -> s.copy(feedback = s.feedback.copy(keyPressSound = checked)) }
        }
        addSwitchRow(sound, R.string.settings_item_flick_sound,
            R.string.settings_summary_flick_sound, appSettings.feedback.keyFlickSound) { checked ->
            updateSettings { s -> s.copy(feedback = s.feedback.copy(keyFlickSound = checked)) }
        }
        soundThemeRow = addChoiceRow(sound, R.string.settings_item_sound_theme, R.array.settings_sound_theme_labels,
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
        keyboardOffsetRow = addChoiceRow(layout, R.string.settings_item_offset, R.array.settings_offset_labels,
            KeyboardOffset.entries.indexOf(appSettings.keyboardOffset)) { index ->
            updateSettings { it.copy(keyboardOffset = KeyboardOffset.entries[index]) }
        }

        addActionRow(help, R.string.settings_item_tips) {
            startActivity(Intent(this, UsageTipsActivity::class.java))
        }
        addActionRow(help, R.string.settings_item_macro_manager) {
            startActivity(Intent(this, MacroManagerActivity::class.java))
        }
        addActionRow(help, R.string.settings_item_contact) {
            showContactDialog()
        }
        addActionRow(
            help,
            R.string.settings_item_version,
            getString(R.string.settings_item_version_summary, appVersion()),
        ) {
            showPrivacyDialog()
        }
    }

    private fun updateSettings(transform: (AppSettings) -> AppSettings) {
        appSettings = transform(appSettings)
        repository.save(appSettings)
        refreshDependentRows()
    }

    private fun refreshDependentRows() {
        cheonjiinVowelRow.setRowEnabled(
            appSettings.hangulVariant == PortraitHangulVariant.GANADA ||
                    appSettings.hangulVariant == PortraitHangulVariant.QWERTY_COMPACT,
        )

        val soundActive = appSettings.feedback.keyPressSound || appSettings.feedback.keyFlickSound
        soundVolumeRow.setRowEnabled(soundActive)
        soundThemeRow.setRowEnabled(soundActive)

        keyboardOffsetRow.setRowEnabled(appSettings.keyboardScale != KeyboardScale.NORMAL)
    }

    private fun volumeIndexFor(percent: Int): Int =
        if (percent < 10) 0 else (percent / 10).coerceIn(1, 10)

    private fun volumePercentFor(index: Int): Int =
        if (index == 0) 5 else index * 10

    private fun addActionRow(container: LinearLayout, titleRes: Int, summary: String? = null, onAction: () -> Unit) {
        if (container.isNotEmpty()) container.addView(MaterialDivider(this))
        ActionSettingRow(this).also {
            it.configure(titleRes, summary)
            it.onAction = onAction
            container.addView(it, LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT,
            ))
        }
    }

    private fun appVersion(): String =
        packageManager.getPackageInfo(packageName, 0).versionName ?: "?"

    private fun addSwitchRow(
        container: LinearLayout,
        titleRes: Int,
        summaryRes: Int? = null,
        checked: Boolean,
        onChange: (Boolean) -> Unit,
    ): SwitchSettingRow {
        if (container.isNotEmpty()) container.addView(MaterialDivider(this))
        return SwitchSettingRow(this).also {
            it.configure(titleRes, checked, summaryRes)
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

    private fun showContactDialog() {
        val address = getString(R.string.contact_address)
        val body = getString(R.string.contact_body_template, appVersion(), Build.VERSION.RELEASE ?: "?")
        MaterialAlertDialogBuilder(this)
            .setTitle(R.string.settings_item_contact)
            .setMessage(getString(R.string.contact_message, address))
            .setPositiveButton(R.string.contact_send) { _, _ ->
                val intent = Intent(Intent.ACTION_SENDTO).apply {
                    data = "mailto:".toUri()
                    putExtra(Intent.EXTRA_EMAIL, arrayOf(address))
                    putExtra(Intent.EXTRA_SUBJECT, getString(R.string.app_name))
                    putExtra(Intent.EXTRA_TEXT, body)
                }
                try {
                    startActivity(intent)
                } catch (_: ActivityNotFoundException) {
                    Toast.makeText(this, R.string.contact_no_mail_app, Toast.LENGTH_SHORT).show()
                }
            }
            .setNeutralButton(R.string.contact_copy) { _, _ ->
                val clipboard = getSystemService(CLIPBOARD_SERVICE) as ClipboardManager
                clipboard.setPrimaryClip(ClipData.newPlainText(getString(R.string.app_name), address))
                Toast.makeText(this, R.string.contact_copied, Toast.LENGTH_SHORT).show()
            }
            .setNegativeButton(R.string.settings_cancel, null)
            .show()
    }

    private fun showPrivacyDialog() {
        MaterialAlertDialogBuilder(this)
            .setTitle(R.string.settings_item_version)
            .setMessage(getString(R.string.privacy_message, appVersion()))
            .setPositiveButton(android.R.string.ok, null)
            .setNeutralButton(R.string.privacy_policy) { _, _ ->
                try {
                    startActivity(Intent(Intent.ACTION_VIEW, getString(R.string.privacy_policy_url).toUri()))
                } catch (_: ActivityNotFoundException) {
                    Toast.makeText(this, R.string.privacy_no_browser, Toast.LENGTH_SHORT).show()
                }
            }
            .show()
    }
}