package dev.qd3

import android.app.Activity
import android.content.Context
import android.graphics.Color
import android.graphics.drawable.ColorDrawable
import android.graphics.drawable.InsetDrawable
import android.graphics.drawable.RippleDrawable
import android.os.SystemClock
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

internal class GuildRecommendProbe(private val activity: Activity, private val styles: Styles) {
    private val ui = GuildRecommendStyles(styles)
    private val p = styles.p
    private fun dp(value: Int) = p.dp(value)

    fun show(root: LinearLayout, narrow: Boolean) {
        val loader = verifyTargets()
        val layout = loader.loadClass("androidx.constraintlayout.widget.ConstraintLayout").asSubclass(ViewGroup::class.java)
        val params = ConstraintParams(loader)
        val place = RecommendPaneConstraints(loader)
        val width = if (narrow) dp(264) else -1
        val shell = RelativeLayout(activity).apply {
            layoutDirection = if (narrow) View.LAYOUT_DIRECTION_RTL else View.LAYOUT_DIRECTION_LTR
            isFocusableInTouchMode = true
        }
        root.addView(shell, LinearLayout.LayoutParams(width, -1).apply { gravity = Gravity.CENTER_HORIZONTAL })
        val bar = RelativeLayout(activity).apply { id = Target.GUILD_SETTINGS_BAR }
        val title = TextView(activity).apply {
            id = Target.GUILD_SETTINGS_TITLE
            text = if (narrow) "اكتشف القنوات" else "发现频道"
            setSingleLine(true)
        }
        var backClicks = 0
        val back = TextView(activity).apply {
            id = Target.GUILD_SETTINGS_BACK
            background = Symbol(Mark.BACK, p.text, width = dp(24))
            contentDescription = if (narrow) "رجوع" else "返回"
            setOnClickListener { backClicks++ }
        }
        bar.addView(title, RelativeLayout.LayoutParams(-2, -1).apply { addRule(RelativeLayout.CENTER_IN_PARENT) })
        bar.addView(back, RelativeLayout.LayoutParams(dp(24), dp(24)).apply {
            addRule(RelativeLayout.ALIGN_PARENT_LEFT)
            addRule(RelativeLayout.CENTER_VERTICAL)
        })
        shell.addView(bar, RelativeLayout.LayoutParams(-1, dp(50)))

        val page = layout.getConstructor(Context::class.java).newInstance(activity)
        shell.addView(page, RelativeLayout.LayoutParams(-1, -1).apply { addRule(RelativeLayout.BELOW, bar.id) })
        val search = RelativeLayout(activity).apply { id = Target.GUILD_RECOMMEND_SEARCH }
        var searches = 0
        val switcher = FrameLayout(activity).apply {
            id = Target.GUILD_RECOMMEND_SEARCH_SWITCHER
            isFocusableInTouchMode = true
            contentDescription = if (narrow) "البحث في القنوات" else "搜索频道"
            setOnClickListener { searches++ }
        }
        val hint = LinearLayout(activity).apply {
            gravity = Gravity.CENTER_VERTICAL
        }
        val icon = ImageView(activity).apply {
            id = Target.GUILD_RECOMMEND_SEARCH_ICON
            setImageDrawable(Symbol(Mark.SEARCH, p.muted, width = dp(24)))
        }
        val word = TextView(activity).apply {
            id = Target.GUILD_RECOMMEND_SEARCH_WORD
            text = if (narrow) "البحث عن قناة" else "搜索感兴趣的频道"
        }
        hint.addView(icon, dp(16), dp(16))
        hint.addView(word, -2, -2)
        switcher.addView(hint, FrameLayout.LayoutParams(-1, -1))
        search.addView(switcher, RelativeLayout.LayoutParams(-1, dp(36)))
        page.addView(search, params.new(0, dp(36), "startToStart" to 0, "endToEnd" to 0, "topToTop" to 0).apply {
            setMargins(dp(16), dp(12), dp(16), 0)
        })

        val split = RelativeLayout(activity).apply { id = Target.GUILD_RECOMMEND_SPLIT }
        val categoryList = ScrollView(activity).apply {
            id = Target.GUILD_RECOMMEND_CATEGORIES
            isFillViewport = true
        }
        val categories = LinearLayout(activity).apply { orientation = LinearLayout.VERTICAL }
        categoryList.addView(categories, -1, -2)
        split.addView(categoryList, RelativeLayout.LayoutParams(dp(82), -1).apply { addRule(RelativeLayout.ALIGN_PARENT_START) })
        val details = LinearLayout(activity).apply {
            id = Target.GUILD_RECOMMEND_CONTENT
            orientation = LinearLayout.VERTICAL
            setPaddingRelative(dp(16), dp(12), dp(16), dp(16))
        }
        val categoryHeading = TextView(activity).apply { setTextColor(p.text); textSize = 18f }
        details.addView(categoryHeading, -1, -2)
        TextView(activity).apply {
            text = if (narrow) "هنا تظهر نتائج الفئة المحددة" else "这里显示所选分类的推荐内容"
            setTextColor(p.muted)
            textSize = 14f
            setPaddingRelative(0, dp(8), 0, 0)
            details.addView(this, -1, -2)
        }
        split.addView(details, RelativeLayout.LayoutParams(-1, -1).apply { addRule(RelativeLayout.END_OF, categoryList.id) })
        page.addView(split, params.new(-1, -1, "topToBottom" to search.id).apply { topMargin = dp(60) })
        val choices = if (narrow) listOf("موصى بها", "فنون إبداعية وتصوير", "ألعاب", "تقنية", "رياضة", "سفر",
            "أخبار", "تعليم", "ثقافة", "سينما", "تصميم", "موسيقى", "طعام", "كتب", "فنون", "أعمال")
            else listOf("为你推荐", "摄影与视觉创作交流", "游戏", "学习", "兴趣", "音乐", "科技", "旅行",
                "运动", "美食", "电影", "文学", "动漫", "汽车", "校园", "阅读")
        val tiles = choices.map { Category(layout, params, it) }
        var active = 0
        var selections = 0
        fun select(index: Int) {
            active = index
            categoryHeading.text = tiles[index].label.text
            for ((i, tile) in tiles.withIndex()) {
                tile.row.isSelected = i == index
                tile.marker.visibility = if (i == index) View.VISIBLE else View.GONE
                check(ui.category(tile.row))
            }
        }
        for ((i, tile) in tiles.withIndex()) {
            categories.addView(tile.row, LinearLayout.LayoutParams(-1, dp(64)))
            tile.row.setOnClickListener {
                selections++
                select(i)
            }
            tile.row.setOnTouchListener { view, _ ->
                // The host's dedicated touch listener writes a raw color and lets click dispatch continue.
                tile.label.setTextColor(Color.MAGENTA)
                ui.categoryInk(view)
                false
            }
        }
        ui.shell(shell, page)
        check(ui.search(search) > 0 && place.position(split, search.id, dp(8)))
        ui.categoryWidth(page)
        select(0)
        shell.requestFocus()

        root.post {
            check(title.isAccessibilityHeading && back.width == dp(48) && back.height == dp(48))
            if (narrow) check(title.left < back.left) else check(title.left >= back.right)
            check(switcher.height >= dp(56) && search.height == switcher.height)
            check(split.top == search.bottom + dp(8) && split.bottom == page.height)
            check(details.width + categoryList.width == split.width)
            if (narrow) check(details.right == categoryList.left) else check(details.left == categoryList.right)
            check(tiles.all { it.row.height >= dp(56) && it.label.width > 0 })
            check(tiles.all { tile ->
                val text = checkNotNull(tile.label.layout)
                text.height <= tile.label.height && tile.label.right <= tile.group.width
            })
            check(categories.height > categoryList.height)
            check((switcher.background is RippleDrawable) && (tiles[0].row.background is InsetDrawable))
            check(tiles[0].ink() == p.onSecondaryContainer && tiles[1].ink() == p.muted)
            check(switcher.requestFocus() && switcher.isFocused)
            back.tap()
            switcher.tap()
            tiles[1].row.tap(cancel = true)
            root.post {
                check(backClicks == 1 && searches == 1 && selections == 0 && active == 0)
                check(tiles[1].ink() == p.muted)
                tiles[1].row.tap()
                root.post {
                    check(selections == 1 && active == 1 && tiles[1].row.isSelected)
                    check(tiles[0].ink() == p.muted && tiles[1].ink() == p.onSecondaryContainer)
                    tiles[1].row.tap(cancel = true)
                    check(tiles[1].ink() == p.onSecondaryContainer)
                    categoryList.scrollTo(0, dp(100))
                    check(categoryList.scrollY > 0 && active == 1)
                    categoryList.scrollTo(0, 0)
                    select(0)
                    tiles[2].row.isEnabled = false
                    ui.category(tiles[2].row)
                    tiles[2].row.tap()
                    root.post {
                        check(selections == 1 && active == 0)
                        check(tiles[2].ink() != p.muted && tiles[2].ink() != p.onSecondaryContainer)
                        val originalText = word.text
                        word.setTextColor(Color.MAGENTA)
                        switcher.background = ColorDrawable(Color.GREEN)
                        ui.search(search)
                        check(switcher.background is RippleDrawable && word.currentTextColor == p.muted)
                        check(word.text === originalText)
                        check(labelContrast(p.onSecondaryContainer, p.secondaryContainer) >= 4.5)
                        shell.requestFocus()
                        Log.i("QD3Probe", "PASS Guild recommendation page narrow=$narrow night=${p.night} font=${activity.resources.configuration.fontScale}")
                    }
                }
            }
        }
    }

    private inner class Category(layout: Class<out ViewGroup>, params: ConstraintParams, labelText: String) {
        val row = layout.getConstructor(Context::class.java).newInstance(activity)
        val group = LinearLayout(activity).apply { gravity = Gravity.CENTER_VERTICAL }
        val marker = View(activity).apply { id = Target.GUILD_RECOMMEND_CATEGORY_MARK }
        val label = TextView(activity).apply { id = Target.GUILD_RECOMMEND_CATEGORY_LABEL; text = labelText }
        init {
            group.addView(marker, dp(2), dp(16))
            group.addView(label, -2, -2)
            row.addView(group, params.new(-2, -2, "startToStart" to 0, "endToEnd" to 0,
                "topToTop" to 0, "bottomToBottom" to 0))
        }
        fun ink() = label.currentTextColor
    }

    private class ConstraintParams(loader: ClassLoader) {
        val type = loader.loadClass("androidx.constraintlayout.widget.ConstraintLayout\$LayoutParams")
        fun new(width: Int, height: Int, vararg fields: Pair<String, Int>): ViewGroup.MarginLayoutParams {
            val params = type.getConstructor(Integer.TYPE, Integer.TYPE).newInstance(width, height) as ViewGroup.MarginLayoutParams
            fields.forEach { (name, value) -> type.getField(name).setInt(params, value) }
            return params
        }
    }

    private fun verifyTargets(): ClassLoader {
        val pm = activity.packageManager
        val resources = pm.getResourcesForApplication(Target.PACKAGE)
        val ids = mapOf(Target.GUILD_RECOMMEND_SEARCH to "tbq", Target.GUILD_RECOMMEND_SEARCH_SWITCHER to "tbz",
            Target.GUILD_RECOMMEND_SEARCH_WORD to "tra", Target.GUILD_RECOMMEND_SEARCH_ICON to "ijw",
            Target.GUILD_RECOMMEND_SPLIT to "tbu", Target.GUILD_RECOMMEND_CATEGORIES to "1h4",
            Target.GUILD_RECOMMEND_CONTENT to "i30", Target.GUILD_RECOMMEND_STATUS to "34h",
            Target.GUILD_RECOMMEND_CATEGORY_LABEL to "jfo", Target.GUILD_RECOMMEND_CATEGORY_MARK to "j0s",
            Target.GUILD_RECOMMEND_ALT_BACK_ICON to "dz1", Target.GUILD_RECOMMEND_ALT_BACK_TEXT to "k4f",
            Target.GUILD_SETTINGS_BAR to "rlCommenTitle", Target.GUILD_SETTINGS_TITLE to "ivTitleName",
            Target.GUILD_SETTINGS_BACK to "ivTitleBtnLeft",
            0x7f0d0b3b to "dtm", 0x7f0d0969 to "dh1", 0x7f0d0970 to "dh8", 0x7f0d0dda to "ear", 0x7f0d08f5 to "ddw")
        ids.forEach { (id, name) -> check(resources.getResourceEntryName(id) == name) }
        val info = pm.getApplicationInfo(Target.PACKAGE, 0)
        val path = (listOf(info.sourceDir) + info.splitSourceDirs.orEmpty()).joinToString(File.pathSeparator)
        val loader = PathClassLoader(path, ClassLoader.getSystemClassLoader())
        val hooks = linkedSetOf<String>()
        val bridge = object : Bridge {
            override fun after(method: Executable, argumentIndex: Int, callback: After) {
                check(method.declaringClass.classLoader === loader && argumentIndex == 0)
                check(hooks.add(method.declaringClass.simpleName + "." + method.name))
            }
            override fun beforeKey(method: Executable, callback: Keys) = error("Unexpected key hook")
        }
        GuildRecommendPage(bridge, loader) { styles }.apply {
            installPage()
            installSearchHints()
            installCategories()
        }
        check(hooks == setOf("GuildNewRecommendFragment.doOnCreateView", "GuildNewRecommendFragment.onPostThemeChanged",
            "GuildSearchEntryView.f", "GuildSearchEntryView.onThemeChanged", "b.onBindViewHolder",
            "GuildRecommendListPart.onInitView", "CategoryItemAdapter.onBindViewHolder", "r.onTouch"))
        Log.i("QD3Probe", "PASS Guild recommendation targets ${ids.size} resources and ${hooks.size} hooks")
        return loader
    }

    private fun View.tap(cancel: Boolean = false) {
        val now = SystemClock.uptimeMillis()
        for (action in intArrayOf(MotionEvent.ACTION_DOWN, if (cancel) MotionEvent.ACTION_CANCEL else MotionEvent.ACTION_UP)) {
            val event = MotionEvent.obtain(now, now, action, width / 2f, height / 2f, 0)
            try { dispatchTouchEvent(event) } finally { event.recycle() }
        }
    }

    private fun labelContrast(a: Int, b: Int): Double {
        val x = Color.luminance(a)
        val y = Color.luminance(b)
        return (maxOf(x, y) + .05) / (minOf(x, y) + .05)
    }
}
