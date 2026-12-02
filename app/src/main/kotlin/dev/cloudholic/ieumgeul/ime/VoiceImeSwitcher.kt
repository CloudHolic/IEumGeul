package dev.cloudholic.ieumgeul.ime

import android.content.Context
import android.inputmethodservice.InputMethodService
import android.view.inputmethod.InputMethodManager
import android.widget.Toast
import dev.cloudholic.ieumgeul.R

/** Hands control to a system voice IME; falls back to a guidance toast. */
internal object VoiceImeSwitcher {

    fun switch(service: InputMethodService) {
        val imm = service.getSystemService(Context.INPUT_METHOD_SERVICE) as InputMethodManager

        for (imi in imm.enabledInputMethodList) {
            val voiceSubtype = imm.getEnabledInputMethodSubtypeList(imi, true)
                .firstOrNull { it.mode == "voice" }
            if (voiceSubtype != null) {
                service.switchInputMethod(imi.id, voiceSubtype)
                return
            }
        }

        val dedicated = imm.enabledInputMethodList.firstOrNull { imi ->
            val label = imi.loadLabel(service.packageManager).toString()
            imi.id.contains("voice", ignoreCase = true) ||
                label.contains("voice", ignoreCase = true) ||
                label.contains("음성")
        }
        if (dedicated != null) {
            service.switchInputMethod(dedicated.id)
            return
        }

        Toast.makeText(service, R.string.voice_input_missing, Toast.LENGTH_SHORT).show()
    }
}