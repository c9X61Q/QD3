package dev.qd3

import android.app.Activity
import android.content.res.ColorStateList
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.ColorFilter
import android.graphics.Outline
import android.graphics.Paint
import android.graphics.Path
import android.graphics.PixelFormat
import android.graphics.Rect
import android.graphics.drawable.Drawable
import android.graphics.drawable.GradientDrawable
import android.util.Log
import android.view.Gravity
import android.view.KeyEvent
import android.view.View
import android.view.ViewOutlineProvider
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.ProgressBar
import android.widget.ScrollView
import android.widget.TextView
import dalvik.system.PathClassLoader
import java.lang.reflect.Executable

/** Only synthetic media. The target APK is used for resource names and uninitialized class signatures. */
internal class MediaProbe(private val activity: Activity, private val styles: Styles) {
    private val p = styles.p
    private val media = MediaStyles { styles }
    private var clicks = 0
    private var longClicks = 0
    private fun dp(n: Int) = p.dp(n)
    private fun label(value: String, size: Int, color: Int = p.text) = TextView(activity).apply {
        text = value
        textSize = size.toFloat()
        setTextColor(color)
        gravity = Gravity.CENTER_VERTICAL
    }

    private fun verifyHooks() {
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
        val host = MediaBubbles(recorder, loader) { styles }
        host.installImage()
        host.installMultiImage()
        host.installVideo()
        host.installVoice()
        host.installFile()
        host.installOnlineFile()
        check(registered.size == 11) { registered.toString() }
        Log.i("QD3Probe", "PASS QQ media hook signatures " + registered.joinToString())
    }

    fun show(root: LinearLayout) {
        verifyHooks()
        val header = label("聊天媒体组件", 22).apply { setPaddingRelative(dp(20), 0, dp(20), 0) }
        root.addView(header, -1, dp(64))
        val thread = LinearLayout(activity).apply {
            orientation = LinearLayout.VERTICAL
            setPaddingRelative(dp(16), dp(4), dp(16), dp(12))
        }
        val scroller = ScrollView(activity).apply { addView(thread, -1, -2) }
        root.addView(scroller, -1, -1)

        fun row(view: View, width: Int, height: Int, outgoing: Boolean) {
            thread.addView(view, LinearLayout.LayoutParams(dp(width), dp(height)).apply {
                gravity = if (outgoing) Gravity.END else Gravity.START
                bottomMargin = dp(13)
            })
        }

        val photo = FrameLayout(activity).apply {
            setOnClickListener { clicks++ }
            setOnLongClickListener { longClicks++; true }
            contentDescription = "打开示例图片"
        }
        val photoShape = media.pictureRadii(photo, false)
        photo.background = Landscape(photoShape, Color.rgb(208, 221, 224), Color.rgb(53, 99, 100))
        photo.foreground = ThumbnailBorder(p, photoShape)
        row(photo, 205, 116, false)

        val gallery = FrameLayout(activity)
        val thumbnails = LinearLayout(activity).apply {
            setPadding(dp(6), dp(6), dp(6), dp(15))
            gravity = Gravity.CENTER_VERTICAL
        }
        val paints = listOf(0xff9a6b53.toInt(), 0xff4c6e91.toInt(), 0xff5f7650.toInt())
        for ((i, ink) in paints.withIndex()) thumbnails.addView(View(activity).apply {
            background = Landscape(FloatArray(8) { dp(10).toFloat() }, 0xffddd9ce.toInt(), ink)
        }, LinearLayout.LayoutParams(0, -1, 1f).apply { if (i < 2) marginEnd = dp(4) })
        gallery.addView(thumbnails, -1, -1)
        val counter = label("3 张", 12).apply {
            gravity = Gravity.CENTER
            setPadding(dp(8), 0, dp(8), 0)
        }
        media.counter(counter, true)
        gallery.addView(counter, FrameLayout.LayoutParams(-2, dp(24), Gravity.TOP or Gravity.END).apply {
            topMargin = dp(10)
            marginEnd = dp(10)
        })
        val transfer = progress(68)
        gallery.addView(transfer, FrameLayout.LayoutParams(-1, dp(4), Gravity.BOTTOM).apply {
            marginStart = dp(13)
            marginEnd = dp(13)
            bottomMargin = dp(7)
        })
        media.panel(gallery, true)
        media.progress(transfer, true)
        row(gallery, 236, 94, true)

        val video = FrameLayout(activity)
        val videoCover = View(activity).apply {
            background = Landscape(FloatArray(8), 0xffc9d6e4.toInt(), 0xff53668a.toInt())
            clipToOutline = true
        }
        val originalOutline = videoCover.outlineProvider
        video.addView(videoCover, -1, -1)
        media.videoLayer(videoCover, true)
        val play = label("▶", 17, p.onPrimary).apply {
            gravity = Gravity.CENTER
            background = styles.ripple(styles.shape(p.primary, 24))
            setOnClickListener { clicks++ }
            contentDescription = "播放示例视频"
        }
        video.addView(play, FrameLayout.LayoutParams(dp(48), dp(48), Gravity.CENTER))
        val stamp = label("0:24", 12, p.onPrimary).apply {
            gravity = Gravity.CENTER
            background = styles.shape(p.primary, 12)
        }
        video.addView(stamp, FrameLayout.LayoutParams(dp(44), dp(22), Gravity.END or Gravity.BOTTOM).apply {
            marginEnd = dp(12)
            bottomMargin = dp(8)
        })
        row(video, 225, 108, false)

        val voice = LinearLayout(activity).apply {
            gravity = Gravity.CENTER_VERTICAL
            setPaddingRelative(dp(10), 0, dp(16), 0)
        }
        val voicePlay = ImageView(activity).apply {
            setImageDrawable(Symbol(Mark.PHONE, p.primary, width = dp(22)))
            scaleType = ImageView.ScaleType.CENTER
            contentDescription = "播放示例语音"
            setOnClickListener { clicks++ }
        }
        val duration = label("0:08", 14)
        val color = media.color(true)
        voice.addView(voicePlay, dp(48), -1)
        voice.addView(View(activity).apply {
            background = Wave(color)
        }, LinearLayout.LayoutParams(0, dp(32), 1f).apply { marginEnd = dp(8) })
        voice.addView(duration, -2, -1)
        media.panel(voice, true, voice = true)
        media.voiceLabel(duration, color)
        media.voiceIcon(voicePlay, color)
        row(voice, 192, 53, true)

        fun file(outgoing: Boolean, title: String, detail: String, downloaded: Boolean): Triple<LinearLayout, TextView, ProgressBar> {
            val card = LinearLayout(activity).apply {
                gravity = Gravity.CENTER_VERTICAL
                setPaddingRelative(dp(13), dp(8), dp(13), dp(8))
                setOnClickListener { clicks++ }
            }
            val icon = label("PDF", 12, p.onTertiaryContainer).apply {
                gravity = Gravity.CENTER
                background = styles.shape(p.tertiaryContainer, 12)
            }
            card.addView(icon, dp(42), dp(42))
            val content = LinearLayout(activity).apply { orientation = LinearLayout.VERTICAL }
            card.addView(content, LinearLayout.LayoutParams(0, -2, 1f).apply { marginStart = dp(10) })
            val titleView = label(title, 16)
            val detailView = label(detail, 12)
            content.addView(titleView, -1, dp(25))
            content.addView(detailView, -1, dp(20))
            val progress = progress(if (downloaded) 100 else 54)
            progress.visibility = if (downloaded) View.GONE else View.VISIBLE
            content.addView(progress, -1, dp(4))
            media.panel(card, outgoing)
            media.fileLabels(titleView, detailView, outgoing)
            media.progress(progress, outgoing)
            row(card, 242, 72, outgoing)
            return Triple(card, titleView, progress)
        }
        val (card, title, bar) = file(false, "徒步路线.pdf", "1.2 MB · 下载中", false)
        file(true, "行程备忘.pdf", "860 KB · 在线文件", true)

        root.post {
            check(photo.performClick() && photo.performLongClick())
            check(play.performClick() && voicePlay.performClick() && card.performClick())
            check(clicks == 4 && longClicks == 1)
            check(transfer.progress == 68 && bar.progress == 54)
            check(bar.progressTintList?.defaultColor == p.primary)
            check(voice.paddingStart == dp(10) && card.paddingStart == dp(13))
            check(title.currentTextColor == p.text && duration.currentTextColor == color)
            check(voicePlay.imageTintList?.defaultColor == color)
            check(videoCover.clipToOutline && videoCover.outlineProvider !== originalOutline)
            val outline = Outline().also { videoCover.outlineProvider.getOutline(videoCover, it) }
            check(outline.radius == dp(20).toFloat())
            media.videoLayer(videoCover, false)
            check(videoCover.clipToOutline && videoCover.outlineProvider === originalOutline)
            media.videoLayer(videoCover, true)
            verifyRecycle()
            Log.i("QD3Probe", "PASS media images video voice files night=" + p.night)
        }
    }

    private fun progress(value: Int) = ProgressBar(activity, null, android.R.attr.progressBarStyleHorizontal).apply {
        minHeight = 0
        progress = value
    }

    private fun verifyRecycle() {
        val view = TextView(activity).apply {
            setPaddingRelative(dp(12), dp(3), dp(8), dp(4))
        }
        val original = GradientDrawable().apply {
            setColor(0xff794388.toInt())
            setSize(73, 51)
            setPadding(1, 2, 3, 4)
        }
        view.background = original
        view.setPaddingRelative(dp(12), dp(3), dp(8), dp(4))
        media.panel(view, false)
        val first = view.background as MediaPanel
        check(first.intrinsicWidth == 73 && first.intrinsicHeight == 51)
        check(Rect().also { first.getPadding(it) } == Rect(1, 2, 3, 4))
        view.layoutDirection = View.LAYOUT_DIRECTION_RTL
        media.panel(view, true)
        val second = view.background as MediaPanel
        check(second.outgoing && second.rtl && view.paddingStart == dp(12)) {
            "Rebound bubble outgoing=${second.outgoing} rtl=${second.rtl} start=${view.paddingStart} expected=${dp(12)}"
        }
        val bmp = Bitmap.createBitmap(dp(150), dp(60), Bitmap.Config.ARGB_8888)
        second.setBounds(0, 0, bmp.width, bmp.height)
        val canvas = Canvas(bmp)
        val x = bmp.width / 2
        val y = bmp.height / 2
        second.draw(canvas)
        check(bmp.getPixel(x, y) == p.primaryContainer)
        second.state = intArrayOf(android.R.attr.state_pressed)
        second.draw(canvas)
        check(bmp.getPixel(x, y) != p.primaryContainer)
        bmp.recycle()
        media.panel(view, null)
        check(view.background === original && view.paddingStart == dp(12))
        media.panel(view, true)
        val other = styles.shape(p.tertiaryContainer, 10)
        view.background = other
        media.panel(view, null)
        check(view.background === other)
        val tint = ColorStateList.valueOf(p.tertiaryContainer)
        val bar = progress(42).apply { progressTintList = tint }
        media.progress(bar, true)
        check(bar.progress == 42 && bar.progressTintList?.defaultColor == p.onPrimaryContainer)
        media.progress(bar, null)
        check(bar.progress == 42 && bar.progressTintList == tint)
    }

    private class Wave(private val color: Int) : Drawable() {
        private val paint = Paint(Paint.ANTI_ALIAS_FLAG)
        override fun draw(canvas: Canvas) {
            val amplitudes = intArrayOf(2, 5, 9, 14, 9, 5, 8, 13, 16, 11, 3, 7, 10, 6, 3, 8, 5)
            val step = bounds.width().toFloat() / amplitudes.size
            for ((i, amplitude) in amplitudes.withIndex()) {
                paint.color = color
                paint.alpha = if (i < 9) 255 else 100
                val center = bounds.exactCenterY()
                val h = amplitude / 16f * bounds.height() / 2f
                val left = bounds.left + i * step
                canvas.drawRoundRect(left, center - h, left + .55f * step, center + h, step / 2f, step / 2f, paint)
            }
        }
        override fun setAlpha(alpha: Int) = Unit
        override fun setColorFilter(colorFilter: ColorFilter?) { paint.colorFilter = colorFilter }
        @Deprecated("Opacity is determined at draw time")
        override fun getOpacity() = PixelFormat.TRANSLUCENT
    }

    private class Landscape(private val radii: FloatArray, private val sky: Int, private val ink: Int) : Drawable() {
        private val paint = Paint(Paint.ANTI_ALIAS_FLAG)
        private val path = Path()
        override fun draw(canvas: Canvas) {
            val b = bounds
            if (b.isEmpty) return
            path.reset()
            path.addRoundRect(b.left.toFloat(), b.top.toFloat(), b.right.toFloat(), b.bottom.toFloat(), radii, Path.Direction.CW)
            val mark = canvas.save()
            canvas.clipPath(path)
            canvas.translate(b.left.toFloat(), b.top.toFloat())
            canvas.scale(b.width().toFloat() / 208, b.height().toFloat() / 116)
            canvas.drawColor(sky)
            paint.color = 0xfffaf4df.toInt()
            canvas.drawCircle(158f, 31f, 16f, paint)
            path.reset()
            path.moveTo(0f, 86f)
            path.lineTo(56f, 28f)
            path.lineTo(113f, 79f)
            path.lineTo(153f, 57f)
            path.lineTo(208f, 90f)
            path.lineTo(208f, 116f)
            path.lineTo(0f, 116f)
            path.close()
            paint.color = ink
            canvas.drawPath(path, paint)
            canvas.restoreToCount(mark)
        }
        override fun setAlpha(alpha: Int) = Unit
        override fun setColorFilter(colorFilter: ColorFilter?) { paint.colorFilter = colorFilter }
        @Deprecated("Opacity is determined at draw time")
        override fun getOpacity() = PixelFormat.TRANSLUCENT
    }
}
