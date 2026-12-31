package dev.qd3

import android.app.Activity
import android.content.res.ColorStateList
import android.graphics.drawable.Drawable
import android.os.Bundle
import android.util.Log
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.CompoundButton
import android.widget.ImageView
import android.widget.ProgressBar
import android.widget.TextView
import java.lang.reflect.Executable
import java.util.WeakHashMap

/** Explicit View-backed pages of QQ 9.5.5. Host events and binding remain in QQ. */
internal class SecondaryPages(
    private val bridge: Bridge,
    private val loader: ClassLoader,
    private val styles: () -> Styles
) {
    private val pkg = Target.PACKAGE
    private val int = Integer.TYPE
    private val bool = java.lang.Boolean.TYPE
    private val logged = mutableSetOf<String>()
    private fun style() = SecondaryStyles(styles())

    private fun seen(name: String) {
        if (logged.add(name)) Log.i("QD3", "$name styled")
    }

    private fun after(method: Executable, apply: (Any, Any?, Any?) -> Unit) {
        bridge.after(method) { receiver, arg, result ->
            attempt { apply(receiver, arg, result) }
            result
        }
    }

    private fun viewCreation(type: Class<*>, apply: (Any, View) -> Unit) {
        after(type.getDeclaredMethod("onCreateView",
            LayoutInflater::class.java, ViewGroup::class.java, Bundle::class.java)) { receiver, _, result ->
            (result as? View)?.let { apply(receiver, it) }
        }
    }

    fun installSearch() {
        val bar = loader.loadClass(Target.SEARCH)
        val observed = WeakHashMap<View, Unit>()
        fun styledBar(v: View) = when (v.id) {
            Target.SEARCH_PAGE_BAR, Target.GUILD_QUICK_SEARCH_BAR, Target.GUILD_FULL_SEARCH_BAR -> true
            else -> false
        }
        fun searchBar(v: View) {
            if (!styledBar(v)) return
            style().search(v)
            if (v.findViewById<View>(Target.SEARCH_INPUT) != null &&
                v.findViewById<View>(Target.SEARCH_BG) != null && observed.put(v, Unit) == null) {
                trackSearchFocus(v) { style().search(it) }
            }
        }
        for (name in listOf("updateColorByTheme", "updateColorByThemeAndColorType", "updateUIDetailByStyleAndState")) {
            attempt {
                after(bar.getDeclaredMethod(name)) { receiver, _, _ ->
                    val view = receiver as View
                    if (styledBar(view)) style().search(view)
                }
            }
        }
        val type = loader.loadClass("$pkg.search.fragment.UniteSearchFragment")
        viewCreation(type) { _, root ->
            val s = style()
            s.surface(root)
            // The shared element and blur transitions retain ownership of the animated backdrop.
            root.findViewById<View>(Target.SEARCH_PAGE_BAR)?.let(::searchBar)
            seen("Unified search")
        }
        attempt {
            val base = loader.loadClass("$pkg.search.base.activity.BaseSearchActivity")
            after(base.getDeclaredMethod("doOnCreate", Bundle::class.java)) { receiver, _, result ->
                if (result != true) return@after
                val activity = receiver as Activity
                activity.findViewById<View>(Target.SEARCH_PAGE_ROOT)?.let { style().surface(it) }
                activity.findViewById<View>(Target.SEARCH_PAGE_BAR)?.let(::searchBar)
                seen("Dedicated search")
            }
        }
        attempt {
            val entry = loader.loadClass("$pkg.search.fragment.SearchEntryFragment")
            val button = entry.getDeclaredField("settingTextView").apply { isAccessible = true }
            after(entry.getDeclaredMethod("createContentLayout", android.content.Context::class.java)) { receiver, _, result ->
                if (result is View) style().surface(result)
                (button.get(receiver) as? TextView)?.let(style()::textAction)
                seen("Search landing")
            }
        }
        attempt {
            val base = loader.loadClass("$pkg.search.base.fragment.BaseSearchFragment")
            val fields = listOf("noMoreResultView", "footerLoadingView", "footerErrorView",
                "noResultLayout", "centerLoadingLayout").associateWith {
                base.getDeclaredField(it).apply { isAccessible = true }
            }
            viewCreation(base) { receiver, root ->
                val s = style()
                s.surface(root)
                for ((name, field) in fields) when (val view = field.get(receiver)) {
                    is TextView -> when {
                        name != "footerErrorView" -> s.settingsDetail(view)
                        view.hasOnClickListeners() -> s.textAction(view)
                        else -> s.errorLabel(view)
                    }
                    is ViewGroup -> {
                        s.surface(view)
                        for (i in 0 until view.childCount) when (val child = view.getChildAt(i)) {
                            is TextView -> if (child.isClickable) s.textAction(child) else s.settingsDetail(child)
                            is ProgressBar -> child.indeterminateTintList = ColorStateList.valueOf(s.p.primary)
                        }
                    }
                }
                (root.findViewById<View>(Target.SEARCH_RESULTS_TITLE) as? TextView)?.let(s::settingsTitle)
                seen("Native search result states")
            }
        }
    }

    fun installSettings() {
        val base = loader.loadClass("$pkg.setting.fragment.BaseSettingFragment")
        viewCreation(base) { _, root ->
            val s = style()
            s.surface(root)
            root.findViewById<View>(Target.SETTINGS_LIST)?.let(s::surface)
            seen("Native settings page")
        }
        attempt {
            val type = loader.loadClass("com.tencent.biz.qui.quisecnavbar.QUISecNavBar")
            val action = loader.loadClass("com.tencent.biz.qui.quisecnavbar.BaseAction")
            val center = action.enumConstants.first { (it as Enum<*>).name == "ACTION_CENTER_TEXT" }
            val left = action.enumConstants.first { (it as Enum<*>).name == "ACTION_LEFT_BUTTON" }
            val get = type.getMethod("g", action)
            val nav = base.getMethod("If")
            fun bar(view: View) {
                val s = style()
                (get.invoke(view, center) as? TextView)?.let(s::title)
                (get.invoke(view, left) as? ImageView)?.imageTintList = ColorStateList.valueOf(s.p.text)
            }
            for (name in listOf("initNavBar", "onPostThemeChanged")) {
                after(base.getDeclaredMethod(name)) { receiver, _, _ -> (nav.invoke(receiver) as? View)?.let(::bar) }
            }
            for (method in listOf(type.getDeclaredMethod("onThemeChanged"),
                type.getDeclaredMethod("setCenterText", CharSequence::class.java))) {
                after(method) { receiver, _, _ ->
                    (receiver as View).takeIf { it.id == Target.SETTINGS_NAV }?.let(::bar)
                }
            }
        }
        attempt {
            val legacy = loader.loadClass("$pkg.activity.newsetting.custom.view.CustomSettingBaseView")
            after(legacy.getDeclaredMethod("g")) { receiver, _, _ ->
                val root = receiver as View
                root.findViewById<View>(Target.GENERAL_SETTINGS_LIST)?.let {
                    val s = style()
                    s.surface(root)
                    s.surface(it)
                    seen("Legacy general settings")
                }
            }
        }
    }

    fun installSettingsBinding() {
        val row = loader.loadClass(Target.QUI_LIST_ITEMS.first())
        val bg = row.getDeclaredField("d").apply { isAccessible = true }
        val holder = loader.loadClass("$pkg.widget.listitem.e")
        val adapter = loader.loadClass("$pkg.widget.listitem.QUIListItemAdapter")
        val item = holder.getField("itemView")
        fun apply(view: View) {
            val grouping = (bg.get(view) as? Enum<*>)?.name ?: return
            val s = style()
            when (grouping) {
                "AllRound" -> s.settingsTile(view, top = true, bottom = true)
                "TopRound" -> s.settingsTile(view, top = true, bottom = false)
                "BottomRound" -> s.settingsTile(view, top = false, bottom = true)
                "NoneRound" -> s.settingsTile(view, top = false, bottom = false)
                // Leave the shared full-width and transparent variants for their own audits.
                else -> return
            }
            (view.findViewById<View>(Target.SETTINGS_LABEL) as? TextView)?.let(s::settingsTitle)
            seen("Native settings groups")
        }
        val bound = WeakHashMap<View, Unit>()
        after(row.getDeclaredMethod("s")) { receiver, _, _ ->
            val view = receiver as View
            if (bound.containsKey(view)) apply(view)
        }
        after(adapter.getDeclaredMethod("j0", holder, int)) { _, arg, _ ->
            val view = item.get(arg) as? View ?: return@after
            if (row.isInstance(view)) {
                bound[view] = Unit
                apply(view)
            }
        }
    }

    fun installSwitch() {
        val type = loader.loadClass("com.tencent.widget.Switch").asSubclass(CompoundButton::class.java)
        val hasText = type.getDeclaredMethod("hasTextInSwitch").apply { isAccessible = true }
        val fields = listOf(
            Triple("getTrackDrawable", "setTrackDrawable", false),
            Triple("getThumbDrawable", "setThumbDrawable", true)
        ).map { (get, set, thumb) ->
            Triple(type.getMethod(get), type.getMethod(set, Drawable::class.java), thumb)
        }
        // The host's checked state, layout, hit-testing and drag animation are unchanged.
        fun apply(view: CompoundButton) {
            if (hasText.invoke(view) == true) return
            val p = styles().p
            for ((get, set, isThumb) in fields) {
                val old = get.invoke(view) as? Drawable ?: continue
                if ((old as? SwitchPart)?.palette === p) continue
                val part = SwitchPart(old, p, isThumb).apply { state = view.drawableState }
                set.invoke(view, part)
            }
            view.invalidate()
            seen("QQ switch")
        }
        val listener = object : View.OnAttachStateChangeListener {
            override fun onViewAttachedToWindow(v: View) { attempt { apply(v as CompoundButton) } }
            override fun onViewDetachedFromWindow(v: View) = Unit
        }
        for (ctor in type.declaredConstructors) after(ctor) { receiver, _, _ ->
            val v = receiver as View
            v.removeOnAttachStateChangeListener(listener)
            v.addOnAttachStateChangeListener(listener)
        }
        for ((name, params) in listOf("onThemeChanged" to emptyArray(), "setThemeId" to arrayOf(int))) {
            after(type.getDeclaredMethod(name, *params)) { receiver, _, _ ->
                val v = receiver as CompoundButton
                if (v.isAttachedToWindow) apply(v)
            }
        }
    }

    fun installProfile() {
        val type = loader.loadClass("$pkg.profilecard.activity.FriendProfileCardActivity")
        val root = type.getDeclaredField("mRootView").apply { isAccessible = true }
        fun apply(activity: Activity) {
            val s = style()
            // Use the loading overlay only. The cover, content masks and template stay in QQ.
            ((root.get(activity) as? View)?.findViewById<View>(Target.PROFILE_LOADING) as? ViewGroup)?.let { loading ->
                s.surface(loading)
                for (i in 0 until loading.childCount) when (val child = loading.getChildAt(i)) {
                    is ImageView -> child.imageTintList = ColorStateList.valueOf(s.p.primary)
                    is ProgressBar -> child.indeterminateTintList = ColorStateList.valueOf(s.p.primary)
                }
                seen("Profile loading")
            }
        }
        after(type.getDeclaredMethod("initProfileCardLayout")) { receiver, _, _ ->
            apply(receiver as Activity)
        }
        after(type.getDeclaredMethod("updateLoadingPage", bool)) { receiver, _, _ ->
            apply(receiver as Activity)
        }
    }

    fun installProfileContact() {
        val type = loader.loadClass("$pkg.profilecard.bussiness.contact.ProfileContactComponent")
        val contact = loader.loadClass("$pkg.profilecard.data.ProfileContactInfo")
        val methods = listOf(
            type.getDeclaredMethod("addAccountBaseInfoItem", ViewGroup::class.java,
                int, CharSequence::class.java, bool),
            type.getDeclaredMethod("addPhoneInfoViewPhoneItem", ViewGroup::class.java, contact)
        )
        for (method in methods) after(method) { _, _, result ->
            val view = result as? View ?: return@after
            val text = view.findViewById<View>(Target.PROFILE_CONTACT_LABEL) as? TextView ?: return@after
            val s = style()
            s.settingsTile(view, top = true, bottom = true)
            s.settingsTitle(text)
            seen("Profile contact rows")
        }
    }

    fun installProfileActions() {
        val type = loader.loadClass(Target.QUI_BUTTON)
        val kind = type.getMethod("g")
        val mode = type.getDeclaredField("f").apply { isAccessible = true }
        after(type.getDeclaredMethod("m")) { receiver, _, _ ->
            val button = receiver as TextView
            if (button.id != Target.PROFILE_ACTION) return@after
            val primary = when (kind.invoke(button)) {
                0 -> true
                1 -> false
                else -> return@after
            }
            style().profileAction(button, primary, mode.getInt(button))
            seen("Profile actions")
        }
    }
}
