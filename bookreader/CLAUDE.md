# BookReader Module

Модуль чтения книг.

## Обзор

Модуль `bookreader` отвечает за чтение книг в различных форматах (PDF, EPUB, FB2 и др.). Основан на
библиотеке FBReader.

## Основные компоненты

Legacy Activity/Fragment из оригинального FBReader удалены — UI полностью на Compose, навигацией
управляет [Modo](https://github.com/terrakok/Modo) (`Screen`-объекты, `@Parcelize`).

- `screens/ReaderScreen.kt` — экран чтения (Modo `Screen`), принимает URI книги и опциональную
  позицию заметки (`BookmarkPosition`)
- `screens/ReaderSettingsScreen.kt` — настройки чтения
- `screens/ReaderContent.kt` — содержимое экрана: View-обвязка вокруг `FBReaderView`
- `screens/ui/*` — диалоги и панели: оглавление (`TocDialog`), закладки (`BookmarksComposeDialog`,
  `BookmarkBottomSheet`), поиск (`SearchComposePanel`), выделение (`SelectionComposePanel`)
- `screens/viewmodel/ReaderViewModel.kt` — MVI-состояние и действия читалки
- `widgets/FBReaderView.kt` — главный виджет чтения; `PagerWidget`/`ScrollWidget` — режимы листания;
  регистрация действий — `FBReaderViewActions.kt`, контекст предложения для закладок —
  `SentenceContextExtractor.kt`, жесты скролла — `ScrollGestures.kt`
- `app/Storage.kt` — библиотека файлов; модели вынесены в `StorageBook.kt` (`FBook`, `Book`),
  `RecentInfo.kt`, `Bookmark.kt` (`Bookmark`, `Bookmarks`); ошибки — `StorageException`
- `app/PermissionHelper.kt` — разрешения на доступ к файлам (`object`, версии API 24+)

### Поддерживаемые форматы

- PDF
- EPUB
- FB2
- MOBI
- RTF
- И другие

## Закладки

### Bookmark

Kotlin-класс верхнего уровня (`app/Bookmark.kt`), мигрирован из Java:

```kotlin
open class Bookmark {
    var last: Long = 0
    var name: String? = null
    var text: String? = null   // Текст закладки (с FBReader markers)
    var color: Int = 0
    var start: ZLTextPosition? = null
    var end: ZLTextPosition? = null
    var coverUrl: String? = null
    var bookFileUri: String? = null
}
```

Аннотации `@JvmField`/`@JvmStatic` из Java-эпохи удалены — Java-исходников в проекте нет.

### Функция очистки текста

FBReader вставляет специальные символы в текст закладок:

- `U+FFFE` (65534) — маркер переноса слов
- Управляющие символы
- Маркеры `[image]`, `[1]`, `[2]`

Функция `cleanBookmarkText()` в domain слое очищает текст:

```kotlin
// domain/BookmarkTextUtils.kt
fun cleanBookmarkText(text: String): String {
    return text
        .replace(Regex("[\\uFFFE\\uFFFF]"), "")  // FBReader markers
        .replace(Regex("[\\x00-\\x08\\x0B\\x0C\\x0E-\\x1F]"), "")  // Control chars
        .replace("\r\n", " ")
        .replace("\n", " ")
        .replace("\r", " ")
        .replace(Regex("\\[image]"), "")
        .replace(Regex("\\[\\d+]"), "")
        .trim()
        .replace(Regex("  +"), " ")
}
```

Используется при отображении:

- `screens/ui/BookmarksComposeDialog.kt` — список закладок
- `screens/ui/BookmarkBottomSheet.kt` — редактирование закладки

### Диалог закладок

```kotlin
@Composable
fun BookmarksComposeDialog(
    book: Book?,
    fbReaderView: FBReaderView?,
    onDismiss: () -> Unit,
    onDelete: (Bookmark) -> Unit,
)
```

## Структура файлов

```
bookreader/src/main/kotlin/com/github/axet/bookreader/
├── app/
│   ├── BookReaderInitializer.kt  # Инициализация читалки
│   ├── ComicsPlugin.kt
│   ├── DjvuPlugin.kt
│   ├── PDFPlugin.kt
│   ├── PermissionHelper.kt
│   ├── Plugin.kt                # API-интерфейс (71 строка) с backward-compatible врапперами
│   ├── PluginBox.kt             # PluginBox, PluginRenderRect — вынесены из Plugin.kt
│   ├── PluginPage.kt            # PluginPage — abstract class страницы, вынесен из Plugin.kt
│   ├── PluginView.kt            # PluginView + Selection/Link/Search — вынесены из Plugin.kt
│   ├── ReaderPreferences.kt
│   ├── Reflow.kt
│   ├── Storage.kt             # Класс Storage (файлы библиотеки, позиции)
│   ├── StorageBook.kt         # FBook, Book
│   ├── RecentInfo.kt          # RecentInfo (позиция, масштаб, шрифт)
│   ├── Bookmark.kt            # Bookmark, Bookmarks
│   ├── TTFManager.kt
│   └── TextFormatter.kt
├── domain/
│   ├── BookmarkTextUtils.kt     # cleanBookmarkText()
│   ├── BookmarksRepository.kt
│   └── GetLastReadBookUseCase.kt
├── screens/
│   ├── ReaderScreen.kt          # Главный экран чтения
│   ├── ReaderContent.kt
│   ├── ReaderSettingsScreen.kt
│   ├── ReaderSettingsContent.kt
│   ├── testing/
│   │   └── ReaderTestTags.kt
│   └── ui/
│       ├── BookmarksComposeDialog.kt  # Диалог списка закладок
│       ├── BookmarkBottomSheet.kt     # BottomSheet редактирования
│       ├── NavigationComposeDialog.kt
│       ├── ReaderTopBar.kt
│       ├── SearchComposePanel.kt
│       └── SelectionComposePanel.kt
├── viewmodel/
│   ├── ReaderViewModel.kt
│   ├── ReaderActions.kt
│   ├── ReaderState.kt
│   └── SearchState.kt
├── widgets/
│   ├── ActiveAreasView.kt
│   ├── BrightnessGesture.kt
│   ├── FBFooterView.kt
│   ├── BookmarksView.kt / LinksView.kt / SearchView.kt / ConfigShadow.kt  # вынесены из FBReaderView
│   ├── FBReaderView.kt           # Главный виджет чтения
│   ├── FBReaderViewActions.kt    # registerActions(): действия FBReader (ссылки, меню, выделение)
│   ├── ScrollGestures.kt         # Жесты ScrollWidget (выделение, зум, яркость)
│   ├── SentenceContextExtractor.kt # Предложения до/после закладки
│   ├── PagerWidget.kt
│   ├── ScrollWidget.kt          # Мигрирован из Java (RecyclerView-виджет прокрутки)
│   ├── SelectionCoordinates.kt
│   ├── SelectionState.kt
│   ├── SelectionView.kt
│   ├── WallpaperLayout.kt
│   ├── ZLBookmark.kt
│   ├── ZLTextIndexPosition.kt
│   ├── ZoomGestureHandler.kt
│   └── ZoomTouchAdapter.kt
└── services/
    └── ImagesProvider.kt
```

## Зависимости

Модуль использует:

- FBReader библиотеку (модуль `fbreader`)
- DragSortListView для списка книг

## Миграция на Kotlin

> Разделы ниже — исторический журнал миграции с Java (август 2026). Аннотации `@JvmField`/
> `@JvmStatic`, упомянутые в них, **позже удалены**: Java-исходников в проекте не осталось, и
> совместимость нужна только JNI (`fbreader`) и XML-инфляции (`@JvmOverloads` у View). Текущее
> состояние отражено в первом разделе («Основные компоненты»).

### Статус миграции (обновлено 2026-08-29)

**Мигрированные файлы:**

- app/ (все файлы, включая Storage.kt)
- domain/ (все файлы)
- screens/ (все Compose экраны)
- viewmodel/ (все файлы)
- services/ImagesProvider.kt
- widgets/ (все файлы)

**Все Java файлы мигрированы в Kotlin.**

### Новые компоненты (2026-07-26)

- `screens/ReaderScreen.kt` — главный Compose экран чтения
- `screens/ReaderSettingsScreen.kt` — экран настроек
- `screens/viewmodel/` — ViewModel с MVI паттерном
- `widgets/ZoomGestureHandler.kt` — обработка зума
- `widgets/ZoomTouchAdapter.kt` — адаптер для touch событий зума
- `app/ReaderPreferences.kt` — настройки чтения на DataStore
- `domain/GetLastReadBookUseCase.kt` — use case для последней книги

### Миграция Storage.java (завершена 2026-08-29)

**Сложности:**

- Наследуется от внешней Java библиотеки `com.github.axet.androidlibrary.app.Storage`
- Много статических методов, вызываемых из Kotlin кода
- Внутренние классы: `Info`, `Progress`, `ProgresInputstream`, `FileCbz`, `FileCbr`, `FBook`,
  `Book`, `RecentInfo`, `Bookmark`, `Bookmarks`

**Ключевые решения:**

- `@JvmStatic` для собственных статических методов в `companion object`; `@JvmField` для полей.
- Обёртки для статических методов родителя (`getFile`, `exists`, `getName`, `list`,
  `takePersistableUriPermission`, `getTypeByExt`) сделаны **без** `@JvmStatic` — иначе возникает
  "accidental override" с унаследованными статиками. Java и так резолвит унаследованные статики напрямую.
- `open class` для наследуемых внутренних классов (`Bookmark` и др.); публичные поля — `@JvmField`
  с nullable-типами (совместимость `@JvmField` и `lateinit` невозможна).
- `FBView.ImageFitting` — это enum, вложенный в package-private `ZLTextViewBase`. Java резолвил его
  как `FBView.ImageFitting` (наследование вложенного типа), Kotlin так не умеет. После рефакторинга
  `ZLTextViewBase.ImageFitting` стал доступен из `bookreader`, рефлексия больше не нужна:
  `RecentInfo.scale` хранит `ZLTextViewBase.ImageFitting?`, JSON-значение восстанавливается прямым
  перебором `ImageFitting.entries` (без `Class.forName`/`getField`).

### Миграция ScrollWidget.java (завершена 2026-08-29)

**Сложности:**

- Внутренние классы: `ScrollAdapter`, `PageView`, `PageHolder`, `PageCursor`, `Gestures`
- Прямой перевод поля `public ZLTextPosition start` → `@JvmField var start: ZLTextPosition? = null`
  меняет тип для Kotlin-вызывающих с платформенного `ZLTextPosition!` на явный `ZLTextPosition?`,
  поэтому в вызывающих файлах (`ComicsPlugin`, `DjvuPlugin`, `PDFPlugin`) потребовались `!!`.
- `RecyclerView.getChildAt(i)` в Kotlin возвращает `View?` (а не `View`).

**Ключевые решения:**

- `inner class` для всех внутренних классов (обращаются к внешнему `fb`/`adapter`).
- `@JvmField` для полей, читаемых из Java (`adapter`, `gesturesListener`, `PageView.info/text`,
  `PageCursor.start/end`, `Gestures.e`, `PageHolder.page`) — `@JvmField` несовместим с `lateinit`.
- Конфликт имён Java-поле/метод при переводе: в `PageView` анонимный `ProgressBar` имел поле
  `handler` (переименовано в `mHandler`, т.к. `View.getHandler()` уже существует); в `Gestures`
  поле `zoomHandler` + метод `getZoomHandler()` давали clash — явный `getZoomHandler()` удалён,
  остался геттер от `lateinit var zoomHandler`.
- `onScroll`/`onFling` из `GestureDetector.OnGestureListener` имеют **nullable** параметр `e1`;
  в `onScroll` используется поле `e`, поэтому перевод требует `open(e!!)` (не `e2`).

### Миграция FBReaderView.java (завершена 2026-08-29)

**Сложности:**

- Класс наследуется от `RelativeLayout` (а не от `View`): внутренний `CustomView extends FBView` — это
  настоящий текстовый виджет; для ширины/высоты/скроллбара используется `this@FBReaderView.*`.
- Java-геттеры, к которым Kotlin-вызывающие обращались **как к свойствам** (`fb.position`,
  `customview.footer`, `fbv.isReflow`), переведены в Kotlin-свойства (`val position`, `val footer`,
  `val isReflow`) — синтетические свойства работают только для Java-методов, не для Kotlin-функций.
- `FBView.ImageFitting` — package-private enum из `ZLTextViewBase`: во время миграции
  восстанавливался рефлексией; сейчас `ImageOptions.fitToScreen` и `ImageFitting` используются
  напрямую (см. выше), рефлексия удалена.
- `SearchCallback`/`CustomAction` объявлены как `fun interface` для SAM-конверсии из лямбд.
- `ConfigShadow extends Config` — реализованы все абстрактные методы (`getValueInternal`, `listGroups`,
  `isInitialized` и др.).
- Поля `pluginview`/`book`/`selection`/`footer` стали nullable → в вызывающих (`ScrollWidget`,
  `PagerWidget`) потребовались `!!`; `widget` — свойство с кастомным сеттером (в нём логика бывшего
  `setWidget`), `drawer` — обычное свойство, подключение — `attachDrawer(...)`; `app`/`config` — `lateinit`.
- Вложенные `LinksView`/`BookmarksView`/`SearchView` принимают `info: Reflow.Info?` (nullable),
  чтобы соответствовать платформенному типу `Reflow.Info!` из Java.

### Правила для Kotlin-кода модуля

- `lateinit` для свойств, инициализируемых позже (`app`, `config` в `FBReaderView`)
- Обращайте внимание на nullable-типы из API FBReader (`ZLTextPosition?`, `Reflow.Info?`)
- Внутренние классы — `inner class`, если обращаются к внешнему (`ScrollWidget` и др.)
- `companion object` — для фабрик/констант; `@JvmStatic`/`@JvmField` **не нужны** (Java-кода нет)
- `@JvmOverloads` — только на конструкторах `View` для XML-инфляции (`FBReaderView`,
  `FBFooterView`, `WallpaperLayout`)
- Рефлексия по строковым именам полей не используется; обращайтесь к свойствам напрямую

## Примечания

Модуль интегрирован с основным приложением через навигацию. При нажатии на скачанную книгу
открывается этот модуль.