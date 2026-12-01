# Project Rules & Architecture Guidelines

## 1. Tech Stack & Dependencies
- **Language**: Kotlin 2.x (Kotlin Multiplatform)
- **UI**: Compose Multiplatform (Material 3)
- **Dependency Injection**: Koin (Koin Annotations или классический DSL)
- **Networking**: Ktor Client (`io.ktor`) + `kotlinx.serialization` (JSON)
- **Async**: Kotlin Coroutines & Flow
- **Navigation**: Decompose или JetBrains Compose Navigation (`org.jetbrains.androidx.navigation`)
- **Build System**: Gradle Kotlin DSL (`*.gradle.kts`) с обязательным использованием Version Catalog (`gradle/libs.versions.toml`).

## 2. Architecture (Clean Architecture + MVI/MVVM)
Проект разделен на слои внутри `composeApp/src/commonMain/kotlin/...`:
1. **`domain/`**:
    - Чистый Kotlin без зависимостей от Android, UI, Ktor и библиотек сериализации.
    - Содержит `model/` (доменные сущности), `repository/` (интерфейсы репозиториев) и `usecase/` (бизнес-логика).
2. **`data/`**:
    - Реализации репозиториев (`repository/`).
    - Сетевые клиенты и DTO (`remote/dto/`, `remote/api/`). Все DTO должны иметь аннотацию `@Serializable` и мапперы `toDomain()`.
    - Локальное хранилище (`local/`).
3. **`presentation/`**:
    - Фичи, разбитые по экранам (`feature/<feature_name>/`).
    - State-менеджмент через `ViewModel` (`StateFlow<UiState>`, `Channel<UiEffect>`).
    - Composable-экраны (разделять на stateful `FeatureRoute` и stateless `FeatureScreen`).

## 3. Strict Prohibitions (Что делать ЗАПРЕЩЕНО)
- НЕ использовать Java-специфичные библиотеки в `commonMain` (Retrofit, Gson, Moshi, Hilt, Room без KMP-поддержки).
- НЕ хардкодить версии библиотек в `build.gradle.kts` — добавлять их только в `gradle/libs.versions.toml`.
- НЕ оставлять заглушки `TODO()` в бизнес-логике при генерации фичи.
- НЕ пробрасывать исключения сети напрямую в UI — оборачивать ответы в `Result<T>` или sealed-интерфейс `NetworkResult`.

## 4. Verification Workflow
После создания или изменения файлов обязательно:
1. Проверить корректность импортов и синтаксиса.
2. Запустить `./gradlew compileKotlinMetadata` или `./gradlew assembleDebug`, чтобы убедиться в отсутствии ошибок компиляции.
3. Если сборка упала — прочитать лог ошибки и исправить код до полного прохождения билда.
