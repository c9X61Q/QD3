package dev.qd3

import android.app.Activity
import android.content.res.ColorStateList
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Rect
import android.graphics.Typeface
import android.graphics.drawable.AnimationDrawable
import android.graphics.drawable.ColorDrawable
import android.graphics.drawable.GradientDrawable
import android.text.SpannableString
import android.text.Spanned
import android.text.style.StyleSpan
import android.text.TextUtils
import android.util.Log
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.widget.ImageView
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import dalvik.system.PathClassLoader
import java.io.File
import java.lang.reflect.Executable
import kotlin.math.max
import kotlin.math.min

internal class ReplyProbe(private val activity: Activity, private val styles: Styles) {
    private val p = styles.p
    private val ui = ReplyStyles { styles }.apply {
        faster = ReplyFasterText(FixtureFasterText::class.java)
        blend = ReplyBlendText(FixtureBlendText::class.java)
    }
    private fun dp(d: Int) = p.dp(d)
    private fun column() = LinearLayout(activity).apply { orientation = LinearLayout.VERTICAL }
    private fun line() = LinearLayout(activity).apply { gravity = Gravity.CENTER_VERTICAL }
    private fun label(value: String, size: Float, id: Int = View.NO_ID) = TextView(activity).apply {
        this.id = id
        text = value
        textSize = size
        setTextColor(Color.MAGENTA)
        setLinkTextColor(Color.CYAN)
    }

    private fun targets() {
        val manager = activity.packageManager
        val res = manager.getResourcesForApplication(Target.PACKAGE)
        val expected = mapOf(
            Target.AIO_REPLY_BUBBLE to "2yq", Target.AIO_QUOTE to "1pl", Target.AIO_QUOTE_INFO to "i7f",
            Target.AIO_QUOTE_AUTHOR to "2yo", Target.AIO_QUOTE_META to "2yp", Target.AIO_QUOTE_TEXT to "2yy",
            Target.AIO_QUOTE_SUMMARY to "f1e", Target.AIO_QUOTE_STATUS to "lin", Target.AIO_QUOTE_JUMP to "lo3",
            Target.AIO_QUOTE_THUMBNAIL to "jks", Target.AIO_QUOTE_PLAY to "d_m", Target.AIO_QUICK_REPLY_LABEL to "1pr",
            0x7f0d01b0 to "7u", 0x7f0d021a to "9u", 0x7f0d01fa to "9c",
            0x7f080537 to "gxi", 0x7f083c33 to "qui_aio_reply_bg", 0x7f080457 to "blj",
            0x7f08240c to "ik4", 0x7f083d4c to "qui_close_filled_icon_secondary_01",
            0x7f083d4d to "qui_close_filled_icon_secondary_01_pressed"
        )
        expected.forEach { (id, name) -> check(res.getResourceEntryName(id) == name) }
        val info = manager.getApplicationInfo(Target.PACKAGE, 0)
        val path = (listOf(info.sourceDir) + info.splitSourceDirs.orEmpty()).joinToString(File.pathSeparator)
        val loader = PathClassLoader(path, ClassLoader.getSystemClassLoader())
        val methods = linkedSetOf<String>()
        val before = linkedSetOf<String>()
        val registrar = object : Bridge {
            override fun after(method: Executable, argumentIndex: Int, callback: After) {
                check(method.declaringClass.classLoader === loader)
                check(argumentIndex >= 0 && (method.parameterCount == 0 || argumentIndex < method.parameterCount))
                check(methods.add(method.declaringClass.simpleName + "." + method.name))
            }

            override fun beforeKey(method: Executable, callback: Keys) = error("Unexpected key hook")
            override fun before(method: Executable, callback: (Any?, Any?) -> Unit) {
                check(method.declaringClass.classLoader === loader)
                check(before.add(method.declaringClass.simpleName + "." + method.name))
            }
        }
        ReplyBubbles(registrar, loader) { styles }.run {
            installQuotes()
            installQuickReply()
            installComposerQuote()
        }
        check(before == setOf("AIOReplyComponent.P1"))
        check(methods == setOf("AIOReplyComponent.P1", "AIOReplyComponent.M2", "AIOReplyComponent.F2",
            "AIOReplyComponent.G2", "AIOReplyComponent.H2", "AIOReplyComponent.I2",
            "AIOReplyComponent.u3", "AIOReplyComponent.x3", "AIOMsgItemReplyComponent.Q1", "InputReplyBarView.a"))
        Log.i("QD3Probe", "PASS chat reply targets ${expected.size} resources ${methods.size + before.size} registrations")
    }

    fun show(root: LinearLayout, alternate: Boolean) {
        targets()
        root.setBackgroundColor(p.surface)
        root.addView(label("聊天引用", 22f).apply {
            setTextColor(p.text)
            gravity = Gravity.CENTER_VERTICAL
            setPaddingRelative(dp(20), 0, dp(20), 0)
            isAccessibilityHeading = true
        }, -1, dp(64))
        val content = column().apply { setPaddingRelative(dp(16), dp(8), dp(16), dp(16)) }
        root.addView(ScrollView(activity).apply { addView(content, -1, -2) }, LinearLayout.LayoutParams(-1, 0, 1f))
        if (alternate) {
            quote(content, outgoing = false, missing = true)
            quote(content, outgoing = true, rtl = true, decorated = true)
        } else {
            quote(content, outgoing = false)
            quote(content, outgoing = true, thumbnail = true)
        }
        quickAction(content, !alternate)
        composer(content)
        root.post { Log.i("QD3Probe", "PASS chat reply alternate=$alternate night=${p.night}") }
    }

    private fun quote(parent: LinearLayout, outgoing: Boolean, thumbnail: Boolean = false,
                      missing: Boolean = false, rtl: Boolean = false, decorated: Boolean = false) {
        val stockBubble = if (decorated) AnimationDrawable().apply {
            addFrame(stock(0xffa757ee.toInt()), 350)
            addFrame(stock(0xffdc273b.toInt()), 350)
        } else stock(0xffa757ee.toInt())
        val stockOverlay = ColorDrawable(Color.YELLOW)
        val overlay = View(activity).apply { background = stockOverlay }
        val messageRow = android.widget.FrameLayout(activity)
        val stockCard = stock(0xff9a733a.toInt())
        val bubble = column().apply {
            id = Target.AIO_REPLY_BUBBLE
            setPaddingRelative(dp(8), dp(8), dp(8), dp(8))
            layoutDirection = if (rtl) View.LAYOUT_DIRECTION_RTL else View.LAYOUT_DIRECTION_LTR
            background = stockBubble
            minimumWidth = dp(48)
            minimumHeight = dp(72)
        }
        val card = column().apply {
            id = Target.AIO_QUOTE
            background = stockCard
            setPaddingRelative(dp(12), dp(8), dp(12), dp(8))
        }
        val info = column().apply { id = Target.AIO_QUOTE_INFO }
        val header = line()
        val author = label(if (rtl) "ليلى" else "林溪", if (rtl) 18f else 13f, Target.AIO_QUOTE_AUTHOR).apply {
            if (rtl) typeface = Typeface.MONOSPACE
        }
        val message = label(when {
            missing -> "原消息不可用"
            rtl -> "لقاء عند الجسر مساءً"
            thumbnail -> "照片 · 河畔步道"
            else -> "今晚有空去河边走走吗？"
        }, 13f, Target.AIO_QUOTE_TEXT)
        val span = StyleSpan(Typeface.ITALIC)
        message.text = SpannableString(message.text).apply {
            setSpan(span, 0, length, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
        }
        val originalText = message.text
        val status = label("无法查看原消息", 13f, Target.AIO_QUOTE_STATUS).apply {
            visibility = if (missing) View.VISIBLE else View.GONE
        }
        val meta = label("引用", 12f, Target.AIO_QUOTE_META).apply { visibility = View.INVISIBLE }
        val summary = label("引用摘要", 13f, Target.AIO_QUOTE_SUMMARY).apply { visibility = View.GONE }
        val jumpIcon = Symbol(Mark.BACK, p.primary, width = dp(20))
        val jump = ImageView(activity).apply {
            id = Target.AIO_QUOTE_JUMP
            contentDescription = "跳转到原消息"
            scaleType = ImageView.ScaleType.CENTER
            setImageDrawable(jumpIcon)
            rotation = if (rtl) 0f else 180f
            visibility = if (missing) View.GONE else View.VISIBLE
        }
        var jumps = 0
        var holds = 0
        var previews = 0
        jump.setOnClickListener { jumps++ }
        card.setOnLongClickListener { holds++; true }
        header.addView(author, LinearLayout.LayoutParams(0, -2, 1f))
        header.addView(jump, dp(32), dp(28))
        info.addView(header, -1, -2)
        info.addView(meta, -1, 0)
        info.addView(message, -1, -2)
        info.addView(summary, -1, -2)
        info.addView(status, -1, -2)
        val previewDrawable = styles.shape(p.tertiaryContainer, 10)
        val preview = ImageView(activity).apply {
            id = Target.AIO_QUOTE_THUMBNAIL
            background = previewDrawable
            contentDescription = "照片缩略图"
            scaleType = ImageView.ScaleType.CENTER
            setImageDrawable(Symbol(Mark.VIDEO, p.onTertiaryContainer, width = dp(28)))
            visibility = if (thumbnail) View.VISIBLE else View.GONE
            setOnClickListener { previews++ }
        }
        info.addView(preview, dp(96), dp(54))
        card.addView(info, -1, -2)
        bubble.addView(card, -1, -2)
        val body = label(if (outgoing) "在桥边碰面。" else "可以，七点见。", 16f).apply {
            setPaddingRelative(dp(6), dp(8), dp(6), dp(4))
            movementMethod = android.text.method.LinkMovementMethod.getInstance()
        }
        var links = 0
        val link = object : android.text.style.ClickableSpan() {
            override fun onClick(widget: View) { links++ }
        }
        val replyText = SpannableString(body.text).apply { setSpan(link, 0, 2, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE) }
        body.setText(replyText, TextView.BufferType.SPANNABLE)
        val displayedReply = body.text
        val faster = FixtureFasterText(activity)
        val blend = FixtureBlendText(activity)
        val labels = listOf(body, faster, blend)
        bubble.addView(body, -1, -2)
        val layout = LinearLayout.LayoutParams(dp(if (rtl) 240 else 260), -2).apply {
            gravity = if (outgoing) Gravity.END else Gravity.START
            bottomMargin = dp(16)
        }
        messageRow.addView(bubble, -1, -2)
        messageRow.addView(overlay, -1, -1)
        parent.addView(messageRow, layout)
        val originalAuthorSize = author.textSize
        if (rtl) check(card.layoutDirection == View.LAYOUT_DIRECTION_RTL || !card.isLaidOut)
        check(ui.message(bubble, overlay, labels, outgoing, decorated))
        check(ui.quote(card, outgoing))
        check(card.paddingStart == dp(12) && bubble.paddingStart == dp(8))
        check(Rect().also { card.background.getPadding(it) } == Rect(1, 2, 3, 4))
        check(card.background.intrinsicWidth == stockCard.intrinsicWidth)
        check(overlay.background == null && bubble.background is TextBubble)
        check(sample(card) == quoteFill(p, outgoing) && sample(bubble) == bubbleFill(p, outgoing))
        val ink = bubbleTextColor(p, outgoing)
        check(textContrast(p.primary, sample(card)) >= 4.5)
        check(textContrast(ink, sample(bubble)) >= 4.5)
        check(body.currentTextColor == ink && body.linkTextColors.defaultColor == ink && body.text === displayedReply)
        check(faster.getTextColors().defaultColor == ink && faster.linkColors()?.defaultColor == ink)
        check(!blend.s() && blend.currentTextColor == ink)
        check((body.text as Spanned).getSpanStart(link) == 0)
        link.onClick(body)
        check(links == 1)
        check(bubble.minimumWidth == if (decorated) 0 else dp(48))
        check(bubble.minimumHeight == if (decorated) 0 else dp(72))
        if (rtl) check((bubble.background as TextBubble).rtl)
        check(message.currentTextColor == p.text && message.currentHintTextColor != p.text)
        check(message.linkTextColors.defaultColor == p.primary && message.text === originalText)
        check((message.text as Spanned).getSpanStart(span) == 0 && author.textSize == originalAuthorSize)
        check(status.visibility == if (missing) View.VISIBLE else View.GONE)
        check(jump.visibility == if (missing) View.GONE else View.VISIBLE)
        check(meta.visibility == View.INVISIBLE && summary.visibility == View.GONE)
        if (!missing) check(jump.performClick() && jumps == 1)
        check(card.performLongClick() && holds == 1)
        if (thumbnail) check(preview.performClick() && previews == 1)
        check(jump.drawable === jumpIcon && preview.background === previewDrawable)
        if (rtl) check(author.typeface == Typeface.MONOSPACE)
        val first = card.background
        val steadyBubble = bubble.background
        check(ui.message(bubble, overlay, labels, outgoing, decorated))
        check(ui.quote(card, outgoing) && card.background === first && bubble.background === steadyBubble)
        card.isPressed = true
        check(sample(card) != quoteFill(p, outgoing))
        card.isPressed = false

        // Before recycling, release owned values without undoing a newer host value.
        val custom = ColorDrawable(Color.DKGRAY)
        author.setTextColor(Color.BLUE)
        overlay.background = custom
        ui.restoreMessage(bubble, overlay, labels)
        ui.restoreQuote(card)
        check(bubble.background === stockBubble && overlay.background === custom && card.background === stockCard)
        check(bubble.minimumWidth == dp(48) && bubble.minimumHeight == dp(72))
        check(author.currentTextColor == Color.BLUE && message.currentTextColor == Color.MAGENTA)
        check(message.linkTextColors.defaultColor == Color.CYAN && message.text === originalText)
        check(body.currentTextColor == Color.MAGENTA && body.linkTextColors.defaultColor == Color.CYAN)
        check(faster.getTextColors().defaultColor == Color.MAGENTA && faster.linkColors() == null && blend.s())
        card.visibility = View.GONE
        check(!ui.quote(card, outgoing) && card.visibility == View.GONE && card.background === stockCard)
        bubble.background = null
        check(!ui.message(bubble, overlay, labels, outgoing, decorated))
        check(bubble.background == null && overlay.background == null && body.text === displayedReply)
        card.visibility = View.VISIBLE
        bubble.background = stockBubble
        bubble.setPaddingRelative(dp(8), dp(8), dp(8), dp(8))
        check(ui.message(bubble, overlay, labels, !outgoing, decorated) && sample(bubble) == bubbleFill(p, !outgoing))
        check(ui.quote(card, !outgoing) && sample(card) == quoteFill(p, !outgoing))
        check(ui.message(bubble, overlay, labels, outgoing, decorated) && sample(bubble) == bubbleFill(p, outgoing))
        check(ui.quote(card, outgoing) && sample(card) == quoteFill(p, outgoing))
    }

    private fun quickAction(parent: LinearLayout, enabled: Boolean) {
        val action = line().apply {
            layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, dp(26))
            setPaddingRelative(dp(16), 0, dp(16), 0)
            contentDescription = "回应"
            isEnabled = enabled
        }
        val label = label("回应", 13f, Target.AIO_QUICK_REPLY_LABEL)
        val icon = ImageView(activity).apply {
            id = Target.AIO_QUOTE_PLAY
            setImageDrawable(Symbol(Mark.BACK, p.onSecondaryContainer, width = dp(18)))
        }
        var clicks = 0
        action.setOnClickListener { clicks++ }
        action.addView(icon, dp(18), dp(18))
        action.addView(label, LinearLayout.LayoutParams(-2, -2).apply { marginStart = dp(8) })
        check(ui.action(action))
        parent.addView(action)
        check(action.layoutParams.height == dp(48) && action.minimumHeight == dp(48))
        check(action.paddingStart == dp(16) && action.isEnabled == enabled)
        if (enabled) check(action.performClick() && clicks == 1)
        check(label.currentTextColor == if (enabled) p.onSecondaryContainer else p.muted)
        check(sample(action) == if (enabled) p.secondaryContainer else p.container)
        val original = action.background
        action.isEnabled = !enabled
        check(ui.action(action) && original === action.background)
        check(label.currentTextColor == if (enabled) p.muted else p.onSecondaryContainer)
        action.isEnabled = enabled
        check(ui.action(action) && action.contentDescription == "回应")
    }

    private fun composer(parent: LinearLayout) {
        val group = column()
        val draft = EditText(activity).apply {
            setText("保留的草稿")
            setTextColor(p.text)
            textSize = 16f
            showSoftInputOnFocus = false
            setSelection(1, 3)
        }
        styles.input(draft)
        val bar = line().apply { setPaddingRelative(dp(12), 0, 0, 0) }
        val source = label("引用 林溪：今晚有空去河边走走吗？", 14f).apply {
            gravity = Gravity.CENTER_VERTICAL
            maxLines = 1
            ellipsize = TextUtils.TruncateAt.END
        }
        val close = ImageView(activity).apply { contentDescription = "取消引用" }
        var cancelled = 0
        var navigated = 0
        close.setOnClickListener { cancelled++; bar.visibility = View.GONE }
        bar.setOnClickListener { navigated++ }
        bar.addView(source, LinearLayout.LayoutParams(0, -1, 1f))
        bar.addView(close, dp(29), -1)
        group.addView(bar, -1, dp(36))
        group.addView(draft, -1, dp(52))
        parent.addView(group, LinearLayout.LayoutParams(-1, -2).apply { topMargin = dp(16) })
        check(draft.requestFocus())
        val before = source.text
        check(ui.composer(bar, source, close))
        check(bar.layoutParams.height == dp(36) && close.layoutParams.width == dp(48))
        check(sample(bar) == p.container && source.currentTextColor == p.text)
        check(source.text === before && source.maxLines == 1 && source.ellipsize == TextUtils.TruncateAt.END)
        check(bar.performClick() && navigated == 1)
        check(close.performClick() && cancelled == 1 && bar.visibility == View.GONE)
        check(draft.text.toString() == "保留的草稿" && draft.selectionStart == 1 && draft.selectionEnd == 3 && draft.hasFocus())
        val oldClose = close.drawable
        check(ui.composer(bar, source, close) && bar.visibility == View.GONE && close.drawable === oldClose)
        check(close.contentDescription == "取消引用")
        bar.visibility = View.VISIBLE
    }

    private fun stock(fill: Int) = object : GradientDrawable() {
        init { setColor(fill); setSize(dp(30), dp(20)) }
        override fun getPadding(out: Rect): Boolean { out.set(1, 2, 3, 4); return true }
    }

    private fun sample(view: View): Int {
        val background = checkNotNull(view.background)
        val oldBounds = Rect(background.bounds)
        val bitmap = Bitmap.createBitmap(dp(132), dp(52), Bitmap.Config.ARGB_8888)
        return try {
            background.setBounds(0, 0, bitmap.width, bitmap.height)
            background.draw(Canvas(bitmap))
            bitmap.getPixel(bitmap.width / 2, bitmap.height / 2)
        } finally {
            background.bounds = oldBounds
            bitmap.recycle()
        }
    }

    private fun textContrast(a: Int, b: Int): Double {
        val l1 = Color.luminance(a).toDouble()
        val l2 = Color.luminance(b).toDouble()
        return (max(l1, l2) + .05) / (min(l1, l2) + .05)
    }
}

internal class FixtureFasterText(context: android.content.Context) : View(context) {
    private var textColors = ColorStateList.valueOf(Color.MAGENTA)
    private var mLinkTextColor: ColorStateList? = null
    fun getTextColors() = textColors
    fun setTextColor(value: ColorStateList) { textColors = value }
    fun setLinkTextColor(value: ColorStateList?) { mLinkTextColor = value }
    fun linkColors() = mLinkTextColor
}

internal class FixtureBlendText(context: android.content.Context) : TextView(context) {
    private var blended = true
    fun s() = blended
    fun setBlendEnable(value: Boolean) { blended = value }
}
