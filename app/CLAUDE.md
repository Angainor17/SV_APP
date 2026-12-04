# App Module

Главный модуль приложения.

## Обзор

Модуль `app` является точкой входа в приложение. Содержит Application класс и главную Activity.

## Основные компоненты

### SvApp

Application класс приложения:

```kotlin
class SvApp : Application() {
    override fun onCreate() {
        super.onCreate()
        // Инициализация DI, библиотек и т.д.
    }
}
```

### MainActivity

Главная Activity приложения (`BaseActivity` → `ComponentActivity`):

```kotlin
@AndroidEntryPoint
class MainActivity : BaseActivity() {
    // Modo: rememberRootScreen / StackNavModel
    // Разрешение POST_NOTIFICATIONS
    // Применение темы через SVAPPTheme
}
```

## Ответственности

- Инициализация DI (Hilt/Dagger)
- Настройка темы и UI
- Навигация между модулями
- Обработка deeplinks

## Структура файлов

```
app/src/main/kotlin/su/sv/app/
├── SvApp.kt               # Application: Hilt, BookReader, ThreeTen, Timber, push, фичефлаги, Coil, Tracer
├── MainActivity.kt        # Главная Activity (BaseActivity)
├── AppScreenTransition.kt # Анимации переходов между экранами
├── AppStackScreen.kt      # Корневой экран с Modo навигацией
└── push/                  # RuStore push: PushListenerService, PushLogger
```

## Зависимости

Модуль зависит от всех feature-модулей:

- `main` — навигация
- `news` — лента новостей
- `books` — каталог книг
- `wiki` — wiki-страница
- `info` — информация
- `bookreader` — чтение книг

## AndroidManifest

В манифесте определены:

- `SvApp` как Application класс
- `MainActivity` как главная Activity с `LAUNCHER` intent-filter
- Необходимые разрешения (permissions)
