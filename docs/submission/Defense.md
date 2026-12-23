# Defense and live demonstration

Show the username menu when explaining logout. Open Settings > Data when demonstrating the backup and restore actions.

Use the [presentation](ElementalChess-Capstone.pdf) and keep the installed app open on a disposable profile. Allow about nine minutes for the slides and live transitions. Keep the last minute for a brief restore recap before questions.

## Questions to practice

- **Why PBKDF2 for login?** The app needs to verify a password against a stored result. A random salt makes equal passwords produce different verification records. The work factor slows guesses.
- **Why does the archive use encryption?** The authorized user needs to read notes and analysis again. AES-GCM decrypts those values and checks their integrity. A random IV is generated for each encryption. Associated data binds a ciphertext to the user, match and field.
- **Where does the key live?** Login derives the key from the password and the independently stored key salt. `Session.close()` invalidates the capability and zeros the app's key byte buffer. Provider internals and immutable JVM strings have lifetimes managed by the JVM.
- **What does a placeholder do?** The driver binds the username or filter value in a prepared statement. Changes to a search should preserve the owner condition and add another parameter for the new value.
- **Why use LEFT JOIN?** A game may end before any move. LEFT JOIN keeps it in the result and counting a child value gives zero. The moves foreign key cascades on game deletion.
- **How can restore be safe?** The backup uses SQLite's snapshot API. Restore copies the file beside the active database, validates schema and integrity, then uses atomic replacement. The session is invalidated and login starts again.
- **How is chess kept independent?** The engine returns an immutable state and uses `java.base`. The app translates its action records to a database representation and renders views.

## Live change practice

Add an outcome filter to the archive. Start with the model and FXML controls, bind the new value in `GameArchive.list`, and adapt a test to show both the added filter and owner scope. Run the targeted archive test before showing the UI.
