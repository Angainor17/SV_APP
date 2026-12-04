# Аудит UI-тестов (декабрь 2026)

## Итог

Instrumented-тесты приведены в порядок: убраны мёртвые тесты и обвязка, исправлены
проверки, которые ничего не проверяли, добавлены недостающие `testTag` в
production-код для планшетной/складываемой вёрстки, тесты стали устойчивы к
системным диалогам и нестабильной сети.

**Результат прогонов (API 35, UI_Test phone + SV_Fold):**

| Модуль | Тестов | Падений |
|---|---|---|
| app | 107 × 2 устройства | 0 |
| bookreader | 26 × 2 | 0 |
| quiz | 4 × 2 | 0 |
| shpargalki | 5 × 2 | 0 |

Часть тестов пропускается через `assumeTrue` (нет сети / нет данных VK / нет
скачанной книги) — пропуск виден в отчёте и не маскируется под успех.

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

### Сеть и внешние данные

- Wiki/Books/News зависят от внешних API. Таймауты увеличены до 15 с, а
  недоступность сети приводит к `assumeTrue`-пропуску, а не к красному тесту
  (эмуляторы периодически теряют DNS).
- `wikiFavorites_listIsDisplayed` больше не кликает кнопку-переключатель вслепую:
  избранное сохраняется между тестами, поэтому статья добавляется только если
  она ещё не в избранном.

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

- Мок API для News/Books/Wiki, чтобы проверять состояния ошибки/загрузки
  детерминированно (сейчас такие тесты помечены `@Ignore`).
- Robolectric для тестов утечек памяти (см. `docs/memory-leak-detection.md`).
