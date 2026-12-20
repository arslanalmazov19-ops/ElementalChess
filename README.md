# ElementalChess

ElementalChess v4.0 is a local two-player JavaFX desktop game. The main menu has direct entry to Classic Chess and Elemental Chess. The Elemental mode adds six elemental abilities, mana, and timed effects to the shared chess rules.

## Play and settings

- Select a piece and destination with the mouse, or drag a piece directly. Right-click marks a square, and right-drag draws a Pixel Arrow. **Esc** clears annotations and cancels a pending action.
- In Elemental Chess, **Q** or **Cast Ability** starts targeting. Press **Q** again or **Esc** to cancel before committing. The ability panel displays the available targets or follow-up actions, current cost, and actual cooldown.
- Use Settings from the main menu or after a match to choose Russian or English, show or hide legal move dots, and select one of six board themes. Apply saves the choices locally. Back discards any unapplied edits.
- The game confirms draw offers and resignations in the match panel. Match results offer a same-mode rematch, the main menu, and settings.

## Build and run

Set `JAVA_HOME` to JDK 21 and check it with `mvn -version`. From the repository root:

```powershell
mvn clean verify
mvn -DskipTests install
mvn -pl elementalchess-app javafx:run
```

The installation command reuses the verified build without repeating its test suite. Themes, fonts, and piece art load locally from application resources.

## Architecture and documentation

`elementalchess-engine` owns chess rules, legal actions, outcome evaluation, and immutable game snapshots. `elementalchess-app` owns the JavaFX views, local preferences, input, and animation.

[Requirements v4.0](docs/SRS_v4.0.md) · [Rules baseline v3.2](docs/SRS_v3.2.md) · [System design](docs/SDD.md) · [Test plan](docs/TestPlan.md) · [Development workflow](AGENTS.md) · [Deferred work](docs/balance-backlog.md)
