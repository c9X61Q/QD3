package dev.qd3

import android.app.Activity
import android.app.Application
import android.app.Dialog
import android.app.Instrumentation
import android.content.ComponentCallbacks
import android.content.pm.PackageManager
import android.content.res.Configuration
import android.content.res.Resources
import android.graphics.drawable.Drawable
import android.os.Build
import android.util.Log
import android.view.KeyEvent
import android.view.View
import android.view.ViewGroup
import android.widget.TextView
import java.util.concurrent.atomic.AtomicBoolean

private const val TAG = "QD3"
private val warned = AtomicBoolean()
internal inline fun <T> attempt(block: () -> T): T? {
    try {
        return block()
    } catch (error: Throwable) {
        if (error !is Exception && error !is LinkageError) throw error
        if (warned.compareAndSet(false, true))
            Log.w(TAG, "Optional adaptation skipped (" + error.javaClass.simpleName + ")")
        return null
    }
}

internal class Module private constructor(private val bridge: Bridge) : View.OnAttachStateChangeListener {
    private val actions = Actions()
    @Volatile private lateinit var styles: Styles

    companion object {
        private val installed = AtomicBoolean()
        fun install(bridge: Bridge, pkg: String?, process: String?) {
            if (pkg != Target.PACKAGE || process == null ||
                (process != pkg && !process.startsWith("$pkg:")) ||
                !installed.compareAndSet(false, true)) return
            val module = Module(bridge)
            attempt {
                val method = Instrumentation::class.java.getMethod(
                    "callApplicationOnCreate", Application::class.java)
                bridge.after(method) { _, arg, result ->
                    if (arg is Application && arg.packageName == Target.PACKAGE)
                        attempt { module.start(arg, process) }
                    result
                }
            }
        }
    }

    @Suppress("DEPRECATION")
    @android.annotation.SuppressLint("ResourceType") // IDs belong to the validated QQ build.
    private fun start(app: Application, process: String) {
        if (::styles.isInitialized) return
        val mainProcess = Target.isMain(app.packageName, process)
        val info = app.packageManager.getPackageInfo(
            Target.PACKAGE, if (mainProcess) 0 else PackageManager.GET_ACTIVITIES
        )
        val code = if (Build.VERSION.SDK_INT >= 28) info.longVersionCode else info.versionCode.toLong()
        if (!mainProcess && info.activities?.any { it.processName == process } != true) return
        val r = app.resources
        if (!Target.supported(info.versionName, code) || r.getResourceEntryName(Target.LIST) != "obx" ||
            r.getResourceEntryName(Target.SEARCH_BG) != "zrj" || r.getResourceEntryName(Target.TABS) != "3gm") {
            Log.i(TAG, "Unsupported QQ build, skipping " + info.versionName + "/" + code)
            return
        }
        styles = Styles(Palette(r))
        app.registerComponentCallbacks(object : ComponentCallbacks {
            override fun onConfigurationChanged(config: Configuration) {
                attempt { styles = Styles(Palette(app.resources)) }
            }
            override fun onLowMemory() = Unit
        })
        val loader = app.classLoader
        QqTokens(r) { styles.p }.install(bridge, loader)
        fun replace(id: Any?, old: Any?, resources: Resources): Any? =
            if (old is Drawable && id is Int)
                attempt { Surfaces.replace(resources, id, old, styles.p) } ?: old
            else old

        feature("Android drawable resources") {
            val method = Resources::class.java.getMethod("getDrawableForDensity",
                Integer.TYPE, Integer.TYPE, Resources.Theme::class.java)
            bridge.after(method) { res, id, old -> replace(id, old, res as Resources) }
        }
        feature("QQ skin drawables") {
            val skin = loader.loadClass("com.tencent.theme.SkinEngine")
            bridge.after(skin.getMethod("loadDrawable", Integer.TYPE)) { _, id, old ->
                replace(id, old, r)
            }
        }
        val widgets = QqWidgets(bridge, loader) { styles }
        val pages = Pages(bridge, loader) { styles }
        feature("QQ space", pages::installQzone)
        val sectionDetails = SectionDetails(bridge, loader) { styles }
        feature("QQ space detail", sectionDetails::installQzoneDetails)
        feature("QQ space comment sheet", sectionDetails::installQzoneSheet)
        feature("QQ space comment input", sectionDetails::installQzoneComposer)
        val comments = QzoneComments(bridge, loader) { styles }
        feature("FeedPro native comment rows", comments::installRows)
        feature("FeedPro reply actions", comments::installReplyActions)
        feature("FeedPro comment pagination", comments::installFooter)
        if (process == "${Target.PACKAGE}:qzone") {
            feature("QQ space legacy comments", sectionDetails::installLegacyQzoneComments)
            feature("QQ space album tabs", QzoneAlbumTabs(bridge, loader) { styles }::install)
        }
        feature("QQ NT text bubbles", Bubbles(bridge, loader) { styles }::installText)
        if (mainProcess) feature("QQ NT grouped message rows", ChatGrouping(bridge, loader) { styles }::install)
        if (mainProcess) feature("QQ NT date separators", ChatDates(bridge, loader) { styles }::install)
        val replies = ReplyBubbles(bridge, loader) { styles }
        feature("QQ NT quoted messages", replies::installQuotes)
        feature("QQ NT quick reply action", replies::installQuickReply)
        feature("QQ NT composer quote", replies::installComposerQuote)
        feature("QUI list items", widgets::installSettingsRows)
        feature("QQ dialogs") {
            val dialog = loader.loadClass(Target.PACKAGE + ".utils.QQCustomDialog")
            var styledPolicy = false
            bridge.after(dialog.getDeclaredMethod("show")) { receiver, _, old ->
                val shown = receiver as Dialog
                if (shown.isShowing) attempt {
                    shown.findViewById<View>(Target.DIALOG_PANEL)?.let { panel ->
                        if (!PrivacyOverview.apply(panel, styles)) {
                            styles.dialog(panel)
                        } else if (!styledPolicy) {
                            styledPolicy = true
                            Log.i(TAG, "QQ privacy overview layout applied")
                        }
                    }
                }
                old
            }
        }
        feature("QQ action sheets") {
            val sheet = loader.loadClass("com.tencent.widget.ActionSheet")
            bridge.after(sheet.getDeclaredMethod("show", java.lang.Boolean.TYPE, Integer.TYPE)) { receiver, _, old ->
                val shown = receiver as Dialog
                if (shown.isShowing) attempt {
                    shown.findViewById<ViewGroup>(Target.SHEET_PANEL)?.let(styles::sheet)
                }
                old
            }
        }
        if (!mainProcess) {
            Log.i(TAG, "QQ 9.5.5 shared Material 3 styles installed for ${process.substringAfter(':')}")
            return
        }
        val media = MediaBubbles(bridge, loader) { styles }
        feature("QQ single-image bubble", media::installImage)
        feature("QQ multi-image bubble", media::installMultiImage)
        feature("QQ short-video bubble", media::installVideo)
        feature("QQ voice bubble", media::installVoice)
        feature("QQ file bubble", media::installFile)
        feature("QQ online file bubble", media::installOnlineFile)
        val ark = ArkCards(bridge, loader) { styles }
        feature("QQ NT Ark card placeholders", ark::installPlaceholders)
        feature("QQ NT Ark rounded card frame", ark::installFrame)
        val secondary = SecondaryPages(bridge, loader) { styles }
        feature("Standalone search", secondary::installSearch)
        feature("QQ Guild search", sectionDetails::installGuildSearch)
        feature("QQ Guild search history", sectionDetails::installGuildHistory)
        feature("QQ Guild search result tabs", sectionDetails::installGuildSearchTabs)
        val guildSettings = GuildSettings(bridge, loader) { styles }
        feature("Guild channel settings", guildSettings::installPage)
        feature("Guild channel settings rows", guildSettings::installRows)
        feature("Guild task channel confirmation", guildSettings::installMissionSheet)
        feature("Settings pages", secondary::installSettings)
        if (mainProcess) feature("Account and security page", AccountSettings(bridge, loader) { styles }::install)
        feature("Grouped settings rows", secondary::installSettingsBinding)
        feature("QQ switches", secondary::installSwitch)
        feature("Profile loading", secondary::installProfile)
        feature("Profile actions", secondary::installProfileActions)
        feature("Profile contact rows", secondary::installProfileContact)
        feature("Conversation adapter", widgets::installConversations)
        feature("QQ Contacts", pages::installContacts)
        val contacts = ContactPages(bridge, loader) { styles }
        feature("QQ Contacts recommendations", contacts::installRecommendations)
        feature("QQ Contacts friend group headings", contacts::installFriendGroupHeadings)
        feature("QQ Contacts group rows", contacts::installTroopRows)
        feature("QQ Contacts group states", contacts::installTroopPage)
        val requests = FriendRequests(bridge, loader) { styles }
        feature("New friend app bar", requests::installPage)
        feature("New friend list and empty state", requests::installList)
        feature("New friend request rows", requests::installRows)
        feature("New friend history page", requests::installHistoryPage)
        feature("New friend history rows", requests::installHistoryRows)
        feature("New friend blocked notices", requests::installBlockedPage)
        feature("New friend blocked notice rows", requests::installBlockedRows)
        feature("QQ section tabs", pages::installPageTabs)
        feature("QQ Guild", pages::installGuild)
        val discovery = GuildDiscovery(bridge, loader) { styles }
        feature("Guild discovery publish button", discovery::installFab)
        feature("Guild discovery publish guide", discovery::installGuide)
        feature("Guild discovery publish guide shape", discovery::installGuideShape)
        feature("Guild discovery hot event cards", discovery::installHotCards)
        feature("Guild discovery special activity cards",
            GuildSpecialActivities(bridge, loader) { styles }::install)
        feature("Guild discovery category tabs", GuildDiscoveryTabs(bridge, loader) { styles }::install)
        val recommendation = GuildRecommendPage(bridge, loader) { styles }
        feature("Guild recommendation page", recommendation::installPage)
        feature("Guild recommendation search hints", recommendation::installSearchHints)
        feature("Guild recommendation category navigation", recommendation::installCategories)
        feature("Guild recommendation loading and errors",
            GuildRecommendStatus(bridge, loader) { styles }::install)
        val guildCards = GuildRecommendCards(bridge, loader) { styles }
        feature("Guild recommendation cards", guildCards::installCards)
        feature("Guild recommendation banner cards", guildCards::installBannerCards)
        feature("Guild recommendation card surface", guildCards::installList)
        feature("Guild recommendation refresh and pagination",
            GuildRecommendationPaging(bridge, loader) { styles }::install)
        feature("Guild recommendation empty results",
            GuildRecommendationEmpty(bridge, loader) { styles }::install)
        val myGuild = MyGuild(bridge, loader) { styles }
        feature("My Guild page", myGuild::installPage)
        feature("Standalone My Guild app bar", myGuild::installStandaloneChrome)
        feature("My Guild empty states", myGuild::installEmpty)
        feature("My Guild network retry", myGuild::installOffline)
        feature("My Guild state themes", myGuild::installStateTheme)
        feature("My Guild pagination", myGuild::installFooter)
        feature("My Guild recommendation header", myGuild::installRecommendationHeader)
        feature("My Guild recommendations", myGuild::installRecommendationItem)
        feature("My Guild membership action updates", myGuild::installRecommendationActionUpdates)
        feature("QQ Dynamics", pages::installDynamic)
        feature("Home navigation icons", widgets::installTabs)
        feature("QUI badges", widgets::installBadges)
        if (mainProcess) feature("Avatar drawer menu", AvatarMenu(bridge, loader) { styles }::install)
        if (mainProcess) feature("Home adaptive navigation", HomeRailHook(bridge, loader) { styles }::install)
        val classes = listOf(Target.TAB_LAYOUT, Target.TAB_WIDGET, Target.SEARCH,
            Target.EDIT, Target.BUTTON, Target.LEFT, Target.CHATS, Target.SWIPE)
        val count = classes.count { name ->
            attempt {
                val type = loader.loadClass(name).asSubclass(View::class.java)
                for (ctor in type.declaredConstructors) {
                    bridge.after(ctor) { view, _, result ->
                        if (view is View) {
                            // Chained constructors can visit the same instance multiple times.
                            view.removeOnAttachStateChangeListener(this)
                            view.addOnAttachStateChangeListener(this)
                        }
                        result
                    }
                }
                true
            } == true
        }
        attempt {
            val method = loader.loadClass("androidx.recyclerview.widget.RecyclerView")
                .getMethod("onScrollStateChanged", Integer.TYPE)
            bridge.after(method) { list, state, result ->
                attempt { actions.scroll(list as View, state as Int, styles) }
                result
            }
        }
        attempt {
            val method = Activity::class.java.getMethod("dispatchKeyEvent", KeyEvent::class.java)
            bridge.beforeKey(method) { activity, event -> attempt { actions.key(activity, event) } ?: false }
        }
        fun refresh(name: String, method: String, vararg types: Class<*>) {
            attempt {
                bridge.after(loader.loadClass(name).getDeclaredMethod(method, *types)) { v, _, result ->
                    if (v is View && v.isAttachedToWindow &&
                        (v.javaClass.name == Target.BUTTON || v.javaClass.name == Target.SEARCH)) applyTo(v)
                    result
                }
            }
        }
        refresh(Target.SEARCH, "onThemeChanged")
        refresh(Target.BUTTON, "setVisibility", Integer.TYPE)
        Log.i(TAG, "QQ 9.5.5 (17600) UI classes " + count + "/" + classes.size)
    }

    private fun feature(name: String, install: () -> Unit) {
        try {
            install()
            Log.i(TAG, "$name hook installed")
        } catch (error: Throwable) {
            if (error !is Exception && error !is LinkageError) throw error
            Log.w(TAG, "$name hook unavailable (${error.javaClass.simpleName})")
        }
    }

    private val tabsChanged = View.OnLayoutChangeListener { v, _, _, _, _, _, _, _, _ ->
        attempt { styles.tabs(v as ViewGroup) }
    }

    private val messageListLayout = View.OnLayoutChangeListener { v, _, _, _, _, _, _, _, _ ->
        if (v is ViewGroup) attempt { styleVisibleConversations(v) }
    }

    private fun styleVisibleConversations(list: ViewGroup) {
        for (i in 0 until list.childCount) {
            val row = list.getChildAt(i)
            if (row.id == Target.ROW) styleConversation(row, styles)
        }
    }

    override fun onViewAttachedToWindow(v: View) {
        if (v.id == Target.TABS || v.id == android.R.id.tabs)
            v.addOnLayoutChangeListener(tabsChanged)
        if (v.id == Target.LIST) v.addOnLayoutChangeListener(messageListLayout)
        applyTo(v)
    }

    override fun onViewDetachedFromWindow(v: View) {
        v.removeOnLayoutChangeListener(tabsChanged)
        v.removeOnLayoutChangeListener(messageListLayout)
    }

    private fun applyTo(v: View) {
        attempt {
            when (v.javaClass.name) {
                Target.TAB_LAYOUT, Target.TAB_WIDGET ->
                    if (v.id == Target.TABS || v.id == android.R.id.tabs) styles.tabs(v as ViewGroup)
                Target.SEARCH -> if (v.id != Target.SEARCH_PAGE_BAR) styles.search(v)
                Target.EDIT -> if (v.id == Target.INPUT && v is TextView) styles.input(v)
                Target.BUTTON -> if (v.id == Target.SEND && v is TextView) styles.send(v)
                Target.LEFT -> (v.parent as? View)?.takeIf { it.id == Target.HEADER }?.let(styles::header)
                Target.CHATS -> if (v.id == Target.LIST) v.setBackgroundColor(styles.p.surface)
                Target.SWIPE -> if (v.id == Target.ROW) styleConversation(v, styles)
            }
            Unit
        }
    }
}
