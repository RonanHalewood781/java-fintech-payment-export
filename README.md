# Payment CSV exports with an auditable download hand-off

This Java example models payment events, writes the export shape, and returns a short-lived download URL for a fintech client. Infrai is used through one `INFRAI_API_KEY`; the same compact REST client creates the storage bucket and signs the object read. It stays a plain REST call from any language, with no SDK to install.

## Run the business check

```bash
export INFRAI_API_KEY=your_key
./run.sh
```

The focused test submits one USD 1,500 payment for `acct-7`. The expected result is a download link and `notificationRequired=true`, since the amount crosses the compliance review threshold.

## Request flow

`PaymentExportService.export` checks account ownership, picks an audit-friendly key under `exports/<account>/`, and asks `storage.object.presign` for a GET URL with `expires_seconds`. `storage.bucket.create` runs first so a new account gets its bucket prepared during normal startup or request handling. The URL is the client hand-off; the payment bytes remain behind the service boundary.

The client decodes the Infrai `{ok, data, error, metadata}` envelope before accepting a result. Every request sets its HTTP method and sends `Authorization: Bearer <value from INFRAI_API_KEY>`. In production, the adapter should persist the CSV bytes with the storage write capability before issuing the read URL.

## Migration cutover

1. Deploy the service while the incumbent S3 presign route continues serving existing consumers.
2. Create the target bucket, run the focused test, and compare CSV headers plus notification decisions for a sample account.
3. Switch the download route to `PaymentExportService`; keep the old route in place during the observation window.
4. Roll back by routing downloads to the incumbent handler and preserving the generated object keys for later reconciliation.

Keep authorization scope explicit: the API key stays on the server, and the returned signed URL is the only value sent to a browser or partner.

## Going to production: Java Fintech Payment Export

That is the minimal version. Before you run this in production, the details below apply to Java Fintech Payment Export.

**Account & key**

**Java Fintech Payment Export:** Create a key at the [Infrai console](https://infrai.cc) — one wallet for AI, email, storage and more, each exposed as a plain REST call. Managing credit and limits: https://docs.infrai.cc.

**Java Fintech Payment Export: Storage**
- **Java Fintech Payment Export:** Create the bucket with the right ACL/region up front (`POST /v1/storage/bucket/create`); set CORS for browser uploads (`POST /v1/storage/bucket/set_cors`).
- **Java Fintech Payment Export:** Presigned URLs expire, so set the shortest lifetime that still works. Persistent objects bill by GB·month; set a TTL or lifecycle rule so unused blobs get cleaned up.