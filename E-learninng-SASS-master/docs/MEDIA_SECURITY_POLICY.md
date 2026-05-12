# Media Security Policy

The comm-service owns media upload and download decisions. Services that need media storage must use the comm-service media API instead of writing directly to MinIO/S3.

## Allowed Content Types

Default accepted media types:

- `application/pdf`
- `image/jpeg`
- `image/png`
- `image/webp`

The service normalizes content types to lowercase and ignores parameters such as `; charset=utf-8` before comparing with the allowlist. Active-content formats such as HTML, SVG, JavaScript, archives, and executables are not accepted by default.

Override the allowlist only with an explicit environment value:

```text
MEDIA_ALLOWED_CONTENT_TYPES=application/pdf,image/jpeg,image/png,image/webp
```

Do not add a type unless every downstream viewer treats it as untrusted content and the type is required by a product workflow.

## Size Limit

Default maximum file size:

```text
MEDIA_MAX_FILE_SIZE_BYTES=10485760
```

That is 10 MiB per media object. The limit is enforced before issuing public presigned upload URLs, before internal byte uploads are written to storage, and again when a presigned upload is confirmed against S3 object metadata.

## Public Media API

`POST /media/presign-upload` requires an authenticated tenant user. The request must include:

- `filename`
- `contentType`
- `sizeBytes`

The comm-service rejects unsupported content types and files larger than `MEDIA_MAX_FILE_SIZE_BYTES` before creating the media record or issuing a presigned upload URL.

`PATCH /media/{id}/confirm` checks the stored object metadata before marking media as uploaded:

- actual S3 content length must be positive, within the configured max, and equal to the requested size
- actual S3 content type must be allowed and equal to the requested content type
- caller must be the uploader or hold `SCHOOL_ADMIN`, `DIRECTION`, or `ACCOUNTING`

`GET /media/{id}/presign-download` only returns a download URL for uploaded media in the caller tenant when the caller is the uploader or holds `SCHOOL_ADMIN`, `DIRECTION`, or `ACCOUNTING`.

## Internal Upload API

`POST /internal/media/upload-bytes` is reserved for trusted service-to-service calls. It requires `ROLE_INTERNAL_SERVICE`, and the tenant in the JWT must match the tenant in the request body.

Internal uploads use the same content-type allowlist and file-size limit as public uploads. If `uploadedBy` is absent, the service account subject from the internal token is recorded as the uploader.

## Storage Requirements

The MinIO/S3 bucket must remain private. Clients receive only short-lived presigned URLs from comm-service. Do not expose bucket paths, anonymous read access, or direct service credentials to the frontend.
