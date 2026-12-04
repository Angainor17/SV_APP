# BookReader UI Tests

## Что тестируется

`ReaderChromeTest` — изолированные тесты «хрома» читалки: топ-бар (кнопки, меню,
индикатор страницы, поиск) и диалоги (оглавление, закладки, настройки шрифта).

Тесты **не загружают реальную книгу** через FBReader: нативный рендеринг блокирует
главный поток и вешает Compose-тестовый фреймворк. Вместо этого компоненты
рендерятся напрямую с заранее собранным `ReaderState.Content`.

Полный читательский поток (скачанные книги → детали → «Читать») проверяется в
`app/src/androidTest/.../bookreader/ReaderScreenTest.kt`.

## Структура

```
bookreader/src/androidTest/
├── AndroidManifest.xml
└── kotlin/com/github/axet/bookreader/screens/
    ├── integration/
    │   └── ReaderChromeTest.kt   # Топ-бар и диалоги (изолированно)
    └── testing/
        └── HiltTestRunner.kt     # Раннер (указывает HiltTestApplication)
```

## Запуск

```bash
./gradlew :bookreader:connectedDebugAndroidTest
```

Или конкретный класс:

```bash
./gradlew :bookreader:connectedDebugAndroidTest \
  -Pandroid.testInstrumentationRunnerArguments.class=com.github.axet.bookreader.screens.integration.ReaderChromeTest
```

## TestTags

Теги объявлены в `screens/testing/ReaderTestTags.kt` (main source set) и
применяются в `screens/ui/*.kt`. Тест должен ссылаться только на константы,
а не на строковые литералы.
