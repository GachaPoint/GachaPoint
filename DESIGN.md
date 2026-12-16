# GachaPoint Design System

## Карточные BottomSheet-шторки (Card BottomSheet)

Единый стандарт оформления модальных шторок в приложении:

### 1. Контейнер карточки
- **Тема диалога:** `R.style.ThemeOverlay_GachaPoint_BottomSheetDialog` (сброс системного скругления через `Widget.GachaPoint.BottomSheet.Modal`, поддержка прозрачного фона для карточного контейнера при необходимости).
- **Корневая карточка (`MaterialCardView`):**
  - `app:cardBackgroundColor="@color/sheet_card_background"`
  - `app:cardCornerRadius="16dp"`
  - `app:strokeWidth="1dp"`
  - `app:strokeColor="@color/card_stroke"`
  - `app:cardElevation="0dp"`
  - Внешние отступы карточки или внутренний `paddingHorizontal="20dp"`, `paddingTop="12dp"`, `paddingBottom="24dp"`.
- **Раскрытие:** при открытии переводить `BottomSheetBehavior` в `STATE_EXPANDED` и включать `setSkipCollapsed(true)`.

### 2. Драг-хэндл
- Размер: `36dp × 4dp` (`@dimen/sheet_drag_handle_width` × `@dimen/sheet_drag_handle_height` в `values/dimens.xml`, центрирован по горизонтали).
- Фон: `@drawable/sheet_drag_handle`.
- Отступ снизу: `12dp` (`@dimen/sheet_drag_handle_margin_bottom`).

### 3. Шапка шторки и кнопка закрытия
- Заголовок: `fontFamily="@font/genshin_font"`, `textSize="18sp"`, `textStyle="bold"`, `textColor="@color/text"`.
- Справа в шапке (при наличии кнопки закрытия): круглая кнопка закрытия `32dp × 32dp` (`cornerRadius="16dp"` или `CircleShape`), выровнена по центру вертикально с заголовком, с `contentDescription`.

### 4. Основная кнопка действия (CTA) и клавиатура (`WindowInsets.ime()`)
- Высота основной CTA-кнопки: `52dp` (`layout_height="52dp"`).
- Стили кнопок:
  - Основная акцентная: `style="@style/Button.GachaPoint.Tonal"` (либо `Widget.Material3.Button` с `@color/accent` и `cornerRadius="12dp"`).
  - Вторичная / контурная: `style="@style/Button.GachaPoint.Outlined"`.
- **Учёт клавиатуры:** для шторок с полями ввода обязательно вызывать `BottomSheetHelper.applyImeInsets(dialog, sheetView)` (использует `WindowCompat.setDecorFitsSystemWindows(window, false)` и `WindowInsetsCompat.Type.ime()`), чтобы контент и CTA-кнопка корректно поднимались над экранной клавиатурой.
