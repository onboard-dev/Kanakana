package me.zssu.ime.keyboard

/** Colour of the letters in the flick guide: the theme's own colours, or always white / black. */
enum class GuideTextColor {
    THEME, WHITE, BLACK;

    companion object {
        fun of(name: String?): GuideTextColor = entries.firstOrNull { it.name == name } ?: THEME
    }
}
