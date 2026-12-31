package dev.qd3

import android.app.Activity
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Rect
import android.graphics.Shader
import android.graphics.Typeface
import android.graphics.drawable.ColorDrawable
import android.util.Log
import android.util.TypedValue
import android.view.Gravity
import android.view.View
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.ProgressBar
import android.widget.ScrollView
import android.widget.TextView
import dalvik.system.PathClassLoader
import java.io.File
import java.lang.reflect.Executable
import kotlin.math.roundToInt

internal class QzoneCommentsProbe(private val activity: Activity, private val styles: Styles) {
    private val p = styles.p
    private val ui = QzoneCommentStyles(styles)
    private fun dp(value: Int) = p.dp(value)

    private fun targets() {
        val manager = activity.packageManager
        val res = manager.getResourcesForApplication(Target.PACKAGE)
        val expected = mapOf(
            Target.QZONE_COMMENT_ROW to "0ib", Target.QZONE_REPLY_ROW to "0ky",
            Target.QZONE_COMMENT_NAME to "09m", Target.QZONE_REPLY_NAME to "0zr",
            Target.QZONE_COMMENT_BODY to "18p", Target.QZONE_COMMENT_CUSTOM_CONTENT to "vkd",
            Target.QZONE_COMMENT_LIKE to "vke", Target.QZONE_COMMENT_LIKE_ICON to "uxt",
            Target.QZONE_COMMENT_LIKE_COUNT to "k9_", Target.QZONE_COMMENT_TIME to "4q9",
            Target.QZONE_REPLY_EXPAND to "0xj", Target.QZONE_REPLY_COLLAPSE to "0xi",
            Target.QZONE_REPLY_EXPAND_LABEL to "4zf", Target.QZONE_REPLY_EXPAND_ICON to "uv9",
            Target.QZONE_REPLY_EXPAND_LOADING to "uv_", Target.QZONE_REPLY_COLLAPSE_ICON to "0wo",
            Target.QZONE_COMMENT_FOOTER_CONTENT to "lp1", Target.QZONE_COMMENT_FOOTER_PROGRESS to "vpt",
            Target.QZONE_COMMENT_FOOTER_LABEL to "kbr", Target.QZONE_COMMENT_DIVIDER_START to "r7n",
            Target.QZONE_COMMENT_DIVIDER_END to "r7o",
            Target.QZONE_COMMENT_DEFAULT_TEXT to "qui_common_text_primary",
            Target.QZONE_COMMENT_DEFAULT_NAME to "qui_common_text_secondary"
        )
        expected.forEach { (id, name) ->
            check(res.getResourceEntryName(id) == name) { "Resource mismatch for $name" }
        }
        val info = manager.getApplicationInfo(Target.PACKAGE, 0)
        val path = (listOf(info.sourceDir) + info.splitSourceDirs.orEmpty()).joinToString(File.pathSeparator)
        val loader = PathClassLoader(path, ClassLoader.getSystemClassLoader())
        val methods = linkedSetOf<String>()
        val registrar = object : Bridge {
            override fun after(method: Executable, argumentIndex: Int, callback: After) {
                check(method.declaringClass.classLoader === loader)
                check(methods.add(method.declaringClass.simpleName + "." + method.name))
            }

            override fun beforeKey(method: Executable, callback: Keys) = error("Unexpected key hook")
        }
        QzoneComments(registrar, loader) { styles }.run {
            installRows()
            installReplyActions()
            installFooter()
        }
        check(methods == setOf(
            "QzoneFeedProDetailCommentItemView.t0", "QzoneFeedProDetailCommentItemView.s0",
            "QzoneFeedProDetailReplyItemView.t0", "QzoneFeedProDetailReplyItemView.s0",
            "QzoneFeedProDetailMoreReplyShrinkItemView.bindData", "QzoneFeedProDetailMoreReplyShrinkItemView.s0",
            "af.onCreateViewHolder", "af.onLoadMoreStart", "ab.onLoadMoreEnd"
        ))
        Log.i("QD3Probe", "PASS FeedPro targets ${expected.size} resources ${methods.size} hook signatures")
    }

    private fun column() = LinearLayout(activity).apply { orientation = LinearLayout.VERTICAL }
    private fun line() = LinearLayout(activity).apply { gravity = Gravity.CENTER_VERTICAL }
    private fun label(value: String, id: Int = View.NO_ID) = TextView(activity).apply {
        this.id = id
        text = value
        gravity = Gravity.CENTER_VERTICAL
        setTextColor(Color.MAGENTA)
    }

    fun show(root: LinearLayout, loading: Boolean) {
        targets()
        richTextChecks()
        root.setBackgroundColor(p.surface)
        root.addView(label("全部评论").apply {
            setTextColor(p.text)
            textSize = 22f
            setPaddingRelative(dp(20), 0, dp(20), 0)
            isAccessibilityHeading = true
        }, -1, dp(66))
        val content = column()
        val scroll = ScrollView(activity).apply {
            setFillViewport(true)
            addView(content, -1, -2)
        }
        root.addView(scroll, LinearLayout.LayoutParams(-1, 0, 1f))
        row(content, false, "林溪", "今天沿着河边走了一圈，晚霞刚好映在水面上。", false)
        if (!loading) row(content, true, "顾舟", "桥下也能看到倒影。下次可以带相机去。", true)
        more(content, loading)
        row(content, false, "江宁", "我也喜欢这里的步道。", true)
        footer(content, loading)
        root.post {
            check(scroll.isShown)
            Log.i("QD3Probe", "PASS FeedPro comments loading=$loading night=${p.night}")
        }
    }

    private fun row(parent: LinearLayout, reply: Boolean, author: String, words: String, selected: Boolean) {
        val wrapper = column().apply {
            if (reply) setPaddingRelative(dp(56), dp(8), 0, 0)
        }
        val row = column().apply {
            id = if (reply) Target.QZONE_REPLY_ROW else Target.QZONE_COMMENT_ROW
            setPaddingRelative(dp(16), 0, dp(16), 0)
        }
        val header = line()
        header.addView(ImageView(activity).apply {
            contentDescription = "头像"
            background = styles.shape(p.tertiaryContainer, 100)
            scaleType = ImageView.ScaleType.CENTER
            setImageDrawable(Symbol(Mark.PROFILE, p.onTertiaryContainer, width = dp(if (reply) 16 else 22)))
        }, dp(if (reply) 24 else 32), dp(if (reply) 24 else 32))
        val name = label(author, if (reply) Target.QZONE_REPLY_NAME else Target.QZONE_COMMENT_NAME).apply {
            textSize = 14f
            setTextColor(p.primary)
            setPaddingRelative(dp(8), 0, 0, 0)
        }
        header.addView(name, LinearLayout.LayoutParams(0, -2, 1f))
        val time = label("12 分钟前", Target.QZONE_COMMENT_TIME)
        header.addView(time, -2, -2)
        row.addView(header, -1, -2)
        val body = label(words, Target.QZONE_COMMENT_BODY).apply {
            textSize = 16f
            setTextColor(p.text)
            setPaddingRelative(dp(if (reply) 32 else 40), dp(4), dp(12), dp(4))
        }
        val customContent = column().apply { id = Target.QZONE_COMMENT_CUSTOM_CONTENT }
        customContent.addView(body, -1, -2)
        row.addView(customContent, -1, -2)
        val like = line().apply {
            id = Target.QZONE_COMMENT_LIKE
            setPaddingRelative(dp(10), 0, dp(10), 0)
        }
        val icon = checkNotNull(activity.getDrawable(if (selected) android.R.drawable.btn_star_big_on
            else android.R.drawable.btn_star_big_off)).mutate().apply { setTint(p.primary) }
        val animated = ImageView(activity).apply {
            id = Target.QZONE_COMMENT_LIKE_ICON
            setImageDrawable(icon)
        }
        val count = label(if (selected) "2" else "1", Target.QZONE_COMMENT_LIKE_COUNT)
        like.addView(animated, dp(16), dp(16))
        like.addView(count, LinearLayout.LayoutParams(-2, -2).apply { marginStart = dp(6) })
        row.addView(like, LinearLayout.LayoutParams(-2, dp(22)).apply { gravity = Gravity.END })
        val customBackground = ColorDrawable(Color.TRANSPARENT)
        if (reply) customContent.background = customBackground
        var clicks = 0
        var holds = 0
        like.setOnClickListener { clicks++ }
        row.setOnLongClickListener { holds++; true }
        wrapper.addView(row, -1, -2)
        parent.addView(wrapper, -1, -2)
        check(ui.row(wrapper, reply, selected))
        check(row.paddingStart == dp(16) && row.paddingEnd == dp(16) && row.paddingTop == dp(8))
        check(time.currentTextColor == p.muted)
        check(fill(row) == if (reply) p.container else p.low)
        check(fill(like) == if (selected) p.secondaryContainer else Color.TRANSPARENT)
        val first = row.background
        val likeFirst = like.background
        like.visibility = View.INVISIBLE
        check(ui.row(wrapper, reply, selected) && row.background === first && like.background === likeFirst)
        check(like.visibility == View.INVISIBLE)
        like.visibility = View.VISIBLE
        ui.like(wrapper, !selected)
        check(count.currentTextColor == if (selected) p.muted else p.onSecondaryContainer)
        check(like.background !== likeFirst)
        ui.like(wrapper, selected)
        check(like.performClick() && row.performLongClick() && clicks == 1 && holds == 1)
        check(animated.drawable === icon)
        if (reply) check(customContent.background === customBackground)
    }

    private fun more(parent: LinearLayout, loading: Boolean) {
        val wrapper = line().apply { setPaddingRelative(dp(56), dp(8), 0, dp(8)) }
        val expand = line().apply { id = Target.QZONE_REPLY_EXPAND }
        val collapse = line().apply { id = Target.QZONE_REPLY_COLLAPSE }
        val expandLabel = label("展开 2 条回复", Target.QZONE_REPLY_EXPAND_LABEL)
        val collapseLabel = label("收起回复")
        val expandArrow = ImageView(activity).apply {
            id = Target.QZONE_REPLY_EXPAND_ICON
            setImageDrawable(Symbol(Mark.BACK, p.onSecondaryContainer, width = dp(14)))
            rotation = -90f
        }
        val collapseArrow = ImageView(activity).apply {
            id = Target.QZONE_REPLY_COLLAPSE_ICON
            setImageDrawable(Symbol(Mark.BACK, p.onSecondaryContainer, width = dp(14)))
            rotation = 90f
        }
        val progress = spinner(Target.QZONE_REPLY_EXPAND_LOADING)
        var clicks = 0
        expand.setOnClickListener { clicks++ }
        collapse.setOnClickListener { clicks++ }
        expand.addView(expandLabel, -2, -2)
        expand.addView(expandArrow, dp(16), dp(16))
        expand.addView(progress, dp(16), dp(16))
        collapse.addView(collapseLabel, -2, -2)
        collapse.addView(collapseArrow, dp(16), dp(16))
        wrapper.addView(expand, -2, -2)
        wrapper.addView(collapse, -2, -2)
        parent.addView(wrapper, -1, -2)

        fun bind(expanded: Boolean, fetching: Boolean) {
            expand.visibility = if (expanded) View.GONE else View.VISIBLE
            collapse.visibility = if (expanded) View.VISIBLE else View.GONE
            expandArrow.visibility = if (fetching) View.GONE else View.VISIBLE
            progress.visibility = if (fetching) View.VISIBLE else View.GONE
            check(ui.more(wrapper))
            check(expand.visibility == if (expanded) View.GONE else View.VISIBLE)
            check(collapse.visibility == if (expanded) View.VISIBLE else View.GONE)
            check(expandArrow.visibility == if (fetching) View.GONE else View.VISIBLE)
            check(progress.visibility == if (fetching) View.VISIBLE else View.GONE)
            check(expand.minimumHeight == dp(48) && collapse.minimumHeight == dp(48))
            check(expand.paddingStart == dp(16) && collapse.paddingEnd == dp(16))
            check(expandLabel.currentTextColor == p.onSecondaryContainer && collapseLabel.currentTextColor == p.onSecondaryContainer)
            check(fill(expand) == p.secondaryContainer && fill(collapse) == p.secondaryContainer)
        }
        bind(false, false)
        check(expand.performClick() && clicks == 1)
        val surface = expand.background
        bind(true, false)
        check(collapse.performClick() && clicks == 2 && expand.background === surface)
        bind(!loading, loading)
    }

    private fun footer(parent: LinearLayout, loading: Boolean) {
        val row = line().apply {
            id = Target.QZONE_COMMENT_FOOTER_CONTENT
            gravity = Gravity.CENTER
            setPaddingRelative(dp(24), 0, dp(24), 0)
        }
        val progress = spinner(Target.QZONE_COMMENT_FOOTER_PROGRESS)
        val status = label("", Target.QZONE_COMMENT_FOOTER_LABEL).apply {
            setPaddingRelative(dp(8), 0, dp(8), 0)
        }
        val dividers = listOf(Target.QZONE_COMMENT_DIVIDER_START, Target.QZONE_COMMENT_DIVIDER_END)
            .map { id -> View(activity).apply { this.id = id } }
        row.addView(dividers[0], LinearLayout.LayoutParams(0, dp(1), 1f))
        row.addView(progress, dp(18), dp(18))
        row.addView(status, -2, -2)
        row.addView(dividers[1], LinearLayout.LayoutParams(0, dp(1), 1f))
        parent.addView(row, -1, dp(68))

        fun bind(fetching: Boolean, more: Boolean) {
            status.text = if (fetching) "正在加载更多评论" else "没有更多评论了"
            progress.visibility = if (fetching) View.VISIBLE else View.GONE
            row.visibility = if (more && !fetching) View.GONE else View.VISIBLE
            dividers.forEach { it.visibility = if (fetching) View.GONE else View.VISIBLE }
            ui.footer(row)
            check(progress.indeterminateTintList?.defaultColor == p.primary)
            check(status.currentTextColor == p.muted)
            check(progress.visibility == if (fetching) View.VISIBLE else View.GONE)
            check(row.visibility == if (more && !fetching) View.GONE else View.VISIBLE)
            check(dividers.all { it.visibility == if (fetching) View.GONE else View.VISIBLE })
            check(row.paddingStart == dp(24) && fill(row) == p.container)
        }
        bind(true, true)
        val surface = row.background
        bind(false, true)
        check(row.background === surface)
        bind(loading, loading)
    }

    private fun spinner(id: Int) = ProgressBar(activity, null, android.R.attr.progressBarStyleSmall).apply {
        this.id = id
        isIndeterminate = true
    }

    private fun richTextChecks() {
        val display = activity.resources.displayMetrics
        val nominal = (15f * display.density).roundToInt().toFloat()
        val oldColor = Color.MAGENTA
        val ink = Paint().apply { color = oldColor }
        var size = nominal
        var writes = 0
        fun style(name: Boolean = false, custom: Boolean = false) {
            ui.richText(display, ink, intArrayOf(oldColor), name, custom, size,
                { ink.color = it; writes++ },
                { unit, sp -> size = TypedValue.applyDimension(unit, sp, display); writes++ })
        }
        style()
        val expected = TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_SP, 16f, display)
        check(ink.color == p.text && size == expected)
        val previous = writes
        style()
        check(writes == previous)
        ink.color = oldColor
        size = nominal * 2f
        style()
        check(ink.color == p.text && size == nominal * 2f)
        ink.color = oldColor
        size = nominal
        ink.typeface = Typeface.MONOSPACE
        style()
        check(ink.color == oldColor && size == nominal)
        ink.typeface = Typeface.DEFAULT
        ink.shader = LinearGradient(0f, 0f, 16f, 16f, Color.RED, Color.BLUE, Shader.TileMode.CLAMP)
        style(name = true)
        check(ink.color == oldColor && ink.shader != null)
        ink.shader = null
        style(custom = true)
        check(ink.color == oldColor && size == nominal)
        ink.color = Color.GREEN
        style()
        check(ink.color == Color.GREEN && size == nominal)
        ink.color = oldColor
        ink.typeface = Typeface.DEFAULT_BOLD
        style(name = true)
        check(ink.color == p.primary && ink.typeface == Typeface.DEFAULT_BOLD)
    }

    private fun fill(view: View): Int {
        val background = checkNotNull(view.background)
        val bounds = Rect(background.bounds)
        val bitmap = Bitmap.createBitmap(dp(100), dp(52), Bitmap.Config.ARGB_8888)
        return try {
            background.setBounds(0, 0, bitmap.width, bitmap.height)
            background.draw(Canvas(bitmap))
            bitmap.getPixel(bitmap.width / 2, bitmap.height / 2)
        } finally {
            background.bounds = bounds
            bitmap.recycle()
        }
    }
}
