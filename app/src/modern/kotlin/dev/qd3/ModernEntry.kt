package dev.qd3

import android.app.Activity
import android.view.KeyEvent
import io.github.libxposed.api.XposedModule
import io.github.libxposed.api.XposedModuleInterface.ModuleLoadedParam
import io.github.libxposed.api.XposedModuleInterface.PackageReadyParam
import java.lang.reflect.Executable

class ModernEntry : XposedModule(), Bridge {
    private var process: String? = null

    override fun onModuleLoaded(param: ModuleLoadedParam) {
        process = param.processName
    }

    override fun onPackageReady(param: PackageReadyParam) {
        if (param.isFirstPackage) Module.install(this, param.packageName, process)
    }

    override fun after(method: Executable, argumentIndex: Int, callback: After) {
        val owner = method.staticReceiver()
        hook(method).intercept { chain ->
            val value = chain.proceed()
            val receiver = chain.thisObject ?: owner ?: return@intercept value
            callback(receiver, if (argumentIndex < method.parameterCount) chain.getArg(argumentIndex) else null, value)
        }
    }

    override fun beforeKey(method: Executable, callback: Keys) {
        hook(method).intercept { chain ->
            if (callback(chain.thisObject as Activity, chain.getArg(0) as KeyEvent)) true
            else chain.proceed()
        }
    }

    override fun before(method: Executable, callback: (Any?, Any?) -> Unit) {
        hook(method).intercept { chain ->
            callback(chain.thisObject, if (method.parameterCount == 0) null else chain.getArg(0))
            chain.proceed()
        }
    }
}
