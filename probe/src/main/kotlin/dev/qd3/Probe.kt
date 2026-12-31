package dev.qd3

import android.app.Activity
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Typeface
import android.graphics.Rect
import android.graphics.drawable.GradientDrawable
import android.graphics.drawable.ColorDrawable
import android.content.res.ColorStateList
import android.os.Bundle
import android.text.SpannableString
import android.text.Spanned
import android.text.TextPaint
import android.text.method.LinkMovementMethod
import android.text.style.ClickableSpan
import android.util.Log
import android.view.*
import android.widget.*
import com.tencent.mobileqq.aio.input.AIOInputSendBtn
import com.tencent.mobileqq.aio.input.edit.AIOEditText
import com.tencent.mobileqq.widget.search.QUISearchBar
import com.tencent.qqnt.chats.view.ClipSkinnableRecycleView
import dalvik.system.PathClassLoader
import java.lang.reflect.Executable

/** Standalone UI fixture. No LSPosed, network connection or QQ account involved. */
class Probe : Activity() {
    private val p by lazy { Palette(resources) }
    private val styles by lazy { Styles(p) }
    private val actions = Actions()
    private val qq by lazy { packageManager.getResourcesForApplication(Target.PACKAGE) }
    private var clicks = 0
    private fun dp(value: Int) = p.dp(value)
    private fun label(value: String, size: Int, color: Int = p.text) = TextView(this).apply {
        text = value
        textSize = size.toFloat()
        setTextColor(color)
        gravity = Gravity.CENTER_VERTICAL
    }

    private fun checkResources() {
        val ids = intArrayOf(0x7f083ddf, 0x7f083de0, 0x7f085331, 0x7f085333, 0x7f0853b7,
            0x7f0853b9, 0x7f083daa, 0x7f083dc0, 0x7f083dc1, 0x7f083dc3, 0x7f083dc4, 0x7f083dc5,
            0x7f083dc6, 0x7f083dc8, 0x7f084366, 0x7f0853d2, 0x7f083c27, 0x7f08534b, 0x7f08551f, 0x7f085522)
        for (id in ids) {
            val old = qq.getDrawable(id, null)
            val new = Surfaces.replace(qq, id, old, p)
            check(old !== new)
            check(old.intrinsicWidth == new.intrinsicWidth && old.intrinsicHeight == new.intrinsicHeight)
            check(Rect().also { old.getPadding(it) } == Rect().also { new.getPadding(it) })
        }
        val marks = (0x7f08435a..0x7f08435f) + (0x7f084367..0x7f08436c) +
            (0x7f08436e..0x7f084373) + (0x7f08437c..0x7f084381) +
            listOf(0x7f083bc8,0x7f083ee5,0x7f08427b)
        for (id in marks) {
            val old = qq.getDrawable(id,null)
            val new = Surfaces.replace(qq,id,old,p)
            check(new is Symbol)
            check(new.intrinsicHeight == old.intrinsicHeight && new.intrinsicWidth == old.intrinsicWidth)
        }
        check(qq.getResourceEntryName(Target.ADD) == "ba3")
        check(qq.getResourceEntryName(Target.LIST) == "obx")
        check(qq.getResourceEntryName(Target.SEARCH_BG) == "zrj")
        check(qq.getResourceEntryName(Target.TABS) == "3gm")
        val secondaryIds = mapOf(
            Target.SEARCH_PAGE_BAR to "search_box", Target.SEARCH_PAGE_ROOT to "root",
            Target.SEARCH_CANCEL to "zr0", Target.SEARCH_CLEAR to "zrd", Target.SEARCH_BACK to "zqy",
            Target.SETTINGS_NAV to "jo9", Target.SETTINGS_LIST to "i4m",
            Target.GENERAL_SETTINGS_LIST to "rkm", Target.SETTINGS_LABEL to "zs4",
            Target.PROFILE_LOADING to "y5y", Target.PROFILE_ACTION to "r_v"
        )
        for ((id, name) in secondaryIds) check(qq.getResourceEntryName(id) == name)
        Log.i("QD3Probe", "PASS resources " + (ids.size + marks.size + secondaryIds.size))
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        checkResources()
        val root = column().apply {
            setBackgroundColor(p.surface)
            isFocusableInTouchMode = true
            setOnApplyWindowInsetsListener { v, insets ->
                val bars = insets.getInsets(WindowInsets.Type.systemBars() or WindowInsets.Type.displayCutout())
                v.setPadding(bars.left,bars.top,bars.right,bars.bottom)
                insets
            }
        }
        setContentView(root)
        val section = intent.getStringExtra("section")
        if (section == "chat-grouping" || section == "avatar-menu" || section == "account-security") {
            ChatAndSettingsProbe(this, styles).show(root, section, intent.getBooleanExtra("rtl", false))
            return
        }
        if (section == "home-rail") {
            HomeRailProbe(this, styles).show(root, intent.getBooleanExtra("rtl", false))
            return
        }
        if (section == "chat-keyboard") {
            ChatKeyboardProbe(this, styles, actions).show(root)
            return
        }
        if (section == "guild-categories" || section == "guild-categories-reveal") {
            GuildDiscoveryTabsProbe(this, styles).show(root, section.endsWith("-reveal"))
            return
        }
        if (section == "my-guild-recommend" || section == "my-guild-recommend-narrow") {
            MyGuildRecommendationProbe(this, styles).show(root, section.endsWith("-narrow"))
            return
        }
        if (section?.startsWith("my-guild-") == true) {
            MyGuildProbe(this, styles).show(root, section.removePrefix("my-guild-"))
            return
        }
        if (section == "guild-discovery") {
            GuildDiscoveryProbe(this, styles).show(root)
            return
        }
        if (section == "guild-special" || section == "guild-special-narrow") {
            GuildSpecialActivityProbe(this, styles).show(root, section.endsWith("-narrow"))
            return
        }
        if (section == "guild-recommend-page" || section == "guild-recommend-page-narrow") {
            GuildRecommendProbe(this, styles).show(root, section.endsWith("-narrow"))
            return
        }
        if (section?.startsWith("guild-recommend-status-") == true) {
            GuildRecommendStatusProbe(this, styles).show(root, section.removePrefix("guild-recommend-status-"))
            return
        }
        if (section == "guild-recommend-cards" || section == "guild-recommend-cards-narrow") {
            GuildRecommendCardsProbe(this, styles).show(root, section.endsWith("-narrow"))
            return
        }
        if (section == "guild-banner" || section == "guild-banner-narrow") {
            GuildBannerProbe(this, styles).show(root, section.endsWith("-narrow"))
            return
        }
        if (section == "guild-recommend-paging") {
            GuildRecommendationPagingProbe(this, styles).show(root)
            return
        }
        if (section == "guild-recommend-empty" || section == "guild-recommend-empty-narrow") {
            GuildRecommendationEmptyProbe(this, styles).show(root, section.endsWith("-narrow"))
            return
        }
        if (section == "chat-ark") {
            ArkProbe(this, styles).show(root)
            return
        }
        if (section == "chat-reply" || section == "chat-reply-states") {
            ReplyProbe(this, styles).show(root, section == "chat-reply-states")
            return
        }
        if (section == "qzone-comment-rows" || section == "qzone-comment-loading") {
            QzoneCommentsProbe(this, styles).show(root, section == "qzone-comment-loading")
            return
        }
        if (section == "qzone-album-tabs") {
            QzoneAlbumTabsProbe(this, styles).show(root)
            return
        }
        if (section == "guild-settings" || section == "guild-confirm") {
            GuildSettingsProbe(this, styles).show(root, section == "guild-confirm")
            return
        }
        if (section == "new-friend" || section == "new-friend-empty" || section == "new-friend-filtered") {
            FriendRequestsProbe(this, styles).show(root, section == "new-friend-empty", section == "new-friend-filtered")
            return
        }
        if (section != null && section in setOf("new-friend-blocked", "new-friend-blocked-empty",
                "new-friend-history", "new-friend-history-empty")) {
            RequestDetailsProbe(this, styles).show(root, history = section.startsWith("new-friend-history"),
                empty = section.endsWith("-empty"))
            return
        }
        if (section == "media") {
            MediaProbe(this, styles).show(root)
            return
        }
        if (section == "troops") {
            ContactProbe(this, styles).show(root)
            return
        }
        if (section == "contacts") {
            ContactProbe(this, styles).showHome(root)
            return
        }
        if (section == "guild-search" || section == "qzone-comments") {
            SectionDetailsProbe(this, styles).show(root, section)
            return
        }
        if (section != null && section in listOf("search", "settings", "profile")) {
            SecondaryProbe(this, styles).show(root, section)
            return
        }
        if (section in listOf("guild", "qzone", "dynamic")) {
            section(root, requireNotNull(section))
            return
        }
        if (intent.getBooleanExtra("chat", false)) {
            chat(root)
            return
        }
        val head = line().apply {
            setPaddingRelative(dp(20),0,dp(12),0)
            addView(avatar(3, 38),dp(38),dp(38))
            addView(label("消息",22).apply { id = Target.HEADING }, weight(16))
            addView(ImageView(this@Probe).apply { id = Target.ADD },dp(44),dp(44))
        }
        styles.header(head)
        root.addView(head,-1,dp(72))
        val bar = QUISearchBar(this)
        val search = EditText(this).apply {
            id = Target.SEARCH_INPUT
            background = null
            hint = "搜索消息、联系人和群聊"
            textSize = 16f
            setPaddingRelative(dp(20),0,dp(20),0)
            setCompoundDrawablesRelativeWithIntrinsicBounds(
                Symbol(Mark.SEARCH,p.muted,width=dp(24)),null,null,null)
            compoundDrawablePadding = dp(16)
        }
        bar.addView(View(this).apply { id = Target.SEARCH_BG },-1,-1)
        bar.addView(search,-1,-1)
        styles.search(bar)
        root.addView(bar,LinearLayout.LayoutParams(-1,dp(56)).apply {
            setMargins(dp(16),dp(4),dp(16),dp(12))
        })
        val frame = FrameLayout(this).apply { id = Target.FRAME }
        root.addView(frame, LinearLayout.LayoutParams(-1,0,1f))
        val list = ClipSkinnableRecycleView(this).apply { id = Target.LIST }
        frame.addView(list,-1,-1)
        val rows = column()
        list.addView(rows,-1,-2)
        val names = listOf("周末徒步", "阿禾", "读书小组", "小夏", "摄影社", "林澈", "产品设计组", "许宁", "橘子汽水")
        val lines = listOf("周六九点，公园南门见", "刚到家，明天聊", "下周分享的书已经选好啦", "发几张照片给你",
            "周末去拍日落吗？", "咖啡店的位置发你了", "新的配色方案已更新", "好，等你消息", "今晚听这张专辑")
        repeat(36) { i ->
            val n = i % names.size
            val row = line().apply {
                id = Target.CONTENT
                setPaddingRelative(dp(24),0,dp(24),0)
                isActivated = n == 0
                setOnClickListener {
                    startActivity(android.content.Intent(this@Probe,Probe::class.java).putExtra("chat",true))
                }
            }
            row.addView(avatar(n,48),dp(48),dp(48))
            val detail = column().apply {
                id = Target.DETAILS
                addView(label(names[n],16).apply { id = Target.TITLE })
                addView(label(lines[n],14).apply { id = Target.SUMMARY; setSingleLine() })
            }
            row.addView(detail, weight(14))
            val time = column().apply {
                gravity = Gravity.END
                addView(label(if (n<5) "10:" + (56-n*7) else "昨天",12,p.muted).apply {
                    gravity = Gravity.END
                    setSingleLine()
                }, -1, dp(18))
                if (n == 0) addView(icon(Mark.PIN,p.onPrimaryContainer,16),dp(20),dp(22))
                if (n == 1 || n == 4) addView(label(if(n==1) "2" else "6",12).apply {
                    id = Target.BADGE
                    gravity = Gravity.CENTER
                },dp(20),dp(20))
            }
            row.addView(time,dp(54),-2)
            styles.row(row, n <= 1, n == 0 || n == 8)
            rows.addView(row,LinearLayout.LayoutParams(-1,dp(76)).apply {
                if (n==0) bottomMargin = dp(6)
            })
        }
        val tabs = line().apply { setPadding(0,dp(4),0,dp(4)) }
        listOf("消息","联系人","动态").forEachIndexed { i, text ->
            val item = column().apply {
                gravity = Gravity.CENTER_HORIZONTAL
                val iconId = intArrayOf(0x7f08436e,0x7f084367,0x7f08435a)[i]
                val glyph = Surfaces.replace(qq, iconId, qq.getDrawable(iconId,null), p)
                check(glyph is Symbol)
                addView(ImageView(this@Probe).apply {
                    setImageDrawable(glyph)
                    isDuplicateParentStateEnabled = true
                },LinearLayout.LayoutParams(dp(24),dp(24)).apply { topMargin=dp(12) })
                addView(label(text,12).apply { isDuplicateParentStateEnabled = true },
                    LinearLayout.LayoutParams(-2,-2).apply { topMargin=dp(6) })
                isSelected = i==0
                setOnClickListener { current ->
                    repeat(tabs.childCount) { tabs.getChildAt(it).isSelected = tabs.getChildAt(it) === current }
                }
            }
            tabs.addView(item,LinearLayout.LayoutParams(0,dp(64),1f))
        }
        root.addView(tabs,-1,dp(72))
        styles.tabs(tabs)
        root.post {
            list.scrollTo(0, list.height + dp(20))
            actions.scroll(list, 0, styles)
            check(frame.childCount == 2)
            actions.scroll(list, 0, styles)
            check(frame.childCount == 2 && frame.getChildAt(1).isShown)
            frame.getChildAt(1).performClick()
            check(list.scrollY == 0 && !frame.getChildAt(1).isShown)
            Log.i("QD3Probe", "PASS icons and scroll night=" + p.night)
            if (intent.getBooleanExtra("timeout", false)) {
                list.scrollTo(0,list.height+dp(40))
                actions.scroll(list,0,styles)
                check(frame.getChildAt(1).isShown)
                list.postDelayed({
                    check(!frame.getChildAt(1).isShown)
                    Log.i("QD3Probe","PASS timeout")
                },3600)
            }
            if (intent.getBooleanExtra("ime", false)) {
                search.requestFocus()
                search.postDelayed({
                    getSystemService(android.view.inputmethod.InputMethodManager::class.java)
                        .showSoftInput(search, 0)
                }, 350)
                search.postDelayed({
                    check(root.rootWindowInsets.isVisible(WindowInsets.Type.ime()))
                    actions.scroll(list, 1, styles)
                }, 2400)
                search.postDelayed({
                    check(!root.rootWindowInsets.isVisible(WindowInsets.Type.ime()))
                    check(search.hasFocus())
                    Log.i("QD3Probe", "PASS ime")
                }, 3600)
            }
        }
    }

    override fun onWindowFocusChanged(hasFocus: Boolean) {
        super.onWindowFocusChanged(hasFocus)
        if (!hasFocus) return
        val bars = WindowInsetsController.APPEARANCE_LIGHT_STATUS_BARS or
            WindowInsetsController.APPEARANCE_LIGHT_NAVIGATION_BARS
        window.insetsController?.setSystemBarsAppearance(if (p.night) 0 else bars, bars)
    }

    private fun column() = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
    private fun line() = LinearLayout(this).apply { gravity = Gravity.CENTER_VERTICAL }
    private fun weight(margin: Int) = LinearLayout.LayoutParams(0,-2,1f).apply {
        marginStart = dp(margin)
    }
    private fun icon(mark: Mark, color: Int, size: Int = 24) = ImageView(this).apply {
        scaleType = ImageView.ScaleType.CENTER
        setImageDrawable(Symbol(mark,color,width=dp(size)))
    }
    private fun avatar(index: Int, size: Int): View {
        val (bg,fg) = when (index % 5) {
            0 -> p.primary to p.onPrimary
            1 -> p.tertiaryContainer to p.onTertiaryContainer
            2 -> p.secondaryContainer to p.onSecondaryContainer
            3 -> p.primaryContainer to p.onPrimaryContainer
            else -> p.onTertiaryContainer to p.tertiaryContainer
        }
        val avatar = if (index % 2 == 0) icon(Mark.PEOPLE,fg,26) else
            label(listOf("山","禾","书","夏","影","澈","设","宁","橘")[index],18,fg)
                .apply { gravity=Gravity.CENTER }
        avatar.background = styles.shape(bg,if(index%2==0) 16 else size)
        return avatar
    }

    private fun section(root: LinearLayout, section: String) {
        val (title, tabs, entries) = when (section) {
            "guild" -> Triple("频道", listOf("发现", "我的频道"), listOf(
                "摄影社" to "# 作品交流", "读书小组" to "# 本周分享", "周末徒步" to "# 行程安排"))
            "qzone" -> Triple("好友动态", listOf("好友", "特别关心"), listOf(
                "小夏" to "今天的云停在了山腰。", "林澈" to "在新街角找到了一家书店。",
                "周末徒步" to "这周沿溪绕一圈，下午出发。"))
            else -> Triple("动态", emptyList(), listOf(
                "好友动态" to "看看朋友的新动态", "游戏中心" to "查看最近玩过的游戏", "运动" to "查看步数"))
        }
        root.addView(label(title, 22).apply {
            setPaddingRelative(dp(20), 0, dp(20), 0)
            setBackgroundColor(p.low)
        }, -1, dp(64))
        val buttons = line().apply { setPaddingRelative(dp(8), 0, dp(8), 0) }
        if (tabs.isNotEmpty()) root.addView(buttons, -1, dp(56))
        for (name in tabs) {
            val tab = label(name, 14).apply {
                gravity = Gravity.CENTER
                setOnClickListener { selected ->
                    for (i in 0 until buttons.childCount)
                        buttons.getChildAt(i).isSelected = buttons.getChildAt(i) === selected
                }
            }
            with(styles) { tab.paint(SectionTile(p, p.low, 24, 3, 4, select = true)) }
            buttons.addView(tab, LinearLayout.LayoutParams(0, -1, 1f))
        }
        buttons.getChildAt(0)?.performClick()
        entries.forEachIndexed { index, (name, summary) ->
            val item = line().apply {
                setPaddingRelative(dp(22), dp(10), dp(22), dp(10))
                addView(avatar(index, 44), dp(44), dp(44))
                addView(column().apply {
                    addView(label(name, 16).apply { typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL) })
                    addView(label(summary, 14, p.muted))
                }, weight(12))
                if (section == "qzone") gravity = Gravity.TOP
                setOnClickListener { clicks++ }
            }
            val padding = item.paddingStart
            with(styles) { item.paint(SectionTile(p, p.container, if (section == "qzone") 24 else 18, 8, 3)) }
            check(item.paddingStart == padding)
            root.addView(item, -1, dp(if (section == "qzone") 110 else 66))
        }
        check(root.getChildAt(root.childCount - 1).performClick() && clicks == 1)
        Log.i("QD3Probe", "PASS section $section night=" + p.night)
    }

    private fun chat(root: LinearLayout) {
        val head = line().apply {
            setPaddingRelative(dp(4),0,dp(8),0)
            addView(icon(Mark.BACK,p.text).apply { setOnClickListener { finish() } },dp(48),dp(48))
            addView(avatar(1,40),dp(40),dp(40))
            addView(column().apply {
                addView(label("阿禾",18).apply { typeface = Typeface.DEFAULT_BOLD })
                addView(label("在线",12,p.primary))
            }, weight(12))
            for (s in listOf(Mark.PHONE, Mark.VIDEO, Mark.MORE)) addView(icon(s,p.text),dp(46),dp(48))
        }
        root.addView(head,-1,dp(72))
        val scroller = ScrollView(this)
        val thread = column().apply { setPadding(dp(16),dp(20),dp(16),dp(12)) }
        scroller.addView(thread,-1,-2)
        root.addView(scroller,LinearLayout.LayoutParams(-1,0,1f))
        val dates = ChatDateStyles()
        fun stamp(value: String) {
            val row = FrameLayout(this)
            val date = label(value, 12, p.muted).apply { contentDescription = value }
            dates.apply(date, styles, shown = true, customTone = null)
            row.addView(date, FrameLayout.LayoutParams(-2, -2, Gravity.CENTER))
            thread.addView(row, -1, dp(50))
        }
        fun bubble(value: String, out: Boolean) {
            val res = if (out) 0x7f083ddf else 0x7f083de0
            val bg = TextBubble(qq.getDrawable(res, null), p, out, false)
            val msg = label(value,16,if (out) p.onPrimaryContainer else p.text).apply {
                maxWidth = (resources.displayMetrics.widthPixels * .77f).toInt()
                background = bg
                setPadding(dp(16),dp(12),dp(16),dp(12))
                styleBubbleText(this, p, out)
            }
            thread.addView(msg,LinearLayout.LayoutParams(-2,-2).apply {
                gravity = if (out) Gravity.END else Gravity.START
                bottomMargin = dp(10)
            })
        }
        stamp("今天  09:38")
        bubble("周末去山里走走？",false)
        bubble("好啊，去上次看日落的地方？",true)
        bubble("对！这次从北边上去，沿着溪边走，\n大约两个小时就能到山顶。",false)
        bubble("我带相机和三脚架。",true)
        stamp("今天  10:24")
        bubble("那我准备点三明治。\n还是喜欢金枪鱼的？",false)
        bubble("嗯，再加一杯冰美式 ☕",true)
        bubble("周六九点，公园南门见！",false)
        val input = AIOEditText(this).apply {
            id = Target.INPUT
            setPaddingRelative(dp(16), 0, dp(16), 0)
            hint = "输入消息"
            showSoftInputOnFocus = false
        }
        val send = AIOInputSendBtn(this).apply {
            id = Target.SEND
            text = "发送"
            setOnClickListener { clicks++ }
        }
        styles.input(input)
        styles.send(send)
        val composer = LinearLayout(this).apply {
            setPaddingRelative(dp(12),0,dp(12),0)
            addView(icon(Mark.ADD,p.onPrimaryContainer).apply { background=styles.shape(p.primaryContainer,24) },dp(44),dp(44))
            input.setCompoundDrawablesRelativeWithIntrinsicBounds(null,null,Symbol(Mark.FACE,p.muted,width=dp(24)),null)
            gravity = Gravity.CENTER_VERTICAL
            addView(input, LinearLayout.LayoutParams(0, dp(48), 1f).apply { marginStart=dp(8) })
            addView(send, LinearLayout.LayoutParams(dp(76), dp(48)).apply { marginStart = dp(8) })
        }
        root.addView(composer, -1, dp(68))
        root.post {
            checkBubbleDraw()
            checkBubbleTypography()
            checkKeys(input,send)
            root.requestFocus()
            Log.i("QD3Probe","PASS keys and bubbles night=" + p.night)
        }
    }
    private fun checkBubbleTypography() {
        val label = label("", 16)
        val text = SpannableString("链接\n第二行")
        var linkClicks = 0
        val link = object : ClickableSpan() {
            override fun onClick(widget: View) { linkClicks++ }
        }
        text.setSpan(link, 0, 2, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
        label.text = text
        label.movementMethod = LinkMovementMethod.getInstance()
        styleBubbleText(label, p, false)
        check(label.lineSpacingExtra >= 0 && label.movementMethod is LinkMovementMethod)
        check((label.text as Spanned).getSpans(0, 2, ClickableSpan::class.java).single() === link)
        link.onClick(label)
        check(linkClicks == 1)
        val roomy = dp(40).toFloat()
        label.setLineSpacing(roomy, 1f)
        styleBubbleText(label, p, true)
        check(label.lineSpacingExtra == roomy && label.currentTextColor == p.onPrimaryContainer)

        val app = packageManager.getApplicationInfo(Target.PACKAGE, 0)
        val files = listOf(app.sourceDir) + app.splitSourceDirs.orEmpty()
        val loader = PathClassLoader(files.joinToString(java.io.File.pathSeparator), ClassLoader.getSystemClassLoader())
        val custom = loader.loadClass("com.tencent.qqnt.aio.widget.SelectableFasterTextView")
        CustomBubbleSpacing(custom) // Check the original APK signatures without constructing its chat widget.
        val fixture = BubbleSpacingView(this)
        val adapter = CustomBubbleSpacing(BubbleSpacingView::class.java)
        adapter.applyTo(fixture)
        check(fixture.extra == bubbleLineExtra(resources.displayMetrics, fixture.paint.textSize,
            fixture.paint.getFontMetricsInt(null).toFloat(), 0f) && fixture.extra > 0)
        fixture.setLineSpacing(roomy, 1f)
        adapter.applyTo(fixture)
        check(fixture.extra == roomy)
        fixture.setLineSpacing(0f, 1.25f)
        adapter.applyTo(fixture)
        check(fixture.extra == 0f && fixture.multiplier == 1.25f)
        checkChatDates(loader)
        Log.i("QD3Probe", "PASS bubble typography link and QQ renderer signatures night=" + p.night)
    }
    private fun checkChatDates(loader: ClassLoader) {
        var registered = false
        val recording = object : Bridge {
            override fun after(method: Executable, argumentIndex: Int, callback: After) {
                check(method.declaringClass.classLoader === loader)
                check(method.name == "P1" && argumentIndex == 1)
                registered = true
            }
            override fun beforeKey(method: Executable, callback: Keys) = error("Unexpected key hook")
        }
        ChatDates(recording, loader) { styles }.install()
        check(registered)
        val dates = ChatDateStyles()
        val desc = "今天  09:38"
        val original = ColorDrawable(p.surface)
        val date = label(desc, 11).apply {
            contentDescription = desc
            background = original
            setPaddingRelative(dp(2), 0, dp(4), 0)
        }
        check(dates.apply(date, styles, shown = true, customTone = null))
        check(date.background !== original && date.paddingStart >= dp(12))
        val selectedTone = ColorStateList.valueOf(p.onPrimaryContainer)
        check(!dates.apply(date, styles, shown = true, customTone = selectedTone))
        check(date.background === original && date.textColors == selectedTone && date.paddingStart == dp(2))
        check(dates.apply(date, styles, shown = true, customTone = null))
        date.visibility = View.GONE
        check(!dates.apply(date, styles, shown = false, customTone = null))
        check(date.background === original && date.visibility == View.GONE && date.text.contentEquals(desc)
            && date.contentDescription.contentEquals(desc))
        Log.i("QD3Probe", "PASS NT date separator binding theme and recycled visibility night=" + p.night)
    }
    private fun checkBubbleDraw() {
        val old = GradientDrawable().apply { setSize(97, 55); setPadding(7, 8, 9, 10) }
        for (outgoing in listOf(false, true)) {
            for (rtl in listOf(false, true)) {
                val bubble = TextBubble(old, p, outgoing, rtl)
                check(bubble.intrinsicWidth == 97 && bubble.intrinsicHeight == 55)
                check(Rect().also { bubble.getPadding(it) } == Rect(7, 8, 9, 10))
                val radii = bubble.cornerRadii!!
                check((radii[4] < radii[6]) == (outgoing != rtl))
                val bitmap = Bitmap.createBitmap(dp(100), dp(64), Bitmap.Config.ARGB_8888)
                val canvas = Canvas(bitmap)
                bubble.setBounds(0, 0, bitmap.width, bitmap.height)
                bubble.draw(canvas)
                val x = bitmap.width / 2
                val y = bitmap.height / 2
                val base = if (outgoing) p.primaryContainer else p.high
                check(bitmap.getPixel(x, y) == base)
                bubble.state = intArrayOf(android.R.attr.state_pressed)
                bubble.draw(canvas)
                check(bitmap.getPixel(x, y) != base)
                val pressed = bitmap.getPixel(x, y)
                bubble.state = intArrayOf(android.R.attr.state_activated)
                bubble.draw(canvas)
                check(bitmap.getPixel(x, y) != base && bitmap.getPixel(x, y) != pressed)
                bubble.state = intArrayOf()
                bubble.draw(canvas)
                check(bitmap.getPixel(x, y) == base)
                bitmap.recycle()
            }
        }
    }
    private fun checkKeys(input: View, send: View) {
        check(input.requestFocus())
        fun key(ctrl: Boolean = true, repeat: Int = 0, action: Int = KeyEvent.ACTION_DOWN) =
            actions.key(this, KeyEvent(100, 100, action, KeyEvent.KEYCODE_ENTER, repeat,
                if (ctrl) KeyEvent.META_CTRL_ON else 0))
        check(!key(ctrl = false))
        send.isEnabled = false
        check(!key())
        send.isEnabled = true
        send.visibility = View.GONE
        check(!key())
        send.visibility = View.VISIBLE
        check(key() && key(repeat = 1) && key(action = KeyEvent.ACTION_UP))
        check(clicks == 1)
    }
}

internal class BubbleSpacingView(context: android.content.Context) : View(context) {
    val paint = TextPaint().apply { textSize = 16f }
    var extra = 0f
        private set
    var multiplier = 1f
        private set

    fun getLineSpacingExtra() = extra
    fun getLineSpacingMultiplier() = multiplier
    fun setLineSpacing(extra: Float, multiplier: Float) {
        this.extra = extra
        this.multiplier = multiplier
    }
}
