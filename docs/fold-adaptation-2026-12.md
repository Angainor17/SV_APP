# Адаптация под foldable — аудит и статус (2026-12-01)

Связанные документы: `docs/ADAPTIVE_UI_ARCHITECTURE.md`, раздел «Foldables» в
`docs/technical-debt.md`.

## Что уже работает

- Форм-фактор (`Compact`/`Medium`/`Expanded`) определяется по **размеру окна**
  (`LocalWindowInfo.containerSize` → `WindowSizeClass`), а не экрана — корректно при fold/unfold и
  в split-screen. Пороги 600 / 840 dp.
- Навигация: BottomNavigation (Compact) / NavigationRail (Medium, Expanded).
- Master-detail для Wiki (`WikiMasterDetailScreen`), избранного (`FavoritesMasterDetailScreen`) и
  закладок (`BookmarksMasterDetailScreen`) на базе `MasterDetailLayout`. Записи «отложено» в
  техдолге были устаревшими — исправлены.
- Activity resizeable: в `AndroidManifest.xml` нет `screenOrientation`/`resizeableActivity=false`/
  `configChanges`; включён `enableEdgeToEdge()` в `MainActivity`.

## Сделано в этом проходе

- **`NoteItem` (books)**: пороги свайпа-удаления считались от `LocalConfiguration.screenWidthDp`.
  Теперь от ширины самого элемента (`onSizeChanged`). Раньше на планшете/foldable/split-screen
  порог (25–30 % ширины *экрана*) мог превышать ширину карточки — удалить свайпом было нельзя или
  нужно было тянуть непропорционально далеко.
- Переход `WindowSizeClassProvider` на актуальный API window-core 1.5 (поведение не менялось).

Коммит: `d925883e`.

## Открытые вопросы по fold

### 1. ✅ Потеря позиции чтения при fold/unfold (P2) — сделано 2026-12-03

`MainActivity` пересоздаётся на смену конфигурации; позиция читалки не восстанавливалась.

**Корневая причина:** `ReaderViewModel` сохранял `fb.position` через
`as? FBReaderView.ZLTextIndexPosition`, а `FBReaderView.position` всегда возвращает
`ZLTextFixedPosition` (для плагинов — страницу). Каст к подклассу всегда давал `null`.

**Сделано:** `savedPosition` имеет тип `ZLTextPosition`; снимок обновляется на каждом
перелистывании; при пересоздании `FBReaderView` позиция инжектируется в `fbook.info.position`
до `loadBook()` — тем же путём, что и «продолжить чтение», поэтому работает и для PDF/DJVU/CBZ.
Подробности — в разделе Foldables `docs/technical-debt.md`.

**Осталось:** текстовая книга (EPUB/FB2) — тот же путь сохранения, но отдельно не проверялась
(в каталоге API только PDF).

### 2. Hinge / `FoldingFeature` — не используется

`WindowInfoTracker`/`WindowLayoutInfo` не подключены. Нужно только для двухстраничного режима
читалки (не размещать текст поперёк сгиба / режим tabletop). Заводить, когда появится потребитель.

### 3. Двухстраничный режим читалки — не реализован

Зависит от п. 1 и от доработки `ScrollWidget`/`PagerWidget`.

### 4. Predictive back (Android 16+)

Нужна ручная проверка жестов читалки у краёв экрана (см. техдолг).

## Чек-лист ручной проверки на foldable/эмуляторе

Эмуляторы: Resizable (Experimental) или Pixel Fold / 7 Pro Fold (AVD).

- [ ] Fold → unfold на каждом из 4 root-экранов: навигация переключается Bottom ↔ Rail без потери
      текущей вкладки и скролла.
- [ ] Wiki / избранное / закладки: в Expanded видны две панели; при складывании выбранный элемент
      не теряется, при раскладывании — не падает.
- [ ] Закладки: свайп-удаление заметки срабатывает в Compact, Medium и Expanded (порог от ширины
      карточки).
- [ ] Split-screen (1/2 и 1/3 экрана): форм-фактор следует размеру окна.
- [x] Читалка: fold/unfold во время чтения (текст и PDF) — после unfold должна открыться та же
      страница. *Проверено 2026-12-04 на Pixel Fold AVD (API 35, `SV_Fold`): PDF — 4/137 до fold,
      4/137 после unfold; в logcat подтверждён relaunch MainActivity. Повторное открытие книги
      после выхода — тоже 4/137. Modo-стек (карточка книги) переживает fold/unfold.*
- [ ] Ссылки в раскрывающемся тексте (`ExpandingText`) — клик открывает ссылку (переписан Linkify).
- [ ] Смена темы при развёрнутом экране (Xiaomi/MIUI-фикс в `SVAPPTheme` не сломан).
