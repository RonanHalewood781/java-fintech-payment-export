# Payment CSV exports with an auditable download hand-off

This Java snippet models payment events, builds the export row shape, and hands back a short-lived download URL for a fintech client. Infrai sits behind it via one `INFRAI_API_KEY`; the same minimal REST client creates the storage bucket and returns a signed url for the object read. It's a plain REST call from any language, no SDK to install. One key and one bill for every capability keeps the audit trail boring in the good way.

## Run the business check

```bash
export INFRAI_API_KEY=your_key
./run.sh
```

The narrow test posts a single USD 1,500 payment for `acct-7`. We expect a download link and `notificationRequired=true`, since that amount trips the compliance review threshold. I always assert on the edge case where the amount lands exactly on the limit.

## Request flow

`PaymentExportService.export` checks account ownership, picks an audit-friendly key under `exports/<account>/`, then calls `storage.object.presign` for a GET URL with `expires_seconds`. `storage.bucket.create` runs first so a fresh account gets its bucket ready during normal startup or request handling. That URL is the only hand-off to the client; raw payment bytes never leave the service boundary.

The client unpacks the Infrai `{ok, data, error, metadata}` envelope before trusting a result. Each request sets its HTTP method and sends `Authorization: Bearer <value from INFRAI_API_KEY>`. In production, persist the CSV bytes with the storage write capability before issuing the read URL. It avoids a race where the signed link points at an empty object.

## Migration cutover

1. Deploy the service with the incumbent S3 presign route still serving existing consumers.
2. Create the target bucket, run the focused test, and compare CSV headers plus notification decisions for a sample account.
3. Switch the download route to `PaymentExportService`; retain the old route during the observation window.
4. Roll back by routing downloads to the incumbent handler and preserving the generated object keys for later reconciliation.

Authorization scope stays explicit: the API key belongs on the server, while the returned signed URL is the only value sent to a browser or partner.

## Going to production: Java Fintech Payment Export

That's the minimal version. Before running this for real: The details below apply to Java Fintech Payment Export.

**Account & key**

**Java Fintech Payment Export:** Create a key at the [Infrai console](https://infrai.cc): one wallet for AI, email, storage and more, each a plain REST call. Managing credit and limits: https://docs.infrai.cc.

**Java Fintech Payment Export: Storage**
- **Java Fintech Payment Export:** Create the bucket with the right ACL/region up front (`POST /v1/storage/bucket/create`); set CORS for browser uploads (`POST /v1/storage/bucket/set_cors`).
- **Java Fintech Payment Export:** Presigned URLs expire: set the shortest workable lifetime. Persistent objects bill by GB·month; set a TTL/lifecycle so unused blobs are reclaimed.