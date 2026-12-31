package dev.qd3

import android.content.res.ColorStateList
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.os.Build
import android.util.TypedValue
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.view.ViewGroup.LayoutParams.MATCH_PARENT
import android.view.ViewGroup.LayoutParams.WRAP_CONTENT
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.ProgressBar
import android.widget.TextView
import java.lang.reflect.Executable
import java.util.WeakHashMap

/** The standalone split pane uses the common block machinery with a custom terminal view. */
internal class GuildRecommendationPaging(
    private val bridge: Bridge, private val loader: ClassLoader, private val styles: () -> Styles
) {
    private val footers = WeakHashMap<View, Boolean>()
    private val refreshIndicators = WeakHashMap<ImageView, Unit>()

    fun install() {
        val blockPrefix = "com.tencent.biz.richframework.part.block."
        val host = loader.loadClass(blockPrefix + "BlockContainer")
        val merger = loader.loadClass(blockPrefix + "BlockMerger")
        val container = merger.getMethod("getBlockContainer")
        val provider = loader.loadClass("com.tencent.biz.richframework.part.IRefreshViewProvider")
        val refresh = loader.loadClass(Target.PACKAGE + ".guild.discovery.widget.DiscoveryLoadingHeaderView")
        val image = refresh.getDeclaredField("d").apply { isAccessible = true }
        val base = loader.loadClass(blockPrefix + "base.PullLoadMoreAdapter")
        val holder = loader.loadClass("androidx.recyclerview.widget.RecyclerView\$ViewHolder")
        val itemView = holder.getField("itemView")
        val fragment = loader.loadClass(Target.PACKAGE + ".guild.discovery.guildblockdetail.newrecommend.GuildNewRecommendFragment")
        val hostRoot = loader.loadClass(Target.PACKAGE + ".guild.base.QQGuildCustomTitleBarFragment").getField("G")

        fun owned(adapter: Any): Boolean = merger.isInstance(adapter) && inPane(container.invoke(adapter) as? View)

        after(host.getMethod("setRefreshHeader", provider)) { receiver, arg ->
            if (inPane(receiver as? View) && refresh.isInstance(arg)) {
                val indicator = image.get(arg) as? ImageView ?: return@after
                refreshIndicators[indicator] = Unit
                GuildRecommendationPagingStyles(styles()).refresh(indicator)
            }
        }
        after(base.getDeclaredMethod("setCustomNoMoreDataView", View::class.java)) { receiver, arg ->
            if (arg is FrameLayout && owned(receiver) && GuildRecommendationPagingStyles(styles()).terminal(arg))
                footers[arg] = true
        }
        after(base.getDeclaredMethod("onBindProgressViewHolder", holder, Integer.TYPE)) { receiver, arg ->
            if (arg != null && owned(receiver)) {
                val row = itemView.get(arg) as? View ?: return@after
                if (GuildRecommendationPagingStyles(styles()).progress(row)) footers[row] = false
            }
        }
        after(fragment.getDeclaredMethod("onPostThemeChanged")) { receiver, _ ->
            val root = hostRoot.get(receiver) as? View ?: return@after
            val ui = GuildRecommendationPagingStyles(styles())
            for ((view, terminal) in footers.toMap()) if (inside(view, root)) {
                if (terminal) ui.terminal(view) else ui.progress(view)
            }
            for (view in refreshIndicators.keys.toList()) if (inside(view, root)) ui.refresh(view)
        }
    }

    private fun inPane(view: View?): Boolean =
        view?.id == Target.GUILD_RECOMMEND_CONTENT &&
            ((view.parent as? View)?.parent as? View)?.id == Target.GUILD_RECOMMEND_SPLIT

    private fun inside(view: View, root: View): Boolean {
        var parent = view.parent as? View
        while (parent != null) {
            if (parent === root) return true
            parent = parent.parent as? View
        }
        return false
    }

    private fun after(method: Executable, apply: (Any, Any?) -> Unit) {
        bridge.after(method) { receiver, argument, result ->
            attempt { apply(receiver, argument) }
            result
        }
    }
}

/** Gives QQ's existing indicators and captions semantic color and scalable dimensions. */
internal class GuildRecommendationPagingStyles(private val styles: Styles) {
    private val p get() = styles.p

    fun refresh(image: ImageView) {
        val tint = ColorStateList.valueOf(p.primary)
        if (image.imageTintList != tint) image.imageTintList = tint
    }

    fun progress(row: View): Boolean {
        val area = row.findViewById<LinearLayout>(Target.GUILD_RECOMMEND_PROGRESS_BODY) ?: return false
        val meter = area.findViewById<ProgressBar>(Target.MY_GUILD_FOOTER_PROGRESS) ?: return false
        val label = area.findViewById<TextView>(Target.MY_GUILD_FOOTER_LABEL) ?: return false
        val lp = area.layoutParams ?: return false
        if (lp.height != WRAP_CONTENT) {
            lp.height = WRAP_CONTENT
            area.layoutParams = lp
        }
        if (area.minimumHeight != p.dp(48)) area.minimumHeight = p.dp(48)
        padding(area, 12, 8)
        padding(label, 0, 0)
        label(label)
        val meterParams = meter.layoutParams as? LinearLayout.LayoutParams ?: return false
        if (meterParams.width != p.dp(24) || meterParams.height != p.dp(24) ||
            meterParams.marginEnd != p.dp(8) || meterParams.marginStart != 0) {
            meterParams.setMargins(0, 0, 0, 0)
            meterParams.marginEnd = p.dp(8)
            meterParams.marginStart = 0
            meterParams.width = p.dp(24)
            meterParams.height = p.dp(24)
            meter.layoutParams = meterParams
        }
        val tint = ColorStateList.valueOf(p.primary)
        if (meter.indeterminateTintList != tint) meter.indeterminateTintList = tint
        return true
    }

    fun terminal(row: View): Boolean {
        if (row !is FrameLayout || row.childCount != 1) return false
        val caption = row.getChildAt(0) as? TextView ?: return false
        if (caption.id != Target.MY_GUILD_FOOTER_LABEL) return false
        val root = row.layoutParams
        if (root == null) row.layoutParams = FrameLayout.LayoutParams(MATCH_PARENT, WRAP_CONTENT)
        else if (root.height != WRAP_CONTENT) {
            root.height = WRAP_CONTENT
            row.layoutParams = root
        }
        val lp = caption.layoutParams as? FrameLayout.LayoutParams ?: return false
        if (lp.height != WRAP_CONTENT || lp.width != WRAP_CONTENT || lp.gravity != Gravity.CENTER) {
            lp.height = WRAP_CONTENT
            lp.width = WRAP_CONTENT
            lp.gravity = Gravity.CENTER
            caption.layoutParams = lp
        }
        label(caption)
        if ((caption.background as? FooterTone)?.palette !== p) with(styles) { caption.paint(FooterTone(p)) }
        padding(row, 12, 12)
        padding(caption, 12, 6)
        return true
    }

    private fun label(view: TextView) {
        fun sp(value: Int) = TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_SP, value.toFloat(), view.resources.displayMetrics)
        if (view.textSize != sp(14)) view.textSize = 14f
        val linePx = sp(20).toInt()
        if (view.lineHeight != linePx) {
            if (Build.VERSION.SDK_INT >= 28) view.setLineHeight(linePx)
            else view.setLineSpacing(linePx - view.paint.getFontMetricsInt(null).toFloat(), 1f)
        }
        if (view.typeface != Typeface.DEFAULT) view.typeface = Typeface.DEFAULT
        if (view.currentTextColor != p.muted || view.textColors.isStateful) view.setTextColor(p.muted)
        if (view.gravity != Gravity.CENTER) view.gravity = Gravity.CENTER
    }

    private fun padding(view: View, horizontal: Int, vertical: Int) {
        val x = p.dp(horizontal)
        val y = p.dp(vertical)
        if (view.paddingStart != x || view.paddingEnd != x || view.paddingTop != y || view.paddingBottom != y)
            view.setPaddingRelative(x, y, x, y)
    }

    private class FooterTone(val palette: Palette) : GradientDrawable() {
        init { setColor(palette.container); cornerRadius = palette.dp(999).toFloat() }
    }
}
