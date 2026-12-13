package su.sv.commonarchitecture.mock

import okhttp3.MediaType.Companion.toMediaType
import okhttp3.Protocol
import okhttp3.Request
import okhttp3.Response
import okhttp3.ResponseBody.Companion.toResponseBody
import org.json.JSONArray
import org.json.JSONObject
import timber.log.Timber
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Провайдер мок-данных для сетевых запросов.
 *
 * Содержит мок-ответы для всех API:
 * - Wiki API (svremya.su)
 * - Quiz API (svremya.su, apprefix=Quiz / page=Quiz)
 * - Books API (svremya.org)
 * - VK API (api.vk.com)
 *
 * @since 2026-06-24
 */
@Singleton
class MockDataProvider @Inject constructor() {

    // =====================================
    // Wiki API Mocks (svremya.su)
    // =====================================

    /**
     * Мок для поиска статей Wiki.
     * Используется для action=query&list=search
     */
    private val wikiSearchMock: String
        get() = """
        {
            "query": {
                "searchinfo": {
                    "totalhits": 3
                },
                "search": [
                    {
                        "ns": 0,
                        "title": "Ленин, Владимир Ильич",
                        "pageid": 1,
                        "size": 125000,
                        "wordcount": 15000,
                        "snippet": "Владимир Ильич Ленин — российский революционер, советский политический и государственный деятель...",
                        "timestamp": "2024-01-15T10:30:00Z"
                    },
                    {
                        "ns": 0,
                        "title": "Маркс, Карл",
                        "pageid": 2,
                        "size": 98000,
                        "wordcount": 12000,
                        "snippet": "Карл Маркс — немецкий философ, экономист, социолог, политический журналист...",
                        "timestamp": "2024-01-14T08:20:00Z"
                    },
                    {
                        "ns": 0,
                        "title": "Социализм",
                        "pageid": 3,
                        "size": 75000,
                        "wordcount": 9000,
                        "snippet": "Социализм — политическое, социальное и экономическое движение, идеология...",
                        "timestamp": "2024-01-13T12:45:00Z"
                    }
                ]
            },
            "batchcomplete": ""
        }
        """.trimIndent()

    /**
     * Мок для получения страницы Wiki.
     * Используется для action=parse&page=TITLE
     */
    private val wikiPageMock: String
        get() = """
        {
            "parse": {
                "title": "Ленин, Владимир Ильич",
                "pageid": 1,
                "text": {
                    "*": "<div class=\"mw-parser-output\"><p><b>Владимир Ильич Ленин</b> (1870—1924) — российский революционер, советский политический и государственный деятель, создатель партии большевиков, один из организаторов и руководителей Октябрьской революции 1917 года в России.</p><h2>Биография</h2><p>Родился 10 (22) апреля 1870 года в Симбирске. Окончил Симбирскую гимназию. В 1887 году поступил на юридический факультет Казанского университета.</p><h2>Политическая деятельность</h2><p>В 1895 году участвовал в создании петербургского «Союза борьбы за освобождение рабочего класса». В 1903 году возглавил фракцию большевиков в РСДРП.</p></div>"
                },
                "links": [
                    {"ns": 0, "exists": "", "*": "Маркс, Карл"},
                    {"ns": 0, "exists": "", "*": "Революция"},
                    {"ns": 0, "exists": "", "*": "Коммунизм"},
                    {"ns": 0, "exists": "", "*": "СССР"}
                ],
                "displaytitle": "Ленин, Владимир Ильич"
            }
        }
        """.trimIndent()

    /**
     * Мок для OpenSearch Wiki.
     * Возвращает массив: [query, titles[], descriptions[], urls[]]
     */
    private val wikiOpenSearchMock: String
        get() = """
        [
            "Лен",
            ["Ленин, Владимир Ильич", "Ленинград", "Ленинский район"],
            ["Владимир Ильич Ленин — российский революционер", "Ленинград — название Санкт-Петербурга", "Ленинский район — название районов"],
            ["https://svremya.su/index.php/Ленин,_Владимир_Ильич", "https://svremya.su/index.php/Ленинград", "https://svremya.su/index.php/Ленинский_район"]
        ]
        """.trimIndent()

    // =====================================
    // Books API Mocks (svremya.org)
    // =====================================

    /**
     * Мок для списка книг.
     * Переиспользованы данные из BooksApiMock.
     */
    private val booksMock: String
        get() = """
        [
            {
                "ixBook": "0",
                "sTitle": "ОВЛ том №12",
                "sDescription": "В двенадцатый том серии «Основное в ленинизме» вошли произведения, написанные в самый разгар первой буржуазно-демократической революции в России (октябрь 1905 — апрель 1906).",
                "sAuthor": "В. И. Ленин",
                "sCategory": "Свободное время",
                "sCoverLink": "https://svg-shop2.ru/userfls/shop/large/138_ovl-tom-12--uroki-pervoy-ru.png",
                "sDownloadLink": "https://www.rulit.me/download-books-177130.html?t=epub",
                "sFilename": "asdasdasd.pdf"
            },
            {
                "ixBook": "1",
                "sTitle": "Научный социализм",
                "sDescription": "Научный социализм – это марксистско-ленинская теория развития человеческого общества. Наше учебное пособие на 90 % скроено из произведений классиков марксизма-ленинизма.",
                "sAuthor": "Попов М. В., Удовиченко М. С.",
                "sCategory": "Свободное время",
                "sCoverLink": "https://bibl.fra-mos.ru/wp-content/uploads/2024/03/cover.png",
                "sDownloadLink": "https://example.com/book1.fb2",
                "sFilename": "socializm.fb2"
            },
            {
                "ixBook": "2",
                "sTitle": "НАУКА ПОБЕЖДАТЬ",
                "sDescription": "Книга, которую вы держите в руках, - первый шаг в направлении к обществу будущего. В форме бесед авторы излагают основные идеи коммунизма.",
                "sAuthor": "Попов М. В., Удовиченко М. С.",
                "sCategory": "Свободное время",
                "sCoverLink": "https://svg-shop2.ru/userfls/shop/large/92_nauka-pobezhdat-uchebnoe-po.png",
                "sDownloadLink": "https://example.com/book2.pdf",
                "sFilename": "2.pdf"
            },
            {
                "ixBook": "3",
                "sTitle": "Путеводитель по диалектическому материализму",
                "sDescription": "Учебное пособие для начинающих: основные законы и категории диалектики на примерах.",
                "sAuthor": "Богатырёва М. А.",
                "sCategory": "Философия",
                "sCoverLink": "https://example.com/guide-cover.png",
                "sDownloadLink": "https://example.com/guide.fb2",
                "sFilename": "guide.fb2"
            }
        ]
        """.trimIndent()

    // =====================================
    // VK API Mocks (api.vk.com)
    // =====================================

    /**
     * Мок для получения постов со стены VK.
     * Используется для /method/wall.get
     */
    private val vkPostsMock: String
        get() = """
        {
            "response": {
                "count": 2,
                "items": [
                    {
                        "id": 12345,
                        "date": ${System.currentTimeMillis() / 1000},
                        "text": "Важная статья о развитии социалистической мысли в XXI веке. Рекомендуем к прочтению!",
                        "attachments": [
                            {
                                "type": "photo",
                                "photo": {
                                    "id": 456789012,
                                    "sizes": [
                                        {"type": "s", "url": "https://sun1.example.com/s.jpg", "width": 75, "height": 56},
                                        {"type": "m", "url": "https://sun1.example.com/m.jpg", "width": 130, "height": 97},
                                        {"type": "x", "url": "https://sun1.example.com/x.jpg", "width": 604, "height": 453}
                                    ]
                                }
                            }
                        ]
                    },
                    {
                        "id": 12346,
                        "date": ${System.currentTimeMillis() / 1000 - 86400},
                        "text": "Новая книга из серии «Основное в ленинизме» уже доступна для скачивания. Том 12 охватывает период первой русской революции.",
                        "attachments": [
                            {
                                "type": "photo",
                                "photo": {
                                    "id": 456789013,
                                    "sizes": [
                                        {"type": "s", "url": "https://sun2.example.com/s.jpg", "width": 75, "height": 56},
                                        {"type": "m", "url": "https://sun2.example.com/m.jpg", "width": 130, "height": 97},
                                        {"type": "x", "url": "https://sun2.example.com/x.jpg", "width": 604, "height": 453}
                                    ]
                                }
                            },
                            {
                                "type": "video",
                                "video": {
                                    "id": 456789,
                                    "owner_id": "-12345678",
                                    "text": "Документальный фильм о Владимире Ильиче Ленине",
                                    "description": "Документальный фильм",
                                    "access_key": "abc123",
                                    "image": [
                                        {"type": "s", "url": "https://sun2.example.com/video_s.jpg", "width": 130, "height": 97},
                                        {"type": "m", "url": "https://sun2.example.com/video_m.jpg", "width": 320, "height": 240}
                                    ]
                                }
                            }
                        ]
                    }
                ]
            }
        }
        """.trimIndent()

    /**
     * Мок для получения видео VK.
     * Используется для /method/video.get
     */
    private val vkVideoMock: String
        get() = """
        {
            "response": {
                "count": 1,
                "items": [
                    {
                        "id": 456789,
                        "date": ${System.currentTimeMillis() / 1000},
                        "text": "Документальный фильм о Владимире Ильиче Ленине",
                        "attachments": [
                            {
                                "type": "video",
                                "video": {
                                    "id": 456789,
                                    "owner_id": "-12345678",
                                    "text": "Фильм рассказывает о жизни и деятельности В.И. Ленина",
                                    "description": "Документальный фильм",
                                    "access_key": "abc123",
                                    "image": [
                                        {"type": "s", "url": "https://sun1.example.com/video_s.jpg", "width": 130, "height": 97},
                                        {"type": "m", "url": "https://sun1.example.com/video_m.jpg", "width": 320, "height": 240}
                                    ]
                                }
                            }
                        ]
                    }
                ]
            }
        }
        """.trimIndent()

    // =====================================
    // Qa API Mocks (svremya.su/reports/*, svremya.su/qa)
    // =====================================

    /**
     * Мок для успешной отправки репорта (опечатка/вопрос).
     * Используется для POST /reports/typo и POST /reports/question
     */
    private val qaSubmitReportMock: String
        get() = "{}"

    /**
     * Мок для получения списка отвеченных вопросов.
     * Используется для GET /qa?since=
     */
    private val qaAnsweredQuestionsMock: String
        get() = """
        [
            {
                "id": "1",
                "bookId": "0",
                "bookTitle": "ОВЛ том №12",
                "page": 42,
                "selectedText": "Диктатура пролетариата есть особая форма классового союза пролетариата",
                "authorName": "Иван Иванов",
                "questionCreatedAt": ${System.currentTimeMillis() - 172_800_000},
                "answerText": "Это понятие подробно раскрывается в главе 3 — см. также работы Маркса на эту тему.",
                "answerUpdatedAt": ${System.currentTimeMillis() - 86_400_000},
                "startParagraph": 10,
                "startElement": 0,
                "startChar": 0,
                "endParagraph": 10,
                "endElement": 5,
                "endChar": 12
            },
            {
                "id": "2",
                "bookId": "1",
                "bookTitle": "Научный социализм",
                "page": 7,
                "selectedText": "Научный социализм – это марксистско-ленинская теория развития человеческого общества",
                "authorName": "Пётр Петров",
                "questionCreatedAt": ${System.currentTimeMillis() - 259_200_000},
                "answerText": "Уточнение опечатки принято, в следующем издании будет исправлено.",
                "answerUpdatedAt": ${System.currentTimeMillis() - 3_600_000},
                "startParagraph": 2,
                "startElement": 0,
                "startChar": 0,
                "endParagraph": 2,
                "endElement": 3,
                "endChar": 8
            }
        ]
        """.trimIndent()

    // =====================================
    // Quiz API Mocks (svremya.su, apprefix=Quiz / page=Quiz)
    // =====================================

    /** Данные мок-квиза: заголовок страницы, pageId и wikitext (JSON квиза). */
    private data class QuizMock(val pageId: Int, val title: String, val wikitext: String)

    /**
     * Мок-квизы для UI-тестов. Два квиза по теме «marxism-leninism», по 2 вопроса,
     * ровно один правильный ответ в каждом (как требует схема).
     *
     * Идентификаторы квизов (`id` в wikitext) используются в тестах для поиска карточек:
     * `test-quiz-ml`, `test-quiz-short`.
     */
    private val quizMocks: List<QuizMock> = listOf(
        QuizMock(
            pageId = 692,
            title = "Quiz:Тест Марксизм",
            wikitext = """{"id":"test-quiz-ml","title":"Тест: Марксизм","theme":"marxism-leninism","description":"Тестовый квиз по марксизму-ленинизму","createdAt":"2026-12-12T00:00:00Z","questions":[{"id":"q1","text":"Какой город был столицей СССР?","type":"single","answers":[{"id":"q1a1","text":"Москва","correct":true},{"id":"q1a2","text":"Ленинград","correct":false}],"explanation":"Москва была столицей СССР с 1922 по 1991 год."},{"id":"q2","text":"Кто автор «Капитала»?","type":"single","answers":[{"id":"q2a1","text":"Карл Маркс","correct":true},{"id":"q2a2","text":"Владимир Ленин","correct":false}],"explanation":"«Капитал» — главный труд Карла Маркса."}]}""",
        ),
        QuizMock(
            pageId = 693,
            title = "Quiz:Тест Короткий",
            wikitext = """{"id":"test-quiz-short","title":"Тест: Короткий","theme":"marxism-leninism","description":"Короткий тестовый квиз","createdAt":"2026-12-12T00:00:00Z","questions":[{"id":"q1","text":"Сколько республик входило в СССР?","type":"single","answers":[{"id":"q1a1","text":"15","correct":true},{"id":"q1a2","text":"12","correct":false}],"explanation":"В состав СССР входило 15 союзных республик."},{"id":"q2","text":"В каком году произошла Октябрьская революция?","type":"single","answers":[{"id":"q2a1","text":"1917","correct":true},{"id":"q2a2","text":"1905","correct":false}],"explanation":"Октябрьская революция произошла 25 октября (7 ноября) 1917 года."}]}""",
        ),
    )

    // =====================================
    // Public Methods
    // =====================================

    /**
     * Возвращает мок-ответ для Wiki API.
     *
     * @param request HTTP запрос
     * @return Response с мок-данными
     */
    fun getWikiMock(request: Request): Response {
        val url = request.url.toString()

        val mockBody = when {
            url.contains("action=parse") -> {
                Timber.d("MockDataProvider: Returning Wiki page mock")
                wikiPageMock
            }

            url.contains("action=opensearch") -> {
                Timber.d("MockDataProvider: Returning Wiki opensearch mock")
                wikiOpenSearchMock
            }

            else -> {
                Timber.d("MockDataProvider: Returning Wiki search mock")
                wikiSearchMock
            }
        }

        return createMockResponse(request, mockBody)
    }

    /**
     * Возвращает мок-ответ для Qa API.
     *
     * @param request HTTP запрос
     * @return Response с мок-данными
     */
    fun getQaMock(request: Request): Response {
        val url = request.url.toString()

        val mockBody = when {
            url.contains("/qa?") -> {
                Timber.d("MockDataProvider: Returning Qa answered questions mock")
                qaAnsweredQuestionsMock
            }

            else -> {
                Timber.d("MockDataProvider: Returning Qa submit report mock")
                qaSubmitReportMock
            }
        }

        return createMockResponse(request, mockBody)
    }

    /**
     * Возвращает мок-ответ для Quiz API (svremya.su, apprefix=Quiz / page=Quiz).
     *
     * - `action=query&list=allpages` → список заголовков квиз-страниц;
     * - `action=parse&page=Quiz:...` → содержимое страницы (JSON квиза как wikitext).
     *
     * Заголовок страницы из query-параметра `page` декодируется OkHttp автоматически,
     * им и ищем квиз в [quizMocks].
     *
     * @param request HTTP запрос
     * @return Response с мок-данными
     */
    fun getQuizMock(request: Request): Response {
        val url = request.url.toString()

        val mockBody = when {
            url.contains("action=parse") -> {
                val page = request.url.queryParameter("page").orEmpty()
                Timber.d("MockDataProvider: Returning Quiz parse mock for page='$page'")
                buildQuizParseResponse(page)
            }

            else -> {
                Timber.d("MockDataProvider: Returning Quiz allpages list mock")
                buildQuizListResponse()
            }
        }

        return createMockResponse(request, mockBody)
    }

    /**
     * Возвращает мок-ответ для Books API.
     *
     * @param request HTTP запрос
     * @return Response с мок-данными
     */
    fun getBooksMock(request: Request): Response {
        Timber.d("MockDataProvider: Returning Books mock")
        return createMockResponse(request, booksMock)
    }

    /**
     * Возвращает мок-ответ для VK API.
     *
     * @param request HTTP запрос
     * @return Response с мок-данными
     */
    fun getVkMock(request: Request): Response {
        val url = request.url.toString()

        val mockBody = when {
            url.contains("video.get") -> {
                Timber.d("MockDataProvider: Returning VK video mock")
                vkVideoMock
            }

            else -> {
                Timber.d("MockDataProvider: Returning VK posts mock")
                vkPostsMock
            }
        }

        return createMockResponse(request, mockBody)
    }

    // =====================================
    // Private Helpers
    // =====================================

    /**
     * Создает mock Response с заданным телом.
     */
    private fun createMockResponse(request: Request, body: String): Response {
        return Response.Builder()
            .request(request)
            .protocol(Protocol.HTTP_1_1)
            .code(200)
            .message("OK")
            .body(body.toResponseBody(JSON_MEDIA_TYPE))
            .build()
    }

    // =====================================
    // Quiz Helpers
    // =====================================

    /**
     * Список квиз-страниц в формате allpages-ответа MediaWiki:
     * `{"query":{"allpages":[{"pageid":N,"title":"Quiz:..."},...]}}`.
     */
    private fun buildQuizListResponse(): String {
        val allpages = JSONArray()
        quizMocks.forEach { mock ->
            allpages.put(
                JSONObject().apply {
                    put("pageid", mock.pageId)
                    put("title", mock.title)
                },
            )
        }
        val query = JSONObject().put("allpages", allpages)
        return JSONObject().put("query", query).toString()
    }

    /**
     * parse-ответ для одной квиз-страницы:
     * `{"parse":{"title":"...","pageid":N,"wikitext":{"*":"<JSON квиза>"}}}`.
     *
     * [JSONObject] корректно экранирует внутреннюю JSON-строку квиза (значение `*`),
     * поэтому руками ничего не кодируем. Если заголовок не найден — возвращаем
     * пустой wikitext (источник отбросит такой квиз).
     */
    private fun buildQuizParseResponse(pageTitle: String): String {
        val mock = quizMocks.firstOrNull { it.title == pageTitle }
        val wikitextObj = JSONObject().put("*", mock?.wikitext ?: "")
        val parse = JSONObject().apply {
            put("title", pageTitle)
            put("pageid", mock?.pageId ?: 0)
            put("wikitext", wikitextObj)
        }
        return JSONObject().put("parse", parse).toString()
    }

    companion object {
        private val JSON_MEDIA_TYPE = "application/json; charset=utf-8".toMediaType()
    }
}
