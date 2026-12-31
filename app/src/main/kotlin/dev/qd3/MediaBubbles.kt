package dev.qd3

import android.graphics.drawable.Drawable
import android.graphics.drawable.GradientDrawable
import android.util.Log
import android.view.View
import android.widget.ImageView
import android.widget.ProgressBar
import android.widget.TextView
import java.lang.reflect.Executable

/** Adapt the native holder outputs, without reading message content or intercepting actions. */
internal class MediaBubbles(
    private val bridge: Bridge,
    private val loader: ClassLoader,
    private val styles: () -> Styles
) {
    private val aio = Target.PACKAGE + ".aio."
    private val component = aio + "msglist.holder.component."
    private val media = MediaStyles(styles)
    private val logged = mutableSetOf<String>()
    private val item by lazy { loader.loadClass(aio + "msg.AIOMsgItem") }
    private val interfaceItem by lazy { loader.loadClass("com.tencent.aio.data.msglist.a") }
    private val isSelf by lazy { item.getMethod("isSelf") }
    private val skinType by lazy { loader.loadClass(aio + "msglist.holder.skin.AIOBubbleSkinInfo") }
    private val boundItem by lazy {
        loader.loadClass(component + "BaseContentComponent").getDeclaredMethod("f2").apply { isAccessible = true }
    }
    private val token by lazy {
        val type = loader.loadClass(aio + "utils.o")
        type.getField("a") to type.getMethod("c", item)
    }
    private val roundImage by lazy { loader.loadClass(Target.PACKAGE + ".qqui.widget.RoundBubbleImageView") }
    private val readRadii by lazy { roundImage.getDeclaredField("n").apply { isAccessible = true } }
    private val writeRadii by lazy { roundImage.getMethod("setRadii", FloatArray::class.java) }
    // Use list equality. QQ's own setRadius methods can fill the host array in place.
    private val pictureGeometry by lazy {
        ViewStyle<View, List<Float>>(
            { (readRadii.get(it) as FloatArray).toList() },
            { view, radii ->
                writeRadii.invoke(view, radii.toFloatArray())
                view.invalidate()
            }
        )
    }

    private fun info(msg: Any?): Boolean? {
        if (!item.isInstance(msg)) return null
        if (token.second.invoke(token.first.get(null), msg) != true) return null
        return isSelf.invoke(msg) == true
    }

    private fun seen(name: String, direct: Boolean?) {
        if (direct != null && logged.add(name)) Log.i("QD3", "$name styled")
    }

    private fun hook(method: Executable, index: Int = 0, apply: (Any, Any?) -> Unit) {
        bridge.after(method, index) { receiver, arg, old ->
            attempt { apply(receiver, arg) }
            old
        }
    }

    private fun bind(type: Class<*>, apply: (Any, Boolean?) -> Unit) {
        // Verify the signature in each process, without initializing QQ's token singleton.
        check(isSelf.returnType == java.lang.Boolean.TYPE && token.second.returnType == java.lang.Boolean.TYPE)
        val method = type.getDeclaredMethod("P1", Integer.TYPE, interfaceItem, List::class.java)
        hook(method, 1) { receiver, msg -> apply(receiver, info(msg)) }
    }

    private fun picture(view: View, dir: Boolean?) {
        if (!roundImage.isInstance(view)) return
        if (dir == null) pictureGeometry.restore(view)
        else pictureGeometry.set(view, media.pictureRadii(view, dir).toList())
    }

    fun installImage() {
        val type = loader.loadClass(component + "pic.AIOPicContentComponent")
        val view = type.getMethod("S1")
        check(readRadii.type == FloatArray::class.java && writeRadii.returnType == Void.TYPE)
        val getBorder = roundImage.getMethod("j")
        val setBorder = roundImage.getMethod("setBorderImg", Drawable::class.java)
        val stockBorder = ViewStyle<View, Drawable?>(
            { getBorder.invoke(it) as? Drawable },
            { image, drawable -> setBorder.invoke(image, drawable); image.invalidate() }
        )
        bind(type) { receiver, dir ->
            val image = view.invoke(receiver) as? View ?: return@bind
            picture(image, dir)
            val border = getBorder.invoke(image)
            if (dir == null) {
                stockBorder.restore(image)
            } else if (border is GradientDrawable) {
                // The stock thin border is a shape in resources. QQ deliberately omits it for some images.
                val p = styles().p
                val radii = media.pictureRadii(image, dir)
                if ((border as? ThumbnailBorder)?.matches(p, radii) != true) {
                    stockBorder.set(image, ThumbnailBorder(p, radii))
                }
            }
            seen("Single-image bubble", dir)
        }
    }

    fun installMultiImage() {
        val type = loader.loadClass(component + "multipci.AIOMultiPicContentComponent")
        val content = type.getMethod("Q1")
        bind(type) { receiver, dir ->
            val root = content.invoke(receiver) as? View ?: return@bind
            val counter = root.findViewById<View>(Target.MEDIA_IMAGE_COUNT) as? TextView ?: return@bind
            media.panel(root, dir)
            media.counter(counter, dir != null)
            (root.findViewById<View>(Target.MEDIA_TRANSFER_PROGRESS) as? ProgressBar)?.let { media.progress(it, dir) }
            seen("Multi-image bubble", dir)
        }
    }

    fun installVideo() {
        val type = loader.loadClass(component + "video.AIOVideoContentComponent")
        val viewer = loader.loadClass(component + "video.AIOVideoViewer")
        val getVideo = viewer.getMethod("L")
        val video = loader.loadClass(Target.PACKAGE + ".qqnt.videoplay.api.component.BaseVideoView")
        val cover = video.getMethod("k")
        val videoField = type.getDeclaredField("s").apply { isAccessible = true }
        fun apply(container: Any, dir: Boolean?) {
            val view = getVideo.invoke(container) as? View ?: return
            if (!video.isInstance(view)) return
            (cover.invoke(view) as? View)?.let { media.videoLayer(it, dir != null) }
            view.findViewById<View>(Target.MEDIA_PLAYER)?.let { media.videoLayer(it, dir != null) }
            seen("Short-video bubble", dir)
        }
        bind(type) { receiver, dir ->
            videoField.get(receiver)?.let { apply(it, dir) }
        }
        // Viewer.G creates the two layers. Do not replace playback views, cover artwork or controls.
        hook(viewer.getMethod("G", item)) { receiver, message -> apply(receiver, info(message)) }
    }

    fun installVoice() {
        val type = loader.loadClass(component + "ptt.AIOPttContentComponent")
        val getRoot = type.getMethod("Q1")
        val wrapper = type.getDeclaredField("v").apply { isAccessible = true }
        val waveType = loader.loadClass(component + "ptt.PttAudioWaveView")
        val readColor = waveType.getDeclaredField("n").apply { isAccessible = true }
        val setColor = waveType.getMethod("setProgressColor", Integer.TYPE)
        val waveColors = ViewStyle<View, Int>({ readColor.getInt(it) }, { view, color -> setColor.invoke(view, color) })
        fun apply(receiver: Any, dir: Boolean?) {
            val root = getRoot.invoke(receiver) as? View ?: return
            val inner = root.findViewById<View>(Target.MEDIA_VOICE_PANEL) ?: return
            val panel = (wrapper.get(receiver) as? View)?.takeIf { it.background != null } ?: inner
            val color = dir?.let(media::color)
            if (panel !== inner) media.panel(inner, null)
            // A quoted voice has a native wrapper which moves the background and retains its foreground.
            if (panel.background != null || dir == null) media.panel(panel, dir, voice = true)
            (root.findViewById<View>(Target.MEDIA_VOICE_PLAY) as? ImageView)?.let { media.voiceIcon(it, color) }
            for (id in intArrayOf(Target.MEDIA_VOICE_TIME, Target.MEDIA_VOICE_NAME)) {
                (root.findViewById<View>(id) as? TextView)?.let { media.voiceLabel(it, color) }
            }
            root.findViewById<View>(Target.MEDIA_VOICE_WAVE)?.takeIf(waveType::isInstance)?.let {
                if (color == null) waveColors.restore(it) else waveColors.set(it, color)
            }
            seen("Voice bubble", dir)
        }
        check(item.isAssignableFrom(boundItem.returnType))
        bind(type, ::apply)
        for (method in listOf(type.getDeclaredMethod("w3", skinType),
            type.getDeclaredMethod("V2", View::class.java))) {
            hook(method) { receiver, _ -> apply(receiver, info(boundItem.invoke(receiver))) }
        }
    }

    fun installFile() {
        val type = loader.loadClass(component + "file.AIOFileContentComponent")
        val viewer = loader.loadClass(component + "file.AIOFileViewer")
        val current = viewer.getDeclaredField("h").apply { isAccessible = true }
        val branch = viewer.getDeclaredField("e").apply { isAccessible = true }
        val shown = type.getDeclaredField("t").apply { isAccessible = true }
        val preview = viewer.getMethod("w")
        val getLayout = viewer.getDeclaredMethod("q").apply { isAccessible = true }
        val layout = loader.loadClass(component + "file.AIOFileViewer\$a")
        val panel = layout.getMethod("b")
        val name = layout.getMethod("g")
        val detail = layout.getMethod("f")
        val progress = layout.getMethod("d")
        fun apply(receiver: Any, dir: Boolean?) {
            when (branch.getInt(receiver)) {
                1, 2 -> (preview.invoke(receiver) as? View)?.let { picture(it, dir) }
                3 -> {
                    val fields = getLayout.invoke(receiver)
                    (panel.invoke(fields) as? View)?.let { media.panel(it, dir) }
                    media.fileLabels(name.invoke(fields) as? TextView, detail.invoke(fields) as? TextView, dir)
                    (progress.invoke(fields) as? ProgressBar)?.let { media.progress(it, dir) }
                }
                else -> return
            }
            seen("File bubble", dir)
        }
        bind(type) { receiver, dir -> shown.get(receiver)?.let { apply(it, dir) } }
        // Native theme refresh can replace the card background and title colors after binding.
        val file = loader.loadClass(aio + "msg.FileMsgItem")
        val element = loader.loadClass("com.tencent.qqnt.kernel.nativeinterface.MsgElement")
        for (method in listOf(viewer.getMethod("I"), viewer.getMethod("R", file, element))) {
            hook(method) { receiver, _ -> apply(receiver, info(current.get(receiver))) }
        }
    }

    fun installOnlineFile() {
        val type = loader.loadClass(component + "file.AIOOnlineFileContentComponent")
        val content = type.getMethod("Q1")
        bind(type) { receiver, dir ->
            val root = content.invoke(receiver) as? View ?: return@bind
            val card = root.findViewById<View>(Target.MEDIA_ONLINE_FILE_PANEL) ?: return@bind
            media.panel(card, dir)
            val name = root.findViewById<View>(Target.MEDIA_ONLINE_FILE_NAME) as? TextView
            val size = root.findViewById<View>(Target.MEDIA_ONLINE_FILE_SIZE) as? TextView
            media.fileLabels(name, size, dir)
            seen("Online file bubble", dir)
        }
    }
}
