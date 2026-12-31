package dev.qd3

import android.app.Activity
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.PixelFormat
import android.graphics.drawable.ColorDrawable
import android.os.SystemClock
import android.util.Log
import android.view.Gravity
import android.view.KeyEvent
import android.view.MotionEvent
import android.view.View
import android.view.ViewGroup
import android.view.ViewTreeObserver
import android.widget.Button
import android.widget.FrameLayout
import android.widget.HorizontalScrollView
import android.widget.ImageButton
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.RelativeLayout
import android.widget.ScrollView
import android.widget.TextView
import dalvik.system.PathClassLoader
import java.lang.reflect.Executable

/** Fixtures for Contacts group rows and discovery footer. Names and actions are synthetic. */
internal class ContactProbe(private val activity: Activity, private val styles: Styles) {
    private val p = styles.p
    private val ui = ContactStyles { styles }
    private fun dp(n: Int) = p.dp(n)

    private fun verifyTarget() {
        val qq = activity.packageManager.getResourcesForApplication(Target.PACKAGE)
        for ((id, name) in mapOf(
            Target.CONTACT_TROOP_LIST to "qb_troop_list_view", Target.CONTACT_TROOP_AVATAR_FRAME to "d_n",
            Target.CONTACT_TROOP_MORE to "cj4", Target.CONTACT_TROOP_GROUP_COUNT to "contact_count",
            Target.CONTACT_TROOP_GROUP_NAME to "group_name",
            Target.CONTACT_EMPTY_TITLE to "q64", Target.CONTACT_EMPTY_DETAIL to "q5y"
            ,Target.CONTACT_RECOMMEND_ROOT to "ixi",
            Target.CONTACT_RECOMMEND_LIST to "eo1",
            Target.CONTACT_RECOMMEND_HEADER to "i32",
            Target.CONTACT_RECOMMEND_TITLE to "i38",
            Target.CONTACT_RECOMMEND_ADD to "i8s",
            Target.CONTACT_RECOMMEND_CLOSE to "bfl",
            Target.CONTACT_APP_BAR to "j2c",
            Target.CONTACT_APP_BAR_CONTENT to "idz",
            Target.CONTACT_TITLE to "ivTitleName",
            Target.CONTACT_ADD to "ivTitleBtnRightImage"
        )) check(qq.getResourceEntryName(id) == name)
        val app = activity.packageManager.getApplicationInfo(Target.PACKAGE, 0)
        val path = (listOf(app.sourceDir) + app.splitSourceDirs.orEmpty()).joinToString(java.io.File.pathSeparator)
        val loader = PathClassLoader(path, ClassLoader.getSystemClassLoader())
        val registered = linkedSetOf<String>()
        val recorder = object : Bridge {
            override fun after(method: Executable, argumentIndex: Int, callback: After) {
                check(method.declaringClass.classLoader === loader)
                check(argumentIndex == 0 || argumentIndex < method.parameterCount)
                check(registered.add(method.declaringClass.simpleName + "." + method.name))
            }
            override fun beforeKey(method: Executable, callback: (Activity, KeyEvent) -> Boolean) =
                error("Unexpected key hook")
        }
        val host = ContactPages(recorder, loader) { styles }
        host.installRecommendations()
        host.installFriendGroupHeadings()
        host.installTroopRows()
        host.installTroopPage()
        QqWidgets(recorder, loader) { styles }.installTabs()
        check(registered == setOf(
            "b.j", "MayknowRecommendsAdapter.getView",
            "GroupListAdapter.getGroupView", "GroupListAdapter.configHeaderView",
            "ContactsTroopAdapter.getGroupView", "ContactsTroopAdapter.configHeaderView", "ContactsTroopAdapter.getChildView",
            "TroopFragment.If", "TroopFragment.Mf", "TroopFragment.Xf",
            "TabDragAnimationView.setTabDrawable", "TabDragAnimationView.l", "TabDragAnimationView.m"
        ))
        Log.i("QD3Probe", "PASS QQ contacts group hook signatures " + registered.joinToString())
    }

    fun showHome(root: LinearLayout) {
        verifyTarget()
        root.id = Target.CONTACT_ROOT
        var searchClicks = 0
        var requestClicks = 0
        var notificationClicks = 0
        var recommendationClicks = 0
        var selected = 0
        var expanded = false
        fun text(value: String) = TextView(activity).apply {
            text = value
            textSize = 16f
            gravity = Gravity.CENTER_VERTICAL
            setTextColor(p.text)
            setPaddingRelative(dp(16), 0, dp(16), 0)
        }
        var addClicks = 0
        val rtlAppBar = activity.intent.getBooleanExtra("rtlAppBar", false)
        val appBar = RelativeLayout(activity).apply {
            id = Target.CONTACT_APP_BAR
            if (rtlAppBar) layoutDirection = View.LAYOUT_DIRECTION_RTL
        }
        val nativeTitle = text("联系人").apply { id = Target.CONTACT_TITLE }
        val add = ImageView(activity).apply {
            id = Target.CONTACT_ADD
            setImageDrawable(Symbol(Mark.ADD, p.text, width = dp(24)))
            scaleType = ImageView.ScaleType.CENTER
            setOnClickListener { addClicks++ }
        }
        appBar.addView(nativeTitle, RelativeLayout.LayoutParams(-2, -1).apply {
            addRule(RelativeLayout.ALIGN_PARENT_START)
        })
        appBar.addView(add, RelativeLayout.LayoutParams(dp(48), dp(48)).apply {
            addRule(RelativeLayout.ALIGN_PARENT_END)
            addRule(RelativeLayout.CENTER_VERTICAL)
        })
        root.addView(appBar, -1, dp(64))
        val scroll = ScrollView(activity).apply { id = Target.CONTACT_SCROLL }
        root.addView(scroll, LinearLayout.LayoutParams(-1, 0, 1f))
        val content = LinearLayout(activity).apply { orientation = LinearLayout.VERTICAL }
        scroll.addView(content, -1, -2)
        val header = LinearLayout(activity).apply { id = Target.CONTACT_HEADER; orientation = LinearLayout.VERTICAL }
        content.addView(header, -1, -2)
        val search = FrameLayout(activity).apply {
            id = Target.CONTACT_SEARCH
            setPaddingRelative(dp(16), dp(4), dp(16), dp(4))
            addView(View(activity).apply { id = Target.SEARCH_BG }, -1, -1)
            addView(text("⌕  搜索").apply { id = Target.SEARCH_INPUT }, -1, -1)
            setOnClickListener { searchClicks++ }
        }
        val recommendation = FrameLayout(activity).apply { id = Target.CONTACT_RECOMMEND_ROOT }
        val recommendFrame = FrameLayout(activity).apply { id = Target.CONTACT_RECOMMEND_HEADER_FRAME }
        val recommendTitle = text("可能认识的人").apply {
            id = Target.CONTACT_RECOMMEND_TITLE
        }
        val recommendHeader = FrameLayout(activity).apply {
            id = Target.CONTACT_RECOMMEND_HEADER
            setOnClickListener { recommendationClicks++ }
        }
        recommendHeader.addView(recommendTitle, -1, -1)
        recommendFrame.addView(recommendHeader, -2, -1)
        recommendation.addView(recommendFrame, -1, dp(32))
        recommendation.addView(text("晓禾  ·  有共同群聊").apply { id = Target.CONTACT_RECOMMEND_LIST },
            FrameLayout.LayoutParams(-1, dp(64)).apply { topMargin = dp(32) })
        val requests = FrameLayout(activity).apply {
            id = Target.CONTACT_NEW_FRIENDS
            addView(text("新朋友").apply { id = Target.CONTACT_NEW_FRIENDS_TITLE }, -1, -1)
            setOnClickListener { requestClicks++ }
        }
        val divider = FrameLayout(activity).apply {
            id = Target.CONTACT_ENTRY_SEPARATOR
            addView(View(activity).apply { id = Target.CONTACT_ACTIVITY_DIVIDER }, -1, -1)
        }
        val notifications = text("群通知").apply {
            id = Target.CONTACT_ACTIVITY
            setOnClickListener { notificationClicks++ }
        }
        header.addView(search, -1, dp(56))
        header.addView(recommendation, -1, -2)
        header.addView(requests, -1, dp(56))
        header.addView(divider, -1, dp(1))
        header.addView(notifications, -1, dp(56))
        ui.prioritizeContactActions(header)
        ui.prioritizeContactActions(header)
        check((0 until header.childCount).map(header::getChildAt) == listOf(search, requests, divider, notifications, recommendation))
        val bar = HorizontalScrollView(activity).apply { id = Target.CONTACT_TABS; isHorizontalScrollBarEnabled = false }
        val strip = LinearLayout(activity)
        bar.addView(strip, -2, -1)
        content.addView(bar, -1, dp(48))
        val detail = text("禾风  ·  在线").apply { visibility = View.GONE }
        val heading = LinearLayout(activity).apply {
            gravity = Gravity.CENTER_VERTICAL
            addView(text("›  我的好友").apply { maxLines = 1 }, LinearLayout.LayoutParams(0, -1, 1f))
            addView(text("2/4").apply { textSize = 12f; setTextColor(p.muted) }, -2, -1)
            setOnClickListener {
                expanded = !expanded
                detail.visibility = if (expanded) View.VISIBLE else View.GONE
            }
        }
        for ((index, name) in listOf("分组", "好友", "群聊", "频道", "机器人", "设备").withIndex()) {
            strip.addView(text(name).apply {
                gravity = Gravity.CENTER
                setOnClickListener { selected = index; ui.tabs(bar, strip, selected) }
            }, -2, -1)
        }
        ui.tabs(bar, strip, selected)
        ui.friendGroupHeading(heading, pinned = false)
        content.addView(heading, -1, dp(56))
        content.addView(detail, -1, dp(56))
        content.addView(View(activity), -1, dp(600))
        ui.home(root)

        val nav = LinearLayout(activity).apply { id = Target.TABS }
        val names = listOf("消息", "频道", "联系人", "动态")
        for ((index, mark) in listOf(Mark.CHAT, Mark.FORUM, Mark.PEOPLE, Mark.EXPLORE).withIndex()) {
            val item = RelativeLayout(activity).apply { isSelected = index == 2 }
            item.addView(ImageView(activity).apply {
                id = Target.TAB_ICON
                scaleType = ImageView.ScaleType.FIT_START
                setPaddingRelative(0, dp(5), 0, 0)
                background = InsetIcon(p, mark, index == 2)
            }, RelativeLayout.LayoutParams(-1, dp(34)).apply { addRule(RelativeLayout.ALIGN_PARENT_BOTTOM) })
            item.addView(text(names[index]).apply {
                id = Target.TAB_LABEL
                gravity = Gravity.CENTER
                setPadding(0, 0, 0, 0)
                maxLines = 1
            }, RelativeLayout.LayoutParams(-1, -2).apply {
                addRule(RelativeLayout.ALIGN_PARENT_BOTTOM)
                bottomMargin = dp(6)
            })
            nav.addView(item, LinearLayout.LayoutParams(0, -1, 1f))
        }
        root.addView(nav, -1, dp(68))
        styles.tabs(nav)
        root.post {
            styles.tabs(nav)
            for (index in names.indices) {
                val item = nav.getChildAt(index)
                val icon = item.findViewById<View>(Target.TAB_ICON)
                val label = item.findViewById<TextView>(Target.TAB_LABEL)
                check(icon.bottom <= label.top && label.lineCount == 1 && label.layout.height <= label.height)
            }
            check(search.performClick() && searchClicks == 1)
            check(requests.performClick() && requestClicks == 1)
            check(notifications.performClick() && notificationClicks == 1)
            check(notifications.paddingStart >= dp(64) && requests.paddingStart >= dp(48))
            val requestTitle = requests.findViewById<TextView>(Target.CONTACT_NEW_FRIENDS_TITLE)
            check(kotlin.math.abs(requests.paddingStart + requestTitle.paddingStart - notifications.paddingStart) <= 1)
            check(strip.getChildAt(2).performClick() && selected == 2)
            check((strip.getChildAt(2) as TextView).currentTextColor == p.primary && !strip.getChildAt(0).isSelected)
            check(strip.getChildAt(0).performClick() && strip.getChildAt(0).isSelected)
            check(heading.performClick() && expanded && detail.visibility == View.VISIBLE)
            check(heading.performClick() && !expanded && detail.visibility == View.GONE)
            val disclosure = recommendFrame.getChildAt(1)
            val preview = recommendation.findViewById<View>(Target.CONTACT_RECOMMEND_LIST).parent as View
            check(recommendFrame.height == dp(48) && recommendHeader.width + disclosure.width == recommendFrame.width)
            check(disclosure.width >= dp(48) && disclosure.height >= dp(48) && preview.visibility == View.GONE)
            check(recommendHeader.performClick() && recommendationClicks == 1 && preview.visibility == View.GONE)
            check(disclosure.performClick() && preview.visibility == View.VISIBLE)
            ui.home(root)
            check(recommendFrame.childCount == 2 && preview.visibility == View.VISIBLE)
            check(disclosure.performAccessibilityAction(android.view.accessibility.AccessibilityNodeInfo.ACTION_COLLAPSE, null))
            check(preview.visibility == View.GONE && recommendationClicks == 1)
            check((appBar.background as ColorDrawable).color == p.surface)
            val title = header.getChildAt(0) as TextView
            val shortcut = appBar.getChildAt(2) as ImageButton
            val flexible = root.height >= dp(480)
            check(header.getChildAt(1) === search)
            check((title.visibility == View.VISIBLE) == flexible && shortcut.visibility == View.GONE)
            check((nativeTitle.alpha == 0f) == flexible)
            if (flexible) {
                check(title.text.toString() == "联系人")
                check(title.layout.height <= title.height - title.paddingTop - title.paddingBottom) {
                    "Expanded heading has ${title.layout.height}px of text in ${title.height}px including padding"
                }
                check(title.isAccessibilityHeading && title.importantForAccessibility == View.IMPORTANT_FOR_ACCESSIBILITY_YES)
                check(nativeTitle.importantForAccessibility == View.IMPORTANT_FOR_ACCESSIBILITY_NO)
            }
            check(add.performClick() && addClicks == 1)
            val bitmap = Bitmap.createBitmap(64, 64, Bitmap.Config.ARGB_8888)
            Symbol(Mark.CHAT, p.text, width = 24, maximumSize = 24).apply { setBounds(0, 0, 64, 64) }.draw(Canvas(bitmap))
            check((0 until 64).all { y -> (0..19).all { x -> bitmap.getPixel(x, y) == Color.TRANSPARENT } })
            check((20..43).any { y -> (20..43).any { x -> bitmap.getPixel(x, y) != Color.TRANSPARENT } })
            bitmap.recycle()
            fun beforeDraw(action: () -> Unit) {
                root.viewTreeObserver.addOnPreDrawListener(object : ViewTreeObserver.OnPreDrawListener {
                    override fun onPreDraw(): Boolean {
                        if (shortcut.isLayoutRequested) return true
                        root.viewTreeObserver.removeOnPreDrawListener(this)
                        action()
                        return true
                    }
                })
            }
            scroll.viewTreeObserver.addOnScrollChangedListener(object : ViewTreeObserver.OnScrollChangedListener {
                override fun onScrollChanged() {
                    if (scroll.scrollY == 0) return
                    scroll.viewTreeObserver.removeOnScrollChangedListener(this)
                    check((appBar.background as ColorDrawable).color == p.container)
                    check(shortcut.visibility == View.VISIBLE) {
                        "Scroll ${scroll.scrollY}, search bottom ${search.bottom}, RTL=${appBar.layoutDirection}, title ${nativeTitle.left}–${nativeTitle.right}, add ${add.left}–${add.right}"
                    }
                    beforeDraw {
                        check(nativeTitle.alpha == 1f && nativeTitle.importantForAccessibility != View.IMPORTANT_FOR_ACCESSIBILITY_NO)
                        check(shortcut.isShown && shortcut.width >= dp(48) && shortcut.height >= dp(48))
                        val shortcutLeft = shortcut.x
                        val shortcutRight = shortcutLeft + shortcut.width
                        val aligned = if (rtlAppBar) shortcutLeft >= add.right && shortcutRight < nativeTitle.left
                            else shortcutRight <= add.left && shortcutLeft > nativeTitle.right
                        check(aligned) {
                            "RTL=${appBar.layoutDirection}, shortcut $shortcutLeft–$shortcutRight, " +
                                "title ${nativeTitle.left}–${nativeTitle.right}, add ${add.left}–${add.right}"
                        }
                        val time = SystemClock.uptimeMillis()
                        for (kind in listOf(MotionEvent.ACTION_DOWN, MotionEvent.ACTION_UP)) {
                            val event = MotionEvent.obtain(time, time, kind,
                                shortcut.width * .5f, shortcut.height * .5f, 0)
                            try { check(shortcut.dispatchTouchEvent(event)) } finally { event.recycle() }
                        }
                        scroll.post {
                            check(scroll.scrollY == 0 && searchClicks == 1 && addClicks == 1)
                            check(search.performClick() && searchClicks == 2)
                            if (activity.intent.getBooleanExtra("expandedPreview", false)) {
                                disclosure.performClick()
                                check(preview.visibility == View.VISIBLE)
                            }
                            if (activity.intent.getBooleanExtra("collapsedAppBar", false)) {
                                scroll.scrollTo(0, search.bottom + dp(8))
                            }
                            Log.i("QD3Probe", "PASS contacts flexible app bar and return-to-search shortcut night=" + p.night)
                            Log.i("QD3Probe", "PASS contacts home night=" + p.night)
                        }
                    }
                }
            })
            scroll.scrollTo(0, search.bottom + dp(8))
        }
    }

    fun show(root: LinearLayout) {
        verifyTarget()
        var expanded = true
        var opened = 0
        var longPressed = 0
        var discovered = 0
        var moreTapped = 0
        fun label(value: String, sp: Float = 16f, color: Int = p.text) = TextView(activity).apply {
            text = value
            textSize = sp
            setTextColor(color)
            gravity = Gravity.CENTER_VERTICAL
        }
        root.addView(label("群聊", 22f).apply { setPaddingRelative(dp(20), 0, dp(20), 0) }, -1, dp(64))
        val header = label("我加入的群  ·  2", 14f).apply {
            setPaddingRelative(dp(20), 0, dp(20), 0)
        }
        root.addView(header, -1, dp(48))
        ui.groupHeader(header, pinned = true)
        val rows = LinearLayout(activity).apply { orientation = LinearLayout.VERTICAL }
        root.addView(rows, -1, -2)
        header.setOnClickListener {
            expanded = !expanded
            rows.visibility = if (expanded) View.VISIBLE else View.GONE
        }
        val titles = listOf("沿江骑行", "周日读书会")
        val rowViews = titles.mapIndexed { index, value ->
            val title = label(value)
            val detail = label(if (index == 0) "18 位成员" else "31 位成员")
            val row = LinearLayout(activity).apply {
                gravity = Gravity.CENTER_VERTICAL
                setPaddingRelative(dp(20), dp(6), dp(20), dp(6))
                addView(TextView(activity).apply {
                    gravity = Gravity.CENTER; text = value.take(1); textSize = 18f
                    setTextColor(p.onSecondaryContainer)
                    background = styles.shape(p.secondaryContainer, 22)
                }, dp(42), dp(42))
                addView(LinearLayout(activity).apply {
                    setPaddingRelative(dp(14), 0, 0, 0)
                    orientation = LinearLayout.VERTICAL
                    addView(title, -1, -2)
                    addView(detail, -1, -2)
                }, -1, -2)
                setOnClickListener { opened++ }
                setOnLongClickListener { longPressed++; true }
            }
            rows.addView(row, -1, dp(70))
            ui.groupRow(row, title, detail)
            check(title.text.toString() == value && detail.currentTextColor == p.muted)
            row
        }
        val more = label("查看更多", 16f, p.primary).apply { gravity = Gravity.CENTER }
        rows.addView(more, -1, dp(48))
        more.setOnClickListener { moreTapped++ }
        ui.more(more, more)
        val emptyHeader = label("空列表示例", 14f).apply { setPaddingRelative(dp(20), 0, 0, 0) }
        root.addView(emptyHeader, -1, dp(48))
        ui.groupHeader(emptyHeader, pinned = false)
        val empty = LinearLayout(activity).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER
            layoutDirection = View.LAYOUT_DIRECTION_LTR
            setPaddingRelative(dp(24), dp(28), dp(24), dp(28))
        }
        val heading = label("还没有群聊").apply { id = Target.CONTACT_EMPTY_TITLE }
        val summary = label("加入的群聊会出现在这里").apply { id = Target.CONTACT_EMPTY_DETAIL }
        empty.addView(heading, -2, -2)
        empty.addView(summary, -2, dp(40))
        val action = Button(activity).apply {
            text = "发现群聊"
            isAllCaps = false
            setOnClickListener { discovered++ }
        }
        empty.addView(action, ViewGroup.LayoutParams(dp(132), dp(48)))
        root.addView(empty, -1, -2)
        ui.empty(empty, action)
        root.post {
            // The same host actions and visibility are kept when the surrounding style changes.
            check(header.performClick() && !expanded && rows.visibility == View.GONE)
            check(header.performClick() && expanded && rows.visibility == View.VISIBLE)
            check(rowViews[0].performClick() && rowViews[0].performLongClick())
            val originalStyle = rowViews[0].background
            ui.groupRow(rowViews[0], label("复用"), null)
            check(rowViews[0].background === originalStyle && rowViews[0].paddingStart == dp(20))
            check(more.performClick() && action.performClick())
            check(opened == 1 && longPressed == 1 && discovered == 1 && moreTapped == 1)
            check(action.currentTextColor == p.onPrimary && heading.currentTextColor == p.text)
            action.isEnabled = false
            check(action.currentTextColor == p.muted)
            action.isEnabled = true
            empty.visibility = View.GONE
            ui.empty(empty, action)
            check(empty.visibility == View.GONE && empty.paddingStart == dp(24))
            empty.visibility = View.VISIBLE
            val bg = rowViews[0].background as SectionTile
            check(bg.fill == p.container && bg.isStateful && Color.alpha(p.low) == 255)
            @Suppress("DEPRECATION")
            check(header.background.opacity != PixelFormat.TRANSPARENT)
            Log.i("QD3Probe", "PASS contacts group rows and states night=" + p.night)
        }
    }
}

private class InsetIcon(private val p: Palette, mark: Mark, selected: Boolean) : ColorDrawable(Color.TRANSPARENT) {
    private val symbol = Symbol(mark, if (selected) p.onSecondaryContainer else p.muted, width = p.dp(24))

    override fun draw(canvas: Canvas) {
        // QQ's renderer fits the available icon cell after the large label is measured.
        val top = bounds.top + p.dp(5)
        val side = minOf(p.dp(24), bounds.width(), bounds.bottom - top)
        if (side <= 0) return
        val start = bounds.centerX() - side / 2
        symbol.setBounds(start, top, start + side, top + side)
        symbol.draw(canvas)
    }
}
