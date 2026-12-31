package dev.qd3

import android.app.Activity
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.ColorDrawable
import android.text.Selection
import android.text.Spannable
import android.text.SpannableString
import android.text.Spanned
import android.text.method.LinkMovementMethod
import android.text.style.ClickableSpan
import android.text.style.ForegroundColorSpan
import android.text.style.StyleSpan
import android.util.Log
import android.view.Gravity
import android.os.SystemClock
import android.view.MotionEvent
import android.view.View
import android.widget.Button
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import dalvik.system.PathClassLoader
import java.io.File
import java.lang.reflect.Executable
import kotlin.math.max
import kotlin.math.min

internal class RequestDetailsProbe(private val activity: Activity, private val styles: Styles) {
    private val p = styles.p
    private val ui = RequestDetailStyles(styles)
    private val friend = FriendRequestStyles(styles)
    private fun dp(n: Int) = p.dp(n)
    private fun column() = LinearLayout(activity).apply { orientation = LinearLayout.VERTICAL }
    private fun text(value: String, id: Int = View.NO_ID) = TextView(activity).apply {
        this.id = id
        text = value
        textSize = 13f
        setTextColor(Color.MAGENTA)
        gravity = Gravity.CENTER_VERTICAL
    }

    private fun targets() {
        val pm = activity.packageManager
        val r = pm.getResourcesForApplication(Target.PACKAGE)
        val ids = mapOf(
            Target.REQUEST_BLOCKED_LIST to "ldz", Target.REQUEST_BLOCKED_NOTE to "lpu",
            Target.REQUEST_BLOCKED_EMPTY to "bww", Target.REQUEST_BLOCKED_TITLE_ROOT to "jqh",
            Target.REQUEST_BLOCKED_BAR to "rlCommenTitle", Target.REQUEST_HISTORY_ROOT to "root",
            Target.REQUEST_ROW_AGE to "iz", Target.REQUEST_HISTORY_TRAILING to "1qw",
            Target.REQUEST_HISTORY_EXTRA to "c6k", Target.REQUEST_HISTORY_HINT to "m94",
            Target.NEW_FRIEND_ROW to "ibi", Target.NEW_FRIEND_AVATAR to "d", Target.NEW_FRIEND_NAME to "nickname",
            Target.NEW_FRIEND_DESCRIPTION to "i95", Target.NEW_FRIEND_NOTE to "iz7",
            Target.NEW_FRIEND_STATE to "i92", Target.NEW_FRIEND_ACTION to "i8s",
            Target.NEW_FRIEND_FILTER_NAV to "x0n", Target.NEW_FRIEND_FILTER_LIST to "j9u",
            Target.NEW_FRIEND_EMPTY to "f_a", Target.NEW_FRIEND_FILTER_EMPTY_TEXT to "jo4",
            0x7f0d1c04 to "g5j", 0x7f0d1c05 to "g5k", 0x7f0d1b35 to "b3_",
            0x7f0d194a to "ayk", 0x7f0d0486 to "iw", 0x7f1244ea to "4cx",
            0x7f1244e7 to "iys", 0x7f080b8b to "jo"
        )
        ids.forEach { (id, name) -> check(r.getResourceEntryName(id) == name) }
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
        FriendRequests(bridge, loader) { styles }.run {
            installBlockedPage()
            installBlockedRows()
            installHistoryPage()
            installHistoryRows()
        }
        check(hooks == setOf(
            "NewFriendVerifyBlockedListFragment.doOnCreateView", "NewFriendVerifyBlockedListFragment.onResume",
            "e.getView", "NewFriendMoreSysMsgActivity.doOnCreate", "NewFriendMoreSysMsgActivity.onConfigurationChanged",
            "NewFriendMoreSysMsgAdapter.getView"
        ))
        Log.i("QD3Probe", "PASS request detail targets " + ids.size + " resources and " + hooks.size + " hooks")
    }

    private inner class Fixture(display: String, private val history: Boolean) {
        var rowClicks = 0
        var holdClicks = 0
        var buttonClicks = 0
        val photo = ImageView(activity).apply { id = Target.NEW_FRIEND_AVATAR }
        private val picture = ColorDrawable(p.secondaryContainer)
        val name = text(display, Target.NEW_FRIEND_NAME)
        val age = text("24", Target.REQUEST_ROW_AGE).apply {
            gravity = Gravity.CENTER
            textSize = 11f
        }
        val result = text("对方通过群聊认识你", Target.NEW_FRIEND_DESCRIPTION)
        val details = text("通过示例群查找", Target.NEW_FRIEND_NOTE)
        val reply = Button(activity).apply {
            id = Target.NEW_FRIEND_ACTION
            text = if (history) "查看" else "添加"
            setOnClickListener { buttonClicks++ }
        }
        val status = text("已处理", Target.NEW_FRIEND_STATE).apply { visibility = View.GONE }
        val row = LinearLayout(activity).apply {
            id = Target.NEW_FRIEND_ROW
            gravity = Gravity.CENTER_VERTICAL
            setPaddingRelative(dp(20), dp(8), dp(20), dp(8))
            addView(photo, dp(48), dp(48))
            photo.setImageDrawable(picture)
            addView(column().apply {
                setPaddingRelative(dp(12), 0, dp(8), 0)
                addView(name)
                addView(LinearLayout(activity).apply {
                    gravity = Gravity.CENTER_VERTICAL
                    addView(age, -2, dp(14))
                    addView(result, LinearLayout.LayoutParams(0, -2, 1f).apply { marginStart = dp(8) })
                })
                addView(details)
            }, LinearLayout.LayoutParams(0, -2, 1f))
            addView(reply, -2, -2)
            if (history) addView(status, -2, -2)
            setOnClickListener { rowClicks++ }
            setOnLongClickListener { holdClicks++; true }
        }

        fun apply(unread: Boolean = false, mode: Int = 0) {
            val tagged = row.tag
            if (history) {
                val wrapper = row.parent as? FrameLayout ?: error("Missing swipe wrapper")
                val bg = wrapper.background
                val swipeAction = wrapper.getChildAt(0)
                check(ui.historyRow(wrapper))
                check(wrapper.background === bg && wrapper.getChildAt(0) === swipeAction && wrapper.tag != null)
            } else {
                check(ui.blockedRow(row, unread))
                val fill = blockedRowFill(p, unread)
                check(contrast(name.currentTextColor, fill) >= 4.5 && contrast(result.currentTextColor, fill) >= 4.5)
            }
            ui.rowAction(reply, mode)
            check(row.tag === tagged && photo.drawable === picture && photo.clipToOutline)
            check(reply.minimumHeight >= dp(48) && reply.minimumWidth >= dp(48))
            check(age.minimumHeight >= dp(20) && row.paddingStart == dp(20))
        }
    }

    fun show(root: LinearLayout, history: Boolean, empty: Boolean) {
        targets()
        val bar = LinearLayout(activity).apply {
            id = if (history) Target.NEW_FRIEND_FILTER_NAV else Target.REQUEST_BLOCKED_BAR
            gravity = Gravity.CENTER_VERTICAL
            setPaddingRelative(dp(8), 0, dp(16), 0)
        }
        var backs = 0
        val back = ImageView(activity).apply {
            contentDescription = "返回"
            setImageDrawable(Symbol(Mark.BACK, p.text, width = dp(24)))
            scaleType = ImageView.ScaleType.CENTER
            setOnClickListener { backs++ }
        }
        val title = text(if (history) "好友通知" else "未验证通过的通知")
        var clears = 0
        val clear = text("清空记录").apply {
            setPaddingRelative(dp(12), 0, dp(12), 0)
            setOnClickListener { clears++ }
        }
        bar.addView(back, dp(48), dp(48))
        bar.addView(title, LinearLayout.LayoutParams(0, -1, 1f))
        bar.addView(clear, -2, dp(48))
        root.addView(bar, -1, dp(64))
        friend.appBar(bar, title, back, clear, dangerous = true)
        check(title.isAccessibilityHeading && clear.currentTextColor == p.error)
        check(back.performClick() && clear.performClick() && backs == 1 && clears == 1)
        clear.isEnabled = false
        check(clear.currentTextColor == p.muted)
        clear.isEnabled = true

        val page = column().apply {
            id = if (history) Target.REQUEST_HISTORY_ROOT else View.NO_ID
            setPadding(0, dp(6), 0, 0)
        }
        var links = 0
        val note = text("", Target.REQUEST_BLOCKED_NOTE)
        val summary = "这里显示未通过验证的好友申请。"
        val value = SpannableString(summary + "修改设置")
        val link = object : ClickableSpan() {
            override fun onClick(widget: View) { links++ }
        }
        val bold = StyleSpan(Typeface.BOLD)
        value.setSpan(bold, 0, 2, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
        value.setSpan(link, summary.length, value.length, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
        value.setSpan(ForegroundColorSpan(0xff4d94ff.toInt()), summary.length, value.length,
            Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
        note.setText(value, TextView.BufferType.SPANNABLE)
        note.movementMethod = LinkMovementMethod.getInstance()
        val textBefore = note.text as Spannable
        if (!history) page.addView(note, LinearLayout.LayoutParams(-1, -2).apply {
            leftMargin = dp(16)
            rightMargin = dp(16)
            bottomMargin = dp(8)
        })
        val items = column()
        val list = ScrollView(activity).apply {
            id = if (history) Target.NEW_FRIEND_FILTER_LIST else Target.REQUEST_BLOCKED_LIST
            addView(items)
        }
        page.addView(list, LinearLayout.LayoutParams(-1, 0, 1f))
        val emptyText = text(if (history) "暂无好友通知" else "暂无未验证通过的通知",
            if (history) Target.NEW_FRIEND_FILTER_EMPTY_TEXT else Target.REQUEST_BLOCKED_EMPTY).apply {
            gravity = Gravity.CENTER
        }
        val emptyPanel = FrameLayout(activity).apply {
            if (history) id = Target.NEW_FRIEND_EMPTY
            addView(emptyText, FrameLayout.LayoutParams(-1, -1))
        }
        page.addView(emptyPanel, LinearLayout.LayoutParams(-1, 0, 1f))
        root.addView(page, LinearLayout.LayoutParams(-1, 0, 1f))

        fun renderPage() {
            if (history) friend.filtered(page) else check(ui.blockedPage(page))
        }
        renderPage()
        if (!history) {
            Selection.setSelection(textBefore, summary.length, value.length)
            renderPage()
            check(note.text === textBefore && note.movementMethod === LinkMovementMethod.getInstance())
            check(textBefore.getSpanStart(link) == summary.length && textBefore.getSpanEnd(link) == value.length)
            check(textBefore.getSpans(0, value.length, StyleSpan::class.java).single() === bold)
            check(textBefore.getSpans(0, value.length, ForegroundColorSpan::class.java).single().foregroundColor == p.primary)
            check(contrast(note.currentTextColor, p.high) >= 4.5 && contrast(note.linkTextColors.defaultColor, p.high) >= 4.5)
            check(Selection.getSelectionStart(textBefore) == summary.length &&
                Selection.getSelectionEnd(textBefore) == value.length)
            Selection.removeSelection(textBefore)
        }
        fun make(name: String): Fixture {
            val fixture = Fixture(name, history)
            val row = fixture.row
            row.tag = Any()
            if (!history) items.addView(row, -1, -2) else {
                val wrapper = FrameLayout(activity).apply {
                    background = ColorDrawable(p.surface)
                    tag = Any()
                    addView(View(activity).apply { visibility = View.GONE })
                    addView(row, FrameLayout.LayoutParams(-1, -2))
                }
                items.addView(wrapper, -1, -2)
            }
            return fixture
        }
        val first = make("示例联系人 A")
        val second = make("示例联系人 B")
        check(!ui.blockedRow(text("无关控件"), unread = true))
        if (!history) {
            first.apply(unread = false)
            val readSurface = first.row.background
            first.apply(unread = true)
            check(readSurface !== first.row.background)
            val unreadSurface = first.row.background
            first.apply(unread = true)
            check(first.row.background === unreadSurface)
        } else first.apply()
        second.reply.isEnabled = false
        second.apply(mode = if (history) 2 else 0)
        check(second.reply.currentTextColor == p.muted)
        if (history) {
            second.reply.visibility = View.GONE
            second.status.visibility = View.VISIBLE
            second.apply()
            check(second.status.visibility == View.VISIBLE && second.reply.visibility == View.GONE)
        }
        check(first.row.performClick() && first.row.performLongClick() && first.reply.performClick())
        check(first.rowClicks == 1 && first.holdClicks == 1 && first.buttonClicks == 1)
        check(emptyText.currentTextColor == p.text)
        list.visibility = if (empty) View.GONE else View.VISIBLE
        note.visibility = if (empty) View.GONE else View.VISIBLE
        emptyPanel.visibility = if (empty) View.VISIBLE else View.GONE
        renderPage()
        check((emptyPanel.visibility == View.VISIBLE) == empty && (list.visibility == View.GONE) == empty)
        if (!history) check((note.visibility == View.GONE) == empty)
        root.post {
            if (!empty) {
                check(first.reply.height >= dp(48) && first.row.height >= first.reply.height)
                if (!history) {
                    val layout = checkNotNull(note.layout)
                    val offset = value.length - 2
                    val line = layout.getLineForOffset(offset)
                    val x = (layout.getPrimaryHorizontal(offset) + layout.getPrimaryHorizontal(offset + 1)) / 2 +
                        note.totalPaddingLeft - note.scrollX
                    val y = (layout.getLineTop(line) + layout.getLineBottom(line)) / 2f +
                        note.totalPaddingTop - note.scrollY
                    val down = SystemClock.uptimeMillis()
                    for (action in intArrayOf(MotionEvent.ACTION_DOWN, MotionEvent.ACTION_UP)) {
                        val event = MotionEvent.obtain(down, SystemClock.uptimeMillis(), action, x, y, 0)
                        try { check(note.movementMethod.onTouchEvent(note, textBefore, event)) }
                        finally { event.recycle() }
                    }
                    check(links == 1) { "Actual link callback count: $links" }
                }
            }
            Log.i("QD3Probe", "PASS request details history=" + history + " empty=" + empty + " night=" + p.night)
        }
    }

    private fun contrast(a: Int, b: Int): Double {
        val l = Color.luminance(a).toDouble()
        val r = Color.luminance(b).toDouble()
        return (max(l, r) + .05) / (min(l, r) + .05)
    }
}
