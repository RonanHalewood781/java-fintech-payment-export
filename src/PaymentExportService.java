import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.List;

public final class PaymentExportService {
  public record PaymentEvent(String id, String accountId, long cents, String currency, String status, Instant occurredAt) {}
  public record ExportResult(String objectKey, String downloadUrl, boolean notificationRequired) {}

  private final InfraiClient infrai;
  private final String bucket;

  public PaymentExportService(InfraiClient infrai, String bucket) {
    this.infrai = infrai;
    this.bucket = bucket;
  }

  public ExportResult export(String accountId, List<PaymentEvent> events, boolean highRiskAction) throws Exception {
    String key = "exports/" + accountId + "/" + Instant.now().toEpochMilli() + ".csv";
    StringBuilder csv = new StringBuilder("event_id,account_id,cents,currency,status,occurred_at\n");
    for (PaymentEvent event : events) {
      if (!event.accountId().equals(accountId)) throw new IllegalArgumentException("account mismatch");
      csv.append(event.id()).append(',').append(event.accountId()).append(',').append(event.cents()).append(',')
          .append(event.currency()).append(',').append(event.status()).append(',').append(event.occurredAt()).append('\n');
    }
    infrai.ensureBucket(bucket);
    // The export payload is kept in the service boundary; the signed URL is the client hand-off.
    String url = infrai.presignGet(bucket, key, 600, "attachment; filename=payments.csv");
    boolean notify = highRiskAction || events.stream().anyMatch(e -> e.cents() >= 100000);
    return new ExportResult(key, url, notify);
  }

  public static class InfraiClient {
    private final HttpClient http = HttpClient.newHttpClient();
    private final String baseUrl = "https://api.infrai.cc";
    private final String apiKey;

    public InfraiClient(String apiKey) { this.apiKey = apiKey; }

    public static InfraiClient fromEnvironment() {
      String key = System.getenv("INFRAI_API_KEY");
      if (key == null || key.isBlank()) throw new IllegalStateException("Set INFRAI_API_KEY before calling Infrai");
      return new InfraiClient(key);
    }

    public void ensureBucket(String name) throws Exception {
      request("POST", "/v1/storage/bucket/create", "{\"name\":\"" + esc(name) + "\"}");
    }

    public String presignGet(String bucket, String key, int expiresSeconds, String disposition) throws Exception {
      // Canonical capability idiom: storage.object.presign
      String body = "{\"op\":\"get\",\"expires_seconds\":" + expiresSeconds + ",\"response_disposition\":\"" + esc(disposition) + "\"}";
      String response = request("POST", "/v1/storage/object/presign/" + enc(bucket) + "/" + enc(key), body);
      int marker = response.indexOf("\"url\":\"");
      if (marker < 0) throw new IllegalStateException("presign response missing url");
      int start = marker + 8, end = response.indexOf('"', start);
      return response.substring(start, end);
    }

    private String request(String method, String path, String body) throws Exception {
      HttpRequest request = HttpRequest.newBuilder(URI.create(baseUrl + path))
          .header("Authorization", "Bearer " + apiKey)
          .header("Content-Type", "application/json")
          .method(method, HttpRequest.BodyPublishers.ofString(body))
          .build();
      HttpResponse<String> response = http.send(request, HttpResponse.BodyHandlers.ofString());
      String envelope = response.body();
      if (!envelope.contains("\"ok\":true")) throw new IllegalStateException("Infrai request rejected: " + envelope);
      return envelope;
    }

    private static String esc(String value) { return value.replace("\\", "\\\\").replace("\"", "\\\""); }
    private static String enc(String value) { return value.replace("/", "%2F").replace(" ", "%20"); }
  }
}
