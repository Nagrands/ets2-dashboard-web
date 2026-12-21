package ets2painelweb.web;

import java.nio.file.Path;
import java.util.List;

/** Desktop-only controls. Only Progress can be returned to a browser. */
public interface MapControl {
    record Progress(String stage, int processed, int total) {}
    record Snapshot(String state, Progress progress, Path game, Path folder, List<String> loaded,
                    List<String> failed, String reason, boolean queued) {}

    Snapshot snapshot();
    void rebuild(String gameFolder, String manual);
}
