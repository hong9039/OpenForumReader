package com.openforum.reader.data.discuz

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class DiscuzClassicParserTest {

    @Test
    fun parseForumDisplayHtml_extracts4d4yThreads() {
        val html = """
            <html>
              <head><title>Discovery - 4d4y</title></head>
              <body>
                <table>
                  <tbody id="normalthread_3210987">
                    <tr>
                      <th class="subject"><span id="thread_3210987"><a href="viewthread.php?tid=3210987">测试 4d4y 帖子</a></span></th>
                      <td class="author"><cite><a href="space.php?uid=1">hipda_old</a></cite></td>
                      <td class="nums"><strong>18</strong> / <em>520</em></td>
                      <td class="lastpost"><em><a href="#">2026-12-16 21:00</a></em></td>
                    </tr>
                  </tbody>
                </table>
              </body>
            </html>
        """.trimIndent()

        val (boardName, threads) = DiscuzClassicParser.parseForumDisplayHtml(
            siteId = 3L,
            siteName = "4d4y",
            fid = "2",
            boardNameFallback = "Discovery",
            html = html
        )

        assertEquals("Discovery", boardName)
        assertEquals(1, threads.size)
        assertEquals("3210987", threads[0].tid)
        assertEquals("测试 4d4y 帖子", threads[0].subject)
        assertEquals(18, threads[0].replies)
        assertEquals(520, threads[0].views)
    }

    @Test
    fun parseThreadDetailHtml_extractsPostsAndFormHash() {
        val html = """
            <html>
              <body>
                <h1>讨论帖标题</h1>
                <input type="hidden" name="formhash" value="deadbeef" />
                <table id="pid9001">
                  <tr>
                    <td class="postauthor"><div class="postinfo"><a href="#">op_user</a></div></td>
                    <td>
                      <em id="authorposton9001">发表于 2026-12-16 20:00</em>
                      <td class="t_msgfont">第一楼正文内容</td>
                    </td>
                  </tr>
                </table>
              </body>
            </html>
        """.trimIndent()

        val detail = DiscuzClassicParser.parseThreadDetailHtml(
            siteId = 3L,
            fid = "2",
            tid = "3210987",
            page = 1,
            html = html,
            baseUrl = "https://www.4d4y.com/forum"
        )

        assertEquals("deadbeef", detail.formHash)
        assertEquals(1, detail.posts.size)
        assertTrue(detail.posts[0].isOriginalPoster)
        assertEquals("第一楼正文内容", detail.posts[0].cleanText)
    }
}
