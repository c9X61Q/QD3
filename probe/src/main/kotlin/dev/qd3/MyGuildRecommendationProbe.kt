package dev.qd3

import android.annotation.SuppressLint
import android.app.Activity
import android.graphics.Rect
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
import android.view.ViewGroup.LayoutParams.MATCH_PARENT
import android.view.ViewGroup.LayoutParams.WRAP_CONTENT
import android.widget.Button
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.RelativeLayout
import android.widget.TextView
import dalvik.system.PathClassLoader
import java.io.File
import java.lang.reflect.Executable

internal class MyGuildRecommendationProbe(private val activity: Activity, styles: Styles) {
    private val p = styles.p
    private val ui = MyGuildRecommendationStyles(styles)
    private val qq by lazy { activity.packageManager.getResourcesForApplication(Target.PACKAGE) }
    private fun dp(n: Int) = p.dp(n)

    private fun verifyTargets() {
        val ids = mapOf(
            Target.MY_GUILD_RECOMMEND_COVER to "s4h", Target.MY_GUILD_RECOMMEND_DETAILS to "o5f",
            Target.MY_GUILD_RECOMMEND_NAME to "t43", Target.MY_GUILD_RECOMMEND_SUMMARY to "s8g",
            Target.MY_GUILD_RECOMMEND_TAGS to "te7", Target.MY_GUILD_RECOMMEND_ACTION to "v3h",
            Target.MY_GUILD_RECOMMEND_MORE to "wnr", Target.MY_GUILD_JOIN_LABEL to "0bp",
            0x7f121b49 to "z_1", 0x7f0d0c3f to "e0n", 0x7f0d0c40 to "e0o",
            0x7f083d1f to "qui_chevron_right_icon_primary_light"
        )
        ids.forEach { (id, name) -> check(qq.getResourceEntryName(id) == name) }
        val info = activity.packageManager.getApplicationInfo(Target.PACKAGE, 0)
        val path = (listOf(info.sourceDir) + info.splitSourceDirs.orEmpty()).joinToString(File.pathSeparator)
        val loader = PathClassLoader(path, ClassLoader.getSystemClassLoader())
        val hooks = linkedMapOf<String, Int>()
        val bridge = object : Bridge {
            override fun after(method: Executable, argumentIndex: Int, callback: After) {
                check(method.declaringClass.classLoader === loader)
                check(hooks.put(method.declaringClass.simpleName + "." + method.name, argumentIndex) == null)
            }
            override fun beforeKey(method: Executable, callback: Keys) = error("Unexpected key hook")
        }
        MyGuild(bridge, loader) { Styles(p) }.apply {
            installRecommendationHeader()
            installRecommendationItem()
            installRecommendationActionUpdates()
        }
        check(hooks == mapOf("MyGuildRecommendTitleDelegate.c" to 0, "MyGuildRecommendTitleDelegate.i" to 1,
            "MyGuildRecommendItemDelegate.c" to 0, "MyGuildRecommendItemDelegate.i" to 1,
            "MyGuildRecommendItemDelegate.p" to 1))
        val tag = loader.loadClass("com.tencent.biz.qui.quitagview.QUITagView")
        check(RelativeLayout::class.java.isAssignableFrom(tag))
        Log.i("QD3Probe", "PASS My Guild recommendations targets ${ids.size} resources and ${hooks.size} hooks")
    }

    private fun label(textValue: CharSequence, idValue: Int = View.NO_ID) = TextView(activity).apply {
        id = idValue
        text = textValue
        textSize = 17f
    }

    @SuppressLint("ResourceType") // Verified QQ drawable from the local target APK.
    private inner class SectionTitle {
        val row = FrameLayout(activity)
        val more = FrameLayout(activity).apply { id = Target.MY_GUILD_RECOMMEND_MORE }
        val title = label("发现频道")
        val text = label("更多")
        var taps = 0

        init {
            row.addView(ImageView(activity).apply { setBackgroundColor(p.divider) },
                FrameLayout.LayoutParams(MATCH_PARENT, dp(1)))
            row.addView(title, FrameLayout.LayoutParams(WRAP_CONTENT, WRAP_CONTENT))
            row.addView(more, FrameLayout.LayoutParams(dp(68), dp(30), Gravity.END))
            more.addView(text, FrameLayout.LayoutParams(WRAP_CONTENT, WRAP_CONTENT))
            more.addView(ImageView(activity).apply { setImageDrawable(qq.getDrawable(0x7f083d1f, null)) },
                FrameLayout.LayoutParams(dp(16), dp(16)))
            more.setOnClickListener { taps++ }
            check(ui.header(row))
            val count = row.childCount
            check(ui.header(row) && row.childCount == count)
        }
    }

    private inner class Item(title: String, val join: Boolean, withTags: Boolean, showCover: Boolean) {
        val row = FrameLayout(activity)
        val action = Button(activity).apply {
            id = Target.MY_GUILD_RECOMMEND_ACTION
            isAllCaps = false
            text = if (join) "加入" else "去频道"
            contentDescription = text
        }
        val summary = label("分享作品、获取灵感，也可以看看大家的问题。", Target.MY_GUILD_RECOMMEND_SUMMARY)
        val span = ImageSpan(Symbol(Mark.FORUM, p.primary, width = dp(14)).apply {
            setBounds(0, 0, dp(14), dp(14))
        })
        val name = label(SpannableString("$title ").apply {
            setSpan(span, length - 1, length, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
        }, Target.MY_GUILD_RECOMMEND_NAME)
        val cover = ImageView(activity).apply {
            id = Target.MY_GUILD_RECOMMEND_COVER
            if (showCover) setImageDrawable(Symbol(Mark.EXPLORE, p.primary, width = dp(32)))
        }
        val details = LinearLayout(activity).apply {
            id = Target.MY_GUILD_RECOMMEND_DETAILS
            orientation = LinearLayout.VERTICAL
        }
        val tags = LinearLayout(activity).apply { id = Target.MY_GUILD_RECOMMEND_TAGS }
        val nativeTags = ArrayList<View>()
        var rowTaps = 0
        var actionTaps = 0

        init {
            details.addView(name)
            details.addView(summary)
            details.addView(tags)
            row.addView(cover, FrameLayout.LayoutParams(dp(48), dp(48)))
            row.addView(details, FrameLayout.LayoutParams(MATCH_PARENT, MATCH_PARENT))
            row.addView(action, FrameLayout.LayoutParams(dp(60), dp(29), Gravity.END))
            row.setOnClickListener { rowTaps++ }
            action.setOnClickListener { actionTaps++ }
            summary.visibility = if (withTags) View.GONE else View.VISIBLE
            tags.visibility = if (withTags) View.VISIBLE else View.GONE
            if (withTags) for (s in listOf("户外摄影", "作品交流与技巧", "城市漫步", "周末出行", "新手入门")) addTag(s)
            val image = cover.drawable
            check(ui.item(row)?.second === action)
            check(row.childCount == 1 && cover.drawable === image && cover.clipToOutline)
            ui.action(action, join)
            check((name.text as Spanned).getSpans(0, name.length(), ImageSpan::class.java).single() === span)
            check(action.background is RippleDrawable)
        }

        fun addTag(text: String) {
            val tag = RelativeLayout(activity)
            val inner = LinearLayout(activity).apply { gravity = Gravity.CENTER_VERTICAL }
            inner.addView(label(text))
            tag.addView(inner, RelativeLayout.LayoutParams(WRAP_CONTENT, dp(18)).apply {
                addRule(RelativeLayout.CENTER_IN_PARENT)
            })
            tags.addView(tag, LinearLayout.LayoutParams(WRAP_CONTENT, WRAP_CONTENT))
            nativeTags += tag
        }

        fun verifyLayout(narrow: Boolean) {
            check(action.width >= dp(48) && action.height >= dp(48))
            val actionBox = rect(row, action)
            val textBox = rect(row, details)
            check(!Rect.intersects(actionBox, textBox) && actionBox.right <= row.width)
            if (narrow) check(actionBox.top >= textBox.bottom)
            else check(actionBox.top < textBox.bottom && cover.left < details.left)
            if (tags.visibility == View.VISIBLE) {
                val flow = tags.getChildAt(0) as ViewGroup
                check(flow.childCount == nativeTags.size)
                check(nativeTags.map { it.top }.toSet().size >= 2)
                for ((i, tag) in nativeTags.withIndex()) {
                    check(flow.getChildAt(i) === tag && tag.right <= flow.width && tag.left >= 0)
                    val inner = (tag as ViewGroup).getChildAt(0) as LinearLayout
                    val tagLabel = inner.getChildAt(0) as TextView
                    val tagBox = Rect()
                    val labelBox = Rect()
                    check(tag.getGlobalVisibleRect(tagBox) && tagLabel.getGlobalVisibleRect(labelBox) &&
                        tagBox.contains(labelBox) && labelBox.width() == tagLabel.width && tagLabel.width > 0) {
                        "Tag label bounds: tag=$tagBox, label=$labelBox, measured=${tagLabel.width}, rtl=$narrow"
                    }
                }
            }
        }
    }

    fun show(root: LinearLayout, narrow: Boolean) {
        verifyTargets()
        root.addView(label("我的频道").apply {
            textSize = 22f
            setTextColor(p.text)
            setPaddingRelative(dp(24), dp(12), dp(24), dp(16))
        })
        val host = LinearLayout(activity).apply {
            orientation = LinearLayout.VERTICAL
            if (narrow) layoutDirection = View.LAYOUT_DIRECTION_RTL
        }
        root.addView(host, LinearLayout.LayoutParams(if (narrow) dp(275) else MATCH_PARENT,
            WRAP_CONTENT).apply { gravity = Gravity.CENTER_HORIZONTAL })
        val header = SectionTitle()
        val first = Item("光影与城市摄影分享", true, withTags = true, showCover = true)
        val second = Item("周末设计读书会", false, withTags = false, showCover = false)
        for (row in listOf(header.row, first.row, second.row))
            host.addView(row, LinearLayout.LayoutParams(MATCH_PARENT, WRAP_CONTENT))
        host.post {
            val title = rect(header.row, header.title)
            val more = rect(header.row, header.more)
            check(header.more.height >= dp(48) && !Rect.intersects(title, more) && header.text.lineCount == 1)
            first.verifyLayout(narrow)
            second.verifyLayout(narrow)
            check(first.action.currentTextColor == p.onSecondaryContainer)
            check(second.action.currentTextColor == p.primary && second.cover.drawable == null)

            tap(header.row, header.more)
            tap(first.row, first.name)
            tap(first.row, first.action)
            second.action.isEnabled = false
            check(second.action.currentTextColor != p.primary)
            tap(second.row, second.action)
            host.post {
                check(header.taps == 1 && first.rowTaps == 1 && first.actionTaps == 1 && second.actionTaps == 0)
                second.action.isEnabled = true
                first.action.text = "去频道"
                ui.action(first.action, false)
                check(first.action.currentTextColor == p.primary)
                first.tags.removeAllViews()
                first.nativeTags.clear()
                for (s in listOf("电影摄影", "长曝光入门", "旅拍练习", "风格分享", "胶片入门")) first.addTag(s)
                ui.item(first.row)
                check(first.row.findViewById<View>(Target.MY_GUILD_RECOMMEND_ACTION) === first.action)
                first.action.text = "加入"
                ui.action(first.action, true)
                first.row.post {
                    check(first.tags.getChildAt(0) is ViewGroup && first.row.childCount == 1)
                    Log.i("QD3Probe", "PASS My Guild recommendations narrow=$narrow night=${p.night} font=${activity.resources.configuration.fontScale}")
                }
            }
        }
    }

    private fun rect(row: FrameLayout, target: View) = Rect(0, 0, target.width, target.height).also {
        row.offsetDescendantRectToMyCoords(target, it)
    }

    private fun tap(row: FrameLayout, target: View) {
        val box = rect(row, target)
        val time = SystemClock.uptimeMillis()
        for (action in listOf(MotionEvent.ACTION_DOWN, MotionEvent.ACTION_UP)) {
            MotionEvent.obtain(time, time, action, box.exactCenterX(), box.exactCenterY(), 0).also {
                row.dispatchTouchEvent(it)
                it.recycle()
            }
        }
    }
}
