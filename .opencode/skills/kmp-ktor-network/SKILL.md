---
name: kmp-ktor-network
description: Создает сетевые клиенты, DTO-модели и репозитории на базе Ktor Client и Kotlinx Serialization в KMP (включая REST-запросы и SSE-стриминг). Использовать при интеграции внешнего API.
---

# Стандарты сетевого слоя на Ktor (KMP)

## Правила реализации
1. **DTO и сериализация**:
    - Все модели в `data/remote/dto/` помечай `@Serializable`, для полей JSON используй `@SerialName("...")`.
    - Все поля DTO должны иметь значения по умолчанию (`= null` или `= ""`), чтобы изменение контракта API не ломало парсинг.
    - Для каждого DTO пиши extension-маппер `fun SomeDto.toDomain(): SomeModel`.

2. **Обработка HTTP-ошибок**:
    - Перед чтением тела ответа или стрима всегда проверяй `if (!response.status.isSuccess())`.
    - При статусе >= 400 читай тело через `response.bodyAsText()`, парси структуру ошибки API и возвращай осмысленное сообщение.

3. **SSE-стриминг (`Flow<StreamEvent>`)**:
    - Используй `client.preparePost(...) { ... }.execute { response -> ... }` и `response.bodyAsChannel()`.
    - Читай построчно через `channel.readLine()`, обрабатывая префикс `data: ` и маркер `[DONE]`.
    - Внутри `catch (e: Exception)` **обязательно** первой строкой пиши `if (e is CancellationException) throw e`, чтобы не сломать отмену корутин во ViewModel.

4. **Изоляция**:
    - Сетевой клиент не должен знать об Android Context или UI-состояниях. Ключи API передавай через конструктор или интерфейс `ApiKeyProvider`.
