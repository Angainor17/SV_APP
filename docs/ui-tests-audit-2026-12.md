# Аудит UI-тестов (декабрь 2026)

## Итог

Instrumented-тесты приведены в порядок: убраны мёртвые тесты и обвязка, исправлены
проверки, которые ничего не проверяли, добавлены недостающие `testTag` в
production-код для планшетной/складываемой вёрстки, тесты стали устойчивы к
системным диалогам. Запросы к внешним API подменяются моками, поэтому проверки
News/Wiki/Books детерминированы и не зависят от сети.

**Результат прогонов (API 35, UI_Test phone + SV_Fold):**

| Модуль | Тестов | Падений | Пропусков |
|---|---|---|---|
| app | 105 × 2 устройства | 0 | 11 × 2 |
| bookreader | 26 × 2 | 0 | 0 |
| quiz | 4 × 2 | 0 | 0 |
| shpargalki | 5 × 2 | 0 | 0 |

Оставшиеся пропуски: нет скачанной книги на устройстве, статья Wiki открыта
inline (нет кнопки «Назад»), deep link Wiki не реализован, `MemoryLeakTest`
(`@Ignore`). Сетевых пропусков больше нет.

## Ключевые исправления

### Разрешение на уведомления

`MainActivity` при старте запрашивает `POST_NOTIFICATIONS` (Android 13+). На
чистой установке системный диалог перекрывал UI: тесты падали с
`IllegalStateException: No compose hierarchies found` (на Fold — 84 из 107).
Добавлен `GrantPermissionRule` в `BaseUiTest` и в `NewsScreenTest` (у него
собственные правила). Правило стоит между Hilt- и compose-правилами, т.е.
разрешение выдаётся до запуска Activity.

### Проверки, которые ничего не проверяли

- `assert(x) { ... }` — это JVM-assert, на Android отключён. Заменено на
  `org.junit.Assert.assertTrue`.
- `assertIsNotDisplayed()` для `AnimatedVisibility(visible = false)` — дети не
  композируются, нужен `assertDoesNotExist()`.
- `onNodeWithTag` при нескольких совпадениях — заменено на
  `onAllNodesWithTag(...).onFirst()`.
- Тесты с `catch` вокруг всего и `Thread.sleep` переписаны на
  `waitUntil`/`waitForIdle`; тестовые часы Compose сами продвигают время.
- Сравнение состояния переключателей — по `ContentDescription`/`StateDescription`,
  а не по факту клика.

### Вёрстка для планшетов и складываемых устройств

Foldable (Expanded) использует другие ветки UI, у которых не было тегов.
Добавлены `testTag`:

- `bottomnav/BottomNavigationUi.kt` — корень `NavigationRail`;
- `wiki/.../WikiMasterDetailScreen.kt` — корень master-detail;
- `books/.../BookDetailInfoUi.kt` — обложка, название, автор, описание в tablet-ветке;
- `books/.../DownloadedBooksList.kt` — кнопка удаления в grid-ветке;
- `bookreader/.../ReaderTopBar.kt` — пункты меню, счётчик/загрузка/стрелки поиска.

Тесты удаления скачанной книги теперь учитывают обе формы (swipe на телефоне,
кнопка на планшете).

### Моки API

Вместо сетевых `assumeTrue`-пропусков все UI-тесты приложения работают с
моками (`commonarchitecture/mock/MockInterceptor`):

- `MockConfig.IS_MOCK_ENABLED` стал `@Volatile var` (был `const val`) — тесты
  включают моки на время прогона. Защита release сохранена:
  `MockConfig.isMockAllowed()` проверяет `BuildConfig.DEBUG`.
- `MockApiRule` в `BaseUiTest` включается до compose-правила (Activity стартует
  сразу и делает первые запросы) и сбрасывает настройки после теста.
- Правило также инициализирует `AndroidThreeTen` — в тестах приложение
  `HiltTestApplication`, поэтому `SvApp.onCreate()` не выполняется, и без данных
  о часовых поясах падало форматирование дат в новостях.
- Для детерминированных состояний добавлены `MockConfig.MOCK_DELAY_MS`
  (искусственная задержка) и `MockConfig.FAIL_REQUESTS` (бросает `IOException`).
  На них построены `NewsLoadingTest` (индикатор загрузки) и `NewsErrorTest`
  (ошибка + повторная загрузка после «починки» сети). Раньше эти сценарии были
  `@Ignore`.
- В мок-данные Books добавлена книга «Путеводитель…» / автор «Богатырёва» —
  под запросы существующих тестов поиска; в посты VK добавлено видео — под
  тесты видео-превью.
- В планшетные/складываемые ветки добавлены теги: `NewsItem.ITEM_TITLE`,
  кнопка «Избранное» в `WikiMasterDetailScreen`, `ROOT`/`LIST`/`ITEM` в
  `FavoritesMasterDetailScreen`/`WikiFavoritesPanel`.

### Сеть и внешние данные

- Таймауты ожиданий — 15 с; сетевые тесты больше не пропускаются.
- `wikiFavorites_listIsDisplayed` больше не кликает кнопку-переключатель вслепую:
  избранное сохраняется между тестами, поэтому статья добавляется только если
  она ещё не в избранном.
- Тесты избранного сначала гарантируют наличие избранной статьи, а не
  пропускаются при пустом избранном.

### Мёртвая тестовая инфраструктура удалена

- `app/.../testing/TestUtils.kt` — не использовался.
- `ScreenActions` — оставлены только переходы по вкладкам.
- `TestTags.Reader` и неиспользуемые `Common.*` — удалены (у bookreader свои теги).
- `BaseUiTest` — удалены `waitForTag`, `waitUntil`, `retryOnFailure`,
  `assertTagExists`, `assertTagIsDisplayed`, `clickOnTag`.
- `managers/.../ExampleInstrumentedTest.kt` — не компилировался (нет
  `androidTestImplementation`/раннера в модуле).
- `bookreader/src/androidTest` — удалены `TestActivity`, `TestBookProvider`,
  `MockReaderViewModel`, устаревшие разрешения в манифесте и README.
- `MemoryLeakTest` целиком `@Ignore`: LeakCanary не интегрируется с
  instrumented-тестами (подробности — `docs/memory-leak-detection.md`).

### Тестовые сценарии

- `ReaderChromeTest`: индикатор страниц (`3 / 42`, клик → `ToggleNavigation`),
  меню «Ещё» (пункты и действия), поиск (ввод, счётчик `3/5`, загрузка,
  enabled/disabled у стрелок), кнопка поиска.
- `QuizCardTest`: количество вопросов через plurals, отсутствие бейджа «Новое»,
  `assertTrue` вместо `assertEquals(true, ...)`.
- `BooksCatalogTest`/`Extended`: поиск проверяет, что каждый видимый элемент
  содержит запрос; фильтр категорий — `assertIsSelected`; режим заметок —
  `StateDescription`; удаление — обе формы и диалог подтверждения.

## Конфигурация сборки

- `testOptions { animationsDisabled = true }` в `app/build.gradle.kts`.
- `androidx.compose.ui:ui-test-manifest` убран из общего `androidTest`-бандла —
  он остаётся только как `debugImplementation` в каждом модуле.
- Удалены задачи `runSmokeTests`/`runReleaseTests`/`runNavigationTests`: они
  выставляли аргумент раннера в `doFirst`, т.е. после конфигурации
  `connectedAndroidTest`, и фильтр не применялся. Канонический запуск —
  `./scripts/run_ui_tests.sh {smoke|release|navigation}`.

## Как запускать

```bash
./scripts/run_ui_tests.sh            # все
./scripts/run_ui_tests.sh smoke
./scripts/run_ui_tests.sh release
./gradlew :app:connectedDebugAndroidTest
```

## Осталось на будущее

- Robolectric для тестов утечек памяти (см. `docs/memory-leak-detection.md`).
- Deep link для Wiki — тест-заготовка помечена `@Ignore` до реализации.
