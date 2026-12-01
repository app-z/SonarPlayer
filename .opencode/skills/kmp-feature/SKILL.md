---
name: kmp-feature
description: Создает новую вертикальную фичу в Kotlin Multiplatform проекте по стандартам Clean Architecture (Domain, Data, Presentation, Compose UI и регистрация в Koin). Использовать при запросах на создание нового экрана, модуля или функциональности.
---

# Инструкция по созданию KMP-фичи

При получении задачи на создание новой фичи `<FeatureName>` (например, `Chat`, `Profile`, `Auth`), создай все слои строго в указанном порядке:

## Шаг 1: Domain Layer (`domain/`)
1. Создай доменную модель `<FeatureName>Item.kt` в `domain/model/`.
2. Создай интерфейс `<FeatureName>Repository.kt` в `domain/repository/`, возвращающий `Result<T>` или `Flow<T>`.
3. Создай UseCase (например, `Get<FeatureName>UseCase.kt`) в `domain/usecase/` с оператором `invoke()`.

## Шаг 2: Data Layer (`data/`)
1. Создай DTO-модель `<FeatureName>Dto.kt` в `data/remote/dto/` с `@Serializable` и extension-функцией `fun <FeatureName>Dto.toDomain()`.
2. Создай API-клиент `<FeatureName>Api.kt` в `data/remote/api/` на базе Ktor `HttpClient`.
3. Создай реализацию `<FeatureName>RepositoryImpl.kt` в `data/repository/` с обработкой `CancellationException` (пробрасывать дальше) и сетевых ошибок.

## Шаг 3: Presentation Layer (`presentation/feature/<feature_name>/`)
1. Создай контракт `<FeatureName>Contract.kt`, содержащий:
    - `data class <FeatureName>UiState(val isLoading: Boolean = false, val data: ..., val error: String? = null)`
    - `sealed interface <FeatureName>Event` (действия пользователя)
    - `sealed interface <FeatureName>Effect` (разовые события: навигация, тосты)
2. Создай `<FeatureName>ViewModel.kt`, наследующийся от `androidx.lifecycle.ViewModel`, с `StateFlow` для стейта и методом `onEvent(event)`.
3. Создай `<FeatureName>Screen.kt`:
    - `fun <FeatureName>Route(viewModel: <FeatureName>ViewModel = koinViewModel())` — подписка на стейт.
    - `fun <FeatureName>Screen(state: <FeatureName>UiState, onEvent: (<FeatureName>Event) -> Unit)` — чистая верстка на Compose Material 3 (учитывай состояния `isLoading`, `error` и пустой список).

## Шаг 4: Dependency Injection (`di/`)
1. Создай или обнови `<FeatureName>Module.kt`:
   ```kotlin
   val <featureName>Module = module {
       singleOf(::<FeatureName>Api)
       singleOf(::<FeatureName>RepositoryImpl) bind <FeatureName>Repository::class
       factoryOf(::Get<FeatureName>UseCase)
       viewModelOf(::<FeatureName>ViewModel)
   }
   ```
2. Подключи модуль в общий список модулей приложения (`appModule`).

## Шаг 5: Проверка
Запусти `./gradlew assembleDebug` и убедись, что код компилируется без ошибок.
