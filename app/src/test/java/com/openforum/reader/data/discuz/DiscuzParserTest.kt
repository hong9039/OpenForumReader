package com.openforum.reader.data.discuz

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class DiscuzParserTest {

    @Test
    fun parseForumIndex_extractsCategoriesAndBoards() {
        val sampleJson = """
            {
              "Variables": {
                "catlist": [
                  { "fid": "1", "name": "技术交流", "forums": ["2", "3"] }
                ],
                "forumlist": [
                  { "fid": "2", "name": "Android 开发", "description": "Kotlin &amp; Compose", "todayposts": "12", "threads": "340" },
                  { "fid": "3", "name": "硬件外设", "description": "装机讨论", "todayposts": "5", "threads": "120" }
                ]
              }
            }
        """.trimIndent()

        val categories = DiscuzParser.parseForumIndex(siteId = 10L, rawJson = sampleJson)
        assertEquals(1, categories.size)
        assertEquals("技术交流", categories[0].name)
        assertEquals(2, categories[0].boards.size)
        assertEquals("Kotlin & Compose", categories[0].boards[0].description)
        assertEquals(12, categories[0].boards[0].todayPosts)
    }

    @Test
    fun parseThreadDetail_extractsQuoteAndImages() {
        val sampleJson = """
            {
              "Variables": {
                "formhash": "abc12345",
                "ppp": "20",
                "thread": {
                  "fid": "2",
                  "subject": "测试帖子标题",
                  "author": "alice",
                  "authorid": "1001",
                  "replies": "25"
                },
                "postlist": [
                  {
                    "pid": "5001",
                    "author": "alice",
                    "authorid": "1001",
                    "number": "1",
                    "dateline": "2026-12-16 10:00",
                    "message": "<div class=\"quote\"><blockquote>引用内容</blockquote></div>正文第一行<br/>正文第二行<img src=\"data/attachment/a.png\"/>"
                  }
                ]
              }
            }
        """.trimIndent()

        val detail = DiscuzParser.parseThreadDetail(
            siteId = 1L,
            fid = "2",
            tid = "999",
            page = 1,
            rawJson = sampleJson,
            baseUrl = "https://bbs.example.com"
        )

        assertEquals("abc12345", detail.formHash)
        assertEquals(2, detail.totalPages)
        assertEquals(1, detail.posts.size)
        val post = detail.posts[0]
        assertTrue(post.isOriginalPoster)
        assertEquals("引用内容", post.quoteText)
        assertTrue(post.cleanText.contains("正文第一行"))
        assertEquals(listOf("https://bbs.example.com/data/attachment/a.png"), post.imageUrls)
    }
}
