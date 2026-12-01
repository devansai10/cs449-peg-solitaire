package edu.cs449.solitaire;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Random;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/** Official JUnit acceptance coverage for the six Sprint 4 demonstration cases. */
class Sprint4AcceptanceTest {
  @TempDir
  Path tempDirectory;

  @Test
  void completeManualGameWithoutRandomizationIsRecorded() {
    GameRecording recording = finishManualGame(false);

    assertTrue(recording.isComplete());
    assertEquals("START", recording.frames().get(0).action());
    assertTrue(recording.frames().stream().skip(1)
        .allMatch(frame -> frame.action().startsWith("MOVE ")));
    SolitaireGame finalGame = recording.gameAt(recording.frames().size() - 1);
    assertEquals(finalGame.moveCount() + 1, recording.frames().size());
    assertEquals(recording.gameAt(0).pegCount() - finalGame.pegCount(), finalGame.moveCount());
  }

  @Test
  void completeManualGameWithoutRandomizationIsReplayed() throws IOException {
    assertSavedReplayMatches(finishManualGame(false), "manual-no-randomization.txt");
  }

  @Test
  void completeManualGameWithSporadicRandomizationIsRecorded() {
    GameRecording recording = finishManualGame(true);

    assertTrue(recording.isComplete());
    assertEquals(2, recording.frames().stream()
        .filter(frame -> frame.action().equals("RANDOMIZE")).count());
    assertTrue(recording.frames().stream().anyMatch(frame -> frame.action().startsWith("MOVE ")));
  }

  @Test
  void completeManualGameWithSporadicRandomizationIsReplayed() throws IOException {
    assertSavedReplayMatches(finishManualGame(true), "manual-with-randomization.txt");
  }

  @Test
  void completeAutomatedGameIsRecorded() {
    GameRecording recording = finishAutomatedGame();

    assertTrue(recording.isComplete());
    assertEquals(GameMode.AUTOMATED, recording.mode());
    assertTrue(recording.frames().stream().skip(1)
        .allMatch(frame -> frame.action().startsWith("AUTO_MOVE ")));
    SolitaireGame finalGame = recording.gameAt(recording.frames().size() - 1);
    assertEquals(finalGame.moveCount() + 1, recording.frames().size());
    assertEquals(recording.gameAt(0).pegCount() - finalGame.pegCount(), finalGame.moveCount());
  }

  @Test
  void completeAutomatedGameIsReplayed() throws IOException {
    assertSavedReplayMatches(finishAutomatedGame(), "automated.txt");
  }

  @Test
  void replayRejectsARecordedMoveThatDoesNotProduceTheSavedBoard() throws IOException {
    GameRecording recording = finishManualGame(false);
    Path file = tempDirectory.resolve("corrupt-transition.txt");
    recording.save(file);
    List<String> lines = Files.readAllLines(file);
    lines.set(5, lines.get(5).replaceFirst("MOVE [^|]+", "MOVE 0,0 TO 0,2"));
    Files.write(file, lines);

    IOException failure = assertThrows(IOException.class, () -> GameRecording.load(file));
    assertTrue(failure.getMessage().contains("does not produce"));
  }

  @Test
  void replayRejectsMalformedOrIncompleteRecordingStructure() throws IOException {
    Path wrongHeader = tempDirectory.resolve("wrong-header.txt");
    Files.writeString(wrongHeader, "not a peg solitaire recording");
    assertThrows(IOException.class, () -> GameRecording.load(wrongHeader));

    Path noFrames = tempDirectory.resolve("no-frames.txt");
    Files.write(noFrames, List.of("PEG_SOLITAIRE_BRAINVITA_RECORDING_V1",
        "shape=English", "size=7", "mode=MANUAL"));
    assertThrows(IOException.class, () -> GameRecording.load(noFrames));
  }

  private GameRecording finishManualGame(boolean randomize) {
    ManualGameSession session = new ManualGameSession(new BoardShape.English(), 7, true);
    Random random = new Random(449);
    int randomizations = 0;
    while (!session.game().isOver()) {
      int threshold = randomizations == 0 ? 1 : 3;
      if (randomize && randomizations < 2 && session.game().moveCount() >= threshold) {
        assertTrue(session.randomize(random));
        randomizations++;
      } else {
        assertFalse(session.game().legalMoves().isEmpty());
        assertTrue(session.move(session.game().legalMoves().get(0)));
      }
    }
    assertEquals(randomize ? 2 : 0, randomizations);
    return session.recording().orElseThrow();
  }

  private GameRecording finishAutomatedGame() {
    AutomatedGameSession session = new AutomatedGameSession(
        new BoardShape.English(), 7, true);
    assertFalse(session.playToEnd(new Random(449)).isEmpty());
    assertTrue(session.game().isOver());
    return session.recording().orElseThrow();
  }

  private void assertSavedReplayMatches(GameRecording original, String fileName)
      throws IOException {
    Path file = tempDirectory.resolve(fileName);
    original.save(file);
    GameRecording replay = GameRecording.load(file);

    assertEquals(original.shapeName(), replay.shapeName());
    assertEquals(original.size(), replay.size());
    assertEquals(original.mode(), replay.mode());
    assertEquals(original.frames(), replay.frames());
    assertTrue(replay.isComplete());
    for (int index = 0; index < replay.frames().size(); index++) {
      assertEquals(original.gameAt(index).state(), replay.gameAt(index).state());
    }
    int finalFrame = replay.frames().size() - 1;
    assertEquals(original.gameAt(finalFrame).result(), replay.gameAt(finalFrame).result());
  }
}
