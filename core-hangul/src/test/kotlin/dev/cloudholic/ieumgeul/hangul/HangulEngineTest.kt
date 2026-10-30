package dev.cloudholic.ieumgeul.hangul

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertIs

/**
 * Full-coverage verification of HangulEngine against the black-box probe of
 * milgeegle v1.9.0 (specs/milgeegle-reference.md 3.1-3.10).
 */
class HangulEngineTest {

    private class Harness(settings: HangulEngineSettings = HangulEngineSettings()) {
        val engine = HangulEngine(settings)
        var now = 0L

        /** Tap outside the double-tap window. */
        fun tap(jamo: Char): CompositionResult {
            now += 600
            return engine.tapConsonant(jamo, now)
        }

        /** Tap inside the double-tap window. */
        fun fastTap(jamo: Char): CompositionResult {
            now += 100
            return engine.tapConsonant(jamo, now)
        }

        fun flick(
            jamo: Char,
            direction: GestureDirection,
            release: FlickRelease = FlickRelease.Neutral,
        ): CompositionResult = engine.flickConsonant(jamo, direction, release)

        fun el(element: VowelElement): CompositionResult = engine.tapVowelElement(element)

        /** [ㅣㅡ] key tap; [fast] keeps the cycle window. */
        fun ieu(fast: Boolean = true): CompositionResult {
            now += if (fast) 100 else 600
            return engine.tapIeuKey(now)
        }

        fun vowel(jamo: Char): CompositionResult = engine.tapVowel(jamo)
    }

    private fun assertResult(result: CompositionResult, commit: String, composing: String) {
        assertEquals(commit, result.commitText, "commitText")
        assertEquals(composing, result.composingText, "composingText")
    }

    private fun backspace(h: Harness): String {
        val r = h.engine.backspace()
        return assertIs<BackspaceResult.Composing>(r).composingText
    }

    // ----- 3.1/3.2 basic taps and 4-direction flicks -----

    @Test
    fun singleConsonantTapComposesLead() {
        val h = Harness()
        assertResult(h.tap('ㄱ'), "", "ㄱ")
    }

    @Test
    fun consecutiveDifferentConsonantsCommitSeparately() {
        val h = Harness()
        h.tap('ㄱ')
        assertResult(h.tap('ㄴ'), "ㄱ", "ㄴ")
    }

    @Test
    fun fourDirectionFlicks() {
        val h = Harness()
        assertResult(h.flick('ㄱ', GestureDirection.RIGHT), "", "가")
        assertResult(h.flick('ㄱ', GestureDirection.LEFT), "", "걸")
        assertResult(h.flick('ㄱ', GestureDirection.UP), "", "고")
        assertResult(h.flick('ㄱ', GestureDirection.DOWN), "", "구")
    }

    @Test
    fun leadTapThenSameKeyFlickCombines() {
        val h = Harness()
        h.tap('ㄱ')
        assertResult(h.flick('ㄱ', GestureDirection.RIGHT), "", "가")
    }

    @Test
    fun diagonalFlickDisabledCancelsStroke() {
        val h = Harness()
        h.tap('ㄱ')
        assertResult(h.flick('ㄱ', GestureDirection.DOWN_RIGHT), "", "ㄱ")
        assertResult(h.flick('ㄱ', GestureDirection.UP_LEFT), "", "ㄱ")
    }

    @Test
    fun diagonalFlickEnabledProducesEuAndI() {
        val h = Harness(HangulEngineSettings(diagonalFlickEnabled = true))
        assertResult(h.flick('ㄷ', GestureDirection.DOWN_RIGHT), "", "디")
        assertResult(h.flick('ㄷ', GestureDirection.UP_LEFT), "", "드")
    }

    // ----- 3.3 compound flick transitions (14 entries) -----

    @Test
    fun compoundFlickTransitions() {
        val cases = listOf(
            listOf(GestureDirection.RIGHT, GestureDirection.RIGHT) to "갸",
            listOf(GestureDirection.RIGHT, GestureDirection.DOWN) to "개",
            listOf(GestureDirection.RIGHT, GestureDirection.RIGHT, GestureDirection.DOWN) to "걔",
            listOf(GestureDirection.LEFT) to "걸",
            listOf(GestureDirection.LEFT, GestureDirection.LEFT) to "겨",
            listOf(GestureDirection.LEFT, GestureDirection.DOWN) to "게",
            listOf(GestureDirection.LEFT, GestureDirection.LEFT, GestureDirection.DOWN) to "계",
            listOf(GestureDirection.UP) to "고",
            listOf(GestureDirection.UP, GestureDirection.UP) to "교",
            listOf(GestureDirection.UP, GestureDirection.RIGHT) to "과",
            listOf(GestureDirection.UP, GestureDirection.DOWN) to "괴",
            listOf(GestureDirection.UP, GestureDirection.RIGHT, GestureDirection.DOWN) to "괘",
            listOf(GestureDirection.DOWN) to "구",
            listOf(GestureDirection.DOWN, GestureDirection.DOWN) to "규",
            listOf(GestureDirection.DOWN, GestureDirection.LEFT) to "궈",
            listOf(GestureDirection.DOWN, GestureDirection.UP) to "귀",
            listOf(GestureDirection.DOWN, GestureDirection.LEFT, GestureDirection.DOWN) to "궤",
        )
        for ((directions, expected) in cases) {
            val h = Harness()
            for (direction in directions) {
                h.flick('ㄱ', direction)
            }
            assertEquals(expected, h.engine.composingText, "flicks $directions")
        }
    }

    @Test
    fun impossibleFlickCommitsAndStartsNewSyllable() {
        val h = Harness()
        h.tap('ㄱ')
        h.el(VowelElement.EU) // 그
        assertResult(h.flick('ㄱ', GestureDirection.DOWN), "그", "구")

        val h2 = Harness()
        h2.tap('ㄱ')
        h2.flick('ㄱ', GestureDirection.RIGHT) // 가
        assertResult(h2.flick('ㄱ', GestureDirection.UP), "가", "고")

        val h3 = Harness()
        h3.tap('ㄱ')
        h3.flick('ㄱ', GestureDirection.RIGHT)
        assertResult(h3.flick('ㅇ', GestureDirection.RIGHT), "가", "아")
    }

    // ----- 3.4 element transition table (21 vowels x 3 elements) -----

    private data class ElementRow(
        val label: String,
        val build: Harness.() -> Unit,
        val byI: Pair<String, String>,
        val byDot: Pair<String, String>,
        val byEu: Pair<String, String>,
    )

    private fun leadThen(vararg dirs: GestureDirection): Harness.() -> Unit = {
        tap('ㄱ')
        dirs.forEach { flick('ㄱ', it) }
    }

    private val elementRows = listOf(
        ElementRow("ㅣ", leadThen(), "기" to "ㅣ", "" to "가", "" to "긔"),
        ElementRow("ㅏ", leadThen(GestureDirection.RIGHT), "" to "개", "" to "갸", "" to "걔"),
        ElementRow("ㅑ", leadThen(GestureDirection.RIGHT, GestureDirection.RIGHT), "" to "걔", "" to "가", "갸" to "ㅡ"),
        ElementRow("ㅐ", leadThen(GestureDirection.RIGHT, GestureDirection.DOWN), "개" to "ㅣ", "개" to "·", "개" to "ㅡ"),
        ElementRow("ㅒ", leadThen(GestureDirection.RIGHT, GestureDirection.RIGHT, GestureDirection.DOWN), "걔" to "ㅣ", "걔" to "·", "걔" to "ㅡ"),
        ElementRow("ㅓ", leadThen(GestureDirection.LEFT), "" to "게", "" to "겨", "" to "계"),
        ElementRow("ㅔ", leadThen(GestureDirection.LEFT, GestureDirection.DOWN), "게" to "ㅣ", "게" to "·", "게" to "ㅡ"),
        ElementRow("ㅕ", leadThen(GestureDirection.LEFT, GestureDirection.LEFT), "" to "계", "" to "거", "겨" to "ㅡ"),
        ElementRow("ㅖ", leadThen(GestureDirection.LEFT, GestureDirection.LEFT, GestureDirection.DOWN), "계" to "ㅣ", "계" to "·", "계" to "ㅡ"),
        ElementRow("ㅗ", leadThen(GestureDirection.UP), "" to "괴", "" to "교", "" to "과"),
        ElementRow("ㅘ", leadThen(GestureDirection.UP, GestureDirection.RIGHT), "" to "괘", "과" to "·", "과" to "ㅡ"),
        ElementRow("ㅙ", leadThen(GestureDirection.UP, GestureDirection.RIGHT, GestureDirection.DOWN), "괘" to "ㅣ", "괘" to "·", "괘" to "ㅡ"),
        ElementRow("ㅚ", leadThen(GestureDirection.UP, GestureDirection.DOWN), "괴" to "ㅣ", "" to "과", "괴" to "ㅡ"),
        ElementRow("ㅛ", leadThen(GestureDirection.UP, GestureDirection.UP), "교" to "ㅣ", "" to "고", "교" to "ㅡ"),
        ElementRow("ㅜ", leadThen(GestureDirection.DOWN), "" to "귀", "" to "규", "" to "궈"),
        ElementRow("ㅝ", leadThen(GestureDirection.DOWN, GestureDirection.LEFT), "" to "궤", "궈" to "·", "궈" to "ㅡ"),
        ElementRow("ㅞ", leadThen(GestureDirection.DOWN, GestureDirection.LEFT, GestureDirection.DOWN), "궤" to "ㅣ", "궤" to "·", "궤" to "ㅡ"),
        ElementRow("ㅟ", leadThen(GestureDirection.DOWN, GestureDirection.UP), "귀" to "ㅣ", "귀" to "·", "귀" to "ㅡ"),
        ElementRow("ㅠ", leadThen(GestureDirection.DOWN, GestureDirection.DOWN), "" to "궈", "" to "구", "규" to "ㅡ"),
        ElementRow(
            "ㅡ",
            { tap('ㄱ'); el(VowelElement.EU) },
            "" to "긔",
            "" to "구",
            "그" to "ㅡ",
        ),
        ElementRow(
            "ㅢ",
            { tap('ㄱ'); el(VowelElement.EU); el(VowelElement.I) },
            "긔" to "ㅣ",
            "긔" to "·",
            "긔" to "ㅡ",
        ),
    )

    @Test
    fun elementTransitionMatrix() {
        for (row in elementRows) {
            for ((element, expected) in listOf(
                VowelElement.I to row.byI,
                VowelElement.DOT to row.byDot,
                VowelElement.EU to row.byEu,
            )) {
                val h = Harness()
                with(h) { row.build() }
                assertResult(h.el(element), expected.first, expected.second)
            }
        }
    }

    @Test
    fun dotAccumulationWrapsModuloTwo() {
        val h = Harness()
        h.el(VowelElement.DOT)
        h.el(VowelElement.DOT)
        h.el(VowelElement.DOT)
        assertEquals("·", h.engine.composingText)
        h.el(VowelElement.DOT)
        assertEquals("··", h.engine.composingText)
        h.el(VowelElement.I)
        assertEquals("ㅕ", h.engine.composingText)

        val h2 = Harness()
        h2.el(VowelElement.DOT)
        h2.el(VowelElement.DOT)
        h2.el(VowelElement.DOT)
        assertResult(h2.el(VowelElement.I), "", "ㅓ")
    }

    @Test
    fun hybridElementAfterFlickVowel() {
        val h = Harness()
        h.tap('ㄱ')
        h.flick('ㄱ', GestureDirection.UP)
        assertResult(h.el(VowelElement.DOT), "", "교")
        val h2 = Harness()
        h2.tap('ㄱ')
        h2.flick('ㄱ', GestureDirection.RIGHT)
        assertResult(h2.el(VowelElement.I), "", "개")
    }

    // ----- 3.5 [ㅣㅡ] key -----

    @Test
    fun ieuKeyCyclesThreeValues() {
        val h = Harness()
        assertResult(h.ieu(), "", "ㅣ")
        assertResult(h.ieu(), "", "ㅡ")
        assertResult(h.ieu(), "", "ㅢ")
        assertResult(h.ieu(), "", "ㅣ")
        assertResult(h.ieu(), "", "ㅡ")
        assertResult(h.ieu(), "", "ㅢ")
    }

    @Test
    fun ieuKeySlowRetapsRestart() {
        val h = Harness()
        assertResult(h.ieu(fast = false), "", "ㅣ")
        assertResult(h.ieu(fast = false), "ㅣ", "ㅣ")
    }

    @Test
    fun ieuKeyCycleWithLead() {
        val h = Harness()
        h.tap('ㄱ')
        assertResult(h.ieu(), "", "기")
        assertResult(h.ieu(), "", "그")
        assertResult(h.ieu(), "", "긔")
        assertResult(h.ieu(), "", "기")
    }

    @Test
    fun ieuKeyOnExistingVowelActsAsElementI() {
        val h = Harness()
        h.tap('ㄱ')
        h.flick('ㄱ', GestureDirection.UP) // 고
        assertResult(h.ieu(), "", "괴")
        assertResult(h.ieu(), "괴", "ㅣ")
    }

    @Test
    fun directVowelInputForDiagonalFix() {
        val h = Harness()
        assertResult(h.vowel('ㅢ'), "", "ㅢ")
        val h2 = Harness()
        h2.tap('ㄱ')
        assertResult(h2.vowel('ㅢ'), "ㄱ", "ㅢ")
    }

    // ----- 3.6 이어밀기 (drag release) -----

    @Test
    fun releaseOnConsonantKeyAttachesJongseong() {
        val h = Harness()
        assertResult(
            h.flick('ㄱ', GestureDirection.RIGHT, FlickRelease.OnConsonant('ㅇ')),
            "",
            "강",
        )
        val h2 = Harness()
        assertResult(
            h2.flick('ㄱ', GestureDirection.RIGHT, FlickRelease.OnConsonant('ㅁ')),
            "",
            "감",
        )
        val h3 = Harness()
        assertResult(
            h3.flick('ㄱ', GestureDirection.DOWN, FlickRelease.OnConsonant('ㅇ')),
            "",
            "궁",
        )
    }

    @Test
    fun releaseOnStartKeyAfterExcursionAttachesItsJongseong() {
        val h = Harness()
        assertResult(
            h.flick('ㄱ', GestureDirection.RIGHT, FlickRelease.OnConsonant('ㄱ')),
            "",
            "각",
        )
    }

    @Test
    fun neutralReleaseKeepsCv() {
        val h = Harness()
        assertResult(h.flick('ㄱ', GestureDirection.RIGHT), "", "가")
    }

    @Test
    fun releaseOnVowelKeyCombinesElement() {
        val h = Harness()
        assertResult(
            h.flick('ㄱ', GestureDirection.RIGHT, FlickRelease.OnVowel(VowelElement.I)),
            "",
            "개",
        )
    }

    @Test
    fun compoundThenJongseongRelease() {
        val h = Harness()
        h.tap('ㄱ')
        h.flick('ㄱ', GestureDirection.RIGHT) // 가
        assertResult(
            h.flick('ㄱ', GestureDirection.RIGHT, FlickRelease.OnConsonant('ㅇ')),
            "",
            "걍",
        )
    }

    @Test
    fun jongseongFlickDisabledKeepsCv() {
        val h = Harness(HangulEngineSettings(jongseongFlickEnabled = false))
        assertResult(
            h.flick('ㄱ', GestureDirection.RIGHT, FlickRelease.OnConsonant('ㅇ')),
            "",
            "가",
        )
    }

    // ----- 3.1.2/3.7 jongseong, tense consonants -----

    @Test
    fun sequentialJongseongAndClusters() {
        val h = Harness()
        h.tap('ㄱ')
        h.flick('ㄱ', GestureDirection.RIGHT)
        assertResult(h.tap('ㄷ'), "", "각")

        val h2 = Harness()
        h2.tap('ㄱ')
        h2.flick('ㄱ', GestureDirection.RIGHT)
        h2.tap('ㅂ')
        assertResult(h2.tap('ㅅ'), "", "값")

        val h3 = Harness()
        h3.tap('ㄷ')
        h3.flick('ㄷ', GestureDirection.RIGHT)
        h3.tap('ㄹ')
        assertResult(h3.tap('ㄱ'), "", "닭")

        val h4 = Harness()
        h4.tap('ㅇ')
        h4.flick('ㅇ', GestureDirection.RIGHT)
        h4.tap('ㄴ')
        assertResult(h4.tap('ㅈ'), "", "앉")
    }

    @Test
    fun invalidClusterCandidateCommitsAndStartsNewLead() {
        val h = Harness()
        h.tap('ㄱ')
        h.flick('ㄱ', GestureDirection.RIGHT)
        h.tap('ㄷ') // 갇
        assertResult(h.tap('ㄱ'), "각", "ㄱ")
    }

    @Test
    fun fastDoubleTapTensesLead() {
        val h = Harness()
        h.tap('ㄱ')
        assertResult(h.fastTap('ㄱ'), "", "ㄲ")
        assertResult(h.fastTap('ㄱ'), "", "ㄲ")

        val h2 = Harness()
        h2.tap('ㄴ')
        assertResult(h2.fastTap('ㄴ'), "ㄴ", "ㄴ")
    }

    @Test
    fun slowDoubleTapRepeatsSeparately() {
        val h = Harness()
        h.tap('ㄱ')
        assertResult(h.tap('ㄱ'), "ㄱ", "ㄱ")
    }

    @Test
    fun tenseLeadFlickCombinesVowel() {
        val h = Harness()
        h.tap('ㄱ')
        h.fastTap('ㄱ')
        assertResult(h.flick('ㄱ', GestureDirection.RIGHT), "", "까")
    }

    @Test
    fun tenseJongseongByFastDoubleTap() {
        val h = Harness()
        h.tap('ㄱ')
        h.flick('ㄱ', GestureDirection.RIGHT)
        h.fastTap('ㄱ')
        assertResult(h.fastTap('ㄱ'), "", "갂")

        val h2 = Harness()
        h2.tap('ㄱ')
        h2.flick('ㄱ', GestureDirection.RIGHT)
        h2.fastTap('ㅅ')
        assertResult(h2.fastTap('ㅅ'), "", "갔")
    }

    @Test
    fun splitOfJongImpossibleTenseOnFastRetap() {
        val h = Harness()
        h.tap('ㄱ')
        h.flick('ㄱ', GestureDirection.RIGHT)
        h.fastTap('ㄷ') // 갇
        assertResult(h.fastTap('ㄷ'), "가", "ㄸ")
        assertResult(h.flick('ㄷ', GestureDirection.RIGHT), "", "따")
    }

    @Test
    fun slowRetapOnJongCommitsAndStartsLead() {
        val h = Harness()
        h.tap('ㄱ')
        h.flick('ㄱ', GestureDirection.RIGHT)
        h.tap('ㄷ') // 갇
        assertResult(h.tap('ㄷ'), "갇", "ㄷ")
    }

    // ----- 3.7.3 liaison -----

    @Test
    fun liaisonSingleJongMovesWhole() {
        val h = Harness()
        h.tap('ㄱ')
        h.flick('ㄱ', GestureDirection.RIGHT)
        h.tap('ㄷ') // 갇
        assertResult(h.el(VowelElement.I), "가", "디")
    }

    @Test
    fun liaisonTenseJongMovesWhole() {
        val h = Harness()
        h.tap('ㄱ')
        h.flick('ㄱ', GestureDirection.RIGHT)
        h.fastTap('ㅅ')
        h.fastTap('ㅅ') // 갔
        assertResult(h.el(VowelElement.I), "가", "씨")

        val h2 = Harness()
        h2.tap('ㄱ')
        h2.flick('ㄱ', GestureDirection.RIGHT)
        h2.fastTap('ㄱ')
        h2.fastTap('ㄱ') // 갂
        assertResult(h2.el(VowelElement.I), "가", "끼")
    }

    @Test
    fun liaisonClusterMovesSecondHalf() {
        val h = Harness()
        h.tap('ㅇ')
        h.flick('ㅇ', GestureDirection.RIGHT)
        h.tap('ㄴ')
        h.tap('ㅈ') // 앉
        assertResult(h.el(VowelElement.I), "안", "지")
    }

    @Test
    fun liaisonWithDirectVowel() {
        val h = Harness()
        h.tap('ㄱ')
        h.flick('ㄱ', GestureDirection.RIGHT)
        h.tap('ㄷ')
        assertResult(h.vowel('ㅏ'), "가", "다")
    }

    // ----- 3.8 next-syllable confirm -----

    @Test
    fun nextSyllableDragReleaseCommitsBoth() {
        val h = Harness()
        h.tap('ㄱ')
        h.flick('ㄱ', GestureDirection.RIGHT) // 가
        assertResult(
            h.flick('ㄱ', GestureDirection.RIGHT, FlickRelease.OnNextSyllableKey),
            "가가",
            "",
        )

        val h2 = Harness()
        h2.tap('ㄱ')
        h2.flick('ㄱ', GestureDirection.UP) // 고
        assertResult(
            h2.flick('ㄱ', GestureDirection.RIGHT, FlickRelease.OnNextSyllableKey),
            "고가",
            "",
        )

        val h3 = Harness()
        h3.tap('ㄱ')
        h3.flick('ㄱ', GestureDirection.RIGHT)
        assertResult(
            h3.flick('ㄱ', GestureDirection.DOWN, FlickRelease.OnNextSyllableKey),
            "가구",
            "",
        )
    }

    @Test
    fun finishComposingCommitsSyllable() {
        val h = Harness()
        h.tap('ㄱ')
        h.flick('ㄱ', GestureDirection.RIGHT)
        assertResult(h.engine.finishComposing(), "가", "")

        val h2 = Harness()
        assertResult(h2.engine.finishComposing(), "", "")
    }

    // ----- 3.9 backspace reduction -----

    @Test
    fun backspaceClusterChain() {
        val h = Harness()
        h.tap('ㅇ')
        h.flick('ㅇ', GestureDirection.RIGHT)
        h.tap('ㄴ')
        h.tap('ㅈ') // 앉
        assertEquals("안", backspace(h))
        assertEquals("아", backspace(h))
        assertEquals("ㅇ", backspace(h))
        assertEquals("", backspace(h))
        assertIs<BackspaceResult.NotHandled>(h.engine.backspace())
    }

    @Test
    fun backspaceTenseJongRemovedAtOnce() {
        val h = Harness()
        h.tap('ㄱ')
        h.flick('ㄱ', GestureDirection.RIGHT)
        h.fastTap('ㄱ')
        h.fastTap('ㄱ') // 갂
        assertEquals("가", backspace(h))
        assertEquals("ㄱ", backspace(h))
        assertEquals("", backspace(h))
    }

    @Test
    fun backspaceCompoundVowelReduction() {
        val reductions = listOf(
            listOf(GestureDirection.UP, GestureDirection.RIGHT) to listOf("고"), // 과
            listOf(GestureDirection.UP, GestureDirection.RIGHT, GestureDirection.DOWN) to listOf("고"), // 괘 → ㅗ
            listOf(GestureDirection.UP, GestureDirection.DOWN) to listOf("고"), // 괴
            listOf(GestureDirection.DOWN, GestureDirection.LEFT) to listOf("구"), // 궈
            listOf(GestureDirection.DOWN, GestureDirection.LEFT, GestureDirection.DOWN) to listOf("구"), // 궤
            listOf(GestureDirection.DOWN, GestureDirection.UP) to listOf("구"), // 귀
        )
        for ((directions, chain) in reductions) {
            val h = Harness()
            h.tap('ㄱ')
            directions.forEach { h.flick('ㄱ', it) }
            for (expected in chain) {
                assertEquals(expected, backspace(h), "flicks $directions")
            }
            assertEquals("ㄱ", backspace(h))
        }
    }

    @Test
    fun backspaceRemovesMonophthongInOneStep() {
        val h = Harness()
        h.tap('ㄱ')
        h.flick('ㄱ', GestureDirection.RIGHT)
        h.flick('ㄱ', GestureDirection.DOWN) // 개
        assertEquals("ㄱ", backspace(h))

        val h2 = Harness()
        h2.tap('ㄱ')
        h2.flick('ㄱ', GestureDirection.RIGHT)
        h2.flick('ㄱ', GestureDirection.RIGHT) // 갸
        assertEquals("ㄱ", backspace(h2))
    }

    @Test
    fun backspaceDotStates() {
        val h = Harness()
        h.tap('ㄱ')
        h.el(VowelElement.DOT)
        h.el(VowelElement.DOT) // ㄱ··
        assertEquals("ㄱ·", backspace(h))
        assertEquals("ㄱ", backspace(h))
        assertEquals("", backspace(h))
    }

    @Test
    fun backspaceStandaloneVowel() {
        val h = Harness()
        h.el(VowelElement.DOT)
        h.el(VowelElement.I) // ㅓ
        assertEquals("", backspace(h))
        assertIs<BackspaceResult.NotHandled>(h.engine.backspace())
    }

    // ----- 3.10 vowel-only panel / direct input -----

    @Test
    fun directVowelOnCvCommitsAndStartsStandalone() {
        val h = Harness()
        h.tap('ㄱ')
        h.flick('ㄱ', GestureDirection.RIGHT) // 가
        assertResult(h.vowel('ㅏ'), "가", "ㅏ")
    }

    @Test
    fun standaloneVowelThenConsonantTapCommits() {
        val h = Harness()
        h.el(VowelElement.DOT) // ·
        assertResult(h.tap('ㄱ'), "·", "ㄱ")

        val h2 = Harness()
        h2.el(VowelElement.DOT)
        h2.el(VowelElement.DOT)
        h2.el(VowelElement.I) // ㅕ
        assertResult(h2.tap('ㄱ'), "ㅕ", "ㄱ")
    }

    // ----- input validation -----

    @Test
    fun rejectsInvalidJamo() {
        val h = Harness()
        assertFailsWith<IllegalArgumentException> { h.engine.tapConsonant('ㅄ', 0) }
        assertFailsWith<IllegalArgumentException> { h.engine.flickConsonant('ㄻ', GestureDirection.RIGHT) }
        assertFailsWith<IllegalArgumentException> { h.engine.tapVowel('ㄱ') }
    }
}
