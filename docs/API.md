# CampusFind REST reference

All URLs are relative to the Spring application origin. The browser client and API use the same origin. Dates use `YYYY-MM-DD`, times use `HH:mm`, and date-times use local campus ISO format, e.g. `2026-04-19T10:25`. Input identifiers are positive numeric keys unless explicitly described as human-readable codes. Clients cannot set their own item code or lifecycle status.

## Sessions and writes

1. Immediately before a POST, PUT or DELETE, request `GET /api/public/csrf` with cookies enabled. Read `headerName` and `token` from its JSON response. Do not cache a token across writes. Send that header and the matching browser cookie with the mutation, including multipart uploads and login. `frontend/assets/js/common.js` implements the client.
2. `POST /api/admin/auth/login` accepts JSON `email`, `password`, returns `admin` and `profile`, and sets the HttpOnly `lf_admin_session` cookie. The token is not in JSON. `FACULTY` is a contact-only role. Only active `ADMIN` and `SUPER_ADMIN` accounts can enter `/admin/**` or use administrative data APIs.
3. `GET /api/admin/auth/profile` returns the authenticated profile. `PUT` accepts `fullName`, `email`, `department`, `designation`, `phoneNumber`, `officialEmail`, `building`, `floor`, `cabinNumber`, `officeHours`, `publicContactEnabled`. To change a password, also send `currentPassword` and `newPassword` with the profile. Changing a password invalidates the other sessions.
4. `POST /api/admin/auth/logout` invalidates the session and expires its cookie.

Use `application/json` for ordinary mutations, and let the browser set the multipart boundary for `FormData`. Lists with paging accept one-based `page` and `pageSize` and return `{items, page, pageSize, total, totalPages}`. Successful reads and administrative writes normally return 200; a public submission returns 201. Errors use `{error, details?}`. Validation 400, authentication 401, permission/CSRF 403, absent or private listing/media 404, invalid transition/duplicate 409, unsupported content type 415. Protected HTML pages redirect unauthenticated visitors to login.

## Public (no sign-in)

| Method and path | Response and filters |
| --- | --- |
| `GET /api/health` | `ok` and service name, 503 if the database is unavailable |
| `GET /api/public/csrf` | Masked request token and expected header name |
| `GET /api/public/stats` | Counts, published date, public application settings, upload limits and `campusTime` |
| `GET /api/public/categories` | `categories` array: id, categoryName, description, itemCount. `listing=true` includes inactive categories still used by available items. |
| `GET /api/public/admins` | `admins` array of active public staff contacts |
| `GET /api/public/admins/{adminId}` | `admin` with official contact and office information |
| `GET /api/public/items` | Available items only. `search`, `categoryId`, `location`, `dateFrom`, `dateTo`, `sort=newest\|oldest\|found_desc\|name`, paging, max 36 per page |
| `GET /api/public/items/{itemCode}` | `item` including `images`, public description and `responsibleAdmin`. Example `ITEM-000013`. No finder, private notes, internal storage or login address. |
| `GET /api/media/{filename}` | JPEG pixels. Only accessible URLs returned in JSON should be used. Availability or admin rights are checked on every request. |
| `POST /api/public/found-submissions` | Multipart body below. Returns `id`, `submissionReference`, `message`. No inventory entry is created yet. |

Submission multipart fields: `itemName`, `categoryId`, optional `brand`, optional `colour`, `description` (10–2000), `identifyingDetails` (staff-only), `foundLocation`, `foundDate`, `foundTime`, `finderName`, optional `finderRegisterNumber`, `finderDepartment`, `finderPhone`, `selectedAdminId`, `alreadyHandedOver=true`, and one to five repeated binary `images` parts. The application settings may further lower the limit. Duplicate normalized submissions are rejected rather than creating another pending row.

## Administrative resources

All paths below start with `/api/admin`. Every write records the authenticated operator separately from any staff member named in the request.

| Method and relative path | Contract |
| --- | --- |
| `GET /dashboard` | `stats`, `recentSubmissions`, `pendingConfirmations`, `recentlyRegistered`, `recentlyReturned`, `byCategory`, `statusDistribution`, `storageOccupancy`, `recentActivity` |
| `GET /submissions` | `status=SUBMITTED\|CONFIRMED\|REJECTED`, `awaiting=true`, `selectedAdminId`, `search`, paging |
| `GET /submissions/{id}` | Submission with staff-only identifying details, finder, original photo list and linked item if registered |
| `PUT /submissions/{id}` | Pending only. Item fields, `description`, `identifyingDetails`, `foundTime`, `selectedAdminId`, optional `internalNotes`, `finderName` |
| `POST /submissions/{id}/confirm-receipt` | JSON `receivedByAdminId` matching the submission, `storageLocationId`, `receivedAt`, `receiptConfirmed=true`, `publicDescription`, optional `privateDescription`, `receiptNote`, `publish`. Returns `itemId`, `itemCode`, `status`. |
| `POST /submissions/{id}/reject` | `reason` (4–1000); keeps the complete rejected record, no inventory record |
| `GET /items` | `search`, `itemCode`, `status`, `categoryId`, `adminId`, `storageLocationId`, `dateFrom`, `dateTo`, `inCustody=true`, `sort=newest\|oldest\|code\|name`, paging |
| `POST /items` | Direct counter intake. Multipart `item` part of type `application/json` with item fields, receipt time, storage and physical confirmation; repeated binary `images` parts. Returns the new full inventory view. |
| `GET /items/{id}` | Full record including images, original receiving administrator, current custodian, storage and history. GET also accepts an item code. |
| `PUT /items/{id}` | JSON with editable item fields. An administrator or storage change creates a custody entry. Original receiver, receipt time, source and code are immutable. |
| `POST /items/{id}/publish` | Only a received, stored, photographed item with an active public contact can become available |
| `POST /items/{id}/unpublish` | Removes a public listing and sets state back to received |
| `POST /items/{id}/archive` | Archives a received or available item. Retains the record. |
| `POST /items/{id}/move` | `storageLocationId`, optional `description`. Records previous and new locations. |
| `GET /items/{id}/history` | `custody`, `returns` and recent `activity` arrays |
| `POST /items/{id}/images` | Multipart `images`; optional `replaceId` query parameter atomically replaces one photo |
| `DELETE /items/{id}/images/{imageId}` | Removes an image. Cannot remove the last one without a replacement. |
| `POST /items/{id}/return` | `receivingPersonName`, optional `receivingRegisterNumber`, `handedOverByAdminId`, `handoverDate`, `handoverTime`, `handoverConfirmed=true`, optional `notes`. The website records only a completed handover. |
| `GET /returns` | `search` by item code, name or recipient; paging |
| `GET /storage` | `locations` array with occupancy, `search`, `active=true\|false` |
| `POST /storage`, `PUT /storage/{id}` | `building`, `floor`, `room`, optional `cabinet`, `shelf`, `locker`, `box`, `description`, and `active` on edit |
| `GET /storage/{id}` | Address, current items and storage history |
| `GET /directory` | `items` and `departments`. `search`, `department` |
| `POST /directory`, `PUT /directory/{id}` | Contact fields as for profile, without password change fields. On creation, `portalAccess=true` requires a strong initial `password`; otherwise a contact-only entry is created. |
| `GET /directory/{id}` | Directory details and open items |
| `PUT /directory/{id}/status` | `active` boolean. Cannot deactivate yourself or disable the custodian of pending/open items. |
| `POST /directory/{id}/reassign-items` | `toAdminId`. Explicitly transfers pending and open items with per-record history. Closed records and original receiver IDs are untouched. |
| `GET /categories` | `categories` with registered, available and submitted usage counts |
| `POST /categories`, `PUT /categories/{id}` | `categoryName`, `description`, `active` on edit. No destructive delete endpoint. |
| `GET /reports/summary` | Inclusive `from`, `to`, `categoryId`; totals, monthly series and inventory groups |
| `GET /reports/items`, `GET /reports/returns` | Same filters; JSON `items` or `format=csv` attachment. Inventory uses receipt dates, returns use handover dates. Private. |
| `GET /activity-logs` | `actionType`, `search`, paging. No update/delete endpoints. |
| `GET /settings`, `PUT /settings` | `siteName`, `collegeName`, `supportEmail`, `defaultOfficeHours`, `publicNotice`, `maxImageSizeMb` (1–10), `maxImagesPerSubmission` (1–5) |

### Item fields

`itemName`, `categoryId`, optional `brand` and `colour`, `publicDescription`, optional `privateDescription`, `foundLocation`, `foundDate`, `storageLocationId`, `receivedByAdminId`. Direct intake additionally requires `receivedAt`, `receiptConfirmed=true` and photos. `publish` defaults to false. When editing, the administrator field (alias `responsibleAdminId`) means the **current** custodian only. The read view distinguishes `receivedByAdminId` / `receivedByName` from `responsibleAdminId` / `adminName`.
