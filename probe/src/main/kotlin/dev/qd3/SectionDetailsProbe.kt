package dev.qd3

import android.app.Activity
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Rect
import android.util.Log
import android.view.Gravity
import android.view.KeyEvent
import android.view.View
import android.widget.Button
import android.widget.EditText
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import dalvik.system.PathClassLoader
import java.lang.reflect.Executable

internal class SectionDetailsProbe(private val activity: Activity, private val styles: Styles) {
    private val p = styles.p
    private val ui = SectionDetailsStyles { styles }
    private fun dp(n: Int) = p.dp(n)

    private fun verifyTargets(guild: Boolean) {
        val resources = activity.packageManager.getResourcesForApplication(Target.PACKAGE)
        val ids = if (guild) mapOf(
            Target.GUILD_QUICK_SEARCH_WRAPPER to "t71", Target.GUILD_QUICK_SEARCH_BAR to "2fs",
            Target.GUILD_QUICK_SEARCH_BACK to "a43", Target.GUILD_HISTORY_TERM to "t73",
            Target.GUILD_HISTORY_HEADER to "t75", Target.GUILD_HISTORY_METHODS_TITLE to "56e",
            Target.GUILD_FULL_SEARCH_BAR to "wzs", Target.GUILD_SEARCH_RESULT_PANE to "b9w",
            Target.GUILD_SEARCH_RESULT_TABS to "j_x"
        ) else mapOf(
            Target.QZONE_DETAIL_TITLE_BAR to "0o_", Target.QZONE_DETAIL_REPLY_FIELD to "0o6",
            Target.QZONE_DETAIL_REPLY_LABEL to "0o7", Target.QZONE_COMMENT_SHEET to "ozj",
            Target.QZONE_COMMENT_HANDLE to "ozk", Target.QZONE_COMMENT_SHEET_TITLE to "p1_",
            Target.QZONE_COMMENT_SHEET_EMPTY to "ozi", Target.QZONE_COMMENT_EDIT to "0_3",
            Target.QZONE_COMMENT_SEND to "0_u", Target.QZONE_LEGACY_COMMENT_ROOT to "hes"
        )
        for ((id, name) in ids) check(resources.getResourceEntryName(id) == name)
        val info = activity.packageManager.getApplicationInfo(Target.PACKAGE, 0)
        val path = (listOf(info.sourceDir) + info.splitSourceDirs.orEmpty()).joinToString(java.io.File.pathSeparator)
        val loader = PathClassLoader(path, ClassLoader.getSystemClassLoader())
        val names = linkedSetOf<String>()
        val recorder = object : Bridge {
            override fun after(method: Executable, argumentIndex: Int, callback: After) {
                check(method.declaringClass.classLoader === loader)
                check(argumentIndex == 0 || argumentIndex < method.parameterCount)
                check(names.add(method.declaringClass.simpleName + "." + method.name))
            }
            override fun beforeKey(method: Executable, callback: (Activity, KeyEvent) -> Boolean) = error("Unexpected key hook")
        }
        val host = SectionDetails(recorder, loader) { styles }
        if (guild) {
            host.installGuildSearch()
            host.installGuildHistory()
            host.installGuildSearchTabs()
            check(names == setOf(
                "GuildQuickSearchFragment.onCreateView", "GuildFullSearchResultFragment.onCreateView",
                "GuildFullSearchResultFragment.onPostThemeChanged", "GuildQuickSearchHistoryView.d",
                "GuildQuickSearchHistoryView.g", "i.getView", "QUIPageTabBar.notifyDataSetChanged",
                "GuildSearchResultPageTabBar.updateTextColor"
            )) { names.toString() }
        } else {
            host.installQzoneDetails()
            host.installQzoneSheet()
            host.installQzoneComposer()
            host.installLegacyQzoneComments()
            check(names == setOf(
                "QzoneFeedProDetailFragment.onViewCreatedAfterPartInit", "QZoneFeedXDetailFragment.onViewCreatedAfterPartInit",
                "QUSHalfScreenImmersiveFloatingView.o", "QZoneBlankStateView.s0", "QZoneBlankStateView.t0",
                "QZoneCommentPanelFragment.onViewCreated", "QUIButton.m", "QzoneCommentDetailActivity.onCreate"
            )) { names.toString() }
        }
        Log.i("QD3Probe", "PASS QQ " + (if (guild) "Guild search" else "Qzone details") + " hook signatures " + names.joinToString())
    }

    private fun column() = LinearLayout(activity).apply { orientation = LinearLayout.VERTICAL }
    private fun line() = LinearLayout(activity).apply { gravity = Gravity.CENTER_VERTICAL }
    private fun label(value: String, sp: Float, id: Int = View.NO_ID) = TextView(activity).apply {
        this.id = id
        text = value
        textSize = sp
        setTextColor(p.text)
        gravity = Gravity.CENTER_VERTICAL
    }
    private fun LinearLayout.heading(value: String) {
        addView(label(value, 22f).apply { setPaddingRelative(dp(20), 0, dp(20), 0) }, -1, dp(64))
    }

    fun show(root: LinearLayout, section: String) {
        val guild = section == "guild-search"
        verifyTargets(guild)
        val content = column()
        val scroll = ScrollView(activity).apply {
            isFillViewport = true
            addView(content, -1, -2)
        }
        root.addView(scroll, -1, -1)
        val verify = if (guild) guildSearch(content) else qzoneComments(content)
        root.post {
            verify()
            Log.i("QD3Probe", "PASS section details $section night=" + p.night)
        }
    }

    private fun guildSearch(root: LinearLayout): () -> Unit {
        root.heading("频道搜索")
        var clearHistory = 0
        var selectedTerm = 0
        var filter = 0
        var back = 0
        val search = FrameLayout(activity).apply {
            setPaddingRelative(dp(20), dp(4), dp(20), dp(4))
        }
        val bar = FrameLayout(activity).apply { id = Target.GUILD_QUICK_SEARCH_BAR }
        val shape = View(activity).apply { id = Target.SEARCH_BG }
        bar.addView(shape, -1, -1)
        val input = EditText(activity).apply {
            id = Target.SEARCH_INPUT
            background = null
            isSingleLine = true
            setPaddingRelative(dp(46), 0, dp(14), 0)
            hint = "搜索频道消息"
            setText("山间步道")
            setSelection(1, 3)
        }
        bar.addView(input, -1, -1)
        val backButton = ImageView(activity).apply {
            id = Target.GUILD_QUICK_SEARCH_BACK
            scaleType = ImageView.ScaleType.CENTER
            setImageDrawable(Symbol(Mark.BACK, p.text, width = dp(22)))
            contentDescription = "返回"
            setOnClickListener { back++ }
        }
        bar.addView(backButton, dp(44), -1)
        search.addView(bar, -1, -1)
        root.addView(search, -1, dp(60))
        ui.quickSearch(root, search)
        SecondaryStyles(styles).search(bar)
        trackSearchFocus(bar)

        val history = column().apply { setPaddingRelative(dp(20), dp(4), dp(20), dp(12)) }
        val heading = line().apply { id = Target.GUILD_HISTORY_HEADER }
        heading.addView(label("历史搜索", 16f), LinearLayout.LayoutParams(0, dp(52), 1f))
        val clear = Button(activity).apply {
            id = Target.GUILD_HISTORY_DELETE
            background = Symbol(Mark.MORE, p.text, width = dp(24))
            contentDescription = "清除历史"
            setOnClickListener { clearHistory++ }
        }
        heading.addView(clear, dp(24), dp(24))
        history.addView(heading, -1, -2)
        val chips = line()
        val terms = listOf("步道", "活动安排", "周末骑行").map { name ->
            val term = label(name, 14f, Target.GUILD_HISTORY_TERM).apply {
                setPaddingRelative(dp(16), 0, dp(16), 0)
                setOnClickListener { selectedTerm++ }
            }
            chips.addView(term, LinearLayout.LayoutParams(-2, dp(38)).apply { marginEnd = dp(8) })
            ui.historyTerm(term, term)
            term
        }
        history.addView(chips, -1, -2)
        history.addView(label("按类型搜索", 16f, Target.GUILD_HISTORY_METHODS_TITLE), -1, dp(52))
        val methods = line()
        val option = label("文件", 14f, Target.GUILD_HISTORY_METHODS[0]).apply {
            setPaddingRelative(dp(16), 0, dp(16), 0)
            setOnClickListener { filter++ }
        }
        methods.addView(option, -2, dp(36))
        history.addView(methods, -1, -2)
        root.addView(history, -1, -2)
        ui.guildHistory(history)
        val frame = column().apply { id = Target.GUILD_SEARCH_RESULT_PANE }
        val tabs = line().apply { id = Target.GUILD_SEARCH_RESULT_TABS }
        val indicator = View(activity)
        val first = label("综合", 14f).apply { gravity = Gravity.CENTER; isSelected = true }
        val second = label("文件", 14f).apply { gravity = Gravity.CENTER }
        for (label in listOf(first, second)) tabs.addView(label, LinearLayout.LayoutParams(0, dp(48), 1f))
        frame.addView(tabs, -1, -2)
        frame.addView(indicator, dp(46), dp(3))
        var selected = 0
        fun select(index: Int) {
            selected = index
            first.isSelected = index == 0
            second.isSelected = index == 1
            ui.searchTabs(tabs, tabs, index)
            indicator.setBackgroundColor(p.primary)
            indicator.translationX = (tabs.width / 4f) * (if (index == 0) 1 else 3) - dp(23)
        }
        first.setOnClickListener { select(0) }
        second.setOnClickListener { select(1) }
        frame.addView(label("搜索结果示例", 14f).apply { setPaddingRelative(dp(20), 0, dp(20), 0) }, -1, dp(54))
        root.addView(frame, -1, -2)
        ui.fullSearch(root)
        return {
            check(input.text.toString() == "山间步道" && input.selectionStart == 1 && input.selectionEnd == 3)
            check(input.requestFocus())
            check(shape.background != null && input.paddingStart == dp(46))
            SecondaryStyles(styles).search(bar)
            check(input.isFocused && input.text.toString() == "山间步道" && input.selectionStart == 1 && input.selectionEnd == 3)
            check(backButton.performClick() && clear.performClick() && terms[1].performClick() && option.performClick())
            check(back == 1 && clearHistory == 1 && selectedTerm == 1 && filter == 1)
            check(second.performClick() && second.isSelected && selected == 1 && second.currentTextColor == p.primary)
            check(first.currentTextColor == p.muted)
            select(0)
        }
    }

    private fun qzoneComments(root: LinearLayout): () -> Unit {
        var open = 0
        var sorts = 0
        var tappedBack = 0
        var sends = 0
        val title = line().apply { id = Target.QZONE_DETAIL_TITLE_BAR }
        val back = ImageView(activity).apply {
            id = Target.QZONE_DETAIL_BACK
            scaleType = ImageView.ScaleType.CENTER
            setImageDrawable(Symbol(Mark.BACK, p.text, width = dp(24)))
            contentDescription = "返回"
            setOnClickListener { tappedBack++ }
        }
        title.addView(back, dp(48), dp(52))
        val titleLabel = label("动态详情", 20f, Target.QZONE_DETAIL_TITLE)
        title.addView(titleLabel, -2, dp(52))
        root.addView(title, -1, -2)
        val post = column().apply {
            setPaddingRelative(dp(22), dp(18), dp(22), dp(18))
            addView(label("宋枝", 16f), -1, dp(24))
            addView(label("晚风里闻到了桂花香。", 16f), -1, dp(42))
            background = styles.shape(p.container, 20)
        }
        root.addView(post, LinearLayout.LayoutParams(-1, -2).apply {
            setMargins(dp(16), dp(16), dp(16), dp(8))
        })
        val quick = FrameLayout(activity).apply { id = Target.QZONE_FEEDPRO_REPLY_BAR }
        val openField = View(activity).apply {
            id = Target.QZONE_DETAIL_REPLY_FIELD
            contentDescription = "写评论"
            setOnClickListener { open++ }
        }
        val openLabel = label("写一条评论", 16f, Target.QZONE_DETAIL_REPLY_LABEL).apply {
            setPaddingRelative(dp(22), 0, dp(22), 0)
        }
        fun replyParams() = FrameLayout.LayoutParams(-1, dp(40), Gravity.CENTER_VERTICAL).apply {
            marginStart = dp(20)
            marginEnd = dp(20)
        }
        quick.addView(openField, replyParams())
        quick.addView(openLabel, replyParams())
        root.addView(quick, -1, dp(60))
        check(ui.detail(root))

        val sheet = column().apply {
            id = Target.QZONE_COMMENT_SHEET
            setPaddingRelative(dp(20), dp(14), dp(20), dp(14))
        }
        sheet.addView(View(activity).apply { id = Target.QZONE_COMMENT_HANDLE },
            LinearLayout.LayoutParams(dp(32), dp(4)).apply { gravity = Gravity.CENTER_HORIZONTAL })
        val sheetHeading = line()
        sheetHeading.addView(label("评论", 18f, Target.QZONE_COMMENT_SHEET_TITLE),
            LinearLayout.LayoutParams(0, dp(56), 1f))
        val sort = line().apply {
            id = Target.QZONE_COMMENT_SORT
            setPaddingRelative(dp(12), 0, dp(12), 0)
            setOnClickListener { sorts++ }
        }
        val sortLabel = label("按时间", 14f, Target.QZONE_COMMENT_SORT_TEXT)
        sort.addView(sortLabel, -2, -1)
        sheetHeading.addView(sort, -2, dp(32))
        sheet.addView(sheetHeading, -1, -2)
        val empty = column().apply { id = Target.QZONE_COMMENT_SHEET_EMPTY }
        val emptyTitle = label("还没有评论", 16f, Target.CONTACT_EMPTY_TITLE).apply { gravity = Gravity.CENTER }
        val emptyDetail = label("评论将在这里显示", 14f, Target.CONTACT_EMPTY_DETAIL).apply { gravity = Gravity.CENTER }
        empty.addView(emptyTitle, -1, dp(46))
        empty.addView(emptyDetail, -1, dp(40))
        sheet.addView(empty, -1, -2)
        root.addView(sheet, LinearLayout.LayoutParams(-1, -2).apply { topMargin = dp(22) })
        ui.commentSheet(sheet)
        ui.commentEmpty(empty, null)

        val dock = line().apply {
            id = Target.QZONE_COMMENT_COMPOSER
            setPaddingRelative(dp(12), dp(8), dp(12), dp(8))
        }
        val draft = EditText(activity).apply {
            id = Target.QZONE_COMMENT_EDIT
            setText("虚构草稿")
            setSelection(1, 3)
            setTextColor(p.text)
            textSize = 16f
            hint = "写评论"
            setPaddingRelative(dp(16), 0, dp(16), 0)
        }
        dock.addView(draft, LinearLayout.LayoutParams(0, dp(46), 1f).apply { marginEnd = dp(8) })
        val send = Button(activity).apply {
            id = Target.QZONE_COMMENT_SEND
            isAllCaps = false
            text = "发送"
            setOnClickListener { sends++ }
        }
        dock.addView(send, dp(76), dp(46))
        root.addView(dock, -1, -2)
        ui.commentComposer(dock)
        ui.commentSend(send, mode = 2)
        return {
            check(draft.text.toString() == "虚构草稿" && draft.selectionStart == 1 && draft.selectionEnd == 3)
            check(draft.paddingStart == dp(16) && draft.currentHintTextColor == p.muted)
            ui.commentComposer(dock)
            check(draft.text.toString() == "虚构草稿" && draft.selectionStart == 1 && draft.selectionEnd == 3)
            check(openField.performClick() && sort.performClick() && back.performClick())
            check(open == 1 && sorts == 1 && tappedBack == 1 && sends == 0)
            check(send.currentTextColor == p.muted)
            ui.commentSend(send, mode = 0)
            check(send.currentTextColor == p.onPrimary && send.performClick() && sends == 1)
            ui.commentSend(send, mode = 2)
            check(sheet.paddingStart == dp(20) && sortLabel.currentTextColor == p.onSecondaryContainer)
            val bmp = Bitmap.createBitmap(dp(72), dp(56), Bitmap.Config.ARGB_8888)
            val background = sheet.background
            val originalBounds = Rect(background.bounds)
            try {
                background.setBounds(0, 0, bmp.width, bmp.height)
                background.draw(Canvas(bmp))
                check(Color.alpha(bmp.getPixel(0, 0)) == 0 && bmp.getPixel(bmp.width / 2, bmp.height / 2) == p.low)
                check(bmp.getPixel(0, bmp.height - 1) == p.low)
            } finally {
                background.bounds = originalBounds
                bmp.recycle()
            }
        }
    }
}
