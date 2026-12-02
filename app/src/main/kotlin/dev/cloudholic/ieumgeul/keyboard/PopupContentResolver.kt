package dev.cloudholic.ieumgeul.keyboard

import dev.cloudholic.ieumgeul.hangul.FlickRelease
import dev.cloudholic.ieumgeul.hangul.GestureDirection
import dev.cloudholic.ieumgeul.hangul.VowelElement
import dev.cloudholic.ieumgeul.model.KeyAction
import dev.cloudholic.ieumgeul.model.PreviewMode
import dev.cloudholic.ieumgeul.render.PopupContent

/** Pure resolver mapping active keystrokes to [PopupContent] payloads. */
internal object PopupContentResolver {

    fun resolvePress(
        action: KeyAction,
        label: String,
        previewMode: PreviewMode,
        diagonalFlickEnabled: Boolean,
        qwertyFlickEnabled: Boolean,
        strokeDownTimeMs: Long,
        preview: PreviewTextResolver,
    ): PopupContent? {
        if (previewMode == PreviewMode.NONE) return null

        val showGuide = previewMode == PreviewMode.PREVIEW_AND_GUIDE

        return when (action) {
            is KeyAction.Consonant -> if (showGuide) {
                val diagTop = if (diagonalFlickEnabled) "ㅡ" else null
                val diagBottom = if (diagonalFlickEnabled) "ㅣ" else null
                PopupContent.GuideGrid(
                    arrayOf(
                        diagTop, "ㅗ", diagTop,
                        "ㅓ", action.jamo.toString(), "ㅏ",
                        diagBottom, "ㅜ", diagBottom,
                    ),
                )
            } else {
                singleOrNull(preview.onPreviewConsonantTap(action.jamo, strokeDownTimeMs))
            }
            KeyAction.HangulIeuVowel -> if (showGuide) {
                PopupContent.GuideGrid(
                    arrayOf(
                        "ㅢ", "ㅣ", "ㅢ",
                        "ㅡ", "ㅣ", "ㅡ",
                        "ㅢ", "ㅣ", "ㅢ",
                    ),
                )
            } else {
                singleOrNull(preview.onPreviewIeuTap(strokeDownTimeMs))
            }
            KeyAction.HangulCheonjiinCompound -> if (showGuide) {
                PopupContent.GuideGrid(
                    arrayOf(
                        null, "ㅣ", null,
                        "ㅡ", "·", "ㅡ",
                        null, "ㅣ", null,
                    ),
                )
            } else {
                singleOrNull(preview.onPreviewVowelElement(VowelElement.DOT))
            }
            KeyAction.PunctuationFlick -> if (showGuide) {
                PopupContent.GuideGrid(
                    arrayOf(
                        null, "!", null,
                        ",", ".", "?",
                        null, ".", null,
                    ),
                )
            } else {
                PopupContent.Single(".")
            }
            is KeyAction.VowelElementKey ->
                singleOrNull(preview.onPreviewVowelElement(action.element))
            is KeyAction.DirectVowel ->
                singleOrNull(preview.onPreviewDirectVowel(action.jamo))
            is KeyAction.CommitText -> singleOrNull(label.ifEmpty { action.text })
            is KeyAction.NineWayFlick -> if (showGuide) {
                PopupContent.GuideGrid(Array(9) { action.cells[it] })
            } else {
                PopupContent.Single(action.symbolFor(null))
            }
            is KeyAction.CaseTogglePunctuation -> if (showGuide) {
                PopupContent.GuideGrid(
                    arrayOf(
                        null, "A/a", null,
                        null, action.symbol, null,
                        null, null, null,
                    ),
                )
            } else {
                PopupContent.Single(action.symbol)
            }
            is KeyAction.SymbolTriplet -> if (showGuide) {
                PopupContent.GuideGrid(
                    arrayOf(
                        null, null, null,
                        action.left, action.center, action.right,
                        null, action.down, null,
                    ),
                )
            } else {
                PopupContent.Single(action.center)
            }
            is KeyAction.QwertyHangulConsonant -> if (showGuide && qwertyFlickEnabled) {
                val top = if (action.shifted != action.normal) action.shifted.toString() else null
                PopupContent.GuideGrid(
                    arrayOf(
                        null, top, null,
                        null, action.normal.toString(), null,
                        null, action.subSymbol, null,
                    ),
                )
            } else {
                singleOrNull(preview.onPreviewDubeolsikConsonant(action.normal))
            }
            is KeyAction.QwertyHangulVowel -> if (showGuide && qwertyFlickEnabled) {
                val top = if (action.shifted != action.normal) action.shifted.toString() else null
                PopupContent.GuideGrid(
                    arrayOf(
                        null, top, null,
                        null, action.normal.toString(), null,
                        null, action.subSymbol, null,
                    ),
                )
            } else {
                singleOrNull(preview.onPreviewDubeolsikVowel(action.normal))
            }
            is KeyAction.QwertyEnglishKey -> if (showGuide && qwertyFlickEnabled) {
                PopupContent.GuideGrid(
                    arrayOf(
                        null, action.upFlick.toString(), null,
                        null, action.primary.toString(), null,
                        null, action.subSymbol, null,
                    ),
                )
            } else {
                singleOrNull(action.primary.toString())
            }
            else -> null
        }
    }

    fun resolveFlick(
        action: KeyAction,
        direction: GestureDirection,
        release: FlickRelease,
        preview: PreviewTextResolver,
    ): PopupContent? = when (action) {
        is KeyAction.Consonant -> {
            singleOrNull(preview.onPreviewConsonantFlick(action.jamo, direction, release))
        }
        KeyAction.HangulIeuVowel -> {
            val text = when (direction) {
                GestureDirection.UP,
                GestureDirection.DOWN,
                    -> preview.onPreviewVowelElement(VowelElement.I)
                GestureDirection.LEFT,
                GestureDirection.RIGHT,
                    -> preview.onPreviewVowelElement(VowelElement.EU)
                GestureDirection.UP_LEFT,
                GestureDirection.UP_RIGHT,
                GestureDirection.DOWN_LEFT,
                GestureDirection.DOWN_RIGHT,
                    -> preview.onPreviewDirectVowel('ㅢ')
            }
            singleOrNull(text)
        }
        KeyAction.HangulCheonjiinCompound -> {
            val text = when (direction) {
                GestureDirection.UP,
                GestureDirection.DOWN,
                    -> preview.onPreviewVowelElement(VowelElement.I)
                GestureDirection.LEFT,
                GestureDirection.RIGHT,
                    -> preview.onPreviewVowelElement(VowelElement.EU)
                else -> ""
            }
            singleOrNull(text)
        }
        KeyAction.PunctuationFlick ->
            KeyAction.PunctuationFlick.symbolFor(direction)?.let(PopupContent::Single)
        is KeyAction.NineWayFlick ->
            PopupContent.Single(action.symbolFor(direction))
        is KeyAction.CaseTogglePunctuation ->
            if (direction == GestureDirection.UP) PopupContent.Single("A/a") else null
        is KeyAction.SymbolTriplet ->
            action.symbolFor(direction)?.let(PopupContent::Single)
        is KeyAction.QwertyHangulConsonant -> when (direction) {
            GestureDirection.UP -> singleOrNull(preview.onPreviewDubeolsikConsonant(action.shifted))
            GestureDirection.DOWN -> PopupContent.Single(action.subSymbol)
            else -> null
        }
        is KeyAction.QwertyHangulVowel -> when (direction) {
            GestureDirection.UP -> singleOrNull(preview.onPreviewDubeolsikVowel(action.shifted))
            GestureDirection.DOWN -> PopupContent.Single(action.subSymbol)
            else -> null
        }
        is KeyAction.QwertyEnglishKey -> when (direction) {
            GestureDirection.UP -> PopupContent.Single(action.upFlick.toString())
            GestureDirection.DOWN -> PopupContent.Single(action.subSymbol)
            else -> null
        }
        else -> null
    }

    private fun singleOrNull(text: String): PopupContent.Single? =
        if (text.isEmpty()) null else PopupContent.Single(text)
}