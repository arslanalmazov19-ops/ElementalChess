# ElementalChess — отложенные идеи развития

Статус всех идей ниже — отложены, для активного игрового процесса не утверждены.

## Интерфейс и оформление

- Исследовать визуальный редизайн с умеренно детализированным пиксель-артом в стиле Dark Fantasy. Наброски предварительные и окончательно не утверждены.
- Подготовить новые ассеты шахматных фигур, рассмотреть главное меню, настройки и улучшения игрового интерфейса. Текущая сборка использует существующие фигуры, игровой экран и диалог «Новая партия».

## Игровые эксперименты

- **Extended Freeze.** Рассмотреть заморозку на два хода соперника вместо одного при совместном тестировании с Thermal Wave.
- **Thermal Wave.** Сравнить волну вокруг клетки назначения Fire Dash и отдельное применение на месте. Возможная область — четыре ортогональные соседние клетки. Разморозка может действовать на обе стороны. Self Thaw на месте по-прежнему затрагивает только саму пешку.
- **Elemental endgame cinematics.** Рассмотреть короткие отдельные сцены для мата, пата, повторения и сдачи. В сцене мата выбирать действительно шахующую фигуру или нейтральное завершение при вскрытом либо двойном шахе. Визуальная сцена не изменяет состояние доски и не удаляет короля.

## Дополнительные функции

- Музыка и звуковые эффекты.
- Многопользовательские комнаты и сетевая синхронизация.
- Шахматные часы и контроль времени.
- Противник под управлением ИИ.
- Локальное сохранение и загрузка партий.

## Deferred v4 design proposals

- **FUT-01 — Story / Campaign Mode.** Consider an untimed single-player story mode with optional reduced animations. Skipping animation would preserve outcomes, legality, and progression. Narrative and campaign rules require separate approval.
- **FUT-02 — Optional Interactive Tutorial.** Consider a menu entry for training with the existing abilities on a small board. Guidance would be confined to training.
- **FUT-03 — Cinematic Game Finishes.** Explore optional piece-specific mate and stalemate sequences, preserving the engine result and the pace of local matches. The exact presentation requires separate approval.
