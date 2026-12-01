package edu.cs449.solitaire;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Random;

/** Creates the three complete text recordings used in the Sprint 4 demonstration. */
public final class SampleRecordingGenerator {
  private SampleRecordingGenerator() {}

  public static void main(String[] arguments) throws IOException {
    Path output = arguments.length == 0 ? Path.of("sample-recordings") : Path.of(arguments[0]);
    Files.createDirectories(output);

    ManualGameSession manual = new ManualGameSession(new BoardShape.English(), 7, true);
    finishManualGame(manual);
    manual.recording().orElseThrow().save(output.resolve("manual-no-randomization.txt"));

    ManualGameSession randomized = new ManualGameSession(new BoardShape.English(), 7, true);
    finishManualGameWithRandomization(randomized);
    randomized.recording().orElseThrow().save(output.resolve("manual-with-randomization.txt"));

    AutomatedGameSession automated = new AutomatedGameSession(
        new BoardShape.English(), 7, true);
    automated.playToEnd(new Random(449));
    automated.recording().orElseThrow().save(output.resolve("automated.txt"));
  }

  private static void finishManualGame(ManualGameSession session) {
    while (!session.game().isOver()) {
      session.move(session.game().legalMoves().get(0));
    }
  }

  private static void finishManualGameWithRandomization(ManualGameSession session) {
    Random random = new Random(449);
    int randomizations = 0;
    while (!session.game().isOver()) {
      int nextRandomizeAfterMove = randomizations == 0 ? 1 : 3;
      if (randomizations < 2 && session.game().moveCount() >= nextRandomizeAfterMove) {
        session.randomize(random);
        randomizations++;
      } else {
        session.move(session.game().legalMoves().get(0));
      }
    }
    if (randomizations != 2) {
      throw new IllegalStateException("The sample game did not reach both randomizations.");
    }
  }
}
