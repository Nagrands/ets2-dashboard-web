package ets2painelweb.setup;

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

    public enum Status { AVAILABLE, CURRENT, UNKNOWN_VERSION, FAILED }
    public record Result(Status status, String version) {}

    private ReleaseCheck() {}

    public static Result latest() throws IOException, InterruptedException {
        return request(API, AppConfig.version());
    }

    static Result request(URI api, String installed) throws IOException, InterruptedException {
        HttpRequest request = HttpRequest.newBuilder(api).timeout(Duration.ofSeconds(10))
                .header("Accept", "application/vnd.github+json")
                .header("User-Agent", "ETS2-Dashboard-Web").GET().build();
        try (HttpClient client = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(5)).build()) {
            var response = client.send(request, HttpResponse.BodyHandlers.ofByteArray());
            if (response.statusCode() != 200) return new Result(Status.FAILED, "");
            var release = new ObjectMapper().readTree(response.body());
            if (release.path("draft").asBoolean() || release.path("prerelease").asBoolean()
                    || !release.path("tag_name").isTextual()) return new Result(Status.FAILED, "");
            return compare(installed, release.path("tag_name").textValue());
        }
    }

    static Result compare(String installed, String tag) {
        var local = VERSION.matcher(installed);
        var remote = VERSION.matcher(tag);
        if (!remote.matches() || !local.matches()) return new Result(Status.UNKNOWN_VERSION, "");
        String version = String.join(".", remote.group(1), remote.group(2), remote.group(3));
        for (int i = 1; i <= 3; i++) {
            int diff = Integer.compare(Integer.parseInt(remote.group(i)), Integer.parseInt(local.group(i)));
            if (diff != 0) return new Result(diff > 0 ? Status.AVAILABLE : Status.CURRENT, version);
        }
        return new Result(Status.CURRENT, version);
    }
}
