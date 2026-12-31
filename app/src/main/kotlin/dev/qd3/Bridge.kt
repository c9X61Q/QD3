package dev.qd3

import android.app.Activity
import android.view.KeyEvent
import java.lang.reflect.Executable
import java.lang.reflect.Method
import java.lang.reflect.Modifier

internal typealias After = (receiver: Any, argument: Any?, result: Any?) -> Any?
internal typealias Keys = (activity: Activity, event: KeyEvent) -> Boolean

internal interface Bridge {
    // For static methods the receiver is the declaring class.
    fun after(method: Executable, argumentIndex: Int = 0, callback: After)
    fun before(method: Executable, callback: (receiver: Any?, firstArgument: Any?) -> Unit) {
        error("Binding callbacks are unavailable")
    }
    fun beforeBind(method: Executable, callback: (Any?) -> Unit) =
        before(method) { _, firstArgument -> callback(firstArgument) }
    fun beforeKey(method: Executable, callback: Keys)
}

internal fun Executable.staticReceiver(): Class<*>? =
    if (this is Method && Modifier.isStatic(modifiers)) declaringClass else null
