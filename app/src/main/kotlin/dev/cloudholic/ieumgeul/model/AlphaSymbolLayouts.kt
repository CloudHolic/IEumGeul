package dev.cloudholic.ieumgeul.model

/** Portrait non-QWERTY English (`ABC`), numeric (`123`), and symbol (`기호1`, `기호2`) layouts. */
object AlphaSymbolLayouts {

    val abcLower5x3: KeyboardLayout = buildAbc5x3(uppercase = false)

    val abcUpper5x3: KeyboardLayout = buildAbc5x3(uppercase = true)

    val number5x3: KeyboardLayout = KeyboardLayout(
        mainRows = listOf(
            listOf(literal("-"), literal("1"), literal("2"), literal("3"), literal("*")),
            listOf(literal("."), literal("4"), literal("5"), literal("6"), literal("#")),
            listOf(literal("/"), literal("7"), literal("8"), literal("9"), literal("0")),
        ),
        utilityRow = defaultUtilityRow,
    )

    val symbol1_5x3: KeyboardLayout = KeyboardLayout(
        mainRows = listOf(
            listOf(
                triplet(".", ",", "~"),
                triplet("!", "&", "?"),
                triplet("^", "\\", "*"),
                triplet("_", ":", ";"),
                triplet("♡", "○", "♥"),
            ),
            listOf(
                triplet("\"", "/", "'"),
                triplet("(", "@", ")"),
                triplet("\uFFE6", "%", "$"),
                triplet("★", "☎", "☆"),
                triplet("♪", "♬", "♩"),
            ),
            listOf(
                triplet("+", "-", "×"),
                triplet("<", "§", ">"),
                triplet("《", "=", "》"),
                triplet("{", "∵", "}"),
                triplet("[", "※", "]"),
            ),
        ),
        utilityRow = defaultUtilityRow,
    )

    val symbol2_5x3: KeyboardLayout = KeyboardLayout(
        mainRows = listOf(
            listOf(
                triplet("↖", "↑", "↗"),
                triplet("←", "㉤", "→"),
                triplet("↙", "↓", "↘"),
                triplet("「", "∴", "」"),
                triplet("\u33C7", "\u321C", "\u2116"),
            ),
            listOf(
                triplet("♠", "◇", "♤"),
                triplet("♣", "◆", "♧"),
                triplet("『", "●", "』"),
                triplet("◀", "■", "▶"),
                triplet("⊙", "◈", "▣"),
            ),
            listOf(
                triplet("☜", "♨", "☞"),
                triplet("♀", "`", "♂"),
                triplet("◐", "◎", "◑"),
                triplet("\u33C2", "\u2121", "\u33D8"),
                triplet("“", "„", "”", down = "〃", subLabel = "〃", longPressText = "〃"),
            ),
        ),
        utilityRow = defaultUtilityRow,
    )

    private fun buildAbc5x3(uppercase: Boolean): KeyboardLayout = KeyboardLayout(
        mainRows = listOf(
            listOf(
                casePunctuation(","),
                abcBundle("abc", "ABC", "①", "1", "Ⅰ", uppercase),
                abcBundle("def", "DEF", "②", "2", "Ⅱ", uppercase),
                abcBundle("ghi", "GHI", "③", "3", "Ⅲ", uppercase),
                casePunctuation("."),
            ),
            listOf(
                casePunctuation("?"),
                abcBundle("jkl", "JKL", "④", "4", "Ⅳ", uppercase),
                abcBundle("mno", "MNO", "⑤", "5", "Ⅴ", uppercase),
                abcBundle("pqr", "PQR", "⑥", "6", "Ⅵ", uppercase),
                casePunctuation(":"),
            ),
            listOf(
                casePunctuation("!"),
                abcBundle("stu", "STU", "⑦", "7", "Ⅶ", uppercase),
                abcBundle("vwx", "VWX", "⑧", "8", "Ⅷ", uppercase),
                abcBundle("yz@", "YZ@", "⑨", "9", "Ⅸ", uppercase),
                slashCurrencyKey(),
            ),
        ),
        utilityRow = defaultUtilityRow,
    )

    private fun abcBundle(
        lower: String,
        upper: String,
        circled: String,
        digit: String,
        roman: String,
        uppercase: Boolean,
    ): KeySpec {
        val primary = if (uppercase) upper else lower
        val opposite = if (uppercase) lower else upper
        return KeySpec(
            label = primary,
            action = KeyAction.NineWayFlick(
                listOf(
                    opposite[0].toString(),
                    opposite[1].toString(),
                    opposite[2].toString(),
                    primary[0].toString(),
                    primary[1].toString(),
                    primary[2].toString(),
                    circled,
                    digit,
                    roman,
                ),
            ),
            longPressAction = KeyAction.CommitText(opposite[1].toString()),
        )
    }

    private fun slashCurrencyKey(): KeySpec = KeySpec(
        label = "/",
        action = KeyAction.NineWayFlick(
            listOf(
                "$",
                "\uFFE6",
                "\uFFE5",
                "\uFFE1",
                "/",
                "\u20AC",
                "\u2469",
                "0",
                "\u2179",
            ),
        ),
    )

    private fun casePunctuation(symbol: String): KeySpec =
        KeySpec(label = symbol, action = KeyAction.CaseTogglePunctuation(symbol))

    private fun literal(text: String): KeySpec =
        KeySpec(label = text, action = KeyAction.CommitText(text))

    private fun triplet(
        left: String,
        center: String,
        right: String,
        down: String? = null,
        subLabel: String? = null,
        longPressText: String? = null,
    ): KeySpec = KeySpec(
        label = "$left $center $right",
        subLabel = subLabel,
        action = KeyAction.SymbolTriplet(left = left, center = center, right = right, down = down),
        longPressAction = longPressText?.let(KeyAction::CommitText),
    )
}