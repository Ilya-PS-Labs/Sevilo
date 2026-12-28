// All rights reserved. See LICENSE.
// Copyright (c) 2026 Ilya-PS Labs (Ilya) — https://ilya-ps.pages.dev
package com.ilyapslabs.nexoweb

import android.app.Activity
import android.app.Dialog
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.ColorDrawable
import android.graphics.drawable.GradientDrawable
import android.text.TextUtils
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.view.Window
import android.view.WindowManager
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView

/**
 * Full-width, rounded (28dp) Liquid Glass bottom-sheet dialogs replacing default gray Android AlertDialogs.
 * CRITICAL: window.setLayout(MATCH_PARENT, WRAP_CONTENT) MUST be called AFTER dialog.show() so Android
 * does not collapse the dialog to a narrow vertical strip.
 */
object NexoDialog {

    private fun dp(activity: Activity, v: Int): Int =
        (v * activity.resources.displayMetrics.density).toInt()

    private fun maxSheetListHeight(activity: Activity): Int =
        (activity.resources.displayMetrics.heightPixels * 0.50f).toInt().coerceAtLeast(dp(activity, 200))

    private fun cardBg(radiusPx: Float, fillColor: Int, strokeColor: Int, strokePx: Int = 2): GradientDrawable =
        GradientDrawable().apply {
            shape = GradientDrawable.RECTANGLE
            cornerRadius = radiusPx
            setColor(fillColor)
            if (strokePx > 0) setStroke(strokePx, strokeColor)
        }

    private fun createShell(activity: Activity, title: String, subtitle: String? = null): Pair<Dialog, LinearLayout> {
        val dialog = Dialog(activity).apply {
            requestWindowFeature(Window.FEATURE_NO_TITLE)
            setCanceledOnTouchOutside(true)
        }
        val pad = dp(activity, 18)
        val container = LinearLayout(activity).apply {
            orientation = LinearLayout.VERTICAL
            layoutDirection = View.LAYOUT_DIRECTION_RTL
            background = cardBg(
                dp(activity, 28).toFloat(),
                Color.parseColor("#F5111116"),
                Color.parseColor("#2EFFFFFF"),
                dp(activity, 1)
            )
            setPadding(pad, dp(activity, 12), pad, dp(activity, 18))
        }
        val outer = LinearLayout(activity).apply {
            orientation = LinearLayout.VERTICAL
            layoutParams = ViewGroup.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            )
            setPadding(dp(activity, 10), dp(activity, 8), dp(activity, 10), dp(activity, 14))
            addView(container, LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            ))
        }
        // Drag handle pill
        val handle = View(activity).apply {
            background = cardBg(dp(activity, 99).toFloat(), Color.parseColor("#4DFFFFFF"), Color.TRANSPARENT, 0)
        }
        container.addView(handle, LinearLayout.LayoutParams(dp(activity, 42), dp(activity, 4)).apply {
            gravity = Gravity.CENTER_HORIZONTAL
            bottomMargin = dp(activity, 14)
        })

        // Title
        val titleView = TextView(activity).apply {
            text = title
            setTextColor(Color.parseColor("#FAFAFA"))
            textSize = 16.5f
            typeface = Typeface.DEFAULT_BOLD
            maxLines = 2
            ellipsize = TextUtils.TruncateAt.END
            gravity = Gravity.START
            textAlignment = View.TEXT_ALIGNMENT_VIEW_START
        }
        container.addView(titleView, LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT,
            ViewGroup.LayoutParams.WRAP_CONTENT
        ))

        if (!subtitle.isNullOrBlank()) {
            val subView = TextView(activity).apply {
                text = subtitle
                setTextColor(Color.parseColor("#A1A1AA"))
                textSize = 11.5f
                maxLines = 2
                ellipsize = TextUtils.TruncateAt.MIDDLE
                textDirection = View.TEXT_DIRECTION_LTR
                gravity = Gravity.START
                setPadding(0, dp(activity, 4), 0, dp(activity, 10))
            }
            container.addView(subView, LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            ))
        } else {
            container.addView(View(activity), LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                dp(activity, 10)
            ))
        }

        dialog.setContentView(outer, ViewGroup.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT,
            ViewGroup.LayoutParams.WRAP_CONTENT
        ))
        return dialog to container
    }

    /** CRITICAL: applies full-width bottom sheet attributes AFTER show() so width never collapses. */
    private fun showSheet(dialog: Dialog, softInput: Boolean = false) {
        val owner = dialog.ownerActivity ?: (dialog.context as? Activity)
        if (owner != null && (owner.isFinishing || owner.isDestroyed)) return
        if (softInput) {
            dialog.window?.setSoftInputMode(
                WindowManager.LayoutParams.SOFT_INPUT_STATE_VISIBLE or
                    WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE
            )
        }
        dialog.show()
        dialog.window?.apply {
            setBackgroundDrawable(ColorDrawable(Color.TRANSPARENT))
            setGravity(Gravity.BOTTOM)
            setDimAmount(0.46f)
            addFlags(WindowManager.LayoutParams.FLAG_DIM_BEHIND)
            setLayout(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            )
        }
    }

    /** Shows a full-width rounded Liquid Glass bottom-sheet action list. */
    fun showActions(
        activity: Activity,
        title: String,
        subtitle: String? = null,
        items: List<Pair<String, () -> Unit>>,
        neutralLabel: String? = null,
        onNeutral: (() -> Unit)? = null
    ) {
        val (dialog, container) = createShell(activity, title, subtitle)
        val scroll = ScrollView(activity).apply { isVerticalScrollBarEnabled = true }
        val list = LinearLayout(activity).apply {
            orientation = LinearLayout.VERTICAL
            layoutParams = ViewGroup.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            )
        }

        items.forEach { (label, action) ->
            val btn = TextView(activity).apply {
                text = label
                isClickable = true
                isFocusable = true
                minHeight = dp(activity, 44)
                setTextColor(Color.parseColor("#F5F5F7"))
                textSize = 13.5f
                maxLines = 3
                ellipsize = TextUtils.TruncateAt.MIDDLE
                textDirection = View.TEXT_DIRECTION_ANY_RTL
                gravity = Gravity.START or Gravity.CENTER_VERTICAL
                setPadding(dp(activity, 15), dp(activity, 12), dp(activity, 15), dp(activity, 12))
                background = cardBg(
                    dp(activity, 16).toFloat(),
                    Color.parseColor("#18FFFFFF"),
                    Color.parseColor("#1AFFFFFF"),
                    dp(activity, 1)
                )
                setOnClickListener {
                    dialog.dismiss()
                    action()
                }
            }
            list.addView(btn, LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            ).apply {
                bottomMargin = dp(activity, 7)
            })
        }
        scroll.addView(list)
        val scrollHeight = if (items.size > 6) maxSheetListHeight(activity) else ViewGroup.LayoutParams.WRAP_CONTENT
        container.addView(scroll, LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT,
            scrollHeight
        ).apply {
            topMargin = dp(activity, 2)
        })

        val footer = LinearLayout(activity).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(0, dp(activity, 10), 0, 0)
        }
        if (neutralLabel != null && onNeutral != null) {
            val neutralBtn = TextView(activity).apply {
                text = neutralLabel
                setTextColor(Color.parseColor("#FB7185"))
                textSize = 13.5f
                typeface = Typeface.DEFAULT_BOLD
                gravity = Gravity.CENTER
                setPadding(dp(activity, 16), dp(activity, 11), dp(activity, 16), dp(activity, 11))
                background = cardBg(dp(activity, 14).toFloat(), Color.parseColor("#24E11D48"), Color.parseColor("#55E11D48"), dp(activity, 1))
                setOnClickListener { dialog.dismiss(); onNeutral() }
            }
            footer.addView(neutralBtn, LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f).apply {
                marginEnd = dp(activity, 8)
            })
        }
        val closeBtn = TextView(activity).apply {
            text = "إغلاق"
            setTextColor(Color.parseColor("#D4D4D8"))
            textSize = 13.5f
            gravity = Gravity.CENTER
            setPadding(dp(activity, 16), dp(activity, 11), dp(activity, 16), dp(activity, 11))
            background = cardBg(dp(activity, 14).toFloat(), Color.parseColor("#14FFFFFF"), Color.parseColor("#22FFFFFF"), dp(activity, 1))
            setOnClickListener { dialog.dismiss() }
        }
        footer.addView(closeBtn, LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f))
        container.addView(footer, LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT,
            ViewGroup.LayoutParams.WRAP_CONTENT
        ))
        showSheet(dialog)
    }

    /** Shows a full-width rounded Liquid Glass info/message sheet with optional primary action (e.g., Copy). */
    fun showInfo(
        activity: Activity,
        title: String,
        message: String,
        primaryLabel: String? = null,
        onPrimary: (() -> Unit)? = null
    ) {
        val (dialog, container) = createShell(activity, title)
        val scroll = ScrollView(activity).apply { isVerticalScrollBarEnabled = true }
        val tv = TextView(activity).apply {
            text = message
            setTextColor(Color.parseColor("#E4E4E7"))
            textSize = 13f
            setLineSpacing(dp(activity, 4).toFloat(), 1f)
            setPadding(dp(activity, 14), dp(activity, 12), dp(activity, 14), dp(activity, 12))
            background = cardBg(dp(activity, 16).toFloat(), Color.parseColor("#12FFFFFF"), Color.parseColor("#1FFFFFFF"), dp(activity, 1))
            setTextIsSelectable(true)
        }
        scroll.addView(tv, ViewGroup.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT,
            ViewGroup.LayoutParams.WRAP_CONTENT
        ))
        container.addView(scroll, LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT,
            maxSheetListHeight(activity).coerceAtMost(dp(activity, 320))
        ))

        val footer = LinearLayout(activity).apply {
            orientation = LinearLayout.HORIZONTAL
            setPadding(0, dp(activity, 12), 0, 0)
        }
        if (primaryLabel != null && onPrimary != null) {
            val actBtn = TextView(activity).apply {
                text = primaryLabel
                setTextColor(Color.WHITE)
                textSize = 13.5f
                typeface = Typeface.DEFAULT_BOLD
                gravity = Gravity.CENTER
                setPadding(dp(activity, 16), dp(activity, 11), dp(activity, 16), dp(activity, 11))
                background = cardBg(dp(activity, 14).toFloat(), Color.parseColor("#E11D48"), Color.TRANSPARENT, 0)
                setOnClickListener { dialog.dismiss(); onPrimary() }
            }
            footer.addView(actBtn, LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f).apply {
                marginEnd = dp(activity, 8)
            })
        }
        val closeBtn = TextView(activity).apply {
            text = "حسناً"
            setTextColor(Color.parseColor("#D4D4D8"))
            textSize = 13.5f
            gravity = Gravity.CENTER
            setPadding(dp(activity, 16), dp(activity, 11), dp(activity, 16), dp(activity, 11))
            background = cardBg(dp(activity, 14).toFloat(), Color.parseColor("#14FFFFFF"), Color.parseColor("#22FFFFFF"), dp(activity, 1))
            setOnClickListener { dialog.dismiss() }
        }
        footer.addView(closeBtn, LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f))
        container.addView(footer, LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT,
            ViewGroup.LayoutParams.WRAP_CONTENT
        ))
        showSheet(dialog)
    }

    /** Shows a full-width rounded Liquid Glass input prompt (e.g., Find in Page, custom URL/time). */
    fun showInput(
        activity: Activity,
        title: String,
        hint: String,
        primaryLabel: String,
        neutralLabel: String? = null,
        onPrimary: (String) -> Unit,
        onNeutral: (() -> Unit)? = null
    ) {
        val (dialog, container) = createShell(activity, title)
        val input = EditText(activity).apply {
            this.hint = hint
            setHintTextColor(Color.parseColor("#71717A"))
            setTextColor(Color.WHITE)
            textSize = 14.5f
            isSingleLine = true
            setPadding(dp(activity, 16), dp(activity, 13), dp(activity, 16), dp(activity, 13))
            background = cardBg(dp(activity, 16).toFloat(), Color.parseColor("#1AFFFFFF"), Color.parseColor("#55E11D48"), dp(activity, 1))
        }
        container.addView(input, LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT,
            ViewGroup.LayoutParams.WRAP_CONTENT
        ).apply {
            bottomMargin = dp(activity, 12)
        })

        val footer = LinearLayout(activity).apply { orientation = LinearLayout.HORIZONTAL }
        val okBtn = TextView(activity).apply {
            text = primaryLabel
            setTextColor(Color.WHITE)
            textSize = 13.5f
            typeface = Typeface.DEFAULT_BOLD
            gravity = Gravity.CENTER
            setPadding(dp(activity, 16), dp(activity, 11), dp(activity, 16), dp(activity, 11))
            background = cardBg(dp(activity, 14).toFloat(), Color.parseColor("#E11D48"), Color.TRANSPARENT, 0)
            setOnClickListener {
                dialog.dismiss()
                onPrimary(input.text.toString())
            }
        }
        footer.addView(okBtn, LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f).apply { marginEnd = dp(activity, 8) })

        if (neutralLabel != null && onNeutral != null) {
            val nBtn = TextView(activity).apply {
                text = neutralLabel
                setTextColor(Color.parseColor("#D4D4D8"))
                textSize = 13.5f
                gravity = Gravity.CENTER
                setPadding(dp(activity, 16), dp(activity, 11), dp(activity, 16), dp(activity, 11))
                background = cardBg(dp(activity, 14).toFloat(), Color.parseColor("#14FFFFFF"), Color.parseColor("#22FFFFFF"), dp(activity, 1))
                setOnClickListener { dialog.dismiss(); onNeutral() }
            }
            footer.addView(nBtn, LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f))
        }
        container.addView(footer, LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT,
            ViewGroup.LayoutParams.WRAP_CONTENT
        ))
        showSheet(dialog, softInput = true)
    }
}
