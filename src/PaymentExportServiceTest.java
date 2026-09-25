import java.time.Instant;
import java.util.List;

public final class PaymentExportServiceTest {
  public static void main(String[] args) throws Exception {
    PaymentExportService.InfraiClient fake = new PaymentExportService.InfraiClient("test-key") {
      @Override public void ensureBucket(String name) {}
      @Override public String presignGet(String bucket, String key, int expiresSeconds, String disposition) { return "https://download.test/" + key; }
    };
    var service = new PaymentExportService(fake, "payments-demo");
    var event = new PaymentExportService.PaymentEvent("p-1", "acct-7", 150000, "USD", "settled", Instant.parse("2026-01-01T00:00:00Z"));
    var result = service.export("acct-7", List.of(event), false);
    if (!result.notificationRequired()) throw new AssertionError("high-value payment must notify compliance");
    if (!result.downloadUrl().startsWith("https://download.test/")) throw new AssertionError("download link missing");
    System.out.println("PASS: high-value export is flagged and returns a download link");
  }
}
