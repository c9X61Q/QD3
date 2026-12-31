package dev.qd3

import org.junit.Assert.*
import org.junit.Test

class TargetTest {
    @Test fun packageAndProcessMustBothMatch() {
        assertTrue(Target.isMain("com.tencent.mobileqq", "com.tencent.mobileqq"))
        assertFalse(Target.isMain(Target.PACKAGE, "com.tencent.mobileqq:MSF"))
        assertFalse(Target.isMain("com.tencent.tim", Target.PACKAGE))
        assertFalse(Target.isMain(null, null))
    }

    @Test fun versionAndBuildMustBothMatch() {
        assertTrue(Target.supported("9.5.5", 17600))
        assertFalse(Target.supported("9.3.70", 16410))
        assertFalse(Target.supported("9.5.5", 17601))
        assertFalse(Target.supported("9.5.6", 17600))
    }

    @Test fun onlyStaticMethodsUseTheirClassAsReceiver() {
        val type = String::class.java
        assertSame(type, type.getMethod("valueOf", Integer.TYPE).staticReceiver())
        assertNull(type.getMethod("length").staticReceiver())
        assertNull(type.getConstructor().staticReceiver())
    }

    @Test fun onlySuccessfulEmptyTerminalRecommendationGetsTheEmptyState() {
        val flags = listOf(true, false)
        for (success in flags) for (last in flags) for (empty in flags) {
            assertEquals(listOf(true, true, true) == listOf(success, last, empty),
                showEmptyRecommendation(success, last, empty))
        }
    }

    @Test fun cornerFollowsMessageDirectionAndMirrorsInRtl() {
        for (outgoing in listOf(false, true)) {
            for (rtl in listOf(false, true)) {
                val corners = bubbleCorners(22f, 6f, outgoing, rtl)
                val right = outgoing != rtl
                assertArrayEquals(floatArrayOf(
                    22f, 22f, 22f, 22f,
                    if (right) 6f else 22f, if (right) 6f else 22f,
                    if (right) 22f else 6f, if (right) 22f else 6f
                ), corners, 0f)
            }
        }
    }
}
