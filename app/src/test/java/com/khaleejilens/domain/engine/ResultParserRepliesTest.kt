package com.khaleejilens.domain.engine

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ResultParserRepliesTest {

    @Test
    fun `reads replies with arabizi note and no tier`() {
        val raw = """
            {"primary":"عاش من شافك",
             "replies":[
               {"text":"الله يحييك","arabizi":"allah yihyeek","note":"the usual answer: may God keep you alive"},
               {"reply":"تسلم","roman":"tislam","when":"to a friend"},
               {"response":"نورتنا","meaning":"you lit the place up"}
             ]}
        """.trimIndent()

        val replies = ResultParser.parseReplies(raw)

        assertEquals(3, replies.size)
        assertEquals("الله يحييك", replies[0].text)
        assertEquals("allah yihyeek", replies[0].arabizi)
        assertEquals("the usual answer: may God keep you alive", replies[0].note)
        assertEquals("تسلم", replies[1].text)
        assertEquals("to a friend", replies[1].note)
        assertEquals(0, replies.filter { it.tier.isNotBlank() }.size)
    }

    @Test
    fun `keeps a reply that repeats the primary but drops repeats inside the list`() {
        val raw = """
            {"primary":"عاش من شافك","replies":[{"text":"عاش من شافك"},{"text":"عاش من شافك."},{"text":"يعيشك"}]}
        """.trimIndent()

        val replies = ResultParser.parseReplies(raw)

        assertEquals(2, replies.size)
        assertEquals("عاش من شافك", replies[0].text)
        assertEquals("يعيشك", replies[1].text)
    }

    @Test
    fun `accepts alternate keys and bare strings`() {
        assertEquals(1, ResultParser.parseReplies("""{"responses":[{"text":"يا هلا"}]}""").size)
        assertEquals(1, ResultParser.parseReplies("""{"howToReply":[{"text":"هلا بك"}]}""").size)
        assertEquals(1, ResultParser.parseReplies("""{"replyOptions":["حياك الله"]}""").size)
    }

    @Test
    fun `empty or missing replies give nothing and the list is capped`() {
        assertTrue(ResultParser.parseReplies("""{"primary":"مرحبا","replies":[]}""").isEmpty())
        assertTrue(ResultParser.parseReplies("""{"primary":"مرحبا"}""").isEmpty())
        assertTrue(ResultParser.parseReplies("not json at all").isEmpty())

        val rows = (1..9).joinToString(",") { "{\"text\":\"رد $it\"}" }
        assertEquals(5, ResultParser.parseReplies("{\"replies\":[$rows]}").size)
    }

    @Test
    fun `a greeting label folds onto the local tier`() {
        assertEquals("local", ResultParser.normalizeTier("greeting"))
        assertEquals("local", ResultParser.normalizeTier("Gulf greeting"))
        assertEquals("local", ResultParser.normalizeTier("تحية"))
    }
}
