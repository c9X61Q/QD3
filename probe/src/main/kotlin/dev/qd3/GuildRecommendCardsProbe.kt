package dev.qd3

import android.app.Activity
import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.drawable.ColorDrawable
import android.graphics.drawable.RippleDrawable
import android.os.SystemClock
import android.text.SpannableString
import android.text.Spanned
import android.text.style.ImageSpan
import android.util.Log
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.view.ViewGroup
import android.view.ViewTreeObserver
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import dalvik.system.PathClassLoader
import java.io.File
import java.lang.reflect.Executable

internal class GuildRecommendCardsProbe(private val activity: Activity, private val styles: Styles) {
    private val p = styles.p
    private fun dp(value: Int) = p.dp(value)

    fun show(root: LinearLayout, narrow: Boolean) {
        val loader = verifyTargets()
        val type = loader.loadClass("androidx.constraintlayout.widget.ConstraintLayout").asSubclass(ViewGroup::class.java)
        val ui = GuildRecommendCardStyles(styles, GuildCardConstraints(loader))
        val page = LinearLayout(activity).apply {
            orientation = LinearLayout.VERTICAL
            layoutDirection = if (narrow) View.LAYOUT_DIRECTION_RTL else View.LAYOUT_DIRECTION_LTR
            isFocusableInTouchMode = true
        }
        root.addView(page, LinearLayout.LayoutParams(if (narrow) dp(264) else -1, -1).apply {
            gravity = Gravity.CENTER_HORIZONTAL
        })
        page.addView(TextView(activity).apply {
            text = if (narrow) "اكتشف القنوات" else "发现频道"
            textSize = 22f
            setTextColor(p.text)
            setPaddingRelative(dp(16), dp(16), dp(16), dp(16))
        }, -1, -2)
        val panes = LinearLayout(activity)
        page.addView(panes, LinearLayout.LayoutParams(-1, 0, 1f))
        panes.addView(TextView(activity).apply {
            text = if (narrow) "الفنون" else "为你推荐"
            setTextColor(p.onSecondaryContainer)
            setBackgroundColor(p.low)
            setPaddingRelative(dp(12), dp(16), dp(8), 0)
        }, dp(if (narrow) 98 else 92), -1)
        val scroll = ScrollView(activity).apply { isFillViewport = true }
        panes.addView(scroll, LinearLayout.LayoutParams(0, -1, 1f))
        val list = LinearLayout(activity).apply { orientation = LinearLayout.VERTICAL }
        scroll.addView(list, -1, -2)

        val first = Card(type, narrow, photo = true, tagged = true)
        val second = Card(type, narrow, photo = false, tagged = false)
        val third = Card(type, narrow, photo = true, tagged = true)
        var rowPresses = 0
        var actionPresses = 0
        first.root.setOnClickListener { rowPresses++ }
        first.action.setOnClickListener { actionPresses++ }
        third.action.isEnabled = false
        for (fixture in listOf(first, second, third)) {
            val body = checkNotNull(ui.card(fixture.root))
            fixture.body = body
            list.addView(fixture.root, LinearLayout.LayoutParams(-1, -2))
            ui.action(fixture.action, fixture === second)
        }
        second.action.text = if (narrow) "انتقل إلى القناة" else "去频道"
        page.requestFocus()
        root.afterLayout {
            for (fixture in listOf(first, second, third)) assertCard(fixture, narrow)
            check(first.tag.isShown && first.body.flow.height > 0)
            check(second.alt.visibility == View.GONE && second.body.flow.height == 0)
            check(second.summary.isShown && second.cover.drawable == null)
            check(first.action.background.current is RippleDrawable && first.action.currentTextColor == p.onSecondaryContainer)
            check(renderCenter(first.action) == p.secondaryContainer)
            check(second.action.currentTextColor == p.primary && renderCenter(second.action) == Color.TRANSPARENT)
            check(third.action.background.current !is RippleDrawable)
            check(renderCenter(third.action) == mix(p.container, p.text, .12f))
            val title = first.title.text
            first.root.tap(first.cover, cancel = true)
            first.root.tap(first.cover)
            first.root.tap(first.action, cancel = true)
            first.root.tap(first.action)
            root.post {
                check(rowPresses == 1 && actionPresses == 1)
                first.action.isEnabled = false
                first.root.tap(first.action)
                root.post {
                    check(rowPresses == 1 && actionPresses == 1)
                    first.action.isEnabled = true
                    first.action.text = if (narrow) "انتقل إلى القناة" else "去频道"
                    ui.action(first.action, member = true)
                    check(first.action.currentTextColor == p.primary)
                    check(renderCenter(first.action) == Color.TRANSPARENT)
                    val art = ColorDrawable(p.tertiaryContainer)
                    first.cover.setImageDrawable(art)
                    first.alt.visibility = View.INVISIBLE
                    first.summary.visibility = View.VISIBLE
                    val background = first.root.background
                    check(ui.card(first.root) === first.body && first.root.background === background)
                    check(first.title.text === title && first.alt.visibility == View.INVISIBLE)
                    check(first.cover.drawable === art)
                    scroll.scrollTo(0, dp(80))
                    root.afterLayout {
                        // The real holder posts an ellipsis check for the second tag.
                        val alt = first.alt
                        check(alt.layout.width > 0)
                        if (alt.layout.getEllipsisCount(0) == 0) alt.visibility = View.VISIBLE
                        first.summary.visibility = View.GONE
                        first.root.tap(first.action)
                        root.post {
                            check(rowPresses == 1 && actionPresses == 2)
                            first.root.background = ColorDrawable(Color.MAGENTA)
                            first.action.background = ColorDrawable(Color.MAGENTA)
                            check(ui.card(first.root) === first.body)
                            ui.action(first.action, member = false)
                            first.action.text = if (narrow) "انضم إلى القناة" else "加入"
                            scroll.scrollTo(0, 0)
                            root.afterLayout {
                                assertCard(first, narrow)
                                check(first.title.text === title && first.cover.drawable === art)
                                check(first.action.currentTextColor == p.onSecondaryContainer &&
                                    renderCenter(first.action) == p.secondaryContainer)
                                Log.i("QD3Probe", "PASS Guild recommendation cards narrow=$narrow night=${p.night} font=${activity.resources.configuration.fontScale}")
                            }
                        }
                    }
                }
            }
        }
    }

    private inner class Card(type: Class<out ViewGroup>, narrow: Boolean, photo: Boolean, tagged: Boolean) {
        val root = type.getConstructor(Context::class.java).newInstance(activity)
        val cover = ImageView(activity).apply {
            id = Target.MY_GUILD_RECOMMEND_COVER
            if (photo) setImageDrawable(ColorDrawable(p.primaryContainer))
            contentDescription = if (narrow) "صورة القناة" else "频道封面"
        }
        val title = TextView(activity).apply {
            id = Target.MY_GUILD_RECOMMEND_NAME
            val caption = if (narrow) "التصوير الفوتوغرافي والفنون " else "摄影与视觉创作交流 "
            val span = SpannableString(caption)
            val badge = checkNotNull(activity.getDrawable(android.R.drawable.star_on)).mutate().apply {
                setTint(p.primary)
                setBounds(0, 0, dp(14), dp(14))
            }
            span.setSpan(ImageSpan(badge, ImageSpan.ALIGN_BASELINE), caption.length - 1, caption.length,
                Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
            text = span
            maxLines = 2
        }
        val tag = TextView(activity).apply {
            id = Target.GUILD_RECOMMEND_CARD_LABEL
            text = if (narrow) "فن وإبداع" else "摄影作品"
            visibility = if (tagged) View.VISIBLE else View.GONE
        }
        val alt = TextView(activity).apply {
            id = Target.GUILD_RECOMMEND_CARD_LABEL_ALT
            text = if (narrow) "مشاركة أسبوعية في المجتمع" else "每周影像交流"
            setSingleLine(true)
            visibility = if (tagged) View.VISIBLE else View.GONE
        }
        val summary = TextView(activity).apply {
            id = Target.GUILD_RECOMMEND_CARD_SUMMARY
            text = if (narrow) "مساحة لمشاركة التجارب والأعمال الجديدة" else "每周分享作品、技巧和创作灵感。"
            visibility = if (tagged) View.GONE else View.VISIBLE
            setSingleLine(true)
        }
        val action = TextView(activity).apply {
            id = Target.GUILD_RECOMMEND_CARD_ACTION
            text = if (narrow) "انضم إلى القناة" else "加入"
            setSingleLine(true)
            isClickable = true
            isFocusable = true
        }
        lateinit var body: GuildRecommendCardBody
        init {
            val labels = LinearLayout(activity)
            labels.addView(tag, -2, -2)
            labels.addView(alt, -2, -2)
            root.addView(cover, dp(48), dp(48))
            root.addView(title, -2, -2)
            root.addView(labels, 0, -2)
            root.addView(summary, 0, -2)
            root.addView(action, dp(60), -2)
        }
    }

    private fun assertCard(fixture: Card, narrow: Boolean) {
        val (cover, title, action) = Triple(fixture.cover, fixture.title, fixture.action)
        val body = fixture.body
        check(body.width > dp(100) && body.bottom + fixture.root.paddingBottom <= fixture.root.height)
        check(cover.width == dp(48) && cover.height == dp(48) && cover.clipToOutline)
        if (narrow) {
            check(title.top >= cover.bottom && title.width == body.width && action.left == 0)
        } else {
            check(title.left >= cover.right && action.right == body.width)
        }
        check(action.top >= title.bottom && action.top >= body.flow.bottom)
        if (fixture.summary.visibility == View.VISIBLE) check(action.top >= fixture.summary.bottom)
        check(action.width >= dp(48) && action.height >= dp(48))
        for (label in listOf(title, fixture.tag, fixture.alt, fixture.summary, action)) {
            if (label.visibility == View.GONE) continue
            val lines = checkNotNull(label.layout)
            check(lines.height <= label.height - label.paddingTop - label.paddingBottom)
            check(label.left >= 0 && label.right <= body.width && lines.width > 0)
        }
    }

    private fun verifyTargets(): ClassLoader {
        val pm = activity.packageManager
        val r = pm.getResourcesForApplication(Target.PACKAGE)
        val resources = mapOf(
            Target.MY_GUILD_RECOMMEND_COVER to "s4h", Target.MY_GUILD_RECOMMEND_NAME to "t43",
            Target.GUILD_RECOMMEND_CARD_ACTION to "dzc", Target.GUILD_RECOMMEND_CARD_SUMMARY to "t5v",
            Target.GUILD_RECOMMEND_CARD_LABEL to "3ho", Target.GUILD_RECOMMEND_CARD_LABEL_ALT to "3hp",
            Target.GUILD_RECOMMEND_GO_LABEL to "z_1", Target.MY_GUILD_JOIN_LABEL to "0bp",
            Target.GUILD_RECOMMEND_CONTENT to "i30", 0x7f0d0cd9 to "e4t"
        )
        resources.forEach { (id, name) -> check(r.getResourceEntryName(id) == name) }
        val info = pm.getApplicationInfo(Target.PACKAGE, 0)
        val loader = PathClassLoader((listOf(info.sourceDir) + info.splitSourceDirs.orEmpty())
            .joinToString(File.pathSeparator), ClassLoader.getSystemClassLoader())
        val hooks = linkedSetOf<String>()
        GuildRecommendCards(object : Bridge {
            override fun after(method: Executable, argumentIndex: Int, callback: After) {
                check(method.declaringClass.classLoader === loader && argumentIndex == 0)
                check(hooks.add(method.declaringClass.simpleName + "." + method.name))
            }
            override fun beforeKey(method: Executable, callback: Keys) = error("Unexpected key hook")
        }, loader) { styles }.apply {
            installCards()
            installList()
        }
        check(hooks == setOf("MyViewHolder.q", "MyViewHolder.t", "QUIButton.m",
            "GuildNewRecommendFragment.onPostThemeChanged", "GuildRecommendContent.onInitView"))
        Log.i("QD3Probe", "PASS Guild recommendation card targets ${resources.size} resources and ${hooks.size} hooks")
        return loader
    }

    private fun renderCenter(view: View): Int {
        val drawable = view.background
        val bitmap = Bitmap.createBitmap(view.width, view.height, Bitmap.Config.ARGB_8888)
        return try {
            drawable.setBounds(0, 0, view.width, view.height)
            drawable.jumpToCurrentState()
            drawable.draw(Canvas(bitmap))
            bitmap.getPixel(view.width / 2, view.height / 2)
        } finally {
            bitmap.recycle()
        }
    }

    private fun View.afterLayout(run: () -> Unit) {
        viewTreeObserver.addOnPreDrawListener(object : ViewTreeObserver.OnPreDrawListener {
            override fun onPreDraw(): Boolean {
                viewTreeObserver.removeOnPreDrawListener(this)
                post(run)
                return true
            }
        })
        invalidate()
    }

    private fun View.tap(target: View, cancel: Boolean = false) {
        val child = IntArray(2).also(target::getLocationOnScreen)
        val row = IntArray(2).also(this::getLocationOnScreen)
        val now = SystemClock.uptimeMillis()
        for (action in intArrayOf(MotionEvent.ACTION_DOWN, if (cancel) MotionEvent.ACTION_CANCEL else MotionEvent.ACTION_UP)) {
            val event = MotionEvent.obtain(now, now, action,
                child[0] - row[0] + target.width / 2f, child[1] - row[1] + target.height / 2f, 0)
            try { dispatchTouchEvent(event) } finally { event.recycle() }
        }
    }
}
