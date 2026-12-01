mkdir -p ~/.config/opencode/skills/figma-to-compose

cat << 'EOF' > ~/.config/opencode/skills/figma-to-compose/SKILL.md
---
name: figma-to-compose
description: Извлекает дизайн-токены (цвета, отступы, скругления, типографику) и структуру компонентов из макета Figma через MCP и генерирует код на Compose Multiplatform (Material 3). Использовать при передаче ссылки на Figma (://figma.com...).
---

# Перенос дизайна из Figma в Compose Multiplatform

При получении ссылки на экран или компонент из Figma выполни шаги строго по порядку:

## Шаг 1. Получение данных из Figma MCP
1. Извлеки `fileKey` и `nodeId` из переданной ссылки (замени `-` на `:` в `nodeId`, если требует инструмент MCP).
2. Вызови инструмент получения узла Figma (`get_figma_data`), передав конкретный `nodeId`, чтобы не перегружать контекст всем файлом.
3. Проанализируй дерево слоёв: определи иерархию контейнеров (`Auto Layout` горизонтальный -> `Row`, вертикальный -> `Column`, наложение -> `Box`), отступы (`padding`, `itemSpacing` -> `Arrangement.spacedBy`), цвета, радиусы скругления и текстовые стили.

## Шаг 2. Обновление дизайн-системы (Theme & Colors)
Если в макете есть новые цвета или задача включает настройку темы:
1. Выпиши основные HEX-цвета из макета и сопоставь их с ролями Material 3 (`primary`, `onPrimary`, `secondary`, `background`, `surface`, `surfaceVariant`, `onSurface`, `outline`).
2. Обнови или создай `core/ui/theme/Color.kt` (цвета в формате `Color(0xFF...)`) и `Theme.kt` (`LightColorScheme` / `DarkColorScheme`).
3. Не хардкодь HEX-цвета напрямую внутри экранов — используй `MaterialTheme.colorScheme.*`.

## Шаг 3. Генерация Compose UI (`commonMain`)
1. Соблюдай правила архитектуры из `AGENTS.md`:
    - Разделяй экран на stateful `<Feature>Route` (работа с `ViewModel`) и stateless `<Feature>Screen(state: <Feature>UiState, onEvent: (<Feature>Event) -> Unit)`.
    - Для списков используй `LazyColumn` / `LazyRow` вместо `Column` с циклом.
    - Для отступов и размеров используй `.dp`, для шрифтов — `.sp`.
2. Если в макете используются иконки:
    - Подбери стандартные аналоги из `androidx.compose.material.icons.Icons.Rounded` / `Outlined` (или `vectorResource`, если иконка кастомная).
3. Добавь `@Preview` (или `org.jetbrains.compose.ui.tooling.preview.Preview`) для быстрой проверки вёрстки.

## Шаг 4. Проверка компиляции
Запусти `./gradlew compileDebugKotlinAndroid --console=plain -q` и убедись, что сгенерированный UI-код компилируется без ошибок.
EOF
