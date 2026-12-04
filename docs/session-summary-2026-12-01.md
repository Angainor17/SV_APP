# Сводка работ (2026-12-01)

Запрос: «проверь техдолг и текущие задачи и выполни что-то полезное — убрать deprecated или
адаптация под fold».

## Итог

| Работа | Статус | Где подробности |
|--------|--------|-----------------|
| Deprecated: window-core, Linkify, `hiltViewModel`, Room | Сделано, закоммичено (`d925883e`) | `docs/deprecated-cleanup-2026-12.md` |
| Fold: пороги свайпа в `NoteItem` от ширины элемента | Сделано, закоммичено (`d925883e`) | `docs/fold-adaptation-2026-12.md` |
| Актуализация `docs/technical-debt.md` (master-detail реализован, список deprecated, неточность про `kotlin-android`) | Сделано, закоммичено (`d925883e`) | `docs/technical-debt.md` |
| Удаление неиспользуемых цветов в `app` (`white`, `splash_icon_tint`) | Сделано, **не закоммичено** | `docs/deprecated-cleanup-2026-12.md` |
| Новые md-отчёты (этот файл и два выше) | Написано, **не закоммичено** | — |
| Потеря позиции чтения при fold/unfold | Не делалось — конфликт с незакоммиченной работой над читалкой | `docs/fold-adaptation-2026-12.md`, п. 1 |
| Мёртвые drawable `fbreader` (~67) | Не делалось — lint не проверяет library-модуль, нужна ручная сверка | `docs/deprecated-cleanup-2026-12.md` |

## Состояние рабочего дерева

Незакоммиченные изменения **не мои** (существовали до начала работы) и сохранены нетронутыми:

- `bookreader/**` (11 файлов: `PDFPlugin`, `PluginView`, `Storage`, `ReaderContent`,
  `BookmarksComposeDialog`, `TocDialog`, `ReaderViewModel`, `FBReaderView`, `PagerWidget`,
  `ScrollWidget`, `ZoomGestureHandler`), `.claude/settings.local.json`, `.idea/gradle.xml`.
- Из просмотренного диффа (`ReaderViewModel`, `ReaderContent`): сохранение позиции вынесено в
  IO (`savePositionAsync`) с `synchronized`-записью, открытие книги переведено на
  `Dispatchers.IO`, добавлен счётчик `pageTick` для индикатора страниц, кнопка «Отмена» в
  навигации возвращает исходную позицию, ошибка рендера показывает экран ошибки,
  `zoomUpdate` не перекомпонует экран без смены `isInZoom`. Остальные файлы (PDFPlugin, Storage,
  FBReaderView, PagerWidget, ScrollWidget, ZoomGestureHandler, диалоги) в этой сессии не
  разбирались.

При коммите читалки: заменить импорт `hiltViewModel` в `ReaderContent.kt` (см. отчёт по
deprecated).

## Проверки



- Полная компиляция `compileDebugKotlin` и `:app:assembleDebug` — успешно.
- Unit-тесты `commonui`, `books`, `qa`, `wiki` — успешно.
- Не выполнялось: ручная проверка на устройстве/эмуляторе (особенно foldable), instrumentation-тесты.

## Рекомендуемые следующие шаги

1. Просмотреть и закоммитить работу над читалкой; затем заняться восстановлением позиции при
   recreate (fold/unfold).
2. Проверить на эмуляторе Pixel Fold чек-лист из `docs/fold-adaptation-2026-12.md`.
3. Вынести `MainActivity` на `rememberRootScreen` (Modo 1.0) с проверкой recreate при смене темы.
4. Разобрать `WrongConstant` в `AndroidFontUtil.kt:229`, чтобы `:fbreader:lintDebug` проходил, и
   затем получить честный список мёртвых ресурсов fbreader.
5. Починить ktlint в `app/push/*` и двух androidTest-файлах.

---

## Дополнение (2026-12-03)

Пункты 1–5 из «Рекомендуемых следующих шагов» выполнены:

| Работа | Статус |
|--------|--------|
| Коммит работы над читалкой и документацией | Сделано (`b511ac06`, `e18f5fb0`) |
| Восстановление позиции при fold/unfold | Сделано — причина в неверном касте к `ZLTextIndexPosition` |
| `MainActivity` → `rememberRootScreen`, ручные Modo-вызовы удалены | Сделано |
| `WrongConstant` в `AndroidFontUtil` + мёртвые ресурсы fbreader | Сделано (`:fbreader:lintDebug` проходит, удалено 68 файлов) |
| ktlint в `app/push/*` и androidTest | Сделано (root `ktlintCheck` проходит) |
| `BadgeManager`/`BooksApiModule` → DataStore, `GetInfoLinksUseCase` без `delay` | Сделано |
| `docs/technical-debt.md` актуализирован | Сделано |

Что осталось: текстовая книга (EPUB/FB2) на foldable — тот же код сохранения, отдельно не
проверялась; instrumentation-тесты. PDF проверен 2026-12-04 на Pixel Fold AVD (API 35):
4/137 до и после fold/unfold, Modo-стек и повторное открытие книги тоже сохраняют страницу.

## Дополнение (2026-12-04)

- **R8 включён в release** (`isMinifyEnabled`, `isShrinkResources`): APK 52.2 → 33.4 МБ
  (−36%). Keep-правила для JNI, Gson и Retrofit — в `app/proguard-rules.pro` и
  `consumer-rules.pro` модулей. Release проверен на эмуляторе API 35 (холодный старт, News,
  Wiki, книги, смена темы, crash-буфер пуст). Подробности — `docs/technical-debt.md` и
  `docs/RELEASE.md`.
- Документация актуализирована под текущее состояние: baseline profile, адаптивные сетки,
  `.kt`-имена, удалённые компоненты, статусы исторических планов.


