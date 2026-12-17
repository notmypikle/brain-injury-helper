package com.bih.app.autofill

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Intent
import android.graphics.PixelFormat
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.text.Editable
import android.text.TextWatcher
import android.view.Gravity
import android.view.View
import android.view.WindowManager
import android.view.accessibility.AccessibilityNodeInfo
import android.view.accessibility.AccessibilityWindowInfo
import android.view.inputmethod.EditorInfo
import android.widget.EditText
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import android.widget.Toast
import com.bih.app.MainActivity
import com.bih.app.R
import com.bih.app.data.OnDeviceProfile

/**
 * Floating "My Answers" drawer. It is an accessibility overlay, so it does
 * not need the "display over other apps" permission. The screen is read
 * only when the drawer opens and when a row is tapped.
 */
class MyAnswersController(private val service: BihAccessibilityService) {

    private var overlay: View? = null
    private var snapped: AccessibilityNodeInfo? = null
    private val wm get() = service.getSystemService(WindowManager::class.java)

    fun isShowing() = overlay != null

    fun show() {
        if (overlay != null) return
        snapped = captureFocus()
        val answers = SavedAnswers.collect(OnDeviceProfile.load(service))
        val view = build(answers)
        val params = WindowManager.LayoutParams(
            WindowManager.LayoutParams.MATCH_PARENT,
            WindowManager.LayoutParams.MATCH_PARENT,
            WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY,
            WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
            PixelFormat.TRANSLUCENT,
        ).apply {
            gravity = Gravity.BOTTOM
            softInputMode = WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE
        }
        wm?.addView(view, params)
        overlay = view
    }

    fun hide() {
        val view = overlay ?: return
        overlay = null
        runCatching { wm?.removeView(view) }
        snapped?.recycle()
        snapped = null
    }

    private fun build(answers: List<SavedAnswers.Item>): View {
        val scrim = FrameLayout(service).apply {
            setBackgroundColor(0x99000000.toInt())
            setOnClickListener { hide() }
            contentDescription = "My Answers"
        }
        val sheet = LinearLayout(service).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundColor(service.getColor(R.color.bih_card))
            val pad = dp(16)
            setPadding(pad, pad, pad, pad)
            setOnClickListener { /* keep taps on the sheet from closing it */ }
        }
        sheet.addView(header())
        if (answers.isEmpty()) {
            sheet.addView(emptyState())
        } else {
            val list = LinearLayout(service).apply { orientation = LinearLayout.VERTICAL }
            val scroll = ScrollView(service).apply {
                isFillViewport = true
                addView(list)
            }
            val search = searchBox { query ->
                render(list, SavedAnswers.filter(answers, query))
            }
            sheet.addView(search)
            sheet.addView(hint("Tap an answer to put it in the box you were typing in."))
            sheet.addView(scroll, LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, 0, 1f,
            ))
            render(list, answers)
        }
        val height = (service.resources.displayMetrics.heightPixels * 0.78f).toInt()
        scrim.addView(
            sheet,
            FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT,
                height,
                Gravity.BOTTOM,
            ),
        )
        return scrim
    }

    private fun header(): View {
        val row = LinearLayout(service).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }
        row.addView(
            TextView(service).apply {
                text = "My Answers"
                setTextColor(service.getColor(R.color.bih_ink))
                textSize = 24f
                setTypeface(typeface, Typeface.BOLD)
            },
            LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f),
        )
        row.addView(greenButton("Close") { hide() })
        return row
    }

    private fun emptyState(): View {
        val box = LinearLayout(service).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(0, dp(24), 0, 0)
        }
        box.addView(TextView(service).apply {
            text = "No answers saved yet."
            setTextColor(service.getColor(R.color.bih_ink))
            textSize = 20f
        })
        box.addView(hint(
            "Save them in My details, or under a form's \"Answers this form will ask for\". " +
                "They stay on this phone.",
        ))
        box.addView(greenButton("Open My details") {
            hide()
            service.startActivity(
                Intent(service, MainActivity::class.java).apply {
                    addFlags(
                        Intent.FLAG_ACTIVITY_NEW_TASK or
                            Intent.FLAG_ACTIVITY_CLEAR_TOP or
                            Intent.FLAG_ACTIVITY_SINGLE_TOP,
                    )
                    putExtra(MainActivity.EXTRA_OPEN_DETAILS, true)
                },
            )
        })
        return box
    }

    private fun searchBox(onQuery: (String) -> Unit): EditText =
        EditText(service).apply {
            hint = "Search answers"
            setHintTextColor(service.getColor(R.color.bih_muted))
            setTextColor(service.getColor(R.color.bih_ink))
            textSize = 18f
            minHeight = dp(56)
            background = rounded(service.getColor(R.color.bih_night))
            val pad = dp(12)
            setPadding(pad, pad, pad, pad)
            imeOptions = EditorInfo.IME_ACTION_SEARCH
            isSingleLine = true
            importantForAccessibility = View.IMPORTANT_FOR_ACCESSIBILITY_YES
            contentDescription = "Search answers"
            addTextChangedListener(object : TextWatcher {
                override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) = Unit
                override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) = Unit
                override fun afterTextChanged(s: Editable?) {
                    onQuery(s?.toString().orEmpty())
                }
            })
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT,
            ).apply { topMargin = dp(12) }
        }

    private fun render(list: LinearLayout, items: List<SavedAnswers.Item>) {
        list.removeAllViews()
        val sections = SavedAnswers.sections(items)
        if (sections.isEmpty()) {
            list.addView(hint("Nothing matches that."))
            return
        }
        sections.forEach { section ->
            list.addView(TextView(service).apply {
                text = section.title
                setTextColor(service.getColor(R.color.bih_green_soft))
                textSize = 16f
                setTypeface(typeface, Typeface.BOLD)
                setPadding(0, dp(16), 0, dp(4))
            })
            section.items.forEach { item -> list.addView(row(item)) }
        }
    }

    private fun row(item: SavedAnswers.Item): View {
        val line = LinearLayout(service).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            minimumHeight = dp(64)
            background = rounded(service.getColor(R.color.bih_night))
            val pad = dp(12)
            setPadding(pad, dp(8), dp(8), dp(8))
            contentDescription = "${item.label}. ${item.value}. Tap to fill."
            setOnClickListener { deliver(item) }
        }
        val words = LinearLayout(service).apply { orientation = LinearLayout.VERTICAL }
        words.addView(TextView(service).apply {
            text = item.label
            setTextColor(service.getColor(R.color.bih_muted))
            textSize = 14f
        })
        words.addView(TextView(service).apply {
            text = item.value
            setTextColor(service.getColor(R.color.bih_ink))
            textSize = 18f
            maxLines = 3
        })
        line.addView(
            words,
            LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f),
        )
        line.addView(greenButton("Copy") {
            copy(item, tellThemToPaste = false)
        }.apply {
            contentDescription = "Copy ${item.label}"
        })
        return line.also {
            (it.layoutParams as? LinearLayout.LayoutParams)?.topMargin = dp(8)
            if (it.layoutParams == null) {
                it.layoutParams = LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT,
                    LinearLayout.LayoutParams.WRAP_CONTENT,
                ).apply { topMargin = dp(8) }
            } else {
                (it.layoutParams as LinearLayout.LayoutParams).topMargin = dp(8)
            }
        }
    }

    private fun deliver(item: SavedAnswers.Item) {
        val live = foreignFocus()
        val target = live ?: snapped
        val actions = target?.actionList?.map { it.id }.orEmpty()
        val known = actions.isNotEmpty()
        val editable = target != null && (
            target.isEditable ||
                target.className?.toString()?.contains("EditText") == true ||
                AccessibilityNodeInfo.ACTION_SET_TEXT in actions
            )
        val kind = AnswerFill.kind(
            hasField = target != null,
            editable = editable,
            password = target?.isPassword == true,
            hint = target?.hintText?.toString(),
            viewId = target?.viewIdResourceName,
        )
        val steps = AnswerFill.steps(
            kind,
            canSetText = target != null && (!known || AccessibilityNodeInfo.ACTION_SET_TEXT in actions),
            canPaste = target != null && (!known || AccessibilityNodeInfo.ACTION_PASTE in actions),
        )
        for (step in steps) {
            val done = when (step) {
                AnswerFill.Step.REFUSE -> {
                    toast("I won't fill a password or payment box.")
                    true
                }
                AnswerFill.Step.SET_TEXT -> target != null && setText(target, item.value).also { ok ->
                    if (ok) toast("Filled ${item.label}")
                }
                AnswerFill.Step.PASTE -> target != null && paste(target, item).also { ok ->
                    if (ok) toast("Filled ${item.label}")
                }
                AnswerFill.Step.COPY -> {
                    copy(item, tellThemToPaste = true)
                    true
                }
            }
            if (done) break
        }
        if (live != null && live !== snapped) live.recycle()
    }

    private fun setText(node: AccessibilityNodeInfo, value: String): Boolean {
        val args = android.os.Bundle()
        args.putCharSequence(
            AccessibilityNodeInfo.ACTION_ARGUMENT_SET_TEXT_CHARSEQUENCE,
            value,
        )
        return runCatching {
            node.performAction(AccessibilityNodeInfo.ACTION_SET_TEXT, args)
        }.getOrDefault(false)
    }

    private fun paste(node: AccessibilityNodeInfo, item: SavedAnswers.Item): Boolean {
        putOnClipboard(item)
        return runCatching { node.performAction(AccessibilityNodeInfo.ACTION_PASTE) }.getOrDefault(false)
    }

    private fun copy(item: SavedAnswers.Item, tellThemToPaste: Boolean) {
        putOnClipboard(item)
        toast(
            if (tellThemToPaste) "Copied ${item.label} — tap the box and Paste"
            else "Copied ${item.label}",
        )
    }

    private fun putOnClipboard(item: SavedAnswers.Item) {
        val clipboard = service.getSystemService(ClipboardManager::class.java) ?: return
        clipboard.setPrimaryClip(ClipData.newPlainText(item.label, item.value))
    }

    /** The box that had focus before this drawer covered it, if it is still focused. */
    private fun captureFocus(): AccessibilityNodeInfo? = foreignFocus()

    private fun foreignFocus(): AccessibilityNodeInfo? {
        val root = foreignRoot() ?: return null
        val focus = root.findFocus(AccessibilityNodeInfo.FOCUS_INPUT)
            ?: root.findFocus(AccessibilityNodeInfo.FOCUS_ACCESSIBILITY)
        if (focus == null || focus == root) {
            root.recycle()
            return focus?.takeIf { it != root }
        }
        root.recycle()
        return focus
    }

    private fun foreignRoot(): AccessibilityNodeInfo? {
        val windows = service.windows
        if (windows.isNullOrEmpty()) return service.rootInActiveWindow
        val chosen = windows.firstOrNull {
            it.type != AccessibilityWindowInfo.TYPE_ACCESSIBILITY_OVERLAY && (it.isActive || it.isFocused)
        } ?: windows.firstOrNull { it.type != AccessibilityWindowInfo.TYPE_ACCESSIBILITY_OVERLAY }
        val root = chosen?.root
        windows.forEach { runCatching { it.recycle() } }
        return root
    }

    private fun hint(text: String) = TextView(service).apply {
        this.text = text
        setTextColor(service.getColor(R.color.bih_muted))
        textSize = 16f
        setPadding(0, dp(8), 0, 0)
    }

    private fun greenButton(label: String, onClick: () -> Unit) = TextView(service).apply {
        text = label
        textSize = 16f
        gravity = Gravity.CENTER
        minHeight = dp(48)
        minimumHeight = dp(48)
        val side = dp(16)
        setPadding(side, dp(8), side, dp(8))
        setTextColor(service.getColor(android.R.color.white))
        background = rounded(service.getColor(R.color.bih_green))
        isClickable = true
        contentDescription = label
        setOnClickListener { onClick() }
    }

    private fun rounded(color: Int) = GradientDrawable().apply {
        setColor(color)
        cornerRadius = dp(16).toFloat()
    }

    private fun dp(value: Int): Int =
        (value * service.resources.displayMetrics.density).toInt()

    private fun toast(message: String) {
        Toast.makeText(service, message, Toast.LENGTH_LONG).show()
    }
}
