package dev.qd3

import org.junit.Assert.assertEquals
import org.junit.Test

class ChatGroupingTest {
    private val first = ChatGroupEntry(
        chatType = 2, peer = "group-fixture", sender = "sender-fixture",
        outgoing = false, seconds = 1_000L, sequence = 10L, text = true, startsWithDate = false
    )
    private val next = first.copy(seconds = 1_145L, sequence = 11L)
    private val later = next.copy(seconds = 1_150L, sequence = 12L)

    @Test
    fun chronologicalPredecessorSupportsBothAdapterOrders() {
        assertEquals(ChatRowPresentation.GROUP_CONTINUATION, chatPresentation(next, first, later))
        assertEquals(ChatRowPresentation.GROUP_CONTINUATION, chatPresentation(next, later, first))
    }

    @Test
    fun newDateSenderDirectionAndConversationResetTheHeader() {
        assertEquals(ChatRowPresentation.ORIGINAL, chatPresentation(next.copy(startsWithDate = true), first, later))
        for (older in listOf(first.copy(sender = "another"), first.copy(outgoing = true), first.copy(peer = "another"))) {
            assertEquals(ChatRowPresentation.ORIGINAL, chatPresentation(next, older, later))
        }
    }

    @Test
    fun insertAndRemoveBetweenMessagesRecalculateTheHeader() {
        val other = first.copy(sender = "another", seconds = 1_100L)
        assertEquals(ChatRowPresentation.GROUP_CONTINUATION, chatPresentation(next, first, later))
        assertEquals(ChatRowPresentation.ORIGINAL, chatPresentation(next, other, later))
        assertEquals(ChatRowPresentation.GROUP_CONTINUATION, chatPresentation(next, first, later))
    }

    @Test
    fun sameSecondUsesSequenceAndAmbiguousInputKeepsTheHeader() {
        val sameSecond = next.copy(seconds = first.seconds)
        assertEquals(ChatRowPresentation.GROUP_CONTINUATION, chatPresentation(sameSecond, first, later))
        assertEquals(ChatRowPresentation.ORIGINAL, chatPresentation(sameSecond.copy(sequence = first.sequence), first, later))
        assertEquals(ChatRowPresentation.ORIGINAL, chatPresentation(next, first, first.copy(seconds = 999L)))
    }

    @Test
    fun specialRowsSeparateGroupsWhilePrivateModeIgnoresNeighbors() {
        assertEquals(ChatRowPresentation.ORIGINAL, chatPresentation(next, first.copy(text = false), later))
        assertEquals(ChatRowPresentation.ORIGINAL, chatPresentation(next.copy(chatType = 4), first, later))
        assertEquals(ChatRowPresentation.PRIVATE, chatPresentation(next.copy(chatType = 1), null, null))
    }
}
