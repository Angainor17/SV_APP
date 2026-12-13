# Технический долг SV APP

**Дата создания:** 2026-07-27
**Последнее обновление:** 2026-12-13

---

## Приоритеты

- 🔴 **P0** — Критично, блокирует релиз или вызывает краши
- 🟠 **P1** — Важно, влияет на производительность или UX
- 🟡 **P2** — Средне, улучшает код и поддерживаемость
- 🟢 **P3** — Низко, косметические улучшения

---

## Миграция на Kotlin

### ✅ Завершить миграцию Java → Kotlin (выполнено 2026-08-29)

**Модуль:** bookreader
**Исходные оставшиеся файлы** (все мигрированы в Kotlin):

- ~~`app/Storage.java`~~ → `app/Storage.kt`
- ~~`widgets/ScrollWidget.java`~~ → `widgets/ScrollWidget.kt`
- ~~`widgets/FBReaderView.java`~~ → `widgets/FBReaderView.kt`

Дополнительно мигрированы ~100 файлов модуля `fbreader` (пакеты `zip`, `dict`, `book`,
`filetypes`, `fonts`, `language`, `util`, `view`, `xml`, `text`, `drm`, `encodings`).
Подробности миграции и возникшие сложности — в `bookreader/CLAUDE.md` (раздел «Миграция на Kotlin»).

> **Примечание:** в `fbreader` остаётся ~160 Java-файлов — это ядро движка FBReader
> (`ZLTextView`, `ZLTextParagraph` и др.), которое не входило в скоуп данной миграции.

---

## Gradle и сборка

### 🟠 P1: Оптимизация транзитивных зависимостей

**Проблема:** Модули объявляют зависимости, которые приходят транзитивно.

**Действия:**

- [ ] Вынести общие зависимости в `api` блоки базовых модулей
- [ ] Удалить дублирующиеся объявления из feature-модулей
- [ ] Протестировать сборку после каждого изменения

**Риски:** KSP ошибки, missing classes

**Документация:** `docs/transitive-dependencies-guide.md`

---

### 🟠 P1: Deprecated настройки AGP (блокер AGP 10)

**Проблема:** в `gradle.properties` остаются флаги, которые AGP 10 удалит. На AGP 9.5.3 сборка
предупреждает, что внешний `org.jetbrains.kotlin.android` больше не нужен.

**Остаётся осознанно (заблокировано внешними зависимостями):**

- `android.builtInKotlin=false`, `android.newDsl=false` — built-in Kotlin не включаем:
  `kotlin-parcelize` с ним несовместим (issuetracker.google.com/issues/478401081). Снять оба
  флага, когда parcelize поддержит built-in Kotlin (или отказаться от parcelize).
- `android.enableJetifier=true` — нужен из-за `com.github.axet:android-library` (тянет
  `com.android.support:25.3.1`). Убирать только после перехода библиотеки на AndroidX/замены.

**Уже удалены:** `android.defaults.buildfeatures.resvalues`,
`android.sdk.defaultTargetSdkToCompileSdkIfUnset`, `android.enableAppCompileTimeRClass`,
`android.usesSdkInManifest.disallowed`, `android.r8.optimizedResourceShrinking`.

**Блокирует:** Миграция на AGP 10.0

---

### ✅ P2 (решено): Зависимости обновлены

Запись от 2026-08-13 устарела: всё из таблицы обновлено. Актуально (2026-12-04):

| Зависимость | Стало |
|-------------|-------|
| Kotlin | 2.4.21 |
| Core KTX | 1.19.1 |
| Lifecycle | 2.11.0 |
| Compose BOM | 2026.09.00 |
| Navigation | 2.10.2 |
| ktlint | 14.2.0 |
| Activity Compose | 1.13.0 |
| Material | 1.14.0 |
| Room | 2.8.5 |
| Hilt | 2.60.1 |
| WorkManager | 2.12.0 |
| Coil | 3.6.3 |
| MockK | 1.14.11 |
| Gradle | 9.9.3 |
| AGP | 9.5.3 |

**Осознанный пин:** OkHttp 4.12.0 — Retrofit 3.0.0 собран против OkHttp 4.12, OkHttp 5.x рядом
даёт `NoSuchMethodError` в рантайме (причина зафиксирована в `libs.versions.toml`).

---

### ✅ P1 (решено 2026-12-04): R8 + shrinkResources в release

**Было:** `isMinifyEnabled = false`, неиспользуемый код и ресурсы попадали в APK.

**Сделано:**
- `app/build.gradle.kts` — `isMinifyEnabled = true`, `isShrinkResources = true`.
- `app/proguard-rules.pro` — keep-правила для Gson (`TypeToken`, поля с `@SerializedName`),
  Retrofit/корутин (`Call`, `Response`, `Continuation`, `Signature`, аннотации).
- `fbreader/consumer-rules.pro` — `-keep class org.geometerplus.**` и сохранение native-методов:
  JNI-код (`libNativeFormats`) ищет классы/методы по именам через `FindClass`/`GetMethodID`.
- `wiki`, `commonui`, `shpargalki` consumer-rules — keep для Gson-моделей без `@SerializedName`,
  которые сериализуются в Room/assets (`WikiLink`, `WikiExternalLink`, `CustomThemeColors`,
  `DialecticsDocument`, `DialecticsNode`).

**Результат:** release APK **52.2 МБ → 33.4 МБ** (−36%, −18.8 МБ) на той же сборке.
`mapping.txt` — в `app/build/outputs/mapping/release/`; Tracer загружает его автоматически
(`uploadMapping = true`).

**Проверено:** подписанный release на эмуляторе API 35 — холодный старт, новости (реальный API),
Wiki, каталог книг и карточка книги, «Наши проекты», переключение темы; в logcat нет
`FATAL`/`ClassNotFound`/`NoSuchMethod`.

---

### 🟡 P2: Gradle 10 — deprecated API и configuration cache проблемы Tracer

**Проблема:** после обновления до Gradle 9.9.3 / AGP 9.5.3 сборка предупреждает
«Deprecated Gradle features were used in this build, making it incompatible with Gradle 10»,
а configuration cache отбрасывается с 18 проблемами. Основной источник — плагин `ru.ok.tracer`:
задача `:app:generateTracerNativeSymbolsForDebug` (`ru.ok.tracer.nativesym.CollectSymbolsTask`)
обращается к `Task.project` во время выполнения, что несовместимо с configuration cache.

**Решение:** дождаться версии Tracer с поддержкой configuration cache (или отключить
`generateTracerNativeSymbols*` для локальных debug-сборок, если native-символы нужны только в
CI/стендах); перед переходом на Gradle 10 прогнать `--warning-mode all` и устранить остальные
источники deprecations.

**Риски:** пока configuration cache переиспользуется лишь частично — сборки медленнее.
На текущие сборку, тесты и lint не влияет.

---

### ✅ Лишние ABI в APK (исправлено 2026-10-11)

**Было:** В APK попадали мёртвые ABI `armeabi` (нет устройств) и `x86` (нет устройств), а также
`x86_64` (нужен только эмулятору).

**Сделано:**
- `app/build.gradle.kts` — `ndk { abiFilters += listOf("arm64-v8a", "armeabi-v7a", "x86_64") }`;
- `fbreader/src/main/jni/Application.mk` — `APP_ABI := armeabi-v7a arm64-v8a x86_64` (убран `x86`).

**Проверено на `:app:assembleRelease`:** в APK осталось 3 ABI (по 13 `.so`), `zipalign -c -P 16` → OK.
`x86_64` оставлен намеренно — для эмулятора на Intel Mac.

---

### ✅ Устаревшие флаги в gradle.properties (частично исправлено 2026-10-11)

**Сделано:** удалён `android.uniquePackageNames=false` (свойство удалено ещё в AGP 8.0, эффекта не
имело).

**Оставлен намеренно:** `android.experimental.enableNative16KbAlignment=true` — в AGP 9.x это уже
дефолт (флаг фактически no-op), но оставлен как страховка от случайного регресса выравнивания
нативных библиотек. Безвреден.

---

### 🟢 P3: x86_64 внешние библиотеки с выравниванием 4 KB

**Проблема:** `libdjvu.so`, `libk2pdfopt.so`, `libwillus.so` из AAR (`com.github.axet`) на `x86_64`
выровнены на 4 KB (0x1000), а не 16 KB. Теоретический риск краша на x86_64-эмуляторе с 16 KB
page size; на реальных arm64-устройствах не встречается.

**Решение:** Не критично (x86_64 — только эмулятор). При необходимости — пересобрать AAR.

---

### 🟢 P3: TODO `// TODO check voronin` в fbreader

**Файл:** `fbreader/build.gradle.kts` (блок `externalNativeBuild → ndkBuild → path`)

**Проблема:** Незакрытый TODO-маркер без описания задачи.

**Решение:** Проверить, что путь `src/main/jni/Android.mk` корректен и сборка нативных библиотек
работает, после чего убрать комментарий.

---

## Безопасность и подпись релиза

### ✅ P1 (решено 2026-12-03): keystore, tracer-токены и подпись release

**Сделано:**
- `SV.jks` удалён из рабочего дерева git (история репозитория переписана ранее), в `.gitignore`
  добавлены `*.jks` / `*.keystore`. `git ls-files` ключей не содержит.
- Keystore и пароли читаются через `secret()` в `app/build.gradle.kts`: Gradle-свойство → env →
  `local.properties` (все источники вне VCS). Настроен `signingConfigs.release`, и `release`
  подписывается только когда keystore реально задан; иначе остаётся unsigned, но не падает.
- Tracer-токены приходят из тех же секретов в закодированном виде (XOR + Base64) и
  декодируются в `tracerToken()`; при отсутствии секретов отчёты просто не отправляются.

**Примечание:** ключ, который когда-то попадал в git, следует считать потенциально
скомпрометированным — текущая копия хранится только локально.

---

## Архитектура

### 🟡 P2: Объединить модуль models с books

**Проблема:** Модуль `models` содержит только 2 файла и используется только в `books`.

**Файлы:**

- `UiBook.kt`
- `UIBookState.kt`

**Решение:** Переместить файлы в модуль `books/catalog/domain/model/`

**Риски:** Минимальные

---

### 🟢 P3: Разделить модуль managers

**Проблема:** Модуль содержит разные типы менеджеров.

**Предложение:**

```
managers/
├── theme/          → theme-manager модуль
│   ├── ThemeViewModel
│   ├── ThemeRepository
│   └── CustomColorsRepository
└── books/          → data-managers модуль
    └── OnBookPagerManager
```

**Риски:** Циклические зависимости

---

## Производительность

### ✅ P1 (снято 2026-12-04): Build Features — включено только нужное

**Фактически:** все feature-модули включают только `compose = true` (`fbreader` — `aidl = true`).
`buildConfig` и `resValues` по умолчанию выключены; в `app` они включены осознанно —
`BuildConfig.RUSTORE_*`/`VERSION_NAME` используются в `SvApp`, а `resValues` нужен для dev-строки
`app_name`. Дополнительно отключать нечего — долг закрыт.

---

### ✅ P2 (снято): Gradle оптимизации — оставшиеся

`kotlin.incremental` включён по умолчанию с Kotlin 1.3.20, file-system watching
(`org.gradle.vfs.watch`) — по умолчанию на macOS/Linux. `org.gradle.parallel`,
`org.gradle.caching` и `org.gradle.configuration-cache` уже включены в `gradle.properties`.

Единственный реальный минус — configuration cache отбрасывается плагином Tracer; см. запись
«Gradle 10 — deprecated API и configuration cache проблемы Tracer».

---

## Код и качество

### ✅ (решено 2026-12-05): Декомпозиция God-файлов bookreader

- `FBReaderView.kt` 2151 → ~1230 строк: вынесены `FBReaderViewActions.kt` (`registerActions`),
  `SentenceContextExtractor.kt`, `ConfigShadow/LinksView/BookmarksView/SearchView.kt`.
- `Storage.kt` 1700+ → ~1050 строк: `FBook/Book`, `RecentInfo`, `Bookmark/Bookmarks` стали
  top-level классами (`StorageBook.kt`, `RecentInfo.kt`, `Bookmark.kt`).
- `ScrollWidget.kt` → ~1470 строк: жесты вынесены в `ScrollGestures.kt`; `PageView`/`ScrollAdapter`
  сильно связаны с виджетом и пока остаются вложенными.
- `ScrollWidget`: `Handler()` без Looper → `Handler(Looper.getMainLooper())`.

### ✅ (частично, 2026-12-05): Unit-тесты

Добавлено ~100 JVM-тестов: `commonarchitecture`, `commonui`, `news`, `quiz`, `shpargalki`,
`bugreport` (+ существующие в `wiki`). Найден баг: `GetNewsListUseCase.toDomain` —
`prevId?.toString() + id?.toString()` даёт id вида `"null123"` для не-репоста.

> **2026-12-13:** квиз-тесты починены после смены конструкторов (`QuizStateStorage` вынесен в
> интерфейс + `QuizStateStorageImpl`, Hilt `@Binds`). Добавлены `books` (13 тестов: мапперы UI)
> и `bookreader` (5 тестов: выбор последней книги). Всего **143 JVM-теста в 9 модулях, 0 падений**.
> Не покрыты: `info`, `managers`, `api`, `main`, `qa` (в `bookreader` — только чистая логика,
> androidTest остаётся основным покрытием).

### 🟡 P2: `!!` в bookreader/fbreader (778 на 2026-12-13 → чистка идёт точечно)

Наследие Java-миграции; основной источник возможных NPE. В 2026-12-13 `ScrollWidget` (275 → 0)
и `PluginView` (138 → 0) очищены: безопасные cast/ранние возвраты на границах adapter-а,
`current` стал `lateinit`, `pluginView`/`pluginReflower` — `checkNotNull` с сообщением.
В bookreader осталось 347 `!!` (было 779), всего с fbreader — 778 (было 1210).
Горячие файлы: `ZLTextView` (114), `PagerWidget` (110), `FBReaderApp` (57), `SelectionView` (46),
`FBView` (38), `ZLAndroidWidget` (33).

### ✅ Удалить hardcoded строки в domain слое (исправлено 2026-08-12)

- `GetLastReadBookUseCase` — `"Книга"` → параметр `defaultTitle`, передаётся из `R.string.default_book_title` (main)
- `BookmarksRepository` — `"Неизвестная книга"` → `context.getString(R.string.sv_unknown_book)` (bookreader)

Обе строки вынесены в Android string resources, в domain-слое не осталось хардкод-строк.

---

### 🟢 P3: Добавить проверку зависимостей в CI

**Задача:** Автоматически проверять устаревшие зависимости.

```kotlin
// build.gradle.kts
tasks.register("checkDependencies") {
    dependsOn("dependencyUpdates")
}
```

---

## Адаптивный UI для планшетов

### ✅ Краш PDF на планшете (решено 2026-08-01)

**Была проблема:** При открытии PDF книги на планшете происходил краш в нативной библиотеке.

**Модуль:** bookreader / fbreader
**Ошибка:** `Fatal signal 5 (SIGTRAP)` в `libmodpdfium.so`

**Стек:**

```
#00 pc 0000000000333e2c  libmodpdfium.so
#01 pc 0000000000335f94  libmodpdfium.so
...
```

**Найденная причина:** `com.github.axet:pdfium:2.0.16` (последняя существующая версия) тянет
`libmodpdfium.so`, собранную с ELF page-alignment **4 KB** (`objdump -p` → `align 2**12`).
Планшеты всё чаще работают с **16 KB page size** (обязательное требование Android 15+ для
Google Play с ноября 2025) — при несовпадении page size нативный аллокатор pdfium падает по
CHECK-assert → `SIGTRAP`. У мейнтейнера библиотеки на GitLab с июля 2024 висит открытый,
не исправленный issue "Requesting for 16kb alignment". Более новой версии `axet/pdfium` не
существует, апгрейд был невозможен.

Более ранние попытки чинили это эвристикой "экран ≥7 дюймов → Android PdfRenderer вместо
pdfium" — эвристика лечила симптом не для той причины (реальный триггер — page size
устройства, а не диагональ экрана) и попутно ломала выделение текста, поиск, TOC и
scroll/two-column режим на затронутых устройствах.

**Решение:** Заменили `com.github.axet:pdfium` на `io.legere:pdfiumandroid:2.0.0` (обёртка над
современной сборкой Google PDFium). Проверено напрямую через `objdump -p` на `.so` из `.aar`:
`libpdfium.so`/`libpdfiumandroid.so` собраны с `align 2**14` (16 KB) на всех ABI. Дополнительно
включили `android.experimental.enableNative16KbAlignment=true` в `gradle.properties`, чтобы
сама упаковка APK тоже выравнивала нативные библиотеки на 16 KB (проверено на собранном
`app-release-unsigned.apk`: смещение данных `.so` внутри zip кратно 16384 для каждого ABI).

Весь PDF-код на pdfium теперь снова единый путь (без tablet/PdfRenderer-развилки) —
`bookreader/src/main/kotlin/com/github/axet/bookreader/app/PDFPlugin.kt`. Полный функционал
(выделение, поиск, TOC) сохранён на всех устройствах.

**Дополнительный фикс:** после замены библиотеки открытие PDF перестало падать, но всплыл второй
краш при создании закладки — сначала `IllegalStateException: Already closed` (поймали конфигом
`AlreadyClosedBehavior.IGNORE`), затем `SIGBUS` прямо в `FPDF_ClosePage` (реальный double-free:
`Selection`/`SelectionPage` намеренно шарит один и тот же `PdfPage`/`PdfTextPage` между
`startPage`/`endPage`/кэшем `map`, и закрывал его больше одного раза — старый pdfium это терпел
молча, новый — нет). Исправлено в `Selection.close()`: закрывать native-ресурсы ровно один раз,
только через `map`.

**Подтверждено на реальном 16KB-устройстве** (эмулятор `sdk_gphone16k_arm64`, тот самый, где
воспроизводился баг): открытие PDF, выделение текста и создание нескольких закладок подряд —
без крашей.

---

### 🟡 P2: Двухстраничный режим читалки

**Проблема:** Читалка книг не поддерживает режим "книжного разворота" для планшетов.

**Модуль:** bookreader
**Файлы:**

- `widgets/ScrollWidget.kt` — крупный виджет (наследие FBReader, ~1470 строк)
- `widgets/FBReaderView.kt` — крупный виджет (наследие FBReader, ~1230 строк)
- `screens/ReaderScreen.kt` — интеграция

**Решение:**

1. Создать `TwoPageLayout.kt` компонент
2. Модифицировать ScrollWidget для отображения двух страниц
3. Добавить настройку в ReaderSettings для включения/выключения
4. Активировать только для Expanded + landscape

**Сложности:**

- Требует изменений в крупных Kotlin-виджетах (ScrollWidget, FBReaderView — наследие FBReader)
- Нужно синхронизировать скролл между двумя страницами
- Управление состоянием (текущая страница, режим)

**Риски:** Может сломать существующий функционал чтения

---

### ✅ P2: Wiki Master-detail layout (реализовано)

`WikiMasterDetailScreen` (подключён в `RootWiki.kt`) и `FavoritesMasterDetailScreen` (подключён в
`FavoritesScreenContent.kt`) на базе `MasterDetailLayout` из commonui — для Expanded список слева,
статья справа. Запись ранее числилась «Отложено» — устарела.

---

### ✅ P2: Bookmarks Master-detail layout (реализовано)

`BookmarksMasterDetailScreen` (подключён в `BookmarksScreen.kt`) — для Expanded список заметок
слева, детали справа. Запись ранее числилась «Отложено» — устарела.

---

### ✅ P2 (снято 2026-12-04): DownloadedBooks адаптивный layout

**Реализовано:** для Medium/Expanded — `LazyVerticalStaggeredGrid` с колонками
`StaggeredGridCells.Adaptive(minSize = 280.dp)` и кнопкой удаления в карточке; на Compact
сохранён список со swipe-to-delete. Файл:
`books/catalog/presentation/downloaded/ui/DownloadedBooksList.kt`. Запись устарела.

---

### ✅ P2 (снято 2026-12-04): BugReport адаптивный layout

**Реализовано:** форма ограничена по ширине и центрирована —
`BugReportForm.kt`: `FORM_MAX_WIDTH = 600.dp`, `Modifier.widthIn(max = adaptiveDims.contentMaxWidth ?: FORM_MAX_WIDTH)`,
`Box(contentAlignment = Alignment.TopCenter)`. Запись устарела.

---

## Foldables и новые версии Android

**Контекст (актуально на 2026-10):** compileSdk/targetSdk = 37 (Android 17). Адаптивный UI уже есть
(`DeviceFormFactor`, `NavigationRail`, `MasterDetailLayout`), форм-фактор определяется через Jetpack
`WindowSizeClass` по размеру **окна** (не экрана). Не покрыт только hinge (`WindowLayoutInfo`/`FoldingFeature`).

### ✅ P2 (решено): `androidx.window:window-core` — WindowSizeClass внедрён

**Сделано (2026-10-11):** Форм-фактор теперь определяется через `WindowSizeClass.compute(...)` по
фактическому размеру окна (`LocalWindowInfo.current.containerSize`), а не по
`LocalConfiguration.current.screenWidthDp`. Добавлен `rememberWindowSizeClass()` в
`commonui/util/WindowSizeClassProvider.kt`; `rememberDeviceFormFactor()` маппит
`WindowWidthSizeClass` (COMPACT/MEDIUM/EXPANDED) → существующий `DeviceFormFactor`, поэтому все
существующие точки вызова (`ProvideAdaptiveDimensions` / `LocalDeviceFormFactor`) не изменились.
В split-screen/multi-window и на foldable в позе «book» форм-фактор теперь определяется по окну.

**Осталось (hinge, отложено):** `WindowLayoutInfo`/`FoldingFeature` (позиция сгиба) не используются.
Это нужно только для будущего двухстраничного режима, чтобы не размещать контент поперёк сгиба.
Подписка на `WindowInfoTracker` сейчас не заводится — нет экрана, который её использовал бы.

### ✅ P2 (решено 2026-12-03): Потеря позиции чтения при fold/unfold (recreate Activity)

**Было:** в манифестах нет `android:configChanges`/`screenOrientation` — приложение resizeable
(это хорошо для foldable/multi-window), но при складывании/раскладывании Activity пересоздаётся,
а позиция чтения не восстанавливалась — после fold читалка открывалась не на той странице.

**Корневая причина:** `ReaderViewModel` сохранял `fb.position` через
`as? FBReaderView.ZLTextIndexPosition`, но `FBReaderView.position` всегда возвращает
`ZLTextFixedPosition` (для плагинов — страницу). Каст к подклассу всегда давал `null`, поэтому
восстановление не срабатывало ни для текста, ни для PDF.

**Сделано:**
- `savedPosition` в `ReaderViewModel` имеет тип `ZLTextPosition` (базовый) и сохраняется без каста.
- Снимок позиции обновляется на каждом перелистывании (`snapshotPosition()` внутри
  `savePositionAsync()`), поэтому позиция не теряется, даже если dispose не успевает выполниться
  при config change.
- При пересоздании `FBReaderView` фабрика берёт `getSavedPosition()` и инжектирует её в
  `fbook.info.position` до `loadBook()` — тот же путь, что и «продолжить чтение», поэтому он
  работает и для плагинов (PDF/DJVU/CBZ), где позиция — номер страницы.

**Проверено 2026-12-04** на Pixel Fold AVD (API 35, `SV_Fold`): PDF открыт на 4/137 → fold →
4/137 → unfold → 4/137; в logcat есть `WindowManager: finishDrawing of relaunch: ...
MainActivity`. Modo-стек (карточка книги) переживает fold/unfold, повторное открытие книги из
«Ваших книг» восстанавливает ту же страницу (4/137). Текстовая книга (EPUB/FB2) идёт тем же
кодом, но отдельно на устройстве не проверялась.

### 🟢 P3: Predictive back (Android 16+) — жесты читалки у краёв экрана

**Проблема:** targetSdk 37 → predictive back включён принудительно. Навигация назад корректна
(`BackHandler` в `ReaderContent.kt:418-432`), но читалка обрабатывает собственные touch-жесты
(зум/пан/выделение) у краёв экрана — потенциальный конфликт с системной зоной back-жеста.

**Решение:** Ручная проверка на устройстве Android 16+ (fullscreen/zoom/search + back-жест);
убедиться, что `FBReaderView` не перехватывает системный back-жест.

### ℹ️ P3 (разобрано, не баг): `WindowInsets(0.dp)` в root-экранах — осознанный паттерн

**Вывод (2026-10-11):** `contentWindowInsets = WindowInsets(0.dp)` / `windowInsets = WindowInsets(0.dp)`
в `RootWiki`/`RootBooksCatalog`/`RootInfo`/`RootNews` — не баг, а защита от двойных отступов. Эти
четыре экрана вложены во внешний `Scaffold` в `main/.../BottomNavigationUi.kt` (`CompactNavLayout` /
`RailNavLayout`), который уже применяет системные инсеты: дефолтный `contentWindowInsets` →
`paddingValues` → `Modifier.padding(paddingValues)` на `NavHost`. Поэтому вложенные
`Scaffold`/`TopAppBar` зануляют инсеты, чтобы статус-бар не отступал дважды.

Полноэкранные экраны, открываемые поверх bottom-nav через Modo-стек (`ArticleScreen`,
`FavoritesScreen`, `BookmarksScreen`, `DownloadedBooksScreen`, `BookDetail`), корректно используют
`contentWindowInsets = WindowInsets.statusBars` — они не под внешним `Scaffold` и сами отвечают за
инсет. Разница в паттернах осознанная.

**Удалять `WindowInsets(0.dp)` из root-экранов нельзя** — это даст двойной отступ сверху (пустая
статус-барная зона над тулбаром).

---

## Документация

### 🟢 P3: Обновить ARCHITECTURE.md

**Проблема:** Файл не обновлялся с момента создания.

**Действия:**

- [ ] Проверить актуальность схемы
- [ ] Добавить новые модули
- [ ] Обновить диаграммы

---

## Выполненные задачи

### ✅ CI + точечный рефакторинг (2026-12-13)

- **CI green:** удалена пустая строка в `QuizScreenTest` (ktlint); quiz unit-тесты обновлены
  под новые конструкторы. `ktlintCheck`, `detekt` (0 findings) и `testDebugUnitTest` проходят.
- **`!!`:** `ScrollWidget` 275 → 0, `PluginView` 138 → 0; в bookreader 779 → 347, суммарно с
  fbreader 1210 → 778. Опасные `!!` заменены на safe-call/ранние возвраты; инвариантные — на
  `checkNotNull` с понятным сообщением.
- **Timber:** 111 вхождений `Timber.tag("voronin")` заменены на стандартные `Timber.d/e/w`.
- **Тесты:** `QuizStateStorage` вынесен в интерфейс (`QuizStateStorageImpl` + Hilt `@Binds`);
  добавлены `books` (13) и `bookreader` (5) JVM-тестов — всего 143, 0 падений.
- **QuizHistoryScreen** подключён в тулбар `QuizRootScreen` (ранее был недостижим).
- Удалён дубль `cleanBookmarkText` из bookreader — используется версия из commonarchitecture.
- Удалён stale worktree `.claude/worktrees/*` (~109 МБ); каталог добавлен в `.gitignore`.

### ✅ Non-suspend Use Cases + Hardcoded строки + Timber (2026-08-12)

- **GetLastReadBookUseCase**: добавлен `suspend`, I/O через `withContext(dispatcherProvider.io)`, `"Книга"` → `R.string.default_book_title`
- **BookmarksRepository**: `"Неизвестная книга"` → `R.string.sv_unknown_book`
- **Timber**: подтверждено, что `CustomColorsRepositoryImpl`, `ContinueReadingViewModel`, `PDFPlugin` уже используют Timber
- **Ложные срабатывания**: QA/Wiki use cases возвращают `Flow` — не требуют `suspend`

### ✅ Вынос хардкод-строк в ресурсы (2026-08-12)

- **GetInfoLinksUseCase** (`info`): 9 текстов ссылок + 9 URL → `info/strings.xml`
- **WikiRepositoryImpl** (`wiki`): `"Ошибка сети"`, `"Неизвестная ошибка"`, `"Пустой ответ от сервера"` → `wiki/strings.xml`
- **GetBookFiltersUseCase** (`books`): `"Все"` → `R.string.books_filter_all`
- **MasterDetailLayout** (`commonui`): `"Выберите элемент для просмотра"` → `R.string.master_detail_select_hint`
- **DownloadedBooksList** (`books`): `"Удалить книгу"` → `R.string.books_downloaded_delete_content_description`

Строки читаются через `ResourcesRepository` (commonarchitecture), а не напрямую через `context.getString`.

### ✅ Lint исправления (2026-07-26)

- Исправлено 16 критических ошибок Range
- Исправлено 91 предупреждение DefaultLocale
- Исправлено NewApi для Splash Screen
- Добавлено POST_NOTIFICATIONS permission

### ✅ Безопасный рефакторинг (2026-07-26)

- Expression body для простых функций
- Упрощение redundant let/when
- Удалено 18 строк кода

### ✅ Строковые ресурсы (2026-07-26)

- Вынесены все user-visible строки
- Добавлены строковые ресурсы в bugreport, bookreader

### ✅ Документация модулей (2026-07-26)

- Актуализированы все 15 CLAUDE.md файлов
- Удалены устаревшие ссылки
- Добавлены новые компоненты

### ✅ AGP 9.0 built-in Kotlin + общий конфиг + тесты (2026-08-11)

- **AGP 9.0 built-in Kotlin миграция:**
    - Убран `kotlin-android` плагин из всех 16 модулей
    - Убраны `android.builtInKotlin=false` и `android.newDsl=false` из `gradle.properties`
    - JVM target задаётся верхнеуровневым блоком `kotlin { compilerOptions { jvmTarget } }` (
      предоставляется AGP)
    - Исправлен `Plugin.Page` → `PluginPage` (2 Java файла)
    - Исправлен `manualResumePause` → убран (modo 0.12.0)
- **Единые SDK-версии:** `buildSrc/ProjectConfig.kt` (compileSdk=37, minSdk=24, targetSdk=37)
- **Общий Android-конфиг:** вынесен в `subprojects` корневого `build.gradle.kts` — убрано 11
  `apply(from = ...)` и удалён `android_feature_commons.kts`
- **Стабильный API:** `androidResources.localeFilters.add()` (@Incubating) →
  `resourceConfigurations += "ru"`
- **Тесты:**
    - `WikiRepositoryImplTest` — исправлены именованные параметры `getPage(title=)` и
      `search(query=, what=)`
    - `commonui` — добавлен `testImplementation(libs.bundles.test)`
- **Версии:** ktlint 14.2.0, OkHttp 5.4.0, material-icons-extended добавлен в 3 модуля, timber в 1
  модуль

### ✅ Настройки Gradle (2026-08-11)

- `resConfigs("ru")` — только русская локализация

### ✅ Адаптивный UI для планшетов (2026-07-27)

- Добавлена зависимость `androidx.window:window-core:1.3.0`
- Создан `DeviceFormFactor` sealed class (Compact/Medium/Expanded)
- Создан `AdaptiveDimensions` для размеров по форм-фактору
- Реализована адаптивная навигация:
    - Compact: BottomNavigation (без изменений)
    - Medium/Expanded: NavigationRail
- Адаптивные колонки в каталоге книг (2/3/4)
- Master-detail компонент для планшетов
- Ограничение ширины контента (Wiki, News, Info)
- Документация: `docs/ADAPTIVE_UI_ARCHITECTURE.md`

### ✅ FullScreenImageViewer (2026-07-28)

- Компонент для полноэкранного просмотра изображений
- HorizontalPager для свайпа между изображениями
- Pinch-to-zoom и pan для масштабирования
- Двойной тап для быстрого зума
- Индикатор страниц и счётчик
- Интеграция в модуль News

### ✅ BugReport адаптивный layout (2026-07-28)

- Ограничение ширины формы (max 600dp)
- Центрирование на планшетах
- Использование LocalAdaptiveDimensions

### ✅ DownloadedBooks адаптивный layout (2026-07-28)

- Grid layout для планшетов (LazyVerticalStaggeredGrid)
- Кнопка удаления в карточке для планшетов
- Долгое нажатие для удаления на планшетах
- Сохранён swipe-to-delete для телефонов

---

## SharedPreferences → DataStore (двойная персистентность)

### ✅ P1 (решено 2026-10-12): ThemeRepositoryImpl — dual persistence → один DataStore

**Было:** Класс хранил `SharedPreferences` (синхронное чтение темы при старте) параллельно с
DataStore (асинхронные Flow-читалки) — двойная запись в `setThemeMode`, две пары ключей
(`theme_mode_sync` в SP и `theme_mode` в DataStore), риск рассинхронизации.

**Сделано:** Оставлен один DataStore. Начальное значение темы читается синхронно один раз в `init`
через `runBlocking { dataStore.data.first() }` и кэшируется в `@Volatile`-поле; `ThemeViewModel`
берёт стартовое значение из кэша. `SharedPreferences` полностью убран.

**Примечание:** прежнее «решение» здесь предлагало `AppCompatDelegate.setDefaultNightMode()`, но тема
в проекте применяется через Compose `SVAPPTheme`, а не AppCompatDelegate — оно нерелевантно.
`runBlocking` — осознанное исключение (однократное чтение крошечного файла на старте, до первого
кадра), чтобы не мигать системной темой.

---

### ✅ P1 (решено 2026-10-12): bookreader — SharedPreferences в Compose → StateFlow

**Было:** `ReaderSettingsContent` (Composable) подписывался на
`SharedPreferences.OnSharedPreferenceChangeListener` через `DisposableEffect` — нарушение реактивного
паттерна.

**Сделано:** Создан `ReaderSettingsViewModel` (`@HiltViewModel`), который владеет SharedPreferences,
подписывается на изменения сам (в `init`/`onCleared`) и отдаёт `StateFlow` для `viewMode`,
`volumeKeys`, `twoColumnView`; методы `toggleViewMode()`/`setVolumeKeys()`/`cycleTwoColumnView()`.
Экран собирает их через `collectAsStateWithLifecycle()`.

**Примечание:** хранилище оставлено SharedPreferences (не DataStore, как предлагалось ранее) —
нативный код FBReader (`FBReaderView`, `Reflow`, `ConfigShadow` и др.) читает те же настройки
напрямую из `getDefaultSharedPreferences`, миграция на DataStore сломала бы этот слой.

---

### ✅ P2 (решено 2026-12-03): BadgeManager — SharedPreferences → DataStore

**Файл:** `main/src/main/kotlin/su/sv/main/badge/BadgeManager.kt`

**Сделано:** флаг переведён на DataStore Preferences (`navigation_badges`), наружу отдаётся
`Flow<Boolean>`; `BadgeViewModel` строит `StateFlow` через `stateIn` и отмечает визит в
`viewModelScope.launch`.

---

### ✅ P2 (решено 2026-12-03): BooksApiModule выдаёт SharedPreferences через Hilt

**Файл:** `books/src/main/kotlin/su/sv/books/catalog/di/BooksApiModule.kt`

**Сделано:** `provideSharedPreferences` удалён. Скачанные книги используют
`DownloadedBooksPreferences` (DataStore `downloaded_books_prefs`), который внедряется напрямую.

---

### ✅ P2 (решено 2026-12-04): BookmarksViewModePrefsRepository — SharedPreferences → DataStore

**Файл:** `books/.../presentation/bookmarks/data/BookmarksViewModePrefsRepository.kt`

**Сделано:** режим просмотра хранится в DataStore (`bookmarks_view_mode`) — чтение через
`Flow<String>`, запись через `suspend fun saveViewMode()`. Добавлен однократный перенос
значения из legacy SharedPreferences (старый файл очищается). В `BookmarksViewModel` первое
чтение асинхронное: `LoadData` ждёт его через `CompletableDeferred`, чтобы сразу загрузить
правильный список (заметки или книги).

Прямых использований `SharedPreferences` в `app`/`books`/`managers`/`commonarchitecture`/`main`
больше нет; в `bookreader` `PreferenceManager` остаётся намеренно — на него завязана
FBReader-библиотека.

---

## Handler/Runnable → Coroutines

### ✅ P1 (решено 2026-11-07): TTSPopup — удалён как мёртвый код

TTS (`TTSPopup`, `TTSView`, `ZLTTSMark`, `tts_popup.xml`) вырезан целиком — единственная точка
входа `ttsOpen()` имела 0 вызовов, UI-кнопки/жеста не было. Зависимость
`com.github.axet:android-library` оставлена (нужна для `ThemeUtils`/`Storage`/`CacheImagesAdapter`),
из неё ушёл только `sound.TTS`.

---

### ✅ P2 (решено 2026-11-07): TimeAnimatorCompat — удалён как мёртвая обёртка

Handler-based animation loop на 24 FPS заменён на `TimeAnimator` в `ScrollWidget.kt`; файл
`TimeAnimatorCompat.kt` удалён.

---

### ✅ (решено 2026-11-07): UIUtil.wait + FIND_PREVIOUS/FIND_NEXT — удалены

Обработчики `FIND_PREVIOUS`/`FIND_NEXT` в `FBReaderView.kt` (паттерн `UIUtil.wait` + Thread +
ProgressDialog + Runnable + `View.post`) были мёртвыми: ни одного `runAction` и ни одной привязки
в `keymap.xml`. Поиск идёт через `performSearchNext`/`performSearchPrevious`. После их удаления
мёртвым стал и `org.geometerplus.android.util.UIUtil` (0 вызовов) — файл удалён.

---

## android.util.Log → Timber

### ✅ Use android.util.Log вместо Timber (исправлено ранее)

**Файлы (все уже используют Timber):**

- `managers/src/main/kotlin/su/sv/managers/theme/CustomColorsRepositoryImpl.kt` — `Timber.e()`, `Timber.tag(TAG).w/d()`
- `main/src/main/kotlin/su/sv/main/continuereading/ContinueReadingViewModel.kt` — `Timber.tag(TAG).d()`
- `bookreader/app/PDFPlugin.kt` — `Timber.tag(TAG).e()`

Все три файла уже мигрированы на Timber.

---

## SparseArray → Kotlin Map

### ✅ P3 (решено 2026-12-04): SparseArray → Kotlin Map

**Файлы:** `bookreader/app/PDFPlugin.kt`, `bookreader/app/DjvuPlugin.kt`

**Сделано:** все `SparseArray<Int, T>` заменены на `HashMap<Int, T>`:
`DjvuLibre.cache`, `Selection.map`, `DjvuSearch.pages` (DjvuPlugin);
`Selection.map`, `PdfSearch.pages` (PDFPlugin). Закрытие нативных страниц переписано на
`map.values.forEach { it.close() }`. `SparseArray` в проекте больше не используется.

---

## TODO/Stubs в коде

### ✅ P1 (решено 2026-12-03): MockConfig — моки отключены для release

**Файл:** `commonarchitecture/src/main/kotlin/su/sv/commonarchitecture/mock/MockConfig.kt`

**Сделано:** `isMockAllowed()` возвращает `BuildConfig.DEBUG`, поэтому моки автоматически
отключены в release независимо от `IS_MOCK_ENABLED`. TODO-комментарий убран, поведение
задокументировано в KDoc.

---

### ✅ P1 (решено 2026-12-03): RootNews — open news (functional gap)

**Файл:** `news/src/main/kotlin/su/sv/news/presentation/root/ui/RootNews.kt`

**Сделано:** Effect `NewsListOneTimeEffect.OpenNewsItem` обрабатывается — нажатие на элемент
ленты открывает новость.

---

### 🟡 P2: GetInfoLinksUseCase — stub без бэкенда

**Файл:** `info/src/main/kotlin/su/sv/info/domain/GetInfoLinksUseCase.kt`

**Проблема:** Список ссылок захардкожен, репозитория нет. Искусственная
задержка `delay(500.milliseconds)` убрана (2026-12-03) — она задерживала открытие экрана
без пользы; `suspend` сохранён, чтобы позже добавить загрузку с API без смены сигнатуры.

**Решение:** Реализовать репозиторий, когда появится бэкенд.

---

### ✅ P2 (снято 2026-12-03): GetLastReadBookUseCase — non-suspend

**Было:** `operator fun invoke(): LastReadBookInfo?` без `suspend`.

**Фактически:** метод уже объявлен как `suspend operator fun invoke(defaultTitle: String)` и
выполняет работу в `withContext(dispatcherProvider.io)`. Запись устарела — долга нет.

---

### ✅ Deprecated API в UI-модулях (исправлено 2026-12-01)

- `WindowSizeClassProvider` (commonui): `WindowSizeClass.compute` / `WindowWidthSizeClass` →
  `BREAKPOINTS_V1.computeWindowSizeClass` + `isWidthAtLeastBreakpoint(WIDTH_DP_*_LOWER_BOUND)`
  (window-core 1.5).
- Linkify (commonui): `UrlAnnotation` / `ClickableText` → `LinkAnnotation.Url`; клик по ссылке
  уходит в `onUrlClicked` через подмену `LocalUriHandler`, без обработчика ссылки неактивны.
- `hiltViewModel`: импорт `androidx.hilt.navigation.compose` →
  `androidx.hilt.lifecycle.viewmodel.compose` во всех модулях, включая `ReaderContent.kt`.
- `MainActivity`: ручные `Modo.save(outState, rootScreen)` / `Modo.onRootScreenFinished` и поля
  `rootScreen`/`onSaveInstanceState`/`onDestroy` удалены — `rememberRootScreen` сам сохраняет и
  восстанавливает граф и чистит модели экранов при завершении Activity (Modo 0.12).
- `QaDatabaseModule`: `fallbackToDestructiveMigration()` → `(dropAllTables = true)`.
- `NoteItem` (books): пороги свайпа считались от `LocalConfiguration.screenWidthDp` (ширина
  экрана), теперь от фактической ширины элемента (`onSizeChanged`) — корректно на foldable,
  в split-screen и на планшетах.

**Остаётся deprecated:**

- `window.navigationBarColor` в `SVAPPTheme` (под `@Suppress`): при edge-to-edge на Android 15+
  игнорируется; убрать после проверки на устройстве.
- Плагин `org.jetbrains.kotlin.android` в модулях (предупреждение AGP) — **осознанно**, см. комментарий
  в `gradle.properties`: `kotlin-parcelize` несовместим со встроенным Kotlin до AGP 10. Запись в
  разделе «AGP 9.0 built-in Kotlin» про «убран из всех 16 модулей» неточна — откачена обратно.

---

### 🟢 P3: Badge support TODO в Navigation

**Файлы:**

- `commonui/src/main/kotlin/su/sv/commonui/ui/adaptive/navigation/RailNavigation.kt`
- `commonui/src/main/kotlin/su/sv/commonui/ui/adaptive/navigation/CompactNavigation.kt`

**Проблема:** `// TODO: Добавить поддержку badge` — `BadgeManager` не интегрирован в навигацию.

---

### ✅ P3 (снято 2026-12-03): ReaderSettingsContent — нереализованные настройки

**Фактически:** TODO-list (sync folder, TTS language, screen lock) из
`ReaderSettingsContent.kt` удалён — настроек с такими заглушками в файле больше нет, а TTS
вырезан из проекта целиком.

---

## findViewById (не ViewBinding и не Compose)

### ✅ P2 (снято 2026-12-03): TTSPopup — 4× findViewById

**Фактически:** `TTSPopup.kt` удалён вместе с остальным TTS-кодом (см. раздел
Handler/Runnable → Coroutines); findViewById в нём больше нет.

---

### ✅ P3 (снято): LoadableResultDialog — findViewById в AlertDialog

Файла `LoadableResultDialog.kt` в `commonui` больше нет — компонент удалён, долг неактуален.

---

## Архитектурные потенциальные проблемы

### ✅ Non-suspend Use Cases — GetLastReadBookUseCase (исправлено 2026-08-12)

**Файл:** `bookreader/domain/GetLastReadBookUseCase.kt`

**Что сделано:**
- `operator fun invoke()` теперь `suspend` — не блокирует корутину
- I/O операции (`Storage.list()`) выполняются через `withContext(dispatcherProvider.io)`
- Хардкод-строка `"Книга"` вынесена в константу `DEFAULT_BOOK_TITLE`

**Ложные срабатывания (не требуют исправления):**
- `ObserveAnsweredQuestionsUseCase` — возвращает `Flow`, не выполняет блокирующих операций
- `ObserveAnsweredQuestionsForBookUseCase` — возвращает `Flow`
- `GetFavoritesUseCase` — возвращает `Flow`
- `GetHistoryUseCase` — возвращает `Flow`

Возврат `Flow` сам по себе не блокирует корутину — Flow ленивый и исполняется только при сборе.

---

### ✅ P2 (снято): lateinit без safe-инициализации

`@Inject lateinit var` в `MainActivity` и `BookDownloadBroadcastReceiver` — стандартная
Hilt-инъекция: поля заполняются до `onCreate`/`onReceive`, NPE невозможен при корректной
настройке Hilt. Проблемы «риск NPE в тестах» нет: тесты с Hilt используют тот же граф, а без
Hilt компонент не запускается.

---

### ✅ P2 (снято 2026-12-03): Ссылка на View в ReaderViewModel

**Файл:** `bookreader/screens/viewmodel/ReaderViewModel.kt`

**Фактически:** View хранится через `WeakReference` (`fbReaderViewRef`), геттер/сеттер
`fbReaderView` оборачивают ссылку; `onCleared()` дополнительно закрывает книгу и снимает
listener настроек. Утечки при смене конфигурации нет — запись устарела.

---

### 🟡 P2: Storage.kt — MD5 как идентификатор книги

**Файл:** `bookreader/app/Storage.kt`

**Проблема:** Обновление файла = смена MD5 ID = потеря истории чтения. Также обложки ищутся по MD5 в
нескольких местах — fragile если логика кэширования изменится.

---

## Потенциальные баги (edge cases)

### ✅ P1 (решено, проверено 2026-12-04): PDF-страница не применяется при открытии заметки

**Файл:** `bookreader/screens/ReaderContent.kt` (~355-370)

**Корневая причина:** в старом коде позиция заметки передавалась в `FBReaderView` вызовом
`gotoPosition()` уже после инициализации View. В сценарии первого открытия (книга ещё не
загружена во View) вызвать его было некуда — позиция терялась.

**Решение:** позиция сохраняется в `ReaderViewModel.savedPosition` (`LoadBook.position` →
`savedPosition`) и в `factory` FBReaderView инжектируется в `fbook.info.position` **до**
`loadBook()` — тем же путём, что «продолжить чтение», поэтому работает и для PDF/DJVU/CBZ.
После применения вызывается `clearSavedPosition()`.

**Проверка (2026-12-04, Pixel Fold AVD API 35):** тестовая заметка на стр. 21 PDF
(start `[20,0,0]`), сохранённая позиция книги — стр. 4. Холодный старт (force-stop → запуск →
«Заметки» → заметка): открывается 21/137; logcat — `Opening reader at position: paragraph=20`,
`loadBook ... position=ZLTextIndexPosition [20,0,0]`, `Book loaded successfully`. При выходе
позиция сохраняется как `[20,0,0]` (не откатывается к стр. 4). Текстовая книга (EPUB/FB2)
отдельно не проверялась — в каталоге только PDF.

---

### ✅ P2 (решено 2026-12-04): Fullscreen flicker — race condition

**Файл:** `bookreader/screens/ReaderContent.kt`

**Причина:** при входе в fullscreen `Scaffold` скрывает TopBar, но `FBReaderView`/`ScrollWidget`
сохраняют `mainAreaHeight`, рассчитанный вместе с тулбаром. Пока layout не пересчитан, на месте
тулбара остаётся полоса фона.

**Решение:** `LaunchedEffect(currentState.isFullscreen)` ждёт завершения анимации TopBar (200 мс),
затем вызывает `requestLayout()` + `invalidate()` у `FBReaderView` (задержка 220 мс). Это
пересчитывает высоту основной области в обоих режимах — Paging и Continuous.

**Проверка:** сборка и smoke-тест на Pixel Fold AVD API 35 (открытие PDF, листание, выгрузка без
крашей). Сам fullscreen-переход на эмуляторе через `adb` не воспроизведён — эвристика требует
подтверждения на устройстве/стенде с полноценным вводом.

---

### ✅ P2 (решено 2026-12-04): SELECTION_DEBOUNCE — race condition панели выделения

**Файл:** `bookreader/screens/viewmodel/ReaderSelectionDelegate.kt`

**Причина:** `hide()` игнорировался, если с момента `show()` прошло < 500 мс, поэтому быстрое
явное скрытие панели не срабатывало.

**Решение:** debounce из `hide()` удалён — скрытие применяется сразу. От повторного показа после
явного закрытия защищает `lastExplicitHideTime`, который выставляется только в `hidePanel()` и
проверяется в `show()`; `show()` больше не обновляет это время.

---

### ✅ P2 (решено 2026-12-04): PdfRenderer.Page не закрывается после draw

**Файл:** `bookreader/app/PDFPlugin.kt`

**Уточнение:** исходное описание уже не соответствовало коду — страница закрывалась сразу после
`renderPageBitmap()` в `render()`/`draw()`, а `PagerWidget.getPageRect()` страницу не открывает.
Реальной утечки на момент проверки не было.

**Что сделано:** все пути работы с `PdfPage`/текстовой страницей обёрнуты в `try/finally`
(`load`, `render`, `draw`, `PdfSearch.search`/`getBounds`, `getLinks`, `getPageText`). При
исключении внутри рендера битмап теперь рециклируется, а страница закрывается в любом случае.

---

### 🟢 P3: Xiaomi/MIUI — не обновляются цвета при смене темы

**Файл:** `memory/xiaomi-miui-theme-fix.md`

**Проблема:** На некоторых Xiaomi активность перезапускается при смене темы, цвета не успевают
обновиться.

---

## UI-тесты (androidTest)

### ✅ Аудит и рефакторинг UI-тестов (выполнено 2026-12-04)

**Что сделано:**

- Убраны тесты-пустышки, дубли и мёртвая обвязка (`TestUtils`, большинство
  `ScreenActions`, неиспользуемые хелперы `BaseUiTest`, нерабочий тест `managers`).
- Исправлены проверки-ноопы (`assert(...)`, `assertIsNotDisplayed` для
  некомпозируемых узлов, многозначные `onNodeWithTag`).
- Добавлены `testTag` в production-код для планшетной/складываемой вёрстки
  (NavigationRail, Wiki master-detail, tablet book detail, grid удаления, меню читалки).
- `GrantPermissionRule` для `POST_NOTIFICATIONS` — системный диалог больше не блокирует тесты.
- API-моки (`MockApiRule`) для News/Wiki/Books: сетевые тесты детерминированы,
  проверяются состояния загрузки и ошибки (`NewsLoadingTest`, `NewsErrorTest`).
- `testOptions { animationsDisabled = true }`; удалены неработающие Gradle-задачи
  `runSmokeTests`/`runReleaseTests`/`runNavigationTests`.
- Итог: app 105×2 (11 пропусков), bookreader 26×2, quiz 4×2, shpargalki 5×2 — 0 падений.
- Подробности: `docs/ui-tests-audit-2026-12.md`.

---

## Утечки памяти (Memory Leaks)

### ✅ LeakCanary в debug-сборке

**Статус:** Добавлено 2026-08-08

**Что сделано:**

- Зависимость: `com.squareup.leakcanary:leakcanary-android:2.14` — только
  `debugImplementation` в `app/build.gradle.kts` (~строка 255); в release не попадает.
- LeakCanary 2.x инициализируется автоматически через свой ContentProvider
  (`leakcanary.AppWatcherInstaller`) — отдельный `DebugSvApp` и debug-манифест НЕ нужны
  (и их нет: `app/src/debug/` содержит только `res/values/ic_launcher_background.xml`).
  Ранее тут значилось несуществующее `DebugSvApp` — устаревшая/ошибочная запись.
- `app/build.gradle.kts` — `debug { applicationIdSuffix = ".dev" }`, поэтому debug-пакет
  `su.sv.app.dev` (не `.debug`) и ставится рядом с release.
- Документация: `docs/memory-leak-detection.md`

**Как использовать:**

1. Собрать debug APK (`./gradlew assembleDebug`)
2. Установить на устройство
3. Приложение запускается как `su.sv.app.dev` (рядом с release `su.sv.app`)
4. При утечке Activity — уведомление с heap dump и MAL/Studio Profiler

**Ограничения:**

- LeakCanary автоматически ловит только Activity leaks после destroy()
- Не интегрирован в.instrumentation-тесты (test runner держит референс на Activity)

---

### 🟡 P2 (отложено): UI-тесты на утечки памяти

**Файл:** `app/src/androidTest/kotlin/su/sv/app/memory/MemoryLeakTest.kt`

**Проблема:** UI-тесты `androidTest` не могут использовать LeakCanary напрямую — `Instrumentation`
держит ссылку на Activity, даже после `finish()`. Heap dump в андроид-тесте взять нельзя.

**Статус:** Заготовка создана и целиком помечена `@Ignore("LeakCanary не интегрирован с
instrumented-тестами")` — пустые тесты не выдаются за успешные. Требует Robolectric или manual
MAT-анализа. Приоритет понижен с P1 до P2: релиз не блокирует, это запланированная работа.

**План реализации:**

1. **Рекомендуемый путь — Robolectric** (JVM-тесты, без Instrumentation interference):
   ```kotlin
   @RunWith(RobolectricTestRunner::class)
   class ReaderScreenLeakTest {
       @Test
       fun `open and close reader should not leak`() {
           val activity = Robolectric.buildActivity(MainActivity::class.java)
               .create().resume().get()
           // открыть книгу → закрыть
           activity.finish()
           Robolectric.processSync()
           // проверить через LeakCanary или GC
       }
   }
   ```

2. **Альтернатива — ручная проверка** на эмуляторе:
    - Запустить debug APK
    - Открыть читалку → закрыть ← ждать 3 сек
    - Проверить уведомление LeakCanary на предмет утечек

**Что тестировать (очереди):**

- [ ] Открытие читалки → закрытие (bookreader; заодно проверяет ленивый `BookReaderInitializer.init`)
- [ ] Навигация по Modo stack (назад-вперёд → проверка stack clean)
- [ ] Bookmark creation/deletion
- [ ] Тест скачивания книги → отмена → повторное скачивание
- [ ] Тест переключения темы (recreate MainActivity)
- [ ] News infinite scroll (LazyColumn/Flow — no stale references)
- [ ] Selection panel open → close (регрессия: быстрый hide должен срабатывать)
- [ ] Fullscreen toggle (enter/exit → проверить отсутствие полосы фона после relayout)

**Зависимости:**

- Добавить `org.robolectric:robolectric` для JVM-тестов
- Настроить Robolectric config (`sdk = [34]`, `qualifiers = "w1080dp-h1920dp"` для coverage)

---

### 🟡 P2 (отложено): Фактические утечки в коде (ручная проверка)

**Статус на 2026-12-13:** п.1 проверен — утечки нет (WeakReference), п.3 неактуален (ручной
вызов удалён); открыт только п.2, который закрывается ручным прогоном LeakCanary.

**Места, где утечки вероятнее всего:**

1. **`ReaderViewModel.fbReaderView`** — ссылка на View в ViewModel хранится через
   `WeakReference` (`fbReaderViewRef`) и не удерживает Activity; при `recreate()` View
   пересоздаётся, ViewModel остаётся, утечки нет. Файл:
   `bookreader/screens/viewmodel/ReaderViewModel.kt`

2. **`OneTimeEffect` в MainActivity** — `recreate()` при смене темы. Если эффект срабатывает
   дважды — двойной recreate.

3. **`Modo.onRootScreenFinished`** — пункт неактуален: ручной вызов удалён, `rememberRootScreen`
   сам очищает модели экранов при завершении Activity (см. раздел deprecated).

---

## Неиспользуемые ресурсы

### ✅ P2 (решено 2026-12-03): Мёртвые ресурсы fbreader и app

**Сделано:**
- `fbreader`: удалены 68 неиспользуемых файлов (20 имён) — `background_kitkat_*.xml` (7),
  `ic_arrow_back/forward_*`, `ic_close_*`, `ic_content_copy_pressed`, `ic_bookmark_outline_pressed`,
  `ic_share_pressed`, `panel.xml`. Оставлены реально используемые иконки
  (`ic_bookmark_outline_white`, `ic_close_white`, `ic_content_copy_white`, `ic_share_white`,
  `ic_missplell`, `baseline_question_mark_24`).
- `fbreader/src/main/res/values/colors.xml`: удалены `light_gray` и `primary`; `white` оставлен —
  на него ссылается `styles.xml` (`DefaultText`).
- `app`: удалён пустой после чистки `colors.xml` (`white`) и неиспользуемый `splash_icon_tint`
  из `splash_colors.xml` в обеих темах.

**Как проверялось:** grep по `R.drawable.*` и `FbreaderR.drawable.*` плюс `@drawable/...`;
динамических имён (`getIdentifier`) для этих ресурсов нет. `:fbreader:lintDebug` и сборка
проходят.

---

## Что уже современное (хорошие новости)

- **Нет AsyncTask** нигде в основном коде
- **Нет Picasso/Glide** — используется Coil
- **Нет System.out.println**
- **viewModelScope** используется консистентно во всех ViewModels
- **Dispatchers.IO** — через `DispatcherProvider`/`withContext`, асинхронная работа с файлами
  вынесена с main (стандарт — `docs/ASYNC.md`)
- **Paging 3** используется (news module)
- **Hilt DI** настроен правильно (@AndroidEntryPoint, @HiltViewModel, @Inject)
- **@Parcelize** используется (UiBook.kt)
- **Sealed classes** — широко используются для state/actions/effects (MVI pattern)
- **Jetpack Compose** — основной UI-паттерн
- **runBlocking** — одно осознанное исключение: `ThemeRepositoryImpl.init` (чтение темы до первого
  кадра); остальной код на корутинах
- **synchronized** — только `ReaderViewModel.persistPosition` (`saveLock`) для сериализации записи
  позиции; `@Synchronized` нет
- **Нет магических чисел** — большинство значений вынесены в именованные константы
- **Нет manual Adapter/ViewHolder** — Paging 3 + Lazy lists

---

## Потенциальные идеи для разработки

> Это не техдолг, а бэклог идей. Каждая идея оформлена так же, как задача, но без приоритета
> P0–P3 — приоритет решается при планировании roadmap'а.

### 💡 Настройки приложения + выбор места сохранения скачанных книг

**Идея:** Добавить в приложение экран «Настройки», а в нём — выбор, куда сохранять скачанные
книги: в общее хранилище устройства (видно пользователю в файловом менеджере, доступно другим
приложениям) либо только во внутренние файлы приложения (изолированно, удаляется вместе с
приложением).

**Модуль:** books (скачивание) + новый экран настроек (main/commonui)
**Файлы:** `books/catalog/.../BookDownload*`, `Storage.kt`/`bookreader/app/Storage.kt`

**Ключевые технические моменты (Scoped Storage, Android 10+):**

- Общее хранилище: `MediaStore.Downloads` / `StorageManager` + `MANAGE_EXTERNAL_STORAGE` (или SAF
  `ACTION_OPEN_DOCUMENT_TREE` для выбора пользователем конкретной папки) — файлы переживают удаление
  приложения, но требуют разрешений и обработки прав.
- Только файлы приложения: `context.getExternalFilesDir(...)` / `context.filesDir` — без разрешений,
  но файлы пропадают при удалении и не видны пользователю.
- Текущее поведение: книги уже скачиваются в app-specific storage — идея лишь добавляет опцию выбора.

**Риски:** разрешения и SAF-флоу усложняют UX; миграция уже скачанных книг при смене настройки;
MD5-идентификация книг (см. `Storage.kt — MD5 как идентификатор`) может зависеть от пути.

### 💡 Push-уведомления через RuStore

Оповещение пользователей о новом контенте (статьи Wiki, новости VK, новые книги в каталоге).
Подробности — [[push-notifications-via-rustore]].

### 💡 Блокирующее / неблокирующее обновление приложения через RuStore

Force update (блокирует использование до обновления) и soft update (баннер-рекомендация).
Проверка минимальной/текущей версии при старте. Подробности — [[update-availability-notifications]].

**⚡ Оптимизации и производительность**

### ✅ 1. Baseline Profiles (реализовано)

Модуль `baselineprofile` + задача `:app:generateReleaseBaselineProfile`; профиль
`app/src/release/generated/baselineProfiles/baseline-prof.txt` закоммичен, доставляется через
`profileinstaller`. Перегенерация — перед релизом (см. `docs/RELEASE.md`).

### ✅ 2. AAB вместо APK (реализовано)

Для RuStore собирается AAB (`./gradlew bundleRelease`), его загружает
`scripts/publish-rustore.sh`; APK остаётся только для сайта.

### ✅ 3. Ленивая инициализация bookreader/fbreader (реализовано 2026-12-04)

`BookReaderInitializer.init()` больше не вызывается в `SvApp.onCreate()`. Инициализация
(ZLAndroidApplication + TTFManager + предзагрузка шрифтов) перенесена в `init {}` у
`ReaderViewModel` — до создания `Storage` и `FBReaderView`, при первом открытии книги.
`GetLastReadBookUseCase` и `BookmarksRepository` создают только `Storage` и работу с JSON, ядру
FBReader не требуются.

**Проверка:** холодный старт Pixel Fold AVD API 35 — в logcat нет `BookReaderInitializer`;
ContinueReading и экран «Заметки» (`BookmarksRepository.getAllNotes`) читают `Storage` и JSON без
инициализации; первый запуск PDF из каталога пишет `init() started/completed` и открывает книгу
(1/117) без крашей.

### ✅ 4. Compose stability / recomposition аудит (реализовано 2026-12-04)

Добавлен opt-in сбор метрик компилятора:

```
./gradlew -PcomposeMetrics :app:compileDebugKotlin
# отчёты: build/compose_reports, метрики: build/compose_metrics
```

По результатам: все `LazyColumn`/`LazyVerticalStaggeredGrid`/`LazyRow` уже имели `key`, основные
UI-модели — `@Immutable`. Исправлены найденные нестабильные параметры: `resetKey: Any?` →
`Int` (`DownloadedBooksList`), `resetScrollKey: Any?` → `Int?` (`BookFiltersChips`), добавлен
`@Immutable` на `ExpandableTocItem` (`TocDialog`). Strong skipping включён по умолчанию в
Compose Compiler 2.x.

### ✅ 5. R8 + ресурсный шринкинг (реализовано 2026-12-04)

Включены `isMinifyEnabled`/`isShrinkResources`; keep-правила для JNI, Gson и Retrofit — см.
раздел «R8 + shrinkResources в release». APK уменьшился с 52.2 до 33.4 МБ.

### ✅ 6. Coil: кэш изображений (реализовано)

В `SvApp.newImageLoader()` заданы memory cache 25% доступной памяти и disk cache 50 МБ
(`image_cache`). Осталось опционально унифицировать placeholder в компонентах обложек.

**📖 Фичи для читалки**

### 💡 7. Полнотекстовый поиск по всем форматам

**Суть:** В PDF/DJVU поиск уже есть (`SearchResult` в плагинах). Проверить нативный FBReader-поиск
по ePub/FB2 и вывести единый UI.

**Трудоёмкость:** M–L

### 💡 8. Экспорт/импорт закладок и прогресса

**Суть:** Выгрузка в JSON/файл и восстановление. Работает без бэкенда, чисто локально.

**Трудоёмкость:** S–M

### 💡 9. OPDS-каталог

**Суть:** Подключение сторонних онлайн-библиотек. FBReader умеет это нативно — оценить, сколько
осталось в форке.

**Трудоёмкость:** M

### 💡 10. Виджет «Продолжить чтение»

**Суть:** Home-screen виджет с последней книгой и позицией (данные уже есть в
`GetLastReadBookUseCase`).

**Трудоёмкость:** S–M

### 💡 11. App shortcuts

**Суть:** Долгое нажатие на иконку → «Продолжить чтение» / «Каталог».

**Трудоёмкость:** S

### 💡 12. Ночной режим по расписанию

**Суть:** Тема уже через DataStore — добавить расписание (закат/время) поверх текущего выбора.

**Трудоёмкость:** S

### 💡 13. Авторизация + синхронизация прогресса/закладок

**Суть:** Синхронизация позиции чтения и закладок между устройствами. Требует бэкенда/аккаунта —
это продуктовое решение, не просто идея.

**Трудоёмкость:** L

**🔧 Качество и дистрибуция**

### 💡 14. In-app review + «рассказать другу»

**Суть:** RuStore review API + share-интент. Дёшево для роста аудитории.

**Трудоёмкость:** S

> Часть пунктов из бэклога (закрыть P1-безопасность, обновить зависимости, MockConfig через
> flavour, CI на PR) — это уже заведённые пункты техдолга выше, здесь не дублирую.

---

## Research и точечные исправления (2026-12-09)

Полный research проекта выявил ряд проблем. Часть исправлена сразу (✅), часть вынесена
в открытые пункты ниже. Исправления намеренно изолированы от активной параллельной работы
в модулях `bookreader`, `bugreport`, `commonarchitecture`.

### ✅ Исправлено (2026-12-09)

| Проблема | Где | Что сделано |
|----------|-----|-------------|
| **News: id обычного поста `"null123"`** | `news/.../GetNewsListUseCase.kt` | `prevId?.toString() + id?.toString()` при `prevId=null` давало `"null123"` → ломало `.distinct()` и stability id. Заменено на `prevId?.toString().orEmpty() + id?.toString().orEmpty()`. Добавлен регрессионный тест `plain post id never contains null literal` + assert `id == "1"` в существующем тесте. |
| **Timber DebugTree в release** | `app/.../SvApp.kt` + `ReleaseTree.kt` | `Timber.plant(DebugTree())` стоял безусловно — отладочные логи (`Timber.tag("voronin").d(...)`) попадали в Logcat релизного APK. Теперь `if (BuildConfig.DEBUG) DebugTree else ReleaseTree` (ReleaseTree пропускает только WARN/ERROR, остальное drop). |
| **Неиспользуемые зависимости** | `gradle/libs.versions.toml`, `shpargalki`, `quiz` | Убран `retrofit2-kotlin-coroutines-adapter` (0 ссылок, Retrofit 3 поддерживает suspend нативно) из bundle + version + library; `libs.timber` из shpargalki и quiz (0 ссылок в `src`, проверено компиляцией + detekt). Попытка убрать `libs.androidx.material.icons.extended` из shpargalki **откатана**: `material3` не подключает `material-icons-core` транзитивно в этом Compose BOM, и `Icons.Filled.KeyboardArrowUp/Down` (`ShpargalkiRootScreenContent.kt`) перестают резолвиться — зависимость нужна. `bookreader/build.gradle.kts` не трогался — там активная параллельная работа. |

### ✅ Backup rules — расследование показало отсутствие проблемы (2026-12-10)

**Файлы:** `app/src/main/AndroidManifest.xml` (`allowBackup="true"`),
`app/src/main/res/xml/backup_rules.xml`, `app/src/main/res/xml/data_extraction_rules.xml`

**Исходная посылка (неверная):** «скачанные книги, позиция чтения и другие данные
пользователя автоматически выгружаются в cloud-бекап без исключений».

**Фактически (после анализа хранилищ):** книги и прогресс чтения лежат **вне**
app-specific storage → Auto Backup их **не покрывает вовсе**:
- Книги качаются в public Downloads (`DownloadManager`,
  `books/BookDownloadRepository.kt`) — внешнее хранилище.
- Прогресс чтения `{md5}.json` пишется рядом с книгой во внешнем хранилище
  (`bookreader/Storage.kt`) — не app-specific.

Auto Backup реально сохраняет только app-specific: reader-prefs (`bookreader`),
`fbreader.ui`, DataStore темы (`managers`), `wiki_database` (favorites/history),
`qa_database` (прогресс викторины), view-mode bookmarks, шрифты `filesDir/Fonts`.
Это **легитимные пользовательские данные**, которые **должны** бэкапиться.
`cacheDir/*` (Coil image_cache, OkHttp-кеши, `bug_reports`) исключается системой
по умолчанию — явно указывать не нужно. Ставить `allowBackup="false"` было бы
вредно (потеря темы/избранного/прогресса).

**Сделано:** `allowBackup="true"` оставлен; пустые TODO-шаблоны заменены на
документированные правила (без `<exclude>` — не нужны, кеши исключаются
авто-матически) с подробными комментариями о составе бэкапа.

### 🟢 P3: Прогресс чтения не бэкапится Auto Backup (UX, отдельная задача)

**Следствие расследования выше:** позиция чтения (`{md5}.json` во внешнем
хранилище) **не попадает** в cloud-бекап и D2D-перенос. На новом устройстве
пользователь теряет место чтения каждой книги. Это не утечка данных (как
считалось ранее), а UX-пробел. Фикс — отдельная архитектурная задача: либо
перенос прогресса в app-specific storage, либо ручной backup/include. Не блокирует
релиз, приоритет P3.

### ✅ CI на PR/push в master (2026-12-10)

**Файл:** `.github/workflows/ci.yml` (новый); ранее единственным workflow был
`publish-rustore.yml` (срабатывает по тегу `v*` / `workflow_dispatch`).

**Решение:** добавлен `ci.yml` на `pull_request`/`push` в master (+ `workflow_dispatch`)
с двумя job'ами на `ubuntu-latest` (JDK 17 temurin, `gradle/actions/setup-gradle@v4`):

1. **static-analysis** — `./gradlew ktlintCheck detekt --continue`. Корневой `detekt`
   (с `source.setFrom(...)` из `build.gradle.kts`) работает **без type resolution** —
   проверено dry-run: в графе задачи нет `:app:compile*`/`:app:ksp*`, т.е. tracer не
   резолвится. `ktlintCheck` — только по исходникам.
2. **unit-tests** — `./gradlew testDebugUnitTest -x :app:testDebugUnitTest --continue`.

**Ограничение `:app` (как в `publish-rustore.yml`):** модуль `:app` применяет плагин
`ru.ok.tracer` и тащит `tracer-*`, которые резолвятся только из внутреннего Nexus VK
(`nexus.vkteam.ru`, см. `settings.gradle.kts` → `excludeGroup("ru.ok.tracer")` без
`useNexus`). На GitHub-раннере `:app:assembleDebug`/`:app:testDebugUnitTest` упадут.
Поэтому `:app:testDebugUnitTest` исключён через `-x`; ни один модуль не зависит от
`:app` (`project(":app")` не встречается в `build.gradle.kts`), так что исключение
полностью убирает резолв tracer. Полная сборка `:app` остаётся на self-hosted раннере
внутри сети VK. Библиотечные модули tracer не используют и проходят CI на обычном раннере.

### ✅ HttpException → domain error mapping в RunCatchingApiRequest (2026-12-10)

**Модуль:** `commonarchitecture` (`RunCatchingApiRequest.kt`, `HttpError.kt`, `NetworkError.kt`)

**Проблема:** `retrofit2.HttpException` (4xx/5xx) сворачивался в generic
`Result.failure(Exception)` без различения кодов — UI не мог показать осмысленный
текст ошибки. (`NetworkError` для no-network уже был.)

**Сделано:** добавлен domain-класс `HttpError(code: Int, cause: Throwable)` (sibling
`NetworkError`, та же package `su.sv.commonarchitecture.data`). В `runCatchingHttpRequest`
ветка `e is HttpException -> Result.failure(HttpError(e.code(), e))` стоит **первой**
в `when` — до эвристики `isNetworkError` (HttpException = «сервер ответил», не сеть).
Порядок safe: существующие тесты NetworkError/IOException не ломаются (HttpException ≠
IOException-семья), 0 ссылок на `HttpException` в consumer'ах (grep) — behavior change
незаметен.

Выбран плоский `HttpError(code)` вместо предложенного sealed `ApiError.NotFound/...`:
consumer'ы (`qa/QaRepositoryImpl`, `books/RemoteBooksRepo`, `api/NewsRepo`) сейчас **не
различают** типы ошибок вообще (даже `NetworkError` никем не проверяется) — taxonomy
преждевременна (YAGNI). Плоский `code` lets UI различать `401/404/5xx` через
`(e as? HttpError)?.code` без фиксации enum'а.

**Тесты:** `RunCatchingApiRequestTest` — +2 теста (`HttpException → HttpError` для
401/404/500, `HttpError !is network error`); 8 тестов всего, green. Consumer-модули
`:qa`/`:books`/`:api` компилируются, `:qa:testDebugUnitTest` green.

**Осталось (отдельная задача):** adoption в UI/ViewModel — отличать `HttpError`/`NetworkError`
и показывать осмысленный текст (401 → «требуется вход», 404 → «не найдено», no-network →
«нет сети»). Сейчас mapping доступен, но никем не потребляется.

### ✅ Detekt — конфиг уже хорошо настроен, baseline не нужен (2026-12-10)

**Файл:** `config/detekt/detekt.yml` (66 строк), `build.gradle.kts`

**Проверка:** `./gradlew detekt` — **0 findings** на 13 102 lloc / 249 файлов / 369 классов.
Код чист под текущим конфигом.

**Finding переоценён:** утверждение «MagicNumber, ReturnCount, LongMethod не настроены»
неточно — все три сконфигурированы:
- `MagicNumber: active: false` — **намеренно** отключен (верно для Compose: dp/цвета/идентификаторы
  — легитимные «магические числа»; включение даст лавину шума).
- `ReturnCount: max: 4, excludeReturnFromLambda: true` — настроен.
- `LongMethod: allowedLines: 60, ignoreAnnotated: [Composable]` — настроен с Compose-исключением.
- `CyclomaticComplexMethod: 20, ignoreAnnotated: [Composable]`, `LongParameterList: 8`,
  `ComplexCondition: 5`, `MaxLineLength: 120 (ignore Composable)`, `FunctionNaming (ignore Composable)`,
  `TooGenericExceptionThrown` (бан RuntimeException/Exception/Throwable/Error) — всё настроено.
Конфиг грамотно адаптирован под Compose-проект (`ignoreAnnotated: [Composable]` повсюду).

**Baseline не нужен:** при 0 findings замораживать нечего — любое нарушение уже «новое» и
видно. `detektBaseline`-задача существует, но генерировать пустой baseline бессмысленно.
Baseline станет полезен, только если расширять конфиг агрессивными правилами (что рискованно:
MagicNumber/ForbiddenImport дадут сотни нарушений → огромный baseline → правила фактически
декоративны).

**Minor optional follow-up:** ruleset `potential-bugs` / `correctness` не настроен явно —
использует дефолты detekt 2.0.0-alpha.6. При 0 findings текущее состояние достаточно; явное
включение конкретных правил (например `HasPlatformType`, `UnreachableCode`) — по мере
потребности, с проверкой, что не лавина.

### 🟡 P2: R8 full mode + Modo keep rules (validate at release)

**Файлы:** `gradle.properties` (`android.r8.strictFullModeForKeepRules=false` — compat mode),
`app/proguard-rules.pro`

**Проблема:** R8 работает в compat-режиме (не full). В `proguard-rules.pro` нет keep-правил
для Modo (`Screen`, `@Parcelize` params) и других reflection-зависимых компонентов. Переход
на full mode без этих правил рисканёт стрипнуть нужные классы в release.

**Верификация (2026-12-10):**
- `proguard-rules.pro` **надёжен** для reflection-тяжёлых частей: Gson (`TypeToken`
  allowobfuscation/allowshrinking, `@SerializedName` поля keep), Retrofit (`Call`/`Response` +
  `kotlin.coroutines.Continuation` keep), `-keepattributes Signature`/`*Annotation*`,
  `-dontwarn ru.ok.tracer.**`. Modo-специфичных keep'ов нет.
- **Modo 0.12.0 не поставляет consumer ProGuard-rules** (jar `com.github.terrakok:modo-compose`
  без `META-INF/proguard`) — Modo не самозащищён через consumer rules. Однако `Screen`-подклассы
  app-defined и прямо референсируются в коде (R8 keep'ит), `@Parcelize`-код генерируется
  Kotlin-плагином и keep'ится ссылками Android-framework. Вероятно safe, но без release-сборки
  + runtime smoke-теста не подтверждено.

**Решение:** валидировать release под `android.r8.strictFullModeForKeepRules=true` (dev
сборка, `local.properties` → `useNexus=true` для резолва tracer), при необходимости добавить
Modo `-keep` (например `Screen`-подклассы / `@Parcelize` CREATOR), прогнать smoke-тесты
экранов (навигация Modo, restore из bundle). Без release-сборки не выполнить — остаётся
на self-hosted VK-раннере.

### ✅ hiltViewModel — импорт уже корректный (проверено 2026-12-10)

**Файлы:** 24 `.kt`-файла в `app`, `bookreader`, `books`, `bugreport`, `info`, `main`,
`news`, `quiz`, `shpargalki`, `wiki`; `ARCHITECTURE.md`.

**Контекст (важная инверсия API):** в `hilt-navigation-compose:1.4.0` (см.
`gradle/libs.versions.toml`) актуальный пакет — **`androidx.hilt.lifecycle.viewmodel.compose`**,
а `androidx.hilt.navigation.compose.hiltViewModel` помечен `@Deprecated` с сообщением
«Moved to package: androidx.hilt.lifecycle.viewmodel.compose». Это инверсия истории
Hilt до 1.4 (где `hilt-lifecycle-viewmodel` был удалён, а `navigation.compose` был
замене). Миграция 2026-12-01 (`docs/deprecated-cleanup-2026-12.md`, коммит `d925883e`)
выполнена в правильном направлении `navigation.compose → lifecycle.viewmodel.compose`.

**Проверено (2026-12-10):** все 24 `.kt`-файла используют `lifecycle.viewmodel.compose` —
0 файлов с deprecated `navigation.compose` (grep по `--include="*.kt"`). Компиляция
`:main:compileDebugKotlin`/`:app:compileDebugKotlin` — **без** hilt deprecation-предупреждений.
`ARCHITECTURE.md:146` содержит только call-site `hiltViewModel()` без deprecated импорта.
Действий не требуется.

**Предупреждение для будущей работы:** не мигрировать `lifecycle.viewmodel.compose` →
`navigation.compose` (это внесёт deprecation-предупреждения — проверено попыткой и
откатом). Корректное направление — `lifecycle.viewmodel.compose`, пока зависимость
остаётся `hilt-navigation-compose:1.4.0`.

### 🟢 P3: minSdk 24 → 26

**Контекст:** `minSdk = 24`. `threetenabp` тянут только ради API 24 (java.time доступен с
API 26). Подъём до 26 уберёт `threetenabp`, включит `java.time` нативно и ряд новых API.

**Решение:** оценить долю устройств API 24-25 (RuStore), мигрировать `LocalDateTime` из
`org.threeten.bp` → `java.time`, убрать зависимость. Отдельная задача с полным тест-прогоном.

---

## Как добавить задачу

1. Определите приоритет (P0-P3)
2. Опишите проблему и влияние
3. Укажите модуль/файлы
4. Опишите возможное решение
5. Укажите риски
6. Добавьте в нужный раздел выше

---

## Шаблон задачи

```markdown
### 🟡 P2: Название задачи

**Проблема:** Описание проблемы.

**Модуль:** Название модуля
**Файлы:** Список файлов

**Решение:** Как решить.

**Риски:** Возможные проблемы.
```