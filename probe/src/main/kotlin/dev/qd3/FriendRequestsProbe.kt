package dev.qd3

import android.app.Activity
import android.graphics.Color
import android.graphics.drawable.ColorDrawable
import android.text.SpannableString
import android.text.Spanned
import android.text.style.StyleSpan
import android.util.Log
import android.view.Gravity
import android.view.View
import android.widget.Button
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import dalvik.system.PathClassLoader
import java.lang.reflect.Executable

internal class FriendRequestsProbe(private val activity: Activity, private val styles: Styles) {
    private val p = styles.p
    private val ui = FriendRequestStyles(styles)
    private fun dp(value: Int) = p.dp(value)

    private fun targets() {
        val manager = activity.packageManager
        val res = manager.getResourcesForApplication(Target.PACKAGE)
        val expected = mapOf(
            Target.NEW_FRIEND_NAV to "x0o", Target.NEW_FRIEND_CONTAINER to "dm6",
            Target.NEW_FRIEND_LIST_BODY to "ebg", Target.NEW_FRIEND_LIST to "j9v",
            Target.NEW_FRIEND_EMPTY to "f_a", Target.NEW_FRIEND_ROW to "ibi",
            Target.NEW_FRIEND_AVATAR to "d", Target.NEW_FRIEND_NAME to "nickname",
            Target.NEW_FRIEND_DESCRIPTION to "i95", Target.NEW_FRIEND_NOTE to "iz7",
            Target.NEW_FRIEND_STATE to "i92", Target.NEW_FRIEND_ACTION to "i8s",
            Target.NEW_FRIEND_REQUEST_SECTION to "e2a", Target.NEW_FRIEND_GENERIC_TITLE to "title",
            Target.NEW_FRIEND_FILTER to "qur", Target.NEW_FRIEND_HISTORY to "wo4",
            Target.NEW_FRIEND_HISTORY_TEXT to "f08", Target.NEW_FRIEND_GUIDE to "a_9",
            Target.NEW_FRIEND_GUIDE_BUTTON to "c5", Target.NEW_FRIEND_GUIDE_CLOSE to "close",
            Target.NEW_FRIEND_FILTER_NAV to "x0n", Target.NEW_FRIEND_FILTER_LIST to "j9u",
            Target.NEW_FRIEND_FILTER_EMPTY_TEXT to "jo4"
        )
        expected.forEach { (id, name) -> check(res.getResourceEntryName(id) == name) }
        val info = manager.getApplicationInfo(Target.PACKAGE, 0)
        val path = (listOf(info.sourceDir) + info.splitSourceDirs.orEmpty()).joinToString(java.io.File.pathSeparator)
        val loader = PathClassLoader(path, ClassLoader.getSystemClassLoader())
        val methods = linkedSetOf<String>()
        val registrar = object : Bridge {
            override fun after(method: Executable, argumentIndex: Int, callback: After) {
                check(method.declaringClass.classLoader === loader)
                check(methods.add(method.declaringClass.simpleName + "." + method.name))
            }

            override fun beforeKey(method: Executable, callback: Keys) = error("Unexpected key hook")
        }
        FriendRequests(registrar, loader) { styles }.run {
            installPage()
            installList()
            installRows()
        }
        check(methods == setOf(
            "NewFriendFragment.onViewCreated", "QUISecNavBar.onThemeChanged",
            "QUISecNavBar.setCenterText", "SystemMsgListView.h", "SystemMsgListView.l",
            "SystemMsgListAdapter.getView", "QUIButton.m",
            "NewFriendMoreSysMsgSuspiciousFragment.onCreateView", "SysMsgSuspiciousAdapter.getView"
        ))
        Log.i("QD3Probe", "PASS new friend targets ${expected.size} resources ${methods.size} hook signatures")
    }

    private fun column() = LinearLayout(activity).apply { orientation = LinearLayout.VERTICAL }
    private fun line() = LinearLayout(activity).apply { gravity = Gravity.CENTER_VERTICAL }
    private fun label(value: String, id: Int = View.NO_ID) = TextView(activity).apply {
        this.id = id
        text = value
        gravity = Gravity.CENTER_VERTICAL
        setTextColor(Color.MAGENTA)
    }

    fun show(root: LinearLayout, empty: Boolean, filtered: Boolean = false) {
        targets()
        val visible = if (empty) View.GONE else View.VISIBLE
        val header = line().apply {
            id = if (filtered) Target.NEW_FRIEND_FILTER_NAV else Target.NEW_FRIEND_NAV
            setPaddingRelative(dp(12), 0, dp(16), 0)
        }
        var backs = 0
        val back = ImageView(activity).apply {
            contentDescription = "返回"
            scaleType = ImageView.ScaleType.CENTER
            setImageDrawable(Symbol(Mark.BACK, p.text, width = dp(24)))
            setOnClickListener { backs++ }
        }
        val title = label(if (filtered) "过滤记录" else "新朋友")
        val right = label("添加").apply {
            if (filtered) visibility = View.GONE
            setPaddingRelative(dp(12), 0, dp(12), 0)
            setOnClickListener { }
        }
        header.addView(back, dp(48), dp(48))
        header.addView(title, LinearLayout.LayoutParams(0, -1, 1f))
        header.addView(right, -2, dp(48))
        root.addView(header, -1, dp(64))
        ui.appBar(header, title, back, right)
        check(title.isAccessibilityHeading && title.currentTextColor == p.text)
        check(back.performClick() && backs == 1 && right.currentTextColor == p.primary)

        val page = FrameLayout(activity).apply { id = Target.NEW_FRIEND_CONTAINER }
        val body = FrameLayout(activity).apply { id = Target.NEW_FRIEND_LIST_BODY }
        val items = column().apply { setPaddingRelative(dp(8), dp(8), dp(8), dp(12)) }
        val scroll = ScrollView(activity).apply {
            id = if (filtered) Target.NEW_FRIEND_FILTER_LIST else Target.NEW_FRIEND_LIST
            addView(items, -1, -2)
        }
        body.addView(scroll, -1, -1)
        body.visibility = visible
        page.addView(body, -1, -1)

        val emptyPanel = column().apply {
            id = Target.NEW_FRIEND_EMPTY
            gravity = Gravity.CENTER_HORIZONTAL
            visibility = if (empty) View.VISIBLE else View.GONE
        }
        emptyPanel.addView(ImageView(activity).apply {
            setImageDrawable(Symbol(Mark.PEOPLE, p.onSecondaryContainer, width = dp(56)))
            background = styles.shape(p.secondaryContainer, 28)
            scaleType = ImageView.ScaleType.CENTER
        }, dp(96), dp(96))
        val emptyLabel = label(if (filtered) "暂无过滤记录" else "暂无好友申请",
            if (filtered) Target.NEW_FRIEND_FILTER_EMPTY_TEXT else View.NO_ID).apply { gravity = Gravity.CENTER }
        emptyPanel.addView(emptyLabel, -1, dp(52))
        page.addView(emptyPanel, FrameLayout.LayoutParams(-1, -2, Gravity.CENTER))
        root.addView(page, LinearLayout.LayoutParams(-1, 0, 1f))
        ui.page(root)
        if (filtered) ui.filtered(page) else ui.list(page)
        check(emptyLabel.currentTextColor == p.text)
        check(emptyPanel.visibility == if (empty) View.VISIBLE else View.GONE)
        check(body.visibility == visible)

        if (!filtered) requestHeading(items)
        val requests = listOf(
            Triple("林汐", "想添加你为好友", "同意"),
            Triple("顾宁", "来自读书小组", "已添加"),
            Triple("程禾", "来自拍照活动", "已拒绝"),
            Triple("江澄", "通过共同好友找到你", "待验证")
        )
        for ((index, content) in requests.withIndex()) {
            request(items, content.first, content.second, content.third, index)
        }
        if (!filtered) {
            history(items)
            guide(items)
        }
        root.post {
            check(emptyPanel.isShown == empty && scroll.isShown != empty)
            Log.i("QD3Probe", "PASS new friend filtered=$filtered empty=$empty night=${p.night}")
        }
    }

    private fun requestHeading(items: LinearLayout) {
        val header = line().apply {
            id = Target.NEW_FRIEND_REQUEST_SECTION
            setPaddingRelative(dp(24), 0, dp(20), 0)
        }
        val title = label("好友申请", Target.NEW_FRIEND_GENERIC_TITLE)
        var filters = 0
        val filter = label("过滤记录", Target.NEW_FRIEND_FILTER).apply {
            setPaddingRelative(dp(12), 0, dp(12), 0)
            setOnClickListener { filters++ }
        }
        header.addView(title, LinearLayout.LayoutParams(0, -2, 1f))
        header.addView(filter, -2, dp(48))
        items.addView(header, -1, dp(56))
        check(ui.section(header) && title.isAccessibilityHeading && filter.performClick() && filters == 1)
    }

    private fun request(items: LinearLayout, name: String, detail: String, status: String, index: Int) {
        val wrapper = FrameLayout(activity).apply { background = ColorDrawable(p.surface) }
        val swipedSurface = wrapper.background
        val panel = line().apply {
            id = Target.NEW_FRIEND_ROW
            setPaddingRelative(dp(24), 0, dp(20), 0)
        }
        val avatar = ImageView(activity).apply {
            id = Target.NEW_FRIEND_AVATAR
            setImageDrawable(Symbol(Mark.PROFILE, p.onSecondaryContainer, width = dp(28)))
            scaleType = ImageView.ScaleType.CENTER
            background = styles.shape(if (index % 2 == 0) p.secondaryContainer else p.tertiaryContainer, 0)
        }
        val heading = label(name, Target.NEW_FRIEND_NAME)
        val message = label(detail, Target.NEW_FRIEND_DESCRIPTION)
        val span = StyleSpan(android.graphics.Typeface.ITALIC)
        message.text = SpannableString(detail).apply {
            setSpan(span, 0, length, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
        }
        val comments = column().apply {
            addView(heading, -1, dp(26))
            addView(message, -1, dp(22))
        }
        panel.addView(avatar, dp(48), dp(48))
        panel.addView(comments, LinearLayout.LayoutParams(0, -2, 1f).apply { marginStart = dp(16) })
        var clicks = 0
        panel.setOnClickListener { clicks++ }
        val action = Button(activity).apply {
            id = Target.NEW_FRIEND_ACTION
            text = status
            isAllCaps = false
            visibility = if (index == 0 || index == 3) View.VISIBLE else View.GONE
            isEnabled = index != 3
            setOnClickListener { clicks++ }
        }
        val result = label(status, Target.NEW_FRIEND_STATE).apply {
            visibility = if (action.visibility == View.VISIBLE) View.GONE else View.VISIBLE
            setPaddingRelative(dp(10), 0, dp(10), 0)
        }
        panel.addView(action, -2, dp(44))
        panel.addView(result, -2, dp(32))
        wrapper.addView(panel, -1, dp(76))
        items.addView(wrapper, -1, dp(76))
        check(ui.row(wrapper))
        ui.action(action, if (index == 3) 2 else 0)
        check(wrapper.background === swipedSurface && panel.background is SettingsTile)
        check(heading.currentTextColor == p.text && message.currentTextColor == p.muted)
        check((message.text as Spanned).getSpanStart(span) == 0)
        check(avatar.clipToOutline && panel.paddingStart == dp(24))
        if (index == 0) check(action.performClick() && clicks == 1)
        if (index == 3) check(!action.isEnabled && action.currentTextColor == p.muted)
        check(panel.performClick() && clicks == if (index == 0) 2 else 1)
        val old = panel.background
        heading.setTextColor(Color.MAGENTA)
        check(ui.row(wrapper) && panel.background === old && heading.currentTextColor == p.text)
        check(result.visibility == if (index == 0 || index == 3) View.GONE else View.VISIBLE)
    }

    private fun history(items: LinearLayout) {
        val row = line().apply {
            id = Target.NEW_FRIEND_HISTORY
            setPaddingRelative(dp(24), 0, dp(24), 0)
        }
        row.addView(label("查看历史申请", Target.NEW_FRIEND_HISTORY_TEXT), -1, dp(52))
        var clicks = 0
        row.setOnClickListener { clicks++ }
        items.addView(row, -1, dp(52))
        check(ui.history(row) && row.performClick() && clicks == 1)
    }

    private fun guide(items: LinearLayout) {
        val panel = line().apply {
            id = Target.NEW_FRIEND_GUIDE
            setPaddingRelative(dp(24), 0, dp(20), 0)
        }
        panel.addView(label("从通讯录查找好友", Target.NEW_FRIEND_GENERIC_TITLE),
            LinearLayout.LayoutParams(0, -2, 1f))
        val button = Button(activity).apply {
            id = Target.NEW_FRIEND_GUIDE_BUTTON
            text = "查看"
        }
        panel.addView(button, -2, dp(44))
        items.addView(panel, -1, dp(64))
        check(ui.guide(panel))
        ui.action(button, 0)
        check(button.currentTextColor == p.onSecondaryContainer)
    }
}
