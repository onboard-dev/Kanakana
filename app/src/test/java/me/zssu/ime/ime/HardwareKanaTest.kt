package me.zssu.ime.ime

import android.view.KeyEvent
import me.zssu.ime.ime.HardwareKana.Command
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class HardwareKanaTest {
    private fun kana(scan: Int, shift: Boolean = false) = HardwareKana.lookup(scan, shift)?.text

    @Test fun numberRow() {
        val plain = listOf(2, 3, 4, 5, 6, 7, 8, 9, 10, 11, 12, 13, 124).map { kana(it) }
        assertEquals(listOf("ぬ", "ふ", "あ", "う", "え", "お", "や", "ゆ", "よ", "わ", "ほ", "へ", "ー"), plain)
    }

    @Test fun letterRows() {
        val top = listOf(16, 17, 18, 19, 20, 21, 22, 23, 24, 25, 26, 27).map { kana(it) }
        assertEquals(listOf("た", "て", "い", "す", "か", "ん", "な", "に", "ら", "せ", "゛", "゜"), top)
        val home = listOf(30, 31, 32, 33, 34, 35, 36, 37, 38, 39, 40, 43).map { kana(it) }
        assertEquals(listOf("ち", "と", "し", "は", "き", "く", "ま", "の", "り", "れ", "け", "む"), home)
        val bottom = listOf(44, 45, 46, 47, 48, 49, 50, 51, 52, 53, 89).map { kana(it) }
        assertEquals(listOf("つ", "さ", "そ", "ひ", "こ", "み", "も", "ね", "る", "め", "ろ"), bottom)
    }

    @Test fun shiftedForms() {
        assertEquals("ぁ", kana(4, true)); assertEquals("ぅ", kana(5, true)); assertEquals("ぇ", kana(6, true))
        assertEquals("ぉ", kana(7, true)); assertEquals("ぃ", kana(18, true))
        assertEquals("ゃ", kana(8, true)); assertEquals("ゅ", kana(9, true)); assertEquals("ょ", kana(10, true))
        assertEquals("を", kana(11, true)); assertEquals("っ", kana(44, true))
        assertEquals("「", kana(27, true)); assertEquals("」", kana(43, true))
        assertEquals("、", kana(51, true)); assertEquals("。", kana(52, true)); assertEquals("・", kana(53, true))
    }

    @Test fun everyJisKanaKeyIsDistinctAndNothingElseIsMapped() {
        // 48 physical keys carry kana (13 + 12 + 12 + 11); the numpad, Enter, Space etc. must stay unmapped.
        val mapped = (0..255).filter { HardwareKana.lookup(it, false) != null }
        assertEquals(48, mapped.size)
        assertNull(HardwareKana.lookup(57, false)) // space
        assertNull(HardwareKana.lookup(28, false)) // enter
        assertNull(HardwareKana.lookup(79, false)) // numpad 1
    }

    @Test fun asciiLegendIsTheUsKey() {
        assertEquals('t', HardwareKana.lookup(20, false)?.ascii)
        assertEquals('@', HardwareKana.lookup(26, false)?.ascii)
        assertEquals('1', HardwareKana.lookup(2, true)?.ascii)
    }

    private fun classify(code: Int, scan: Int = 0, on: Boolean = true, composing: Boolean = false) =
        HardwareKana.classify(code, scan, shift = false, kanaOn = on, composing = composing)

    @Test fun modeKeysWorkInBothModes() {
        assertEquals(Command.ToggleKana, classify(KeyEvent.KEYCODE_ZENKAKU_HANKAKU, on = false))
        assertEquals(Command.ToggleKana, classify(KeyEvent.KEYCODE_ZENKAKU_HANKAKU, on = true))
        assertEquals(Command.KanaOn, classify(KeyEvent.KEYCODE_KATAKANA_HIRAGANA, on = false))
        assertEquals(Command.KanaOff, classify(KeyEvent.KEYCODE_MUHENKAN))
        assertEquals(Command.KanaOff, classify(KeyEvent.KEYCODE_EISU))
    }

    @Test fun hankakuZenkakuArrivesAsGraveKeyOnBluetoothBoards() {
        assertEquals(Command.ToggleKana, classify(KeyEvent.KEYCODE_GRAVE, scan = 41, on = true))
        assertEquals(Command.ToggleKana, classify(KeyEvent.KEYCODE_GRAVE, scan = 41, on = false))
        assertEquals(Command.ToggleKana, classify(KeyEvent.KEYCODE_UNKNOWN, scan = 85))
    }

    private fun direct(scan: Int, shift: Boolean = false, jis: Boolean = true) =
        HardwareKana.classify(KeyEvent.KEYCODE_UNKNOWN, scan, shift, kanaOn = false, composing = false, jisSymbols = jis)

    @Test fun jisSymbolsFillInTheKeysAUsMapGetsWrong() {
        // Found on a tablet that treats a JIS keyboard as US: the yen and ro keys typed nothing,
        // and Shift+2 gave @ and the colon key gave an apostrophe.
        assertEquals(Command.Symbol("¥"), direct(124))
        assertEquals(Command.Symbol("|"), direct(124, shift = true))
        assertEquals(Command.Symbol("\\"), direct(89))
        assertEquals(Command.Symbol("_"), direct(89, shift = true))
        assertEquals(Command.Symbol("\""), direct(3, shift = true))
        assertEquals(Command.Symbol(":"), direct(40))
        assertEquals(Command.Symbol("*"), direct(40, shift = true))
        assertEquals(Command.Symbol("@"), direct(26))
        assertEquals(Command.Symbol("="), direct(12, shift = true))
        assertEquals(Command.Symbol("+"), direct(39, shift = true))
    }

    @Test fun shiftZeroPrintsNothingOnJis() {
        assertEquals(Command.Symbol(""), direct(11, shift = true))
        assertEquals(Command.Pass, direct(11))
    }

    @Test fun keysThatAgreeWithUsStayWithTheEditor() {
        assertEquals(Command.Pass, direct(2)) // 1
        assertEquals(Command.Pass, direct(2, shift = true)) // !
        assertEquals(Command.Pass, direct(39)) // ;
        assertEquals(Command.Pass, direct(20)) // t
        assertEquals(Command.Pass, direct(53, shift = true)) // ?
    }

    @Test fun jisSymbolsCanBeTurnedOffForAUsKeyboard() {
        assertEquals(Command.Pass, direct(124, jis = false))
        assertEquals(Command.Pass, direct(3, shift = true, jis = false))
    }

    @Test fun kanaModeIgnoresJisSymbolsAndKeepsItsKana() {
        val kanaYen = HardwareKana.classify(KeyEvent.KEYCODE_UNKNOWN, 124, false, kanaOn = true, composing = false, jisSymbols = true)
        assertEquals(Command.Kana("ー", '\\'), kanaYen)
    }

    @Test fun directModePassesEverythingElse() {
        assertEquals(Command.Pass, classify(KeyEvent.KEYCODE_T, scan = 20, on = false))
        assertEquals(Command.Pass, classify(KeyEvent.KEYCODE_SPACE, on = false, composing = true))
        assertEquals(Command.Pass, classify(KeyEvent.KEYCODE_DEL, on = false, composing = true))
    }

    @Test fun editingKeysAreOursOnlyWhileComposing() {
        for (code in listOf(KeyEvent.KEYCODE_ENTER, KeyEvent.KEYCODE_DEL, KeyEvent.KEYCODE_DPAD_LEFT,
            KeyEvent.KEYCODE_DPAD_UP, KeyEvent.KEYCODE_ESCAPE, KeyEvent.KEYCODE_FORWARD_DEL)) {
            assertEquals(Command.Pass, classify(code, composing = false))
            assertEquals(false, classify(code, composing = true) == Command.Pass)
        }
        assertEquals(Command.Enter, classify(KeyEvent.KEYCODE_ENTER, composing = true))
        assertEquals(Command.Backspace, classify(KeyEvent.KEYCODE_DEL, composing = true))
    }

    @Test fun functionKeysConvertOnlyWhileComposing() {
        assertEquals(Command.Function(7), classify(KeyEvent.KEYCODE_F7, composing = true))
        assertEquals(Command.Function(6), classify(KeyEvent.KEYCODE_F6, composing = true))
        assertEquals(Command.Function(8), classify(KeyEvent.KEYCODE_F8, composing = true))
        // F9/F10 would convert the key legends (か -> "t"), so the editor gets them untouched.
        assertEquals(Command.Pass, classify(KeyEvent.KEYCODE_F9, composing = true))
        assertEquals(Command.Pass, classify(KeyEvent.KEYCODE_F10, composing = true))
        assertEquals(Command.Pass, classify(KeyEvent.KEYCODE_F7, composing = false))
        assertEquals(Command.Pass, classify(KeyEvent.KEYCODE_F5, composing = true))
    }

    @Test fun spaceAndKanaAreAlwaysOursInKanaMode() {
        assertEquals(Command.Space, classify(KeyEvent.KEYCODE_SPACE))
        assertEquals("か", (classify(KeyEvent.KEYCODE_T, scan = 20) as Command.Kana).text)
        assertEquals(Command.Pass, classify(KeyEvent.KEYCODE_HENKAN, composing = false))
        assertEquals(Command.Convert, classify(KeyEvent.KEYCODE_HENKAN, composing = true))
    }

    @Test fun heldMuhenkanNumberKeysTypeFullWidthDigits() {
        fun chord(scan: Int, shift: Boolean = false, held: Boolean = true, on: Boolean = true) =
            HardwareKana.classify(KeyEvent.KEYCODE_1, scan, shift = shift, kanaOn = on, composing = false, muhenkanHeld = held)
        assertEquals(Command.Kana("１", '1'), chord(2))   // ぬ -> １
        assertEquals(Command.Kana("２", '2'), chord(3))   // ふ -> ２
        assertEquals(Command.Kana("０", '0'), chord(11))  // わ -> ０
        assertEquals(Command.Kana("３", '3'), chord(4, shift = true)) // Shift does not matter
        // Without 無変換 held the key is the ordinary kana.
        assertEquals("ぬ", (chord(2, held = false) as Command.Kana).text)
        assertEquals("ぁ", (chord(4, shift = true, held = false) as Command.Kana).text) // Shift+あ -> ぁ
        // Only the number row takes part.
        assertEquals("た", (chord(16) as Command.Kana).text) // た unchanged
        // With kana input off the chord does nothing special.
        assertEquals(Command.Pass, chord(2, on = false))
    }
}
