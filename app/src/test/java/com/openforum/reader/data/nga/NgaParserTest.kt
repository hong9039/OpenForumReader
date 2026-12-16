package com.openforum.reader.data.nga

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class NgaParserTest {

    @Test
    fun parseThreadList_stripsJsWrapperAndParsesThreads() {
        val raw = """
            window.script_muti_get_var_store={
              "data": {
                "__F": { "name": "晴风村" },
                "__T": {
                  "0": {
                    "tid": 40123456,
                    "fid": -7,
                    "subject": "周末去哪里玩",
                    "author": "nga_user",
                    "authorid": 12345,
                    "replies": 42,
                    "lastpost": 1700000000
                  }
                }
              }
            }
        """.trimIndent()

        val (boardName, threads) = NgaParser.parseThreadList(1L, "NGA", "-7", "杂谈", raw)
        assertEquals("晴风村", boardName)
        assertEquals(1, threads.size)
        assertEquals("40123456", threads[0].tid)
        assertEquals(42, threads[0].replies)
    }

    @Test
    fun parseNgaBbCode_extractsQuoteAndImages() {
        val content = "[quote]前排引用[/quote]正文内容<br/>[img]./mon_202612/test.jpg[/img]"
        val parsed = NgaParser.parseNgaBbCode(content)
        assertEquals("前排引用", parsed.quoteText)
        assertTrue(parsed.cleanText.contains("正文内容"))
        assertEquals(listOf("https://img.nga.178.com/attachments/mon_202612/test.jpg"), parsed.imageUrls)
    }
}
