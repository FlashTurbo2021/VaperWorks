package com.createfly.vaporworks.clientonly;

import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.Set;

final class RelayRoute {
    static final String BACKUP = "https://max.169.40.37.218.sslip.io/api";
    private static final Duration TIMEOUT = Duration.ofSeconds(8);
    private static final long BACKUP_DURATION = Duration.ofMinutes(2).toNanos();

    private final URI primary;
    private final URI backup;
    private long backupSince;
    private boolean usingBackup;

    RelayRoute(String primary, String backup) {
        this.primary = endpoint(primary);
        URI alternate = endpoint(backup);
        this.backup = this.primary == null || this.primary.equals(alternate) ? null : alternate;
    }

    private static URI endpoint(String value) {
        if (value.isEmpty()) return null;
        URI uri = URI.create(value);
        String host = uri.getHost();
        boolean secure = "https".equals(uri.getScheme());
        boolean local = "http".equals(uri.getScheme()) && host != null
            && Set.of("localhost", "127.0.0.1", "[::1]").contains(host);
        if (host == null || uri.getUserInfo() != null || uri.getQuery() != null
                || uri.getFragment() != null || !(secure || local)) {
            throw new IllegalArgumentException("Нужен HTTPS URL; HTTP разрешён только localhost");
        }
        return uri;
    }

    record Reply(HttpResponse<String> response, boolean backup) {}

    Reply send(HttpClient client, String envelope) throws IOException, InterruptedException {
        boolean preferBackup = usingBackup && System.nanoTime() - backupSince < BACKUP_DURATION;
        if (!preferBackup) usingBackup = false;
        URI first = preferBackup ? backup : primary;
        URI second = preferBackup ? primary : backup;
        HttpResponse<String> response;
        try {
            response = send(client, first, envelope, second != null ? client.connectTimeout().orElse(TIMEOUT) : TIMEOUT);
        } catch (IOException error) {
            if (second == null) throw error;
            return complete(send(client, second, envelope, TIMEOUT), !preferBackup);
        }
        if (second != null && switch (response.statusCode()) {
            case 403, 404, 408, 421, 451, 502, 503, 504, 520, 521, 522, 523, 524, 525, 526 -> true;
            default -> false;
        }) {
            return complete(send(client, second, envelope, TIMEOUT), !preferBackup);
        }
        return complete(response, preferBackup);
    }

    private Reply complete(HttpResponse<String> response, boolean fromBackup) {
        if (response.statusCode() == 200) {
            if (fromBackup && !usingBackup) backupSince = System.nanoTime();
            usingBackup = fromBackup;
        }
        return new Reply(response, fromBackup);
    }

    private static HttpResponse<String> send(HttpClient client, URI uri, String envelope, Duration timeout)
            throws IOException, InterruptedException {
        var request = HttpRequest.newBuilder(uri).timeout(timeout)
            .header("Content-Type", "application/json")
            .POST(HttpRequest.BodyPublishers.ofString(envelope)).build();
        return client.send(request, HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8));
    }
}
