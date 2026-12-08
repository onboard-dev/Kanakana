package me.zssu.ime.ime

import android.app.Presentation
import android.content.Context
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.hardware.display.DisplayManager
import android.os.Handler
import android.os.Looper
import android.view.Display
import android.view.Gravity
import android.view.View
import android.view.WindowManager
import android.widget.LinearLayout
import android.widget.TextView

/**
 * A small candidate bar drawn on an external display (Galaxy DeX and the like).
 *
 * The IME window can only live on the built-in display. When that screen is off and the user types on
 * an external display with a physical keyboard, showing it would light the phone and leave the person
 * with no candidates. This bar is a separate, non-focusable and non-touchable window on the external
 * display: it shows あ/A and the conversion candidates, and never takes the keyboard focus.
 */
class ExternalCandidateWindow(private val context: Context) {
    private val handler = Handler(Looper.getMainLooper())
    private var presentation: Presentation? = null
    private var displayId = -1
    private var bar: LinearLayout? = null
    private var mode: TextView? = null
    private var chips: LinearLayout? = null

    /** The mode letter alone shows only briefly after a change; otherwise the bar shows while candidates exist. */
    private var flashing = false
    private val endFlash = Runnable { flashing = false; render() }

    private var kana = true
    private var texts: List<String> = emptyList()
    private var focused = -1
    private var active = false

    /** Same colours as the あ / A indicator: the background follows the input mode, the text contrasts with it. */
    var kanaColor: Int = 0xFF3B7DDD.toInt()
    var directColor: Int = 0xFF5F6368.toInt()

    /** The display to draw on: the first presentation display (external monitor), if any. */
    fun targetDisplay(): Display? =
        context.getSystemService(DisplayManager::class.java)
            ?.getDisplays(DisplayManager.DISPLAY_CATEGORY_PRESENTATION)
            ?.firstOrNull { it.displayId != Display.DEFAULT_DISPLAY }

    fun setActive(value: Boolean) = handler.post {
        active = value
        render()
    }

    fun setMode(kana: Boolean) = handler.post {
        if (kana != this.kana && active) {
            flashing = true
            handler.removeCallbacks(endFlash)
            handler.postDelayed(endFlash, FLASH_MS)
        }
        this.kana = kana
        render()
    }

    fun setCandidates(candidates: List<String>, focusedIndex: Int) = handler.post {
        texts = candidates
        focused = focusedIndex
        render()
    }

    fun release() = handler.post {
        active = false
        dismiss()
    }

    private fun render() {
        if (!active) {
            dismiss()
            return
        }
        val display = targetDisplay() ?: run { dismiss(); return }
        if (bar == null || displayId != display.displayId) {
            dismiss()
            if (!create(display)) return
        }
        val visible = texts.isNotEmpty() || flashing
        // Hide the window itself: an empty window would still paint its (opaque) surface black.
        if (!visible) {
            presentation?.hide()
            return
        }
        if (presentation?.isShowing == false) presentation?.show()
        val background = if (kana) kanaColor else directColor
        val foreground = me.zssu.ime.settings.ModeIndicatorColors.textColorFor(background)
        bar?.setBackgroundColor(background)
        mode?.apply {
            text = if (kana) "あ" else "A"
            setTextColor(foreground)
        }
        val row = chips ?: return
        row.removeAllViews()
        texts.take(MAX_SHOWN).forEachIndexed { index, text ->
            row.addView(TextView(row.context).apply {
                this.text = "${index + 1} $text"
                textSize = 14f
                gravity = Gravity.CENTER_VERTICAL
                // The chosen candidate swaps the two colours.
                setTextColor(if (index == focused) background else foreground)
                setPadding(dpIn(row.context, 8), 0, dpIn(row.context, 8), 0)
                if (index == focused) setBackgroundColor(foreground)
            }, LinearLayout.LayoutParams(LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.MATCH_PARENT))
        }
        row.visibility = if (texts.isEmpty()) View.GONE else View.VISIBLE
        placeWindow()
    }


    private fun create(display: Display): Boolean = try {
        createPresentation(display)
        true
    } catch (e: Exception) {
        android.util.Log.w("ExternalCandidates", "cannot show on display ${display.displayId}", e)
        dismiss()
        false
    }

    private class Views(val container: LinearLayout, val mode: TextView, val chips: LinearLayout)

    /** Built with the target window's own context so dp and sp follow the external display's density. */
    private fun buildViews(ctx: Context): Views {
        val modeView = TextView(ctx).apply {
            textSize = 14f
            typeface = Typeface.DEFAULT_BOLD
            gravity = Gravity.CENTER
        }
        val chipRow = LinearLayout(ctx).apply { orientation = LinearLayout.HORIZONTAL }
        val container = LinearLayout(ctx).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(dpIn(ctx, 8), 0, dpIn(ctx, 8), 0)
            addView(modeView, LinearLayout.LayoutParams(dpIn(ctx, 26), dpIn(ctx, 26)))
            addView(chipRow, LinearLayout.LayoutParams(LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.MATCH_PARENT).apply {
                marginStart = dpIn(ctx, 6)
            })
        }
        return Views(container, modeView, chipRow)
    }

    private fun createPresentation(display: Display) {
        val p = Presentation(context, display)
        val ctx = p.context
        val views = buildViews(ctx)
        p.apply {
            setContentView(views.container)
            window?.apply {
                setBackgroundDrawable(null)
                setFormat(android.graphics.PixelFormat.TRANSLUCENT)
                setGravity(Gravity.BOTTOM or Gravity.CENTER_HORIZONTAL)
                addFlags(
                    WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                        WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE or
                        WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL,
                )
                attributes = attributes.apply {
                    // The DeX taskbar is drawn above any app window (even overlays), so stand just above it.
                    y = dpIn(ctx, TASKBAR_HEIGHT_DP)
                    width = WindowManager.LayoutParams.WRAP_CONTENT
                    height = dpIn(ctx, TASKBAR_HEIGHT_DP)
                }
            }
            setCancelable(false)
        }
        p.show()
        presentation = p
        adopt(display, views)
    }

    /** On the bottom edge, just above the DeX taskbar (which is drawn over any app window). */
    private fun placeWindow() {
        val w = presentation?.window ?: return
        val ctx = presentation?.context ?: return
        val taskbar = dpIn(ctx, TASKBAR_HEIGHT_DP)
        val attrs = w.attributes
        attrs.gravity = Gravity.BOTTOM or Gravity.CENTER_HORIZONTAL
        attrs.x = 0
        attrs.y = taskbar
        attrs.height = taskbar
        w.attributes = attrs
    }

    private fun adopt(display: Display, views: Views) {
        displayId = display.displayId
        bar = views.container
        mode = views.mode
        chips = views.chips
    }

    private fun dpIn(ctx: Context, value: Int) = (value * ctx.resources.displayMetrics.density).toInt()

    private fun dismiss() {
        try { presentation?.dismiss() } catch (_: Exception) {}
        presentation = null
        bar = null
        mode = null
        chips = null
        displayId = -1
    }

    private companion object {
        const val MAX_SHOWN = 9
        const val FLASH_MS = 1500L
        const val TASKBAR_HEIGHT_DP = 42
    }
}
