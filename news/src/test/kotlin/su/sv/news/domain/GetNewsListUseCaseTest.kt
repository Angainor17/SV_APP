package su.sv.news.domain

import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.mockk
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.threeten.bp.LocalDateTime
import su.sv.api.data.NewsRepo
import su.sv.api.data.model.ApiNewsItem
import su.sv.api.data.response.VkAttachmentPhoto
import su.sv.api.data.response.VkAttachmentVideo
import su.sv.api.data.response.VkPhotoSize
import su.sv.api.data.response.VkResponseNewsAttachment
import su.sv.news.domain.model.NewsMediaItem
import java.util.TimeZone

/**
 * Unit-тесты маппинга новостей VK (репосты, медиа, дедупликация).
 */
class GetNewsListUseCaseTest {

    private val newsRepo: NewsRepo = mockk()
    private val useCase = GetNewsListUseCase(newsRepo)

    private val originalZone = TimeZone.getDefault()

    @Before
    fun setUp() {
        // threetenabp без init не знает tz-базу — фиксированный пояс разрешается без неё
        TimeZone.setDefault(TimeZone.getTimeZone("UTC"))
    }

    @After
    fun tearDown() {
        TimeZone.setDefault(originalZone)
    }

    private fun photoAttachment(url: String) = VkResponseNewsAttachment(
        type = "photo",
        photo = VkAttachmentPhoto(1L, listOf(VkPhotoSize(900, 450, url, "x")), null),
        video = null,
    )

    private fun videoAttachment(id: Long) = VkResponseNewsAttachment(
        type = "video",
        photo = null,
        video = VkAttachmentVideo(id, null, null, listOf(VkPhotoSize(900, 450, "v$id.jpg", "x")), null, "-1"),
    )

    private fun post(
        id: Int? = 1,
        ownerId: Int? = -100,
        dateSeconds: Long? = 1_700_000_000L,
        text: String? = "text",
        attachments: List<VkResponseNewsAttachment>? = null,
        copyHistory: List<ApiNewsItem>? = null,
    ) = ApiNewsItem(id, ownerId, dateSeconds, text, attachments, copyHistory)

    private fun givenPosts(vararg items: ApiNewsItem) {
        coEvery { newsRepo.getNews(any(), any()) } returns Result.success(items.toList())
    }

    @Test
    fun `requests page of fixed size with given offset`() = runTest {
        givenPosts()

        useCase.execute(offset = 40)

        coVerify { newsRepo.getNews(offset = 40, count = GetNewsListUseCase.NEWS_PAGE_SIZE) }
    }

    @Test
    fun `failure from repository is propagated`() = runTest {
        val error = RuntimeException("no network")
        coEvery { newsRepo.getNews(any(), any()) } returns Result.failure(error)

        val result = useCase.execute(0)

        assertSame(error, result.exceptionOrNull())
    }

    @Test
    fun `empty response gives empty list`() = runTest {
        givenPosts()

        assertTrue(useCase.execute(0).getOrThrow().isEmpty())
    }

    @Test
    fun `plain post is mapped with text owner and utc date`() = runTest {
        givenPosts(post(ownerId = -42, text = "Привет"))

        val item = useCase.execute(0).getOrThrow().single()

        assertEquals("Привет", item.description)
        assertEquals(-42, item.ownerId)
        assertEquals(LocalDateTime.of(2023, 11, 14, 22, 13, 20), item.date)
        // Идентификатор обычного поста — его id, без префикса "null"
        // (регрессия: было "null1" из-за prevId?.toString() при prevId=null).
        assertEquals("1", item.id)
    }

    @Test
    fun `plain post id never contains null literal`() = runTest {
        givenPosts(post(id = 123, ownerId = -42, text = "текст"))

        val item = useCase.execute(0).getOrThrow().single()

        // Раньше id был "null123" (prevId?.toString() + id?.toString() при prevId=null).
        assertEquals("123", item.id)
        assertTrue(!item.id!!.contains("null"))
    }

    @Test
    fun `null text becomes empty description and null date becomes epoch`() = runTest {
        givenPosts(post(text = null, dateSeconds = null))

        val item = useCase.execute(0).getOrThrow().single()

        assertEquals("", item.description)
        assertEquals(LocalDateTime.of(1970, 1, 1, 0, 0), item.date)
    }

    @Test
    fun `attachments are split into images videos and all media`() = runTest {
        val link = VkResponseNewsAttachment("link", null, null)
        givenPosts(
            post(
                attachments = listOf(
                    photoAttachment("a.jpg"),
                    videoAttachment(7L),
                    link,
                    photoAttachment("b.jpg"),
                )
            )
        )

        val item = useCase.execute(0).getOrThrow().single()

        assertEquals(listOf("a.jpg", "b.jpg"), item.images.map { it.image })
        assertEquals(listOf("7"), item.videos.map { it.id })
        assertEquals(3, item.mediaItems.size)
        assertTrue(item.mediaItems[0] is NewsMediaItem.ImageItem)
        assertTrue(item.mediaItems[1] is NewsMediaItem.VideoItem)
        assertTrue(item.mediaItems[2] is NewsMediaItem.ImageItem)
    }

    @Test
    fun `post without attachments has empty media lists`() = runTest {
        givenPosts(post(attachments = null))

        val item = useCase.execute(0).getOrThrow().single()

        assertTrue(item.images.isEmpty())
        assertTrue(item.videos.isEmpty())
        assertTrue(item.mediaItems.isEmpty())
    }

    @Test
    fun `repost takes content from original post but date from the repost`() = runTest {
        val original = post(
            id = 5,
            ownerId = -200,
            dateSeconds = 1_000L,
            text = "оригинал",
            attachments = listOf(photoAttachment("orig.jpg")),
        )
        givenPosts(
            post(
                id = 9,
                ownerId = -100,
                dateSeconds = 1_700_000_000L,
                text = "комментарий репоста",
                copyHistory = listOf(original),
            )
        )

        val item = useCase.execute(0).getOrThrow().single()

        assertEquals("оригинал", item.description)
        assertEquals(-200, item.ownerId)
        assertEquals(listOf("orig.jpg"), item.images.map { it.image })
        assertEquals(LocalDateTime.of(2023, 11, 14, 22, 13, 20), item.date)
    }

    @Test
    fun `identical posts are deduplicated`() = runTest {
        givenPosts(post(id = 1), post(id = 1), post(id = 2))

        val items = useCase.execute(0).getOrThrow()

        assertEquals(2, items.size)
    }
}
