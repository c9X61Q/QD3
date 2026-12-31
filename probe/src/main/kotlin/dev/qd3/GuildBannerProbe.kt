package dev.qd3

import android.app.Activity
import android.graphics.Color
import android.graphics.drawable.ColorDrawable
import android.util.Log
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.view.ViewGroup
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.RelativeLayout
import android.widget.ScrollView
import android.widget.TextView
import dalvik.system.PathClassLoader
import java.io.File
import java.lang.reflect.Executable

internal class GuildBannerProbe(private val activity: Activity, private val style: Styles) {
    private val p = style.p
    private fun dp(value: Int) = p.dp(value)

    fun show(root: LinearLayout, narrow: Boolean) {
        val loader = verifyHooks()
        val layout = GuildBannerLayout()
        val typography = GuildRecommendCardStyles(style, GuildCardConstraints(loader))
        val scroll = ScrollView(activity)
        root.addView(scroll, -1, -1)
        val list = LinearLayout(activity).apply {
            orientation = LinearLayout.VERTICAL
            layoutDirection = if (narrow) View.LAYOUT_DIRECTION_RTL else View.LAYOUT_DIRECTION_LTR
            setPaddingRelative(dp(16), dp(8), dp(16), dp(16))
        }
        scroll.addView(list, -1, -2)
        val states = listOf(Card(false), Card(true))
        for ((index, card) in states.withIndex()) {
            list.addView(card.row, LinearLayout.LayoutParams(dp(if (narrow) 176 else 312), dp(210)).apply {
                gravity = Gravity.CENTER_HORIZONTAL
                bottomMargin = dp(12)
            })
            check(layout.bind(card.row, style, typography) { card.statusContainer to card.statusText } === card.action)
            typography.action(card.action, member = index == 1)
        }
        root.postDelayed({
            val first = states[0]
            val second = states[1]
            for (card in states) {
                check(card.cover.height == dp(88) && card.scrim.layoutParams.height == dp(88))
                if (card.joined) check(card.scrim.visibility == View.GONE)
                else check(card.scrim.height == card.cover.height)
                check(card.row.height > dp(210) && card.frame.height <= card.row.height)
                check(card.heading.bottom <= card.details.top && card.details.bottom <= card.action.top)
                check(card.action.height >= dp(48) && card.action.bottom <= card.frame.height)
                check(card.title.layout!!.lineCount >= 1)
                check(card.frame.clipToOutline && card.badge.visibility == View.VISIBLE)
                val vertical = narrow || activity.resources.configuration.fontScale >= 1.3f
                check((card.details.orientation == LinearLayout.VERTICAL) == vertical)
                check(card.action.parent === card.frame && card.cover.parent === card.frame)
                check(card.profile.visibility == if (card.joined) View.GONE else View.VISIBLE)
                check(card.status.visibility == if (card.joined) View.VISIBLE else View.INVISIBLE)
                check(card.statusText.currentTextColor == p.primary)
                check(card.statusContainer.layoutParams.height == ViewGroup.LayoutParams.WRAP_CONTENT)
                check(card.tag.currentTextColor == p.onSecondaryContainer)
            }
            check(first.cover.drawable === first.art && second.cover.drawable == null)
            check(first.action.currentTextColor == p.onSecondaryContainer && second.action.currentTextColor == p.primary)
            check(first.badge.text.toString() == "正在热议")
            first.tap(first.cover, MotionEvent.ACTION_CANCEL)
            first.tap(first.cover, MotionEvent.ACTION_UP)
            first.tap(first.action, MotionEvent.ACTION_CANCEL)
            first.tap(first.action, MotionEvent.ACTION_UP)
            root.post {
                check(first.opens == 1 && first.actions == 1)
                first.action.isEnabled = false
                first.tap(first.action, MotionEvent.ACTION_UP)
                root.post {
                    check(first.opens == 1 && first.actions == 1)
                    first.action.isEnabled = true
                    first.action.text = "去频道"
                    first.profile.visibility = View.GONE
                    first.status.visibility = View.VISIBLE
                    check(layout.bind(first.row, style, typography) { first.statusContainer to first.statusText } === first.action)
                    typography.action(first.action, member = true)
                    check(first.action.currentTextColor == p.primary && first.cover.drawable === first.art)
                    check(first.profile.visibility == View.GONE && first.status.visibility == View.VISIBLE)
                    first.action.text = "加入"
                    first.profile.visibility = View.VISIBLE
                    first.status.visibility = View.INVISIBLE
                    typography.action(first.action, member = false)
                    Log.i("QD3Probe", "PASS Guild banner narrow=$narrow night=${p.night} font=${activity.resources.configuration.fontScale}")
                }
            }
        }, 500L)
    }

    private fun verifyHooks(): ClassLoader {
        val pm = activity.packageManager
        val qq = pm.getResourcesForApplication(Target.PACKAGE)
        val expected = mapOf(
            0x7f0d0cd5 to "e4p", Target.GUILD_BANNER_ROW to "2or", Target.GUILD_BANNER_CONTAINER to "b8q",
            Target.GUILD_BANNER_LABEL to "jb7", Target.GUILD_BANNER_COVER to "t7h",
            Target.GUILD_BANNER_SCRIM to "t7i", Target.GUILD_BANNER_ICON_FRAME to "t7k",
            Target.GUILD_BANNER_HEADING to "rwp", Target.GUILD_BANNER_NAME to "t7m",
            Target.GUILD_BANNER_RELATION to "t85", Target.GUILD_BANNER_DETAILS to "t7f",
            Target.GUILD_BANNER_PROFILE to "t7n", Target.GUILD_BANNER_ACTION to "t7x",
            Target.GUILD_BANNER_STATUS to "t7e", Target.GUILD_BANNER_TAG to "t83", Target.GUILD_BANNER_SECOND_TAG to "t84"
        )
        expected.forEach { (id, name) -> check(qq.getResourceEntryName(id) == name) }
        val info = pm.getApplicationInfo(Target.PACKAGE, 0)
        val loader = PathClassLoader((listOf(info.sourceDir) + info.splitSourceDirs.orEmpty()).joinToString(File.pathSeparator),
            ClassLoader.getSystemClassLoader())
        val observed = linkedSetOf<String>()
        val bridge = object : Bridge {
            override fun after(method: Executable, argumentIndex: Int, callback: After) {
                check(method.declaringClass.classLoader === loader)
                check(argumentIndex < method.parameterCount || method.parameterCount == 0)
                check(observed.add(method.name))
            }
            override fun beforeKey(method: Executable, callback: Keys) = error("Unexpected key hook")
        }
        GuildRecommendCards(bridge, loader) { style }.installBannerCards()
        check(observed == setOf("w", "u", "x", "onPostThemeChanged"))
        Log.i("QD3Probe", "PASS Guild banner targets ${expected.size} resources and ${observed.size} hooks")
        return loader
    }

    private inner class Card(val joined: Boolean) {
        private fun label(content: String, key: Int = View.NO_ID) = TextView(activity).apply {
            id = key
            text = content
            setTextColor(Color.MAGENTA)
        }
        private fun params(width: Int, height: Int, below: Int = View.NO_ID) =
            RelativeLayout.LayoutParams(width, height).apply {
                if (below != View.NO_ID) addRule(RelativeLayout.BELOW, below)
            }
        val row = FrameLayout(activity).apply {
            id = Target.GUILD_BANNER_ROW
            setPadding(dp(4), dp(4), dp(4), dp(4))
        }
        val frame = RelativeLayout(activity).apply { id = Target.GUILD_BANNER_CONTAINER }
        val art = ColorDrawable(p.tertiaryContainer)
        val cover = ImageView(activity).apply {
            id = Target.GUILD_BANNER_COVER
            if (!joined) setImageDrawable(art)
        }
        val scrim = View(activity).apply {
            id = Target.GUILD_BANNER_SCRIM
            visibility = if (joined) View.GONE else View.VISIBLE
        }
        val badge = label("正在热议", Target.GUILD_BANNER_LABEL)
        val heading = LinearLayout(activity).apply { id = Target.GUILD_BANNER_HEADING }
        val title = label("周末一起探索社区的设计与手作", Target.GUILD_BANNER_NAME)
        val details = LinearLayout(activity).apply {
            id = Target.GUILD_BANNER_DETAILS
            gravity = Gravity.CENTER_HORIZONTAL
        }
        val profile = label("讨论设计、交流灵感以及分享作品", Target.GUILD_BANNER_PROFILE).apply {
            visibility = if (joined) View.GONE else View.VISIBLE
        }
        val statusText = label("活动进行中")
        val statusContainer = FrameLayout(activity).apply { addView(statusText, -2, dp(18)) }
        val status = FrameLayout(activity).apply {
            id = Target.GUILD_BANNER_STATUS
            visibility = if (joined) View.VISIBLE else View.INVISIBLE
            addView(statusContainer, -2, dp(18))
        }
        val tag = label("社区活动", Target.GUILD_BANNER_TAG).apply {
            visibility = if (joined) View.VISIBLE else View.GONE
        }
        val action = label(if (joined) "去频道" else "加入", Target.GUILD_BANNER_ACTION)
        var opens = 0
        var actions = 0

        init {
            row.addView(frame, -1, -1)
            row.setOnClickListener { opens++ }
            action.setOnClickListener { actions++ }
            frame.addView(cover, params(-1, dp(73)))
            frame.addView(scrim, params(-1, dp(73)))
            frame.addView(badge, params(-2, dp(18)))
            val icon = View(activity).apply { id = Target.GUILD_BANNER_ICON_FRAME }
            frame.addView(icon, params(dp(48), dp(48), cover.id).apply { addRule(RelativeLayout.CENTER_HORIZONTAL) })
            frame.addView(heading, params(-1, -2, icon.id))
            heading.addView(title, LinearLayout.LayoutParams(0, -2, 1f))
            val relation = label("好友也在这里", Target.GUILD_BANNER_RELATION).apply {
                visibility = if (joined) View.GONE else View.VISIBLE
            }
            frame.addView(relation, params(-2, dp(18), heading.id).apply { addRule(RelativeLayout.CENTER_HORIZONTAL) })
            frame.addView(details, params(-1, -2, relation.id))
            details.addView(status, -2, dp(18))
            details.addView(tag, -2, dp(18))
            details.addView(profile, -2, -2)
            frame.addView(action, params(-1, dp(36)).apply { addRule(RelativeLayout.ALIGN_PARENT_BOTTOM) })
        }

        fun tap(view: View, end: Int) {
            val time = android.os.SystemClock.uptimeMillis()
            val x = frame.left + view.left + view.width / 2f
            val y = frame.top + view.top + view.height / 2f
            for (event in listOf(MotionEvent.ACTION_DOWN, end)) {
                val motion = MotionEvent.obtain(time, time, event, x, y, 0)
                row.dispatchTouchEvent(motion)
                motion.recycle()
            }
        }
    }
}
