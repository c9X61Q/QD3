package dev.qd3

import android.app.Activity
import android.graphics.Color
import android.util.Log
import android.view.Gravity
import android.view.View
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.ProgressBar
import android.widget.TextView
import dalvik.system.PathClassLoader
import java.io.File
import java.lang.reflect.Executable

internal class GuildRecommendationPagingProbe(private val activity: Activity, private val styles: Styles) {
    private val ui = GuildRecommendationPagingStyles(styles)
    private val p = styles.p
    private fun dp(value: Int) = p.dp(value)

    fun show(root: LinearLayout) {
        verifyTargets()
        val column = LinearLayout(activity).apply {
            orientation = LinearLayout.VERTICAL
            layoutDirection = View.LAYOUT_DIRECTION_RTL
            setBackgroundColor(p.low)
            setPadding(0, dp(12), 0, dp(12))
        }
        root.addView(column, LinearLayout.LayoutParams(dp(170), -2).apply { gravity = Gravity.CENTER_HORIZONTAL })
        fun heading(text: String) {
            column.addView(TextView(activity).apply {
                this.text = text
                textSize = 16f
                setTextColor(p.text)
                setPaddingRelative(dp(12), dp(12), dp(12), dp(8))
                gravity = Gravity.START
                isAccessibilityHeading = true
            }, -1, -2)
        }
        heading("تحديث")
        val spinner = ImageView(activity).apply {
            setImageDrawable(Symbol(Mark.EXPLORE, p.text, width = dp(24)))
            rotation = 45f
        }
        val art = spinner.drawable
        column.addView(spinner, LinearLayout.LayoutParams(dp(24), dp(24)).apply { gravity = Gravity.CENTER })
        ui.refresh(spinner)
        check(spinner.rotation == 45f && spinner.drawable === art && spinner.imageTintList?.defaultColor == p.primary)
        val replacement = Symbol(Mark.EXPLORE, p.text, width = dp(24))
        spinner.setImageDrawable(replacement)
        check(spinner.drawable === replacement && spinner.imageTintList?.defaultColor == p.primary)
        heading("تحميل")
        val loading = Footer()
        column.addView(loading.root, -1, -2)
        loading.text.text = "جارٍ تحميل المزيد من القنوات"
        check(ui.progress(loading.root))
        heading("خطأ")
        val error = Footer()
        column.addView(error.root, -1, -2)
        error.text.text = "تعذر تحميل المزيد من القنوات"
        error.meter.visibility = View.GONE
        check(ui.progress(error.root))
        heading("نهاية")
        val end = Footer()
        column.addView(end.root, -1, -2)
        val terminal = FrameLayout(activity)
        val caption = TextView(activity).apply {
            id = Target.MY_GUILD_FOOTER_LABEL
            text = "لا توجد قنوات أخرى"
        }
        terminal.addView(caption, FrameLayout.LayoutParams(-1, dp(45)))
        end.end.addView(terminal, FrameLayout.LayoutParams(-1, dp(75)))
        end.end.visibility = View.VISIBLE
        end.area.visibility = View.GONE
        check(ui.terminal(terminal))
        val summary = caption.text
        root.post {
            check(loading.meter.width == dp(24) && loading.meter.isIndeterminate)
            check(loading.meter.indeterminateTintList?.defaultColor == p.primary)
            check(loading.text.currentTextColor == p.muted && error.meter.visibility == View.GONE)
            check(loading.meter.left > loading.text.left)
            check(error.text.layout.height <= error.text.height && loading.text.layout.height <= loading.text.height)
            check(end.area.visibility == View.GONE && caption.isShown)
            check(caption.width <= terminal.width && caption.layout.height <= caption.height - caption.paddingTop - caption.paddingBottom)
            end.end.visibility = View.GONE
            check(ui.terminal(terminal) && !caption.isShown)
            end.end.visibility = View.VISIBLE
            loading.area.visibility = View.GONE
            check(ui.progress(loading.root) && loading.area.visibility == View.GONE)
            loading.area.visibility = View.VISIBLE
            error.text.setTextColor(Color.MAGENTA)
            check(ui.progress(error.root) && error.text.currentTextColor == p.muted && error.meter.visibility == View.GONE)
            check(caption.text === summary && spinner.drawable === replacement)
            Log.i("QD3Probe", "PASS Guild recommendation paging night=${p.night} font=${activity.resources.configuration.fontScale}")
        }
    }

    private inner class Footer {
        val root = FrameLayout(activity)
        val area = LinearLayout(activity).apply {
            id = Target.GUILD_RECOMMEND_PROGRESS_BODY
            gravity = Gravity.CENTER
        }
        val end = FrameLayout(activity).apply { id = Target.GUILD_RECOMMEND_PROGRESS_END; visibility = View.GONE }
        val meter = ProgressBar(activity).apply { id = Target.MY_GUILD_FOOTER_PROGRESS; isIndeterminate = true }
        val text = TextView(activity).apply {
            id = Target.MY_GUILD_FOOTER_LABEL
            setTextColor(Color.MAGENTA)
        }
        init {
            area.addView(meter, LinearLayout.LayoutParams(dp(19), dp(19)).apply { rightMargin = dp(10) })
            area.addView(text, -2, -2)
            root.addView(area, FrameLayout.LayoutParams(-1, dp(60)))
            root.addView(end, -1, -2)
        }
    }

    private fun verifyTargets() {
        val pm = activity.packageManager
        val r = pm.getResourcesForApplication(Target.PACKAGE)
        val ids = mapOf(Target.GUILD_RECOMMEND_CONTENT to "i30", Target.GUILD_RECOMMEND_SPLIT to "tbu",
            Target.GUILD_RECOMMEND_PROGRESS_BODY to "lp1", Target.GUILD_RECOMMEND_PROGRESS_END to "qy2",
            Target.MY_GUILD_FOOTER_PROGRESS to "lz7", Target.MY_GUILD_FOOTER_LABEL to "kbr",
            0x7f0d0983 to "dhq", 0x7f0d23ac to "h0v", 0x7f121cf0 to "zkg")
        ids.forEach { (id, name) -> check(r.getResourceEntryName(id) == name) }
        val info = pm.getApplicationInfo(Target.PACKAGE, 0)
        val loader = PathClassLoader((listOf(info.sourceDir) + info.splitSourceDirs.orEmpty())
            .joinToString(File.pathSeparator), ClassLoader.getSystemClassLoader())
        val hooks = linkedSetOf<String>()
        GuildRecommendationPaging(object : Bridge {
            override fun after(method: Executable, argumentIndex: Int, callback: After) {
                check(method.declaringClass.classLoader === loader && argumentIndex == 0)
                check(hooks.add(method.declaringClass.simpleName + "." + method.name))
            }
            override fun beforeKey(method: Executable, callback: Keys) = error("Unexpected key hook")
        }, loader) { styles }.install()
        check(hooks == setOf("BlockContainer.setRefreshHeader", "PullLoadMoreAdapter.setCustomNoMoreDataView",
            "PullLoadMoreAdapter.onBindProgressViewHolder", "GuildNewRecommendFragment.onPostThemeChanged"))
        Log.i("QD3Probe", "PASS Guild recommendation paging targets ${ids.size} resources and ${hooks.size} hooks")
    }
}
