# ElementalChess Capstone JPMS requirements

Version v1.0.2 implements §4.2 of the Capstone brief. The [v4.2 navigation specification](SRS_v4.2_Capstone.md), [v4.1 Capstone requirements](SRS_v4.1_Capstone.md) and [v3.2 gameplay rules](SRS_v3.2.md) remain in effect.

| ID | Acceptance criteria |
| --- | --- |
| JPMS-1 | The Java 25 Maven build compiles two named modules. The engine exports its API and model, depends on `java.base`, and encapsulates its rules and transition packages. |
| JPMS-2 | The JavaFX launcher starts on the module path. FXML has qualified access to its controllers and custom views. The archive table uses typed value factories. |
| JPMS-3 | SQLite JDBC 3.51.2.0 resolves as `org.xerial.sqlitejdbc` and registers its `java.sql.Driver` provider. Account creation, login, archive and backup work in the named application module. |
| JPMS-4 | The Windows EXE contains a runtime with the application, engine and dependencies linked as named modules. Both shortcuts work and the SQLite profile remains in the user's home. Upgrading the v1.0.1 installer preserves the account and archive, including both encrypted fields. |
| JPMS-5 | The approved appearance, localization and behavior from v1.0.1 carry through in both modes. The v1.0.0 and v1.0.1 release tags and assets are retained. |

[Design and module boundaries](SDD.md) · [Verification procedures](TestPlan.md) · [Requirements evidence](CAPSTONE_M4_CHECKLIST.md)
