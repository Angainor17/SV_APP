package su.sv.news.domain.mapper

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import su.sv.api.data.response.VkAttachmentPhoto
import su.sv.api.data.response.VkAttachmentVideo
import su.sv.api.data.response.VkPhotoSize
import su.sv.api.data.response.VkResponseNewsAttachment
import su.sv.news.domain.model.NewsMediaItem

/**
 * Unit-тесты выбора оптимального размера изображения для ленты новостей.
 */
class VideosMapperTest {

    private fun size(type: String?, width: Int?, url: String?) =
        VkPhotoSize(height = width?.let { it * 2 }, width = width, url = url, type = type)

    private fun photo(sizes: List<VkPhotoSize>?, orig: VkPhotoSize? = null) =
        VkAttachmentPhoto(id = 1L, sizes = sizes, origPhoto = orig)

    // ========== Photo ==========

    @Test
    fun `photo picks size closest to target width 450`() {
        val api = photo(
            listOf(
                size("s", 75, "s.jpg"),
                size("m", 130, "m.jpg"),
                size("x", 453, "x.jpg"),
                size("y", 606, "y.jpg"),
                size("z", 800, "z.jpg"),
            )
        )

        val result = fromApiToDomain(api)

        assertEquals("x.jpg", result.image)
        assertEquals(453, result.width)
        assertEquals(906, result.height)
    }

    @Test
    fun `photo ignores sizes narrower than minimum width`() {
        val api = photo(listOf(size("m", 130, "m.jpg"), size("q", 320, "q.jpg")))

        assertEquals("q.jpg", fromApiToDomain(api).image)
    }

    @Test
    fun `photo ignores sizes with empty or null url`() {
        val api = photo(
            listOf(
                size("x", 450, ""),
                size("y", 460, null),
                size("z", 800, "z.jpg"),
            )
        )

        assertEquals("z.jpg", fromApiToDomain(api).image)
    }

    @Test
    fun `photo without wide enough sizes falls back to type priority`() {
        val api = photo(
            listOf(
                size("s", 75, "s.jpg"),
                size("r", null, "r.jpg"),
                size("x", 200, "x.jpg"),
            )
        )

        // приоритет q -> r -> x ...: первым найден r
        assertEquals("r.jpg", fromApiToDomain(api).image)
    }

    @Test
    fun `photo with unknown size types falls back to last non empty url`() {
        val api = photo(
            listOf(
                size("s", 75, "s.jpg"),
                size("m", 130, "m.jpg"),
                size("o", 100, ""),
            )
        )

        val result = fromApiToDomain(api)

        assertEquals("m.jpg", result.image)
        assertEquals(130, result.width)
    }

    @Test
    fun `photo without sizes uses original photo url without dimensions`() {
        val result = fromApiToDomain(photo(sizes = null, orig = size("w", 2000, "orig.jpg")))

        assertEquals("orig.jpg", result.image)
        assertNull(result.width)
        assertNull(result.height)
    }

    @Test
    fun `photo without sizes and original gives empty url`() {
        assertEquals("", fromApiToDomain(photo(sizes = null)).image)
    }

    @Test
    fun `optimal image url helper uses the same selection`() {
        val api = photo(listOf(size("x", 453, "x.jpg"), size("z", 800, "z.jpg")))

        assertEquals("x.jpg", api.getOptimalImageUrl())
        assertEquals("orig.jpg", photo(null, size("w", 10, "orig.jpg")).getOptimalImageUrl())
    }

    // ========== Video ==========

    @Test
    fun `video builds vk link and picks preview closest to target width`() {
        val api = VkAttachmentVideo(
            id = 456L,
            text = null,
            description = null,
            image = listOf(size("q", 320, "q.jpg"), size("x", 453, "x.jpg"), size("y", 606, "y.jpg")),
            accessKey = null,
            ownerId = "-777",
        )

        val result = fromApiToDomain(api)

        assertEquals("456", result.id)
        assertEquals("x.jpg", result.image)
        assertEquals("https://vk.com/video-777_456", result.link)
    }

    @Test
    fun `video without preview images has empty preview`() {
        val api = VkAttachmentVideo(
            id = 1L, text = null, description = null, image = null, accessKey = null, ownerId = "1",
        )

        val result = fromApiToDomain(api)

        assertEquals("", result.image)
        assertNull(result.width)
        assertEquals("", api.getOptimalPreviewUrl())
    }

    // ========== Attachment dispatch ==========

    @Test
    fun `attachment of photo type is mapped to image item`() {
        val attachment = VkResponseNewsAttachment(
            type = "photo",
            photo = photo(listOf(size("x", 453, "x.jpg"))),
            video = null,
        )

        assertTrue(fromApiToDomain(attachment) is NewsMediaItem.ImageItem)
    }

    @Test
    fun `attachment of video type is mapped to video item`() {
        val attachment = VkResponseNewsAttachment(
            type = "video",
            photo = null,
            video = VkAttachmentVideo(2L, null, null, null, null, "5"),
        )

        assertTrue(fromApiToDomain(attachment) is NewsMediaItem.VideoItem)
    }

    @Test
    fun `attachment with missing payload or unsupported type is skipped`() {
        assertNull(fromApiToDomain(VkResponseNewsAttachment("photo", null, null)))
        assertNull(fromApiToDomain(VkResponseNewsAttachment("video", null, null)))
        assertNull(fromApiToDomain(VkResponseNewsAttachment("link", null, null)))
        assertNull(fromApiToDomain(VkResponseNewsAttachment(null, null, null)))
    }
}
