package ets2painelweb.setup;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import ets2painelweb.config.AppConfig;

import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.util.regex.Pattern;

public final class ReleaseCheck {
    private static final String REPOSITORY = "Nagrands/ets2-dashboard-web";
    private static final URI API = URI.create("https://api.github.com/repos/" + REPOSITORY + "/releases/latest");
    public static final String PAGE = "https://github.com/" + REPOSITORY + "/releases/latest";
    // Match the numeric version embedded by the Windows packaging workflow.
    private static final Pattern VERSION = Pattern.compile("v?([0-9]{1,9})\\.([0-9]{1,9})\\.([0-9]{1,9})(?:[-+].+)?");

    private static final Pattern STABLE = Pattern.compile(
            "v?[0-9]{1,9}\\.[0-9]{1,9}\\.[0-9]{1,9}(?:\\+[a-zA-Z0-9-]+(?:\\.[a-zA-Z0-9-]+)*)?");
    private static final ObjectMapper JSON = new ObjectMapper();

    public enum Status { AVAILABLE, CURRENT, UNKNOWN_VERSION, FAILED }
    public record Result(Status status, String version, String tag) {
        public Result(Status status, String version) { this(status, version, ""); }

        public String page() {
            return tag.isEmpty() ? PAGE : "https://github.com/" + REPOSITORY + "/releases/tag/" + tag;
        }

        public boolean shouldNotify(String previous) {
            return status == Status.AVAILABLE && (previous == null || !STABLE.matcher(previous).matches()
                    || compare(previous, version).status() == Status.AVAILABLE);
        }
    }

    private ReleaseCheck() {}

    public static Result latest() throws IOException, InterruptedException {
        return request(API, AppConfig.version());
    }

    static Result request(URI api, String installed) throws IOException, InterruptedException {
        return request(api, installed, Duration.ofSeconds(10));
    }

    static Result request(URI api, String installed, Duration timeout) throws IOException, InterruptedException {
        try (HttpClient client = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(5)).build()) {
            JsonNode latest = fetch(client, api, timeout);
            if (!latest.path("tag_name").isTextual()) return new Result(Status.FAILED, "");
            if (stable(latest)) return compare(installed, latest.path("tag_name").textValue());

            // A prerelease tag can be published without GitHub's prerelease flag.
            JsonNode releases = fetch(client, api.resolve(api.getPath().replaceFirst("/latest$", "") + "?per_page=100"), timeout);
            Result best = null;
            if (releases.isArray()) {
                for (JsonNode release : releases) {
                    if (!stable(release)) continue;
                    String tag = release.path("tag_name").textValue();
                    if (best == null || compare(best.version(), tag).status() == Status.AVAILABLE)
                        best = compare(installed, tag);
                }
            }
            return best == null ? new Result(Status.FAILED, "") : best;
        }
    }

    private static boolean stable(JsonNode release) {
        return !release.path("draft").asBoolean() && !release.path("prerelease").asBoolean()
                && STABLE.matcher(release.path("tag_name").asText("")).matches();
    }

    private static JsonNode fetch(HttpClient client, URI api, Duration timeout) throws IOException, InterruptedException {
        HttpRequest request = HttpRequest.newBuilder(api).timeout(timeout)
                .header("Accept", "application/vnd.github+json")
                .header("User-Agent", "ETS2-Dashboard-Web").GET().build();
        var response = client.send(request, HttpResponse.BodyHandlers.ofByteArray());
        if (response.statusCode() != 200) return JSON.missingNode();
        return JSON.readTree(response.body());
    }

    static Result compare(String installed, String tag) {
        var local = VERSION.matcher(installed);
        var remote = VERSION.matcher(tag);
        if (!STABLE.matcher(tag).matches() || !remote.matches() || !local.matches()) return new Result(Status.UNKNOWN_VERSION, "");
        String version = String.join(".", remote.group(1), remote.group(2), remote.group(3));
        for (int i = 1; i <= 3; i++) {
            int diff = Integer.compare(Integer.parseInt(remote.group(i)), Integer.parseInt(local.group(i)));
            if (diff != 0) return new Result(diff > 0 ? Status.AVAILABLE : Status.CURRENT, version, tag);
        }
        return new Result(Status.CURRENT, version, tag);
    }
}
