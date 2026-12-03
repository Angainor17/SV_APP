# Очистка deprecated API — отчёт (2026-12-01)

Результат прохода по предупреждениям компилятора и lint. Основной коммит: `d925883e`.
Изменения после него (удаление неиспользуемых цветов) **не закоммичены**.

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

В `ReaderSettingsContent.kt` импорт заменён и закоммичен (файл не имел чужих правок). В
`ReaderContent.kt` импорт **намеренно оставлен старым** — файл содержит незакоммиченные правки
читалки. При коммите читалки заменить:
`androidx.hilt.navigation.compose.hiltViewModel` → `androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel`.

## Проверки

- `./gradlew compileDebugKotlin --rerun-tasks` — успешно, предупреждений в затронутых файлах нет.
- Unit-тесты `:commonui`, `:books`, `:qa`, `:wiki` — успешно.
- `./gradlew :app:assembleDebug` — успешно (после удаления цветов).
- `ktlintCheck --continue`: замечания только в файлах, которых правки не касались
  (`app/.../push/PushListenerService.kt`, `PushLogger.kt`, два androidTest в `app/news`).
- **Не проверено вручную:** клик по ссылке в `ExpandingText` на устройстве (логика переписана,
  автотестов на неё нет).

## Осталось (не делалось осознанно)

| Что | Почему не тронуто |
|-----|-------------------|
| `MainActivity`: Modo `save(outState, rootScreen)`, `onRootScreenFinished` → `rememberRootScreen` | Меняет жизненный цикл корневого экрана; нужна проверка на устройстве (в т.ч. recreate при смене темы). Modo удалит API в 1.0 |
| `window.navigationBarColor` в `SVAPPTheme` (под `@Suppress`) | При edge-to-edge на Android 15+ игнорируется; но есть Xiaomi/MIUI-фикс, убирать только после проверки на устройствах |
| Плагин `org.jetbrains.kotlin.android` во всех модулях (предупреждение AGP) | Осознанно: `kotlin-parcelize` несовместим со встроенным Kotlin до AGP 10, см. комментарий в `gradle.properties` (`android.builtInKotlin=false`) |
| ~67 мёртвых drawable в `fbreader` | Lint не анализирует `UnusedResources` в library-модуле — список из `technical-debt.md` надо сверять вручную (`getIdentifier`, строковые имена) |
| `fbreader/.../AndroidFontUtil.kt:229` — lint `WrongConstant` («Flag not allowed here») | Из-за него `:fbreader:lintDebug` падает. `Typeface.BOLD or ITALIC` — ложное срабатывание или нужен `@SuppressLint`; не разбирался |

## Дополнительно: расхождение в документации

В `technical-debt.md` было записано, что `kotlin-android` убран из всех 16 модулей — по факту он
подключён везде (см. выше). Запись скорректирована.
