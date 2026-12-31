package com.tencent.qqnt.chats.view

import android.content.Context
import android.widget.ScrollView

class ClipSkinnableRecycleView(context: Context) : ScrollView(context) {
    public override fun computeVerticalScrollOffset() = super.computeVerticalScrollOffset()
    fun scrollToPosition(position: Int) {
        check(position == 0)
        scrollTo(0, 0)
    }
}
