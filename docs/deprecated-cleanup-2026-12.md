# Очистка deprecated API — отчёт (2026-12-01)

Результат прохода по предупреждениям компилятора и lint. Основной коммит: `d925883e`.
Все последующие правки закоммичены; документ — исторический снимок на 2026-12-01.

## Метод

- `./gradlew :<module>:compileDebugKotlin --offline --rerun` без `-q` (в quiet-режиме Kotlin-warnings
  не печатаются) и фильтр по `^w: file`.
- `./gradlew :fbreader:lintDebug :app:lintDebug` для `UnusedResources`.

## Исправлено

| Место | Было | Стало |
|-------|------|-------|
| `commonui/util/WindowSizeClassProvider.kt` | `WindowSizeClass.compute`, `WindowWidthSizeClass` | `WindowSizeClass.BREAKPOINTS_V1.computeWindowSizeClass`, `isWidthAtLeastBreakpoint(WIDTH_DP_MEDIUM/EXPANDED_LOWER_BOUND)` (window-core 1.5) |
| `commonui/ui/linkify/*` | `UrlAnnotation`, `ClickableText`, `getUrlAnnotations` | `LinkAnnotation.Url`, `BasicText`, `getLinkAnnotations` |
| 23 файлов в `app`, `books`, `bugreport`, `info`, `main`, `news`, `quiz`, `shpargalki`, `wiki`, `bookreader` | `androidx.hilt.navigation.compose.hiltViewModel` | `androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel` |
| `qa/di/QaDatabaseModule.kt` | `fallbackToDestructiveMigration()` | `fallbackToDestructiveMigration(dropAllTables = true)` |
| `app/res/values*/splash_colors.xml`, `values/colors.xml` | неиспользуемые `splash_icon_tint` (день/ночь), `white` | удалены (нет ссылок в kt/xml; `assembleDebug` проходит) |

### Детали Linkify

`LinkAnnotation.Url` по клику вызывает `LocalUriHandler.openUri`. Чтобы сохранить прежний контракт
`LinkifyText(onUrlClicked)`, `LinkifyText` подменяет `LocalUriHandler`: клик → `onUrlClicked(url)`;
если `onUrlClicked == null`, ссылки неактивны (как и раньше). Единственный потребитель —
`ExpandingText`.

### Нюанс по читалке

В `ReaderSettingsContent.kt` импорт заменён и закоммичен. В `ReaderContent.kt` импорт также
заменён при коммите читалки — открытых расхождений нет.

## Проверки

- `./gradlew compileDebugKotlin --rerun-tasks` — успешно, предупреждений в затронутых файлах нет.
- Unit-тесты `:commonui`, `:books`, `:qa`, `:wiki` — успешно.
- `./gradlew :app:assembleDebug` — успешно (после удаления цветов).
- `ktlintCheck --continue`: замечания только в файлах, которых правки не касались
  (`app/.../push/PushListenerService.kt`, `PushLogger.kt`, два androidTest в `app/news`).
- **Не проверено вручную:** клик по ссылке в `ExpandingText` на устройстве (логика переписана,
  автотестов на неё нет).

## Статус пунктов (обновлено 2026-12-04)

| Что | Статус |
|-----|--------|
| `MainActivity`: Modo `save(outState, rootScreen)`, `onRootScreenFinished` → `rememberRootScreen` | ✅ Выполнено: ручные вызовы удалены, используется `rememberRootScreen` |
| `window.navigationBarColor` в `SVAPPTheme` (под `@Suppress`) | ⏳ Остаётся: при edge-to-edge на Android 15+ игнорируется; убирать после проверки на устройствах (Xiaomi/MIUI) |
| Плагин `org.jetbrains.kotlin.android` во всех модулях (предупреждение AGP) | ⏳ Осознанно: `kotlin-parcelize` несовместим со встроенным Kotlin до AGP 10 |
| ~67 мёртвых drawable в `fbreader` | ✅ Выполнено: удалены 68 файлов неиспользуемых ресурсов |
| `fbreader/.../AndroidFontUtil.kt:229` — lint `WrongConstant` («Flag not allowed here».) | ⏳ Остаётся: ложное срабатывание или нужен `@SuppressLint`; не разбирался |

## Дополнительно: расхождение в документации

В `technical-debt.md` было записано, что `kotlin-android` убран из всех 16 модулей — по факту он
подключён везде (см. выше). Запись скорректирована.
