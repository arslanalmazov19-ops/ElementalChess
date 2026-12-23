# ElementalChess — отложенные идеи развития

Статус всех идей ниже — отложены, для активного игрового процесса не утверждены.

Функциональность Capstone M4 зафиксирована в v1.0.1. Статус проверок и сдачи отражён в [итоговой матрице требований](CAPSTONE_M4_CHECKLIST.md).

## Интерфейс и оформление

- Утверждённые ресурсы описаны в [SRS v4.0](SRS_v4.0.md), архив и вход — в [исходных требованиях Capstone](SRS_v4.1_Capstone.md), текущее меню и настройки — в [SRS v4.2](SRS_v4.2_Capstone.md).

## Игровые эксперименты

- **Extended Freeze.** Рассмотреть заморозку на два хода соперника вместо одного при совместном тестировании с Thermal Wave.
- **Thermal Wave.** Сравнить волну вокруг клетки назначения Fire Dash и отдельное применение на месте. Возможная область — четыре ортогональные соседние клетки. Разморозка может действовать на обе стороны. Self Thaw на месте по-прежнему затрагивает только саму пешку.
- **Elemental endgame cinematics.** Рассмотреть короткие отдельные сцены для мата, пата, повторения и сдачи. В сцене мата выбирать действительно шахующую фигуру или нейтральное завершение при вскрытом либо двойном шахе. Визуальная сцена не изменяет состояние доски и не удаляет короля.

## Дополнительные функции

- Музыка и звуковые эффекты.
- Многопользовательские комнаты и сетевая синхронизация. Пункт скрыт в меню Capstone до появления сетевого режима.
- Подбор соперников, сетевые аккаунты, рейтинги и автоматические обновления.
- Шахматные часы и контроль времени.
- Противник под управлением ИИ.
- Сохранение и возобновление незавершённой партии.

## Deferred v4 design proposals

- **FUT-01 — Story / Campaign Mode.** Consider an untimed single-player story mode with optional reduced animations. Skipping animation would preserve outcomes, legality, and progression. Narrative and campaign rules require separate approval.
- **FUT-02 — Optional Interactive Tutorial.** Consider a menu entry for training with the existing abilities on a small board. Guidance would be confined to training.
- **FUT-03 — Cinematic Game Finishes.** Explore optional piece-specific mate and stalemate sequences, preserving the engine result and the pace of local matches. The exact presentation requires separate approval.
