package com.example.cinetrack

// Gold-styled drop-in for AlertDialog.Builder (same chained calls, same callbacks).
internal class GoldDialogBuilder(private val context: android.content.Context) {
    private var titleText: CharSequence? = null
    private var messageText: CharSequence? = null
    private var contentView: android.view.View? = null
    private var itemLabels: Array<out CharSequence>? = null
    private var itemListener: ((android.content.DialogInterface, Int) -> Unit)? = null
    private var positiveText: CharSequence? = null
    private var positiveListener: ((android.content.DialogInterface, Int) -> Unit)? = null
    private var negativeText: CharSequence? = null
    private var negativeListener: ((android.content.DialogInterface, Int) -> Unit)? = null
    private var neutralText: CharSequence? = null
    private var neutralListener: ((android.content.DialogInterface, Int) -> Unit)? = null
    private var cancelableFlag = true
    private var dismissListener: android.content.DialogInterface.OnDismissListener? = null

    private val surface = android.graphics.Color.rgb(24, 22, 20)
    private val gold = android.graphics.Color.rgb(212, 180, 131)
    private val goldDim = android.graphics.Color.argb(80, 212, 180, 131)
    private val ivory = android.graphics.Color.rgb(242, 237, 228)
    private val body = android.graphics.Color.rgb(214, 208, 198)
    private val muted = android.graphics.Color.rgb(146, 139, 128)

    fun setTitle(title: CharSequence?) = apply { titleText = title }
    fun setTitle(resId: Int) = apply { titleText = context.getString(resId) }
    fun setMessage(message: CharSequence?) = apply { messageText = message }
    fun setMessage(resId: Int) = apply { messageText = context.getString(resId) }
    fun setView(view: android.view.View) = apply { contentView = view }
    fun setCancelable(cancelable: Boolean) = apply { cancelableFlag = cancelable }
    fun setOnDismissListener(listener: android.content.DialogInterface.OnDismissListener?) =
        apply { dismissListener = listener }

    fun setItems(
        items: Array<out CharSequence>,
        listener: ((android.content.DialogInterface, Int) -> Unit)?
    ) = apply {
        itemLabels = items
        itemListener = listener
    }

    fun setPositiveButton(text: CharSequence, listener: ((android.content.DialogInterface, Int) -> Unit)?) =
        apply { positiveText = text; positiveListener = listener }
    fun setPositiveButton(resId: Int, listener: ((android.content.DialogInterface, Int) -> Unit)?) =
        apply { positiveText = context.getString(resId); positiveListener = listener }

    fun setNegativeButton(text: CharSequence, listener: ((android.content.DialogInterface, Int) -> Unit)?) =
        apply { negativeText = text; negativeListener = listener }
    fun setNegativeButton(resId: Int, listener: ((android.content.DialogInterface, Int) -> Unit)?) =
        apply { negativeText = context.getString(resId); negativeListener = listener }

    fun setNeutralButton(text: CharSequence, listener: ((android.content.DialogInterface, Int) -> Unit)?) =
        apply { neutralText = text; neutralListener = listener }
    fun setNeutralButton(resId: Int, listener: ((android.content.DialogInterface, Int) -> Unit)?) =
        apply { neutralText = context.getString(resId); neutralListener = listener }

    fun create(): android.app.Dialog = build()

    fun show(): android.app.Dialog = build().also { it.show() }

    private fun isDark(color: Int): Boolean =
        (android.graphics.Color.red(color) * 299 +
            android.graphics.Color.green(color) * 587 +
            android.graphics.Color.blue(color) * 114) / 1000 < 128

    private fun findEditText(v: android.view.View): android.widget.EditText? {
        if (v is android.widget.EditText) return v
        if (v is android.view.ViewGroup) {
            for (i in 0 until v.childCount) {
                findEditText(v.getChildAt(i))?.let { return it }
            }
        }
        return null
    }

    // Recolors the caller's own views (inputs, labels) so they read on the dark panel.
    private fun restyle(v: android.view.View, dp: (Int) -> Int) {
        if (v is android.widget.EditText) {
            if (isDark(v.currentTextColor)) v.setTextColor(ivory)
            v.setHintTextColor(muted)
            if (v.background !is android.graphics.drawable.GradientDrawable) {
                v.background = android.graphics.drawable.GradientDrawable().apply {
                    setColor(android.graphics.Color.rgb(30, 28, 25))
                    cornerRadius = dp(12).toFloat()
                    setStroke(dp(1), goldDim)
                }
                v.setPadding(dp(14), dp(11), dp(14), dp(11))
            }
            val lp = v.layoutParams
            if (lp is android.view.ViewGroup.MarginLayoutParams && lp.bottomMargin == 0) {
                lp.bottomMargin = dp(10)
                v.layoutParams = lp
            }
        } else if (v is android.widget.TextView) {
            if (isDark(v.currentTextColor)) v.setTextColor(ivory)
        }
        if (v is android.view.ViewGroup) {
            for (i in 0 until v.childCount) restyle(v.getChildAt(i), dp)
        }
    }

    private fun build(): android.app.Dialog {
        val metrics = context.resources.displayMetrics
        val density = metrics.density
        fun dp(v: Int) = (v * density).toInt()
        val serif = android.graphics.Typeface.create("serif", android.graphics.Typeface.NORMAL)
        val light = android.graphics.Typeface.create("sans-serif-light", android.graphics.Typeface.NORMAL)
        val medium = android.graphics.Typeface.create("sans-serif-medium", android.graphics.Typeface.NORMAL)
        val MATCH = android.view.ViewGroup.LayoutParams.MATCH_PARENT
        val WRAP = android.view.ViewGroup.LayoutParams.WRAP_CONTENT

        val dialog = android.app.Dialog(context)
        dialog.requestWindowFeature(android.view.Window.FEATURE_NO_TITLE)
        dialog.setCancelable(cancelableFlag)
        dialog.setOnDismissListener(dismissListener)

        fun label(value: CharSequence, size: Float, color: Int, face: android.graphics.Typeface) =
            android.widget.TextView(context).apply {
                text = value
                textSize = size
                setTextColor(color)
                typeface = face
            }

        fun ripple(content: android.graphics.drawable.Drawable) =
            android.graphics.drawable.RippleDrawable(
                android.content.res.ColorStateList.valueOf(android.graphics.Color.argb(45, 212, 180, 131)),
                content,
                null
            )

        val panel = android.widget.LinearLayout(context).apply {
            orientation = android.widget.LinearLayout.VERTICAL
            setPadding(dp(22), dp(22), dp(22), dp(10))
            background = android.graphics.drawable.GradientDrawable().apply {
                setColor(surface)
                cornerRadius = dp(20).toFloat()
                setStroke(dp(1), goldDim)
            }
        }

        titleText?.let {
            panel.addView(label(it, 21f, ivory, serif).apply { setPadding(0, 0, 0, dp(12)) })
        }
        messageText?.let {
            panel.addView(label(it, 15f, body, light).apply {
                setLineSpacing(dp(3).toFloat(), 1f)
                setPadding(0, 0, 0, dp(14))
            })
        }

        var firstInput: android.widget.EditText? = null
        contentView?.let { v ->
            (v.parent as? android.view.ViewGroup)?.removeView(v)
            restyle(v, ::dp)
            firstInput = findEditText(v)
            panel.addView(
                CappedScrollView(context, (metrics.heightPixels * (if (findEditText(v) != null) 0.28f else 0.5f)).toInt()).apply { addView(v) },
                android.widget.LinearLayout.LayoutParams(MATCH, WRAP)
            )
        }

        itemLabels?.let { labels ->
            val list = android.widget.LinearLayout(context).apply {
                orientation = android.widget.LinearLayout.VERTICAL
            }
            labels.forEachIndexed { index, itemLabel ->
                if (index > 0) {
                    list.addView(
                        android.view.View(context).apply { setBackgroundColor(goldDim) },
                        android.widget.LinearLayout.LayoutParams(MATCH, dp(1))
                    )
                }
                list.addView(
                    label(itemLabel, 16f, ivory, light).apply {
                        setPadding(dp(4), dp(15), dp(4), dp(15))
                        isClickable = true
                        isFocusable = true
                        background = ripple(android.graphics.drawable.ColorDrawable(android.graphics.Color.TRANSPARENT))
                        setOnClickListener {
                            itemListener?.invoke(dialog, index)
                            dialog.dismiss()
                        }
                    },
                    android.widget.LinearLayout.LayoutParams(MATCH, WRAP)
                )
            }
            panel.addView(
                CappedScrollView(context, (metrics.heightPixels * 0.55f).toInt()).apply { addView(list) },
                android.widget.LinearLayout.LayoutParams(MATCH, WRAP)
            )
        }

        if (positiveText != null || negativeText != null || neutralText != null) {
            val actions = android.widget.LinearLayout(context).apply {
                orientation = android.widget.LinearLayout.HORIZONTAL
                gravity = android.view.Gravity.CENTER_VERTICAL
                setPadding(0, dp(8), 0, 0)
            }

            fun addButton(
                text: CharSequence,
                color: Int,
                face: android.graphics.Typeface,
                which: Int,
                listener: ((android.content.DialogInterface, Int) -> Unit)?
            ) {
                actions.addView(label(text, 14f, color, face).apply {
                    letterSpacing = 0.04f
                    setPadding(dp(14), dp(12), dp(14), dp(12))
                    isClickable = true
                    isFocusable = true
                    background = ripple(android.graphics.drawable.ColorDrawable(android.graphics.Color.TRANSPARENT))
                    setOnClickListener {
                        listener?.invoke(dialog, which)
                        dialog.dismiss()
                    }
                })
            }

            neutralText?.let {
                addButton(it, muted, medium, android.content.DialogInterface.BUTTON_NEUTRAL, neutralListener)
            }
            actions.addView(
                android.view.View(context),
                android.widget.LinearLayout.LayoutParams(0, 1, 1f)
            )
            negativeText?.let {
                addButton(it, muted, medium, android.content.DialogInterface.BUTTON_NEGATIVE, negativeListener)
            }
            positiveText?.let {
                addButton(it, gold, medium, android.content.DialogInterface.BUTTON_POSITIVE, positiveListener)
            }
            panel.addView(actions, android.widget.LinearLayout.LayoutParams(MATCH, WRAP))
        } else {
            panel.setPadding(dp(22), dp(22), dp(22), dp(14))
        }

        dialog.setContentView(panel)

        val width = minOf((metrics.widthPixels * 0.9f).toInt(), dp(420))
        dialog.window?.let { window ->
            window.setBackgroundDrawable(android.graphics.drawable.ColorDrawable(android.graphics.Color.TRANSPARENT))
            window.setLayout(width, android.view.WindowManager.LayoutParams.WRAP_CONTENT)
            window.setDimAmount(0.75f)
            if (firstInput != null) {
                window.setGravity(android.view.Gravity.TOP or android.view.Gravity.CENTER_HORIZONTAL)
                window.attributes = window.attributes.also { it.y = dp(56) }
            }
            window.setSoftInputMode(
                android.view.WindowManager.LayoutParams.SOFT_INPUT_ADJUST_PAN or
                    if (firstInput != null) android.view.WindowManager.LayoutParams.SOFT_INPUT_STATE_VISIBLE else 0
            )
        }
        firstInput?.requestFocus()

        return dialog
    }
}

// A ScrollView that never grows taller than maxHeightPx, so dialog buttons stay on screen.
private class CappedScrollView(context: android.content.Context, private val maxHeightPx: Int) :
    android.widget.ScrollView(context) {
    override fun onMeasure(widthMeasureSpec: Int, heightMeasureSpec: Int) {
        super.onMeasure(
            widthMeasureSpec,
            android.view.View.MeasureSpec.makeMeasureSpec(maxHeightPx, android.view.View.MeasureSpec.AT_MOST)
        )
    }
}
