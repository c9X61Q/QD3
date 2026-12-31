package dev.qd3

import android.app.Activity
import android.content.res.ColorStateList
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.drawable.ColorDrawable
import android.util.Log
import android.view.KeyEvent
import android.view.View
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.RadioButton
import android.widget.RadioGroup
import dalvik.system.PathClassLoader
import java.lang.reflect.Executable

internal class QzoneAlbumTabsProbe(private val activity: Activity, private val styles: Styles) {
    fun show(root: LinearLayout) {
        val app = activity.packageManager.getApplicationInfo(Target.PACKAGE, 0)
        val path = (listOf(app.sourceDir) + app.splitSourceDirs.orEmpty()).joinToString(java.io.File.pathSeparator)
        val loader = PathClassLoader(path, ClassLoader.getSystemClassLoader())
        var installed = false
        val recorder = object : Bridge {
            override fun after(method: Executable, argumentIndex: Int, callback: After) {
                check(method.declaringClass.classLoader === loader)
                check(method.declaringClass.name == "com.qzone.album.base.AlbumPersonalizeManager")
                check(method.name == "y" && argumentIndex == 2 && method.parameterCount == 11)
                installed = true
            }
            override fun beforeKey(method: Executable, callback: (Activity, KeyEvent) -> Boolean) =
                error("Unexpected key hook")
        }
        QzoneAlbumTabs(recorder, loader) { styles }.install()
        check(installed)
        val p = styles.p
        val ui = AlbumTabStyles()
        val names = listOf("相册", "最近", "视频", "本地")
        for (count in 3..4) {
            val bar = FrameLayout(activity)
            val tabs = RadioGroup(activity).apply { orientation = RadioGroup.HORIZONTAL }
            val native = ColorDrawable(p.surface)
            tabs.background = native
            bar.addView(tabs, -1, -1)
            root.addView(bar, -1, p.dp(48))
            var destination = -1
            var swaps = 0
            tabs.setOnCheckedChangeListener { _, id -> destination = id; swaps++ }
            for (index in 0 until count) tabs.addView(RadioButton(activity).apply {
                id = index + 1
                text = names[index]
                buttonDrawable = null
                textSize = 10f
                minimumHeight = p.dp(36)
                setPaddingRelative(0, p.dp(30), 0, 0)
            }, RadioGroup.LayoutParams(0, -1, 1f))
            val first = tabs.getChildAt(0) as RadioButton
            val second = tabs.getChildAt(1) as RadioButton
            check(ui.apply(tabs, styles, plain = true))
            // CompoundButton toggles before View.performClick(), which can return false
            // when the only recipient is RadioGroup's checked change listener.
            first.performClick()
            check(destination == 1 && first.isChecked && swaps == 1)
            fun bottomColor(button: RadioButton): Int {
                val bitmap = Bitmap.createBitmap(p.dp(70), p.dp(50), Bitmap.Config.ARGB_8888)
                return try {
                    button.background.setBounds(0, 0, bitmap.width, bitmap.height)
                    button.background.draw(Canvas(bitmap))
                    bitmap.getPixel(bitmap.width / 2, bitmap.height - p.dp(1))
                } finally { bitmap.recycle() }
            }
            check(first.currentTextColor == p.primary && second.currentTextColor == p.muted)
            check(bottomColor(first) == p.primary && bottomColor(second) != p.primary)
            second.performClick()
            check(destination == 2 && second.isChecked && swaps == 2)
            check(bottomColor(second) == p.primary && bottomColor(first) != p.primary)
            check(ui.apply(tabs, styles, plain = true) && swaps == 2 && second.isChecked)
            val hostTheme = ColorStateList.valueOf(p.onPrimaryContainer)
            second.setTextColor(hostTheme)
            check(!ui.apply(tabs, styles, plain = false))
            check(tabs.background === native && bar.layoutParams.height == p.dp(48))
            check(second.textColors == hostTheme && second.paddingTop == p.dp(30) && second.isChecked)
            check(ui.apply(tabs, styles, plain = true) && swaps == 2 && second.isChecked)
        }
        Log.i("QD3Probe", "PASS Qzone album tabs keep checked state and original callbacks night=" + p.night)
    }
}
