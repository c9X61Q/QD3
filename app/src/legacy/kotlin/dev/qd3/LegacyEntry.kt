package dev.qd3

import android.app.Activity
import android.view.KeyEvent
import de.robv.android.xposed.IXposedHookLoadPackage
import de.robv.android.xposed.XC_MethodHook
import de.robv.android.xposed.XposedBridge
import de.robv.android.xposed.callbacks.XC_LoadPackage
import java.lang.reflect.Executable

class LegacyEntry : IXposedHookLoadPackage, Bridge {
    override fun handleLoadPackage(param: XC_LoadPackage.LoadPackageParam) {
        Module.install(this, param.packageName, param.processName)
    }

    override fun after(method: Executable, argumentIndex: Int, callback: After) {
        val owner = method.staticReceiver()
        XposedBridge.hookMethod(method, object : XC_MethodHook() {
            override fun afterHookedMethod(param: MethodHookParam) {
                if (param.hasThrowable()) return
                val old = param.result
                val updated = callback(param.thisObject ?: owner ?: return, param.args.getOrNull(argumentIndex), old)
                if (old !== updated) param.result = updated
            }
        })
    }

    override fun beforeKey(method: Executable, callback: Keys) {
        XposedBridge.hookMethod(method, object : XC_MethodHook() {
            override fun beforeHookedMethod(param: MethodHookParam) {
                if (callback(param.thisObject as Activity, param.args[0] as KeyEvent)) {
                    param.result = true
                }
            }
        })
    }

    override fun before(method: Executable, callback: (Any?, Any?) -> Unit) {
        XposedBridge.hookMethod(method, object : XC_MethodHook() {
            override fun beforeHookedMethod(param: MethodHookParam) {
                callback(param.thisObject, param.args.firstOrNull())
            }
        })
    }
}
