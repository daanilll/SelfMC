package selfmc.service;

import selfmc.i18n.I18n;
import selfmc.util.FileUtil;

import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.util.function.BooleanSupplier;
import java.util.function.Consumer;

public class DownloadService {
    private final HttpClient client = HttpClient.newBuilder()
            .followRedirects(HttpClient.Redirect.ALWAYS)
            .connectTimeout(Duration.ofSeconds(20))
            .build();

    public String getString(String url) throws Exception {
        HttpRequest req = HttpRequest.newBuilder(URI.create(url))
                .timeout(Duration.ofSeconds(30))
                .header("User-Agent", "SelfMC/1.0")
                .GET()
                .build();
        HttpResponse<String> res = client.send(req, HttpResponse.BodyHandlers.ofString());
        if (res.statusCode() >= 200 && res.statusCode() < 300) return res.body();
        throw new IOException("HTTP " + res.statusCode() + " for " + url);
    }

    public void downloadToFile(String url, Path target, Consumer<Double> progress) throws Exception {
        downloadToFile(url, target, progress, null);
    }

    public void downloadToFile(String url, Path target, Consumer<Double> progress, BooleanSupplier cancel) throws Exception {
        FileUtil.ensureDir(target.getParent());
        HttpRequest req = HttpRequest.newBuilder(URI.create(url))
                .timeout(Duration.ofMinutes(10))
                .header("User-Agent", "SelfMC/1.0")
                .GET()
                .build();
        HttpResponse<InputStream> res = client.send(req, HttpResponse.BodyHandlers.ofInputStream());
        if (res.statusCode() < 200 || res.statusCode() >= 300) {
            res.body().close();
            throw new IOException("HTTP " + res.statusCode() + " for " + url);
        }
        long total = res.headers().firstValueAsLong("content-length").orElse(-1L);
        Path tmp = target.resolveSibling(target.getFileName().toString() + ".part");
        try (InputStream in = res.body(); OutputStream out = Files.newOutputStream(tmp)) {
            byte[] buf = new byte[8192];
            long read = 0;
            int r;
            while ((r = in.read(buf)) != -1) {
                if (cancel != null && cancel.getAsBoolean()) {
                    throw new InterruptedException(I18n.getLocale().get("svc.download_cancelled"));
                }
                out.write(buf, 0, r);
                read += r;
                if (progress != null && total > 0) progress.accept((double) read / (double) total);
            }
        } catch (Exception e) {
            try { Files.deleteIfExists(tmp); } catch (Exception ignored) {}
            throw e;
        }
        if (cancel != null && cancel.getAsBoolean()) {
            try { Files.deleteIfExists(tmp); } catch (Exception ignored) {}
            throw new InterruptedException(I18n.getLocale().get("svc.download_cancelled"));
        }
        try {
            Files.move(tmp, target, java.nio.file.StandardCopyOption.REPLACE_EXISTING, java.nio.file.StandardCopyOption.ATOMIC_MOVE);
        } catch (Exception moveEx) {
            // Fallback for filesystems/environments where atomic move is unsupported
            Files.move(tmp, target, java.nio.file.StandardCopyOption.REPLACE_EXISTING);
        }
        if (progress != null) progress.accept(1.0);
    }
}
