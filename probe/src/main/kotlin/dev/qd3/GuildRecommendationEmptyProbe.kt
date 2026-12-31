package dev.qd3

import android.app.Activity
import android.content.res.Configuration
import android.graphics.Color
import android.graphics.drawable.GradientDrawable
import android.util.Log
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.view.ViewGroup
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.TextView
import dalvik.system.PathClassLoader
import java.io.File
import java.lang.reflect.Executable

internal class GuildRecommendationEmptyProbe(private val activity: Activity, private val styles: Styles) {
    private val ui = GuildRecommendationEmptyStyles(styles)
    private val p = styles.p

    fun show(root: LinearLayout, narrow: Boolean) {
        verifyTargets()
        val statusTitle = if (narrow) "لا توجد قنوات مقترحة لهذه الفئة" else "暂无推荐频道"
        val hint = if (narrow) "اسحب لأسفل لتحديث الاقتراحات" else "尝试下拉刷新"
        val content = LinearLayout(activity).apply {
            orientation = LinearLayout.VERTICAL
            layoutDirection = if (narrow) View.LAYOUT_DIRECTION_RTL else View.LAYOUT_DIRECTION_LTR
            setBackgroundColor(p.surface)
        }
        root.addView(content, LinearLayout.LayoutParams(if (narrow) p.dp(158) else -1, -2)
            .apply { gravity = Gravity.CENTER_HORIZONTAL })
        content.addView(TextView(activity).apply {
            text = if (narrow) "اكتشف القنوات" else "发现频道"
            textSize = 22f
            setTextColor(p.text)
            setPaddingRelative(p.dp(12), p.dp(8), p.dp(12), p.dp(8))
        }, -1, -2)
        val row = FrameLayout(activity)
        val progress = LinearLayout(activity).apply {
            id = Target.GUILD_RECOMMEND_PROGRESS_BODY
            visibility = View.GONE
        }
        val failure = TextView(activity).apply { text = "加载失败"; setTextColor(Color.MAGENTA) }
        progress.addView(failure)
        val end = FrameLayout(activity).apply {
            id = Target.GUILD_RECOMMEND_PROGRESS_END
            visibility = View.GONE
            addView(TextView(activity).apply { text = "暂无更多" })
        }
        row.addView(progress, -1, -2)
        row.addView(end, -1, -2)
        content.addView(row, -1, -2)

        fun result(success: Boolean, last: Boolean, empty: Boolean): Boolean {
            val title = statusTitle.takeIf { showEmptyRecommendation(success, last, empty) }
            return ui.show(row, title, hint)
        }

        // Exercise response transitions and ensure the two native footer views are never replaced.
        check(!result(true, false, true) && row.childCount == 2)
        check(result(true, true, true) && row.childCount == 3)
        check(!result(true, false, true) && row.childCount == 2)
        check(result(true, true, true))
        check(!result(false, true, true) && row.childCount == 2)
        progress.visibility = View.VISIBLE
        check(!result(true, true, true) && failure.currentTextColor == Color.MAGENTA)
        check(row.childCount == 2 && progress.visibility == View.VISIBLE)
        progress.visibility = View.GONE
        end.visibility = View.VISIBLE
        check(!result(true, true, false) && row.childCount == 2)
        check(!result(true, true, true) && end.visibility == View.VISIBLE)
        end.visibility = View.GONE
        check(result(true, true, true))
        val panel = row.getChildAt(2) as ViewGroup
        val title = panel.getChildAt(1) as TextView
        val caption = panel.getChildAt(2) as TextView
        check(result(true, true, true) && row.getChildAt(2) === panel)
        val alternate = activity.createConfigurationContext(Configuration(activity.resources.configuration).apply {
            uiMode = (uiMode and Configuration.UI_MODE_NIGHT_MASK.inv()) or
                (if (p.night) Configuration.UI_MODE_NIGHT_NO else Configuration.UI_MODE_NIGHT_YES)
        })
        val alternateStyle = Styles(Palette(alternate.resources))
        check(GuildRecommendationEmptyStyles(alternateStyle).show(row, statusTitle, hint))
        check(title.currentTextColor == alternateStyle.p.text && row.getChildAt(2) === panel)
        check(result(true, true, true))
        root.post {
            check(title.isAccessibilityHeading && panel.getChildAt(0).importantForAccessibility == View.IMPORTANT_FOR_ACCESSIBILITY_NO)
            check(!panel.isClickable && !row.isClickable)
            check(title.currentTextColor == p.text && caption.currentTextColor == p.muted)
            check((panel.background as GradientDrawable).color?.defaultColor == p.container)
            check(title.text == statusTitle && caption.text == hint)
            check(title.layout.height <= title.height && caption.layout.height <= caption.height)
            check(panel.width <= row.width && panel.height > p.dp(108))
            if (narrow && activity.resources.configuration.fontScale >= 1.5f) check(title.lineCount > 1)
            val event = MotionEvent.obtain(0, 0, MotionEvent.ACTION_DOWN, row.width / 2f, row.height / 2f, 0)
            check(!row.dispatchTouchEvent(event))
            event.recycle()
            check(progress.visibility == View.GONE && end.visibility == View.GONE)
            Log.i("QD3Probe", "PASS Guild recommendation empty narrow=$narrow night=${p.night} font=${activity.resources.configuration.fontScale}")
        }
    }

    private fun verifyTargets() {
        val pm = activity.packageManager
        val qq = pm.getResourcesForApplication(Target.PACKAGE)
        val ids = mapOf(
            Target.GUILD_RECOMMEND_CONTENT to "i30", Target.GUILD_RECOMMEND_SPLIT to "tbu",
            Target.GUILD_RECOMMEND_STATUS to "34h", Target.GUILD_RECOMMEND_PROGRESS_BODY to "lp1",
            Target.GUILD_RECOMMEND_PROGRESS_END to "qy2", Target.GUILD_RECOMMEND_EMPTY_TITLE to "04k",
            Target.GUILD_RECOMMEND_REFRESH_HINT to "psp"
        )
        ids.forEach { (id, name) -> check(qq.getResourceEntryName(id) == name) }
        check(qq.getText(Target.GUILD_RECOMMEND_EMPTY_TITLE).isNotBlank())
        check(qq.getText(Target.GUILD_RECOMMEND_REFRESH_HINT).isNotBlank())
        val info = pm.getApplicationInfo(Target.PACKAGE, 0)
        val loader = PathClassLoader((listOf(info.sourceDir) + info.splitSourceDirs.orEmpty())
            .joinToString(File.pathSeparator), ClassLoader.getSystemClassLoader())
        val hooks = linkedSetOf<String>()
        GuildRecommendationEmpty(object : Bridge {
            override fun after(method: Executable, argumentIndex: Int, callback: After) {
                check(method.declaringClass.classLoader === loader && argumentIndex == 0)
                check(hooks.add(method.declaringClass.name.substringAfterLast('.') + "." + method.name))
            }
            override fun beforeKey(method: Executable, callback: Keys) = error("Unexpected key hook")
        }, loader) { styles }.install()
        check(hooks == setOf("GuildRecommendContent\$onInitView\$2.invoke", "PullLoadMoreAdapter.onBindProgressViewHolder",
            "BlockMerger.onRefresh", "GuildRecommendContent.handleBroadcastMessage",
            "GDiscoveryStatusView.d", "GuildNewRecommendFragment.onPostThemeChanged")) { hooks }
        Log.i("QD3Probe", "PASS Guild recommendation empty targets ${ids.size} resources and ${hooks.size} hooks")
    }
}
