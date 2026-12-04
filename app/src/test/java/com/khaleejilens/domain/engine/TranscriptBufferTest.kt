package com.khaleejilens.domain.engine

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class TranscriptBufferTest {

    @Test
    fun `a caption on screen twice is only stored once`() {
        val buffer = TranscriptBuffer()
        assertEquals(1, buffer.accept(listOf("Where are you going?")).size)
        assertEquals(0, buffer.accept(listOf("Where are you going?")).size)
        assertEquals(1, buffer.size)
    }

    @Test
    fun `an ocr wobble of the same caption is dropped`() {
        val buffer = TranscriptBuffer()
        buffer.accept(listOf("I will see you tomorrow"))
        assertEquals(0, buffer.accept(listOf("I wil see you tomorrow")).size)
    }

    @Test
    fun `a caption repeated after it left the window is kept`() {
        val buffer = TranscriptBuffer()
        buffer.accept(listOf("Opening line"))
        for (index in 1..9) buffer.accept(listOf("filler line $index"))
        val added = buffer.accept(listOf("Opening line"))
        assertEquals(1, added.size)
        assertEquals("Opening line", added.first().source)
    }

    @Test
    fun `noise and repeats inside one frame collapse`() {
        val buffer = TranscriptBuffer()
        val added = buffer.accept(listOf("12", "...", "Hello there", "Hello there"))
        assertEquals(1, added.size)
        assertEquals("Hello there", added.first().source)
    }

    @Test
    fun `translations attach in the order the lines were accepted`() {
        val buffer = TranscriptBuffer()
        val added = buffer.accept(listOf("Good morning", "How are you?"))
        assertNull(added[0].translation)
        buffer.complete(added, mapOf(1 to "صباح الخير", 2 to "شلونك؟"))
        val lines = buffer.snapshot()
        assertEquals("صباح الخير", lines[0].translation)
        assertEquals("شلونك؟", lines[1].translation)
    }

    @Test
    fun `a missing translation leaves the line ready for the next attempt`() {
        val buffer = TranscriptBuffer()
        val added = buffer.accept(listOf("See you"))
        buffer.complete(added, emptyMap())
        assertNull(buffer.snapshot().first().translation)
        buffer.complete(added, mapOf(1 to "أشوفك"))
        assertNotNull(buffer.snapshot().first().translation)
    }

    @Test
    fun `the window keeps only the newest captions`() {
        val buffer = TranscriptBuffer(maxLines = 3)
        for (index in 1..5) buffer.accept(listOf("caption number $index"))
        assertEquals(3, buffer.size)
        assertEquals(listOf("caption number 3", "caption number 4", "caption number 5"), buffer.snapshot().map { it.source })
    }

    @Test
    fun `clear empties the window`() {
        val buffer = TranscriptBuffer()
        buffer.accept(listOf("One"))
        buffer.clear()
        assertTrue(buffer.snapshot().isEmpty())
    }

    @Test
    fun `a line that never leaves the screen is dropped as chrome`() {
        val buffer = TranscriptBuffer(staticAfterPolls = 4)
        buffer.accept(listOf("Watch the next episode"))
        repeat(3) { assertTrue(buffer.hold(listOf("Watch the next episode")).isEmpty()) }
        val dropped = buffer.hold(listOf("Watch the next episode"))
        assertEquals(listOf("Watch the next episode"), dropped.map { it.source })
        assertTrue(buffer.snapshot().isEmpty())
    }

    @Test
    fun `a caption that changes between polls is kept`() {
        val buffer = TranscriptBuffer(staticAfterPolls = 3)
        buffer.accept(listOf("First caption"))
        repeat(4) {
            buffer.accept(listOf("caption number $it"))
            assertTrue(buffer.hold(listOf("caption number $it")).isEmpty())
        }
        assertTrue(buffer.snapshot().any { it.source == "First caption" })
    }

    @Test
    fun `hold forgets a line once it leaves the screen`() {
        val buffer = TranscriptBuffer(staticAfterPolls = 3)
        buffer.accept(listOf("Something said"))
        repeat(2) { buffer.hold(listOf("Something said")) }
        buffer.hold(listOf("different words now"))
        repeat(2) { buffer.hold(listOf("Something said")) }
        assertEquals(1, buffer.size)
    }

    @Test
    fun `a line the model keeps skipping counts its attempts`() {
        val buffer = TranscriptBuffer()
        val line = buffer.accept(listOf("Something said")).single()
        buffer.complete(listOf(line), emptyMap())
        assertEquals(1, line.attempts)
        assertNull(line.translation)
        buffer.complete(listOf(line), mapOf(1 to "شيء ما قيل"))
        assertEquals("شيء ما قيل", line.translation)
        assertEquals(1, line.attempts)
    }
}
