# Peg Solitaire BrainVita Sprint 4

Java 21, Swing, Maven, and JUnit 5 implementation of the CS 449 Sprint 4 game.

## Start

```sh
mvn clean test
mvn package
java -jar target/peg-solitaire-brainvita-1.0-SNAPSHOT.jar
```

On macOS, `Play.command` performs the package and launch commands.

## Play

1. Choose English, Hexagon, or Diamond and size 7 or 9.
2. Choose Manual or Automated mode.
3. Select `Record this game` before `New Game` when a saved replay is needed.
4. Click `New Game` to apply the settings.
5. In Manual mode, select a peg and then a legal empty destination. Use
   `Randomize` whenever the current manual board should be rearranged.
6. In Automated mode, click `Autoplay` and the computer will make legal moves
   until the game is over.
7. Click `Save Recording` to write the current recorded frames to a text file.
8. Click `Replay Recording` to select a saved text file and animate its frames.

Randomization preserves the playable board, number of pegs, and move count.
Recordings preserve board type, size, game mode, action labels, move counts, and
every displayed board state. Loading validates every move and randomization
transition before any replay is shown.

Three complete demonstration recordings are in `../sample-recordings`. Regenerate
them after packaging with:

```sh
java -cp target/classes edu.cs449.solitaire.SampleRecordingGenerator ../sample-recordings
```

## Design

`SolitaireGame` owns the rules, board state, legal moves, randomization, and
snapshot validation. `GameSession` contains behavior common to all modes.
`ManualGameSession` accepts a player-selected move and permits randomization.
`AutomatedGameSession` selects a legal move using a supplied random generator.
`GameRecording` saves and validates the human-readable text format and restores
any recorded frame. `SolitaireApp` is only responsible for Swing interaction,
timers, file selection, and rendering.

## Tests

`Sprint4AcceptanceTest` covers all six required complete-game recording/replay
cases and two invalid-file cases. The earlier Sprint 2, Sprint 3, move, layout,
and rating tests remain in the suite. The verified official Maven result is 29
tests run, 0 failures, 0 errors, and 0 skipped tests.
