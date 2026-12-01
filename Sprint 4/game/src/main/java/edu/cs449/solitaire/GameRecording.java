package edu.cs449.solitaire;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import edu.cs449.solitaire.SolitaireGame.State;
import edu.cs449.solitaire.SolitaireGame.Move;
import edu.cs449.solitaire.SolitaireGame.Position;

/** Human-readable text recording containing every visible board state. */
public final class GameRecording {
  private static final String HEADER = "PEG_SOLITAIRE_BRAINVITA_RECORDING_V1";
  private static final Pattern MOVE_ACTION = Pattern.compile(
      "(MOVE|AUTO_MOVE) (-?\\d+),(-?\\d+) TO (-?\\d+),(-?\\d+)");

  public record Frame(String action, State state) {
    public Frame {
      Objects.requireNonNull(action);
      Objects.requireNonNull(state);
      if (action.isBlank() || action.contains("|") || action.contains("\n")) {
        throw new IllegalArgumentException("Recording action must be one line without '|'.");
      }
    }
  }

  private final String shapeName;
  private final int size;
  private final GameMode mode;
  private final List<Frame> frames = new ArrayList<>();

  public GameRecording(BoardShape shape, int size, GameMode mode, SolitaireGame initialGame) {
    this(shape.toString(), size, mode);
    addFrame("START", initialGame);
  }

  private GameRecording(String shapeName, int size, GameMode mode) {
    this.shapeName = Objects.requireNonNull(shapeName);
    this.mode = Objects.requireNonNull(mode);
    BoardShape.fromName(shapeName);
    if (size != 7 && size != 9) {
      throw new IllegalArgumentException("Recorded board size must be 7 or 9.");
    }
    this.size = size;
  }

  public String shapeName() {
    return shapeName;
  }

  public int size() {
    return size;
  }

  public GameMode mode() {
    return mode;
  }

  public List<Frame> frames() {
    return List.copyOf(frames);
  }

  public void addFrame(String action, SolitaireGame game) {
    Objects.requireNonNull(game);
    if (game.size() != size || !game.shape().toString().equals(shapeName)) {
      throw new IllegalArgumentException("Recorded frame does not match the selected board.");
    }
    addValidatedFrame(new Frame(action, game.state()));
  }

  public SolitaireGame gameAt(int frameIndex) {
    Frame frame = frames.get(frameIndex);
    SolitaireGame replay = new SolitaireGame(BoardShape.fromName(shapeName), size);
    replay.restore(frame.state());
    return replay;
  }

  /** True when the final recorded frame is a terminal game position. */
  public boolean isComplete() {
    return !frames.isEmpty() && gameAt(frames.size() - 1).isOver();
  }

  public void save(Path path) throws IOException {
    Objects.requireNonNull(path);
    List<String> lines = new ArrayList<>();
    lines.add(HEADER);
    lines.add("shape=" + shapeName);
    lines.add("size=" + size);
    lines.add("mode=" + mode.name());
    for (Frame frame : frames) {
      lines.add("FRAME|" + frame.action() + "|" + frame.state().moveCount() + "|"
          + String.join("/", frame.state().rows()));
    }
    Files.write(path, lines, StandardCharsets.UTF_8);
  }

  public static GameRecording load(Path path) throws IOException {
    Objects.requireNonNull(path);
    List<String> lines = Files.readAllLines(path, StandardCharsets.UTF_8);
    if (lines.size() < 5 || !HEADER.equals(lines.get(0))) {
      throw new IOException("This is not a Sprint 4 Peg Solitaire recording.");
    }
    try {
      String shape = value(lines.get(1), "shape=");
      int size = Integer.parseInt(value(lines.get(2), "size="));
      GameMode mode = GameMode.valueOf(value(lines.get(3), "mode="));
      GameRecording recording = new GameRecording(shape, size, mode);
      for (int index = 4; index < lines.size(); index++) {
        String[] parts = lines.get(index).split("\\|", 4);
        if (parts.length != 4 || !"FRAME".equals(parts[0])) {
          throw new IllegalArgumentException("Invalid frame line.");
        }
        int moves = Integer.parseInt(parts[2]);
        List<String> rows = List.of(parts[3].split("/", -1));
        State state = new State(rows, moves);
        SolitaireGame validation = new SolitaireGame(BoardShape.fromName(shape), size);
        validation.restore(state);
        recording.addValidatedFrame(new Frame(parts[1], state));
      }
      if (recording.frames.isEmpty()) {
        throw new IllegalArgumentException("Recording contains no frames.");
      }
      return recording;
    } catch (IllegalArgumentException exception) {
      throw new IOException("Invalid Peg Solitaire recording: " + exception.getMessage(), exception);
    }
  }

  private static String value(String line, String prefix) {
    if (!line.startsWith(prefix) || line.length() == prefix.length()) {
      throw new IllegalArgumentException("Missing " + prefix.substring(0, prefix.length() - 1));
    }
    return line.substring(prefix.length());
  }

  private void addValidatedFrame(Frame frame) {
    validateState(frame.state());
    if (frames.isEmpty()) {
      if (!"START".equals(frame.action())) {
        throw new IllegalArgumentException("The first frame must be START.");
      }
      SolitaireGame initial = new SolitaireGame(BoardShape.fromName(shapeName), size);
      if (!initial.state().equals(frame.state())) {
        throw new IllegalArgumentException("The START frame is not a new game board.");
      }
    } else {
      validateTransition(frames.get(frames.size() - 1), frame);
    }
    frames.add(frame);
  }

  private void validateState(State state) {
    SolitaireGame validation = new SolitaireGame(BoardShape.fromName(shapeName), size);
    validation.restore(state);
  }

  private void validateTransition(Frame previous, Frame current) {
    SolitaireGame before = new SolitaireGame(BoardShape.fromName(shapeName), size);
    before.restore(previous.state());
    if (before.isOver()) {
      throw new IllegalArgumentException("A recording cannot continue after the game is over.");
    }

    if ("RANDOMIZE".equals(current.action())) {
      if (mode != GameMode.MANUAL) {
        throw new IllegalArgumentException("Only a manual game may contain RANDOMIZE frames.");
      }
      SolitaireGame after = new SolitaireGame(BoardShape.fromName(shapeName), size);
      after.restore(current.state());
      if (after.moveCount() != before.moveCount() || after.pegCount() != before.pegCount()) {
        throw new IllegalArgumentException(
            "RANDOMIZE must preserve the peg count and move count.");
      }
      return;
    }

    Matcher matcher = MOVE_ACTION.matcher(current.action());
    if (!matcher.matches()) {
      throw new IllegalArgumentException("Unknown recording action: " + current.action());
    }
    String expectedAction = mode == GameMode.MANUAL ? "MOVE" : "AUTO_MOVE";
    if (!expectedAction.equals(matcher.group(1))) {
      throw new IllegalArgumentException("The move action does not match the recorded game mode.");
    }
    Move move = new Move(
        new Position(Integer.parseInt(matcher.group(2)), Integer.parseInt(matcher.group(3))),
        new Position(Integer.parseInt(matcher.group(4)), Integer.parseInt(matcher.group(5))));
    if (!before.move(move) || !before.state().equals(current.state())) {
      throw new IllegalArgumentException(
          "A recorded move does not produce its following board state.");
    }
  }
}
