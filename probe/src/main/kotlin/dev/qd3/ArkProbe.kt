package dev.qd3

import android.app.Activity
import android.graphics.Color
import android.graphics.Outline
import android.graphics.Rect
import android.graphics.drawable.AnimationDrawable
import android.graphics.drawable.ColorDrawable
import android.graphics.drawable.GradientDrawable
import android.graphics.drawable.RippleDrawable
import android.text.SpannableString
import android.util.Log
import android.view.Gravity
import android.view.View
import android.view.ViewOutlineProvider
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.RelativeLayout
import android.widget.ScrollView
import android.widget.TextView
import dalvik.system.PathClassLoader
import java.io.File
import java.lang.reflect.Executable
import kotlin.math.max
import kotlin.math.min

internal class ArkProbe(private val activity: Activity, private val styles: Styles) {
    private val p = styles.p
    private val ui = ArkStyles { styles }
    private fun dp(n: Int) = p.dp(n)
    private val qq by lazy { activity.packageManager.getResourcesForApplication(Target.PACKAGE) }
    @android.annotation.SuppressLint("ResourceType") // Both IDs are validated in QQ resources by targets().
    private fun failureIcon(retry: Boolean) = qq.getDrawable(if (retry) 0x7f0806a5 else 0x7f0806a4, null)

    private fun targets() {
        val resources = mapOf(
            Target.AIO_ARK_VIEW to "y_", Target.AIO_ARK_PLACEHOLDER to "eet", Target.AIO_ARK_ICON to "vpg",
            Target.AIO_ARK_LABEL to "vpu", Target.AIO_ARK_CONTENT to "loading", 0x7f0a0750 to "yc",
            0x7f0a0770 to "mx_", 0x7f0806a4 to "c_i", 0x7f0806a5 to "c_j",
            0x7f083e17 to "qui_common_fill_standard_primary_bg_corner_12", 0x7f120782 to "s3",
            0x7f120787 to "s5"
        )
        resources.forEach { (id, name) -> check(qq.getResourceEntryName(id) == name) }
        val info = activity.packageManager.getApplicationInfo(Target.PACKAGE, 0)
        val path = (listOf(info.sourceDir) + info.splitSourceDirs.orEmpty()).joinToString(File.pathSeparator)
        val loader = PathClassLoader(path, ClassLoader.getSystemClassLoader())
        val registered = mutableMapOf<String, Int>()
        val bridge = object : Bridge {
            override fun after(method: Executable, argumentIndex: Int, callback: After) {
                check(method.declaringClass.classLoader === loader)
                check(method.declaringClass.simpleName == "ArkAppView")
                check(registered.put(method.name, argumentIndex) == null)
            }
            override fun beforeKey(method: Executable, callback: Keys) = error("Unexpected key hook")
        }
        ArkCards(bridge, loader) { styles }.run {
            installPlaceholders()
            installFrame()
        }
        check(registered == mapOf("onLoading" to 0, "onLoadFailed" to 1, "onLoadSuccess" to 0, "b" to 1))
        Log.i("QD3Probe", "PASS Ark target " + resources.size + " resources and " + registered.size + " hooks")
    }

    private inner class Fixture(text: String) {
        val icon = ImageView(activity).apply { id = Target.AIO_ARK_ICON }
        val label = TextView(activity).apply {
            id = Target.AIO_ARK_LABEL
            textSize = 12f
            setTextColor(Color.MAGENTA)
            gravity = Gravity.CENTER
            setText(SpannableString(text), TextView.BufferType.SPANNABLE)
        }
        val originalText = label.text
        val group = LinearLayout(activity).apply {
            id = Target.AIO_ARK_CONTENT
            gravity = Gravity.CENTER
            orientation = LinearLayout.VERTICAL
            addView(icon, LinearLayout.LayoutParams(dp(28), dp(28)).apply { gravity = Gravity.CENTER })
            addView(label, LinearLayout.LayoutParams(-2, -2).apply { gravity = Gravity.CENTER })
        }
        val hostBackground = ColorDrawable(Color.MAGENTA)
        val panel = RelativeLayout(activity).apply {
            id = Target.AIO_ARK_PLACEHOLDER
            contentDescription = "示例卡片"
            background = hostBackground
            setPaddingRelative(dp(12), 0, dp(12), 0)
            addView(group, RelativeLayout.LayoutParams(-2, -2).apply { addRule(RelativeLayout.CENTER_IN_PARENT) })
        }

        fun render(state: ArkPlaceholder, model: Boolean = true) {
            check(ui.placeholder(panel, state, model))
            check(label.text === originalText && panel.contentDescription == "示例卡片")
            check(panel.paddingStart == dp(12) && panel.paddingEnd == dp(12))
            check(contrast(label.currentTextColor, arkFill(p, state)) >= 4.5)
        }
    }

    fun show(root: LinearLayout) {
        targets()
        val column = LinearLayout(activity).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(16), dp(12), dp(16), dp(24))
        }
        root.addView(ScrollView(activity).apply { addView(column) })
        fun title(value: String, size: Float = 14f) {
            column.addView(TextView(activity).apply {
                text = value
                textSize = size
                setTextColor(if (size >= 20f) p.text else p.muted)
                setPadding(0, dp(12), 0, dp(8))
            })
        }
        fun add(fixture: Fixture, height: Int) =
            column.addView(fixture.panel, LinearLayout.LayoutParams(-1, dp(height)))

        title("聊天卡片 · Ark", 24f)
        title("加载中")
        val loading = Fixture("正在加载卡片…")
        fun animation() = AnimationDrawable().apply {
            addFrame(Symbol(Mark.MORE, p.primary, width = dp(24)), 400)
            addFrame(Symbol(Mark.MORE, p.muted, width = dp(24)), 400)
        }
        val animated = animation()
        loading.icon.setImageDrawable(animated)
        add(loading, 104)
        loading.render(ArkPlaceholder.LOADING)
        check(loading.icon.drawable === animated && loading.panel.background is GradientDrawable)
        loading.icon.post { animated.start() }

        title("失败 · 可重试")
        val retry = Fixture("加载失败，轻触重试")
        retry.icon.setImageDrawable(failureIcon(true))
        var clicks = 0
        var holds = 0
        retry.panel.setOnClickListener { clicks++ }
        retry.panel.setOnLongClickListener { holds++; true }
        add(retry, 88)
        retry.render(ArkPlaceholder.FAILURE, model = false)
        check(retry.panel.background !is RippleDrawable)
        retry.render(ArkPlaceholder.FAILURE)
        check(retry.panel.background is RippleDrawable && retry.label.currentTextColor == p.primary)
        check(retry.panel.performClick() && retry.panel.performLongClick() && clicks == 1 && holds == 1)
        retry.panel.isEnabled = false
        retry.render(ArkPlaceholder.FAILURE)
        check(retry.label.currentTextColor == p.muted)
        retry.panel.isEnabled = true
        retry.render(ArkPlaceholder.FAILURE)

        title("失败 · 无重试入口")
        val failure = Fixture("这条卡片暂时不可用")
        failure.icon.setImageDrawable(failureIcon(false))
        failure.panel.setOnClickListener { error("Unexpected click") }
        failure.panel.setOnClickListener(null)
        check(failure.panel.isClickable && !failure.panel.hasOnClickListeners())
        add(failure, 88)
        failure.render(ArkPlaceholder.FAILURE)
        check(failure.panel.background !is RippleDrawable && failure.icon.imageTintList?.defaultColor == p.error)

        title("离线 · 紧凑占位")
        val offline = Fixture("离线卡片不可用")
        offline.icon.setImageDrawable(Symbol(Mark.FORUM, p.muted, width = dp(24)))
        add(offline, 52)
        offline.render(ArkPlaceholder.OFFLINE)
        check(offline.group.orientation == LinearLayout.HORIZONTAL && offline.icon.layoutParams.width == dp(24))
        check((offline.label.layoutParams as LinearLayout.LayoutParams).let { it.marginStart == dp(8) && it.topMargin == 0 })

        title("加载成功 · 保留内容")
        val success = FrameLayout(activity).apply {
            id = Target.AIO_ARK_VIEW
            setBackgroundColor(p.secondaryContainer)
            addView(TextView(activity).apply {
                text = "示例内容由 QQ 绘制"
                textSize = 14f
                setTextColor(p.onSecondaryContainer)
                gravity = Gravity.CENTER
            }, FrameLayout.LayoutParams(-1, -1))
        }
        column.addView(success, LinearLayout.LayoutParams(-1, dp(72)))
        check(success.outlineProvider === ViewOutlineProvider.BACKGROUND)
        check(ui.frame(success, true) && success.clipToOutline)
        check(!ui.frame(success, false) && !success.clipToOutline &&
            success.outlineProvider === ViewOutlineProvider.BACKGROUND)
        check(ui.frame(success, true))
        success.post {
            val outline = Outline()
            val rect = Rect()
            success.outlineProvider.getOutline(success, outline)
            check(outline.canClip() && outline.getRect(rect) && outline.radius == dp(12).toFloat())
            check(rect == Rect(0, 0, success.width, success.height))

            val recycled = Fixture("复用卡片")
            recycled.render(ArkPlaceholder.OFFLINE)
            val nextAnimation = animation()
            recycled.icon.setImageDrawable(nextAnimation)
            recycled.render(ArkPlaceholder.LOADING)
            check(recycled.icon.drawable === nextAnimation && recycled.icon.imageTintList == null)
            check(recycled.group.orientation == LinearLayout.VERTICAL && recycled.icon.layoutParams.width == dp(28))
            check((recycled.label.layoutParams as LinearLayout.LayoutParams).let {
                it.marginStart == 0 && it.topMargin == dp(8)
            })
            check(recycled.panel.visibility == View.VISIBLE && success.visibility == View.VISIBLE)
            recycled.panel.visibility = View.GONE
            ui.restorePlaceholder(recycled.panel)
            check(recycled.panel.visibility == View.GONE && recycled.panel.background === recycled.hostBackground)
            check(!ui.placeholder(recycled.panel, ArkPlaceholder.LOADING))
            Log.i("QD3Probe", "PASS NT Ark states night=" + p.night)
        }
    }

    private fun contrast(a: Int, b: Int): Double {
        val l = Color.luminance(a).toDouble()
        val r = Color.luminance(b).toDouble()
        return (max(l, r) + .05) / (min(l, r) + .05)
    }
}
