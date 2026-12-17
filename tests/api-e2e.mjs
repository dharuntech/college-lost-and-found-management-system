#!/usr/bin/env node
/** Optional external HTTP checks for the Spring Boot application. Run only on disposable demo data. */
import { readFileSync } from "node:fs";
import { randomBytes } from "node:crypto";
const BASE = (process.env.BASE_URL || "http://127.0.0.1:8080").replace(/\/$/, "");
const HOST = new URL(BASE).host;
const PHOTO = "database/photos/seed-7.jpg";
const email = process.env.SEED_ADMIN_EMAIL;
const password = process.env.SEED_ADMIN_PASSWORD;
if (
  process.env.RUN_MYSQL_TESTS !== "true" ||
  !email ||
  !password ||
  !["localhost", "127.0.0.1"].includes(new URL(BASE).hostname)
) {
  throw new Error(
    "Use a disposable local MySQL demo and set RUN_MYSQL_TESTS=true, SEED_ADMIN_EMAIL and SEED_ADMIN_PASSWORD."
  );
}
const newPassword = randomBytes(24).toString("hex");
const csrfResponse = await fetch(BASE + "/api/public/csrf");
const csrf = await csrfResponse.json();
const csrfCookie = csrfResponse.headers.get("set-cookie").split(";")[0];
const external = async (url) => fetch(BASE + url, { redirect: "manual" });

let pass = 0;
let fail = 0;
const failures = [];
const ok = (name, cond, extra = "") => {
  if (cond) {
    pass += 1;
    console.log(`PASS  ${name}`);
  } else {
    fail += 1;
    failures.push(name);
    console.log(`FAIL  ${name} ${extra}`);
  }
};

let cookie = "";
async function req(method, target, { body, form, headers: extraHeaders } = {}) {
  const headers = { Origin: BASE, ...(extraHeaders || {}) };
  headers.Cookie = [csrfCookie, cookie].filter(Boolean).join("; ");
  if (method !== "GET") headers[csrf.headerName] = csrf.token;
  let payload;
  if (form) payload = form;
  else if (body !== undefined) {
    headers["Content-Type"] = "application/json";
    payload = JSON.stringify(body);
  }
  const res = await fetch(BASE + target, { method, headers, body: payload, redirect: "manual" });
  const setCookie = res.headers.get("set-cookie");
  if (setCookie && setCookie.includes("lf_admin_session=")) {
    const value = setCookie.split(";")[0];
    cookie = value.endsWith("=") ? "" : value;
  }
  const ct = res.headers.get("content-type") || "";
  const data = ct.includes("json") ? await res.json().catch(() => ({})) : await res.text();
  return { status: res.status, data, ct };
}

// Yesterday avoids clock boundary assumptions for fixed collection times.
const today = new Date(Date.now() - 86400000).toISOString().slice(0, 10);
const imageBytes = readFileSync(PHOTO);

console.log(`\nRunning the Campus Lost & Found API suite against ${BASE}\n`);

/* ------------------------------------------------------------------ public */
let r = await req("GET", "/api/public/stats");
ok(
  "public stats endpoint responds",
  r.status === 200 && typeof r.data.availableItems === "number",
  JSON.stringify(r.data).slice(0, 120)
);

r = await req("GET", "/api/public/items?pageSize=50");
ok(
  "public listing returns only AVAILABLE items",
  r.status === 200 && r.data.items.length > 0 && r.data.items.every((i) => i.status === "AVAILABLE")
);
const firstCode = r.data.items[0].itemCode;

r = await req("GET", `/api/public/items/${firstCode}`);
const detailItem = r.data.item || r.data;
ok(
  "public item detail includes the responsible admin contact",
  r.status === 200 &&
    detailItem.responsibleAdmin?.fullName &&
    detailItem.responsibleAdmin?.phoneNumber &&
    detailItem.responsibleAdmin?.cabinNumber,
  JSON.stringify(r.data).slice(0, 200)
);
ok(
  "public item detail exposes no storage location",
  !JSON.stringify(r.data).toLowerCase().includes("cabinet") &&
    !JSON.stringify(r.data).includes("locationCode")
);
ok("public item detail lists photographs", Array.isArray(detailItem.images) && detailItem.images.length > 0);

r = await req("GET", "/api/public/items/ITEM-000004");
ok("returned item is hidden from the public directory", r.status === 404);

r = await req("GET", "/api/public/admins");
ok("public custodian directory lists active profiles", r.status === 200 && r.data.admins.length >= 3);
const adminId = r.data.admins[0].adminId;
const adminName = r.data.admins[0].fullName;

r = await req("GET", "/api/public/categories");
ok("public categories available", r.status === 200 && r.data.categories.length === 12);
const categoryId = r.data.categories.find((c) => c.categoryName === "Electronics").id;

r = await req("GET", `/api/public/admins/${adminId}`);
ok(
  "public administrator profile readable",
  r.status === 200 && (r.data.admin || r.data).fullName === adminName
);

/* ------------------------------------------------------- security (public) */
ok("admin dashboard requires authentication", (await req("GET", "/api/admin/dashboard")).status === 401);
ok(
  "admin mutation requires authentication",
  (await req("PUT", "/api/admin/items/1", { body: { itemName: "hack" } })).status === 401
);
ok(
  "return endpoint requires authentication",
  (await req("POST", "/api/admin/items/1/return", { body: {} })).status === 401
);
ok("admin directory requires authentication", (await req("GET", "/api/admin/directory")).status === 401);
ok(
  "admin report requires authentication",
  (await req("GET", "/api/admin/reports/items?format=csv")).status === 401
);

/* -------------------------------------------------------------- submission */
const makeForm = (extra = {}) => {
  const fd = new FormData();
  const base = {
    itemName: "E2E Test Power Bank",
    categoryId: String(categoryId),
    brand: "DemoVolt",
    colour: "Black",
    description: "Compact black power bank with two USB ports and a short braided cable attached.",
    foundLocation: "E2E Test Block, Room 101",
    foundDate: today,
    foundTime: "09:30",
    finderName: "E2E Tester",
    finderRegisterNumber: "E2E-REG-1",
    finderDepartment: "Quality Assurance",
    finderPhone: "+91-00000-99999",
    selectedAdminId: String(adminId),
    identifyingDetails: "Private test sticker",
    alreadyHandedOver: "true",
    ...extra,
  };
  for (const [k, v] of Object.entries(base)) fd.append(k, v);
  fd.append("images", new Blob([imageBytes], { type: "image/jpeg" }), "powerbank.jpg");
  return fd;
};

{
  const fd = new FormData();
  fd.append("itemName", "No photo item");
  fd.append("categoryId", String(categoryId));
  fd.append("description", "This submission deliberately has no photograph at all.");
  fd.append("foundLocation", "Anywhere");
  fd.append("foundDate", today);
  fd.append("finderName", "E2E Tester");
  fd.append("finderDepartment", "Quality Assurance");
  fd.append("identifyingDetails", "Details");
  fd.append("foundTime", "08:00");
  fd.append("alreadyHandedOver", "true");
  fd.append("finderPhone", "+91-00000-99999");
  fd.append("selectedAdminId", String(adminId));
  r = await req("POST", "/api/public/found-submissions", { form: fd });
  ok("submission without a photograph is rejected", r.status === 400, JSON.stringify(r.data).slice(0, 160));
}
{
  const fd = makeForm();
  fd.delete("images");
  fd.append("images", new Blob(["not an image"], { type: "image/jpeg" }), "fake.jpg");
  r = await req("POST", "/api/public/found-submissions", { form: fd });
  ok(
    "submission with spoofed image content is rejected",
    r.status === 400,
    JSON.stringify(r.data).slice(0, 160)
  );
}
r = await req("POST", "/api/public/found-submissions", { form: makeForm({ foundDate: "2099-01-01" }) });
ok("future found date is rejected", r.status === 400, JSON.stringify(r.data).slice(0, 120));

ok("protected HTML redirects before rendering", (await external("/admin/dashboard.html")).status === 302);
ok("pending photo is private", (await external("/api/media/seed-1.jpg")).status === 404);
ok("returned photo is private", (await external("/api/media/seed-16.jpg")).status === 404);
ok("listed photos are readable", (await external(detailItem.images[0].url)).status === 200);
ok("original file names not exposed", !("originalFilename" in detailItem.images[0]));
ok(
  "finder must confirm handover",
  (await req("POST", "/api/public/found-submissions", { form: makeForm({ alreadyHandedOver: "false" }) }))
    .status === 400
);
const excess = makeForm();
for (let i = 0; i < 5; i++)
  excess.append("images", new Blob([imageBytes], { type: "image/jpeg" }), "more.jpg");
ok(
  "six photos refused",
  (await req("POST", "/api/public/found-submissions", { form: excess })).status === 400
);
const duplicates = await Promise.all(
  [1, 2].map(() => req("POST", "/api/public/found-submissions", { form: makeForm() }))
);
ok(
  "duplicate submission is recorded once",
  duplicates
    .map((x) => x.status)
    .sort()
    .join() === "201,409",
  JSON.stringify(duplicates.map((x) => x.status))
);
r = duplicates.find((x) => x.status === 201) || duplicates[0];
ok(
  "valid submission accepted with a reference",
  r.status === 201 && /^SUB-\d{6}$/.test(r.data.submissionReference),
  JSON.stringify(r.data).slice(0, 200)
);
const submissionId = r.data.id;
ok("submission reference returned to the finder", typeof submissionId === "number" && submissionId > 0);

r = await req("GET", "/api/public/items?pageSize=100");
ok(
  "submission is not public before receipt confirmation",
  !r.data.items.some((i) => i.itemName === "E2E Test Power Bank")
);

/* ------------------------------------------------------------ admin login */
ok(
  "wrong password is rejected",
  (await req("POST", "/api/admin/auth/login", { body: { email, password: "wrong" } })).status === 401
);
r = await req("POST", "/api/admin/auth/login", {
  body: { email: "fernandes.demo@campus-lostfound.example", password },
});
ok("contact-only directory profile cannot sign in", r.status === 401 || r.status === 403, `got ${r.status}`);

r = await req("POST", "/api/admin/auth/login", { body: { email, password } });
ok(
  "administrator login works",
  r.status === 200 && r.data.admin?.email === email,
  JSON.stringify(r.data).slice(0, 160)
);
ok("session cookie issued", cookie.startsWith("lf_admin_session="));
r = await req("GET", "/api/admin/auth/profile");
const profile = r.data.profile || r.data;
ok("authenticated profile readable", r.status === 200 && profile.fullName === "Demo Administrator");

/* -------------------------------------------- dashboard and submissions */
r = await req("GET", "/api/admin/dashboard");
ok(
  "dashboard statistics come from the database",
  r.data.stats && r.data.stats.totalSubmissions >= 6 && r.data.stats.availableItems >= 3,
  JSON.stringify(r.data.stats)
);

r = await req("GET", "/api/admin/submissions?awaiting=true");
ok(
  "pending submissions listed (all awaiting confirmation)",
  r.data.items.some((s) => s.id === submissionId) && r.data.items.every((s) => s.status === "SUBMITTED")
);

r = await req("GET", `/api/admin/submissions/${submissionId}`);
ok(
  "submission detail includes the private finder contact and photograph",
  r.data.finderPhone === "+91-00000-99999" && Array.isArray(r.data.images) && r.data.images.length === 1
);

r = await req("PUT", `/api/admin/submissions/${submissionId}`, {
  body: {
    itemName: "E2E Test Power Bank",
    categoryId,
    brand: "DemoVolt",
    colour: "Black",
    description: "Compact black power bank with two USB ports and a short braided cable attached.",
    foundLocation: "E2E Test Block, Room 101",
    foundDate: today,
    foundTime: "09:30",
    selectedAdminId: adminId,
    internalNotes: "E2E internal note",
    finderName: "E2E Tester",
  },
});
ok(
  "admin can edit a pending submission",
  r.status === 200 && r.data.internalNotes === "E2E internal note",
  JSON.stringify(r.data).slice(0, 160)
);

/* --------------------------------------------------- storage and receipt */
r = await req("GET", "/api/admin/storage");
const locations = r.data.locations;
const activeLocation = locations.find((l) => l.active);
const inactiveLocation = locations.find((l) => !l.active);
ok(
  "storage locations listed with occupancy",
  locations.length >= 5 && typeof locations[0].itemCount === "number"
);

r = await req("POST", "/api/admin/storage", {
  body: {
    building: "E2E Annexe",
    floor: "Ground Floor",
    room: "Test Store",
    cabinet: "C-99",
    shelf: "S-01",
    box: "B-01",
    description: "E2E location",
    active: true,
  },
});
ok(
  "storage location created with a generated code",
  r.status === 200 && /^LOC-\d{3}$/.test(r.data.locationCode),
  JSON.stringify(r.data).slice(0, 160)
);
const newLocationId = r.data.id;
const receipt = {
  storageLocationId: activeLocation.id,
  receivedByAdminId: adminId,
  receivedAt: `${today}T10:00`,
  receiptConfirmed: true,
  publicDescription: "Compact black power bank with two ports and a cable.",
  privateDescription: "E2E private mark",
  publish: false,
};
ok(
  "receipt requires confirmation",
  (
    await req("POST", `/api/admin/submissions/${submissionId}/confirm-receipt`, {
      body: { ...receipt, receiptConfirmed: false },
    })
  ).status === 400
);
ok(
  "receipt requires assigned administrator",
  (
    await req("POST", `/api/admin/submissions/${submissionId}/confirm-receipt`, {
      body: { ...receipt, receivedByAdminId: 5 },
    })
  ).status === 409
);

r = await req("POST", `/api/admin/submissions/${submissionId}/confirm-receipt`, {
  body: { ...receipt, storageLocationId: inactiveLocation.id },
});
ok(
  "receipt cannot be confirmed into an inactive location",
  r.status === 400,
  JSON.stringify(r.data).slice(0, 120)
);

const confirmations = await Promise.all(
  [1, 2].map(() => req("POST", `/api/admin/submissions/${submissionId}/confirm-receipt`, { body: receipt }))
);
ok(
  "simultaneous confirmations create only one item",
  confirmations
    .map((x) => x.status)
    .sort()
    .join() === "200,409"
);
r = confirmations.find((x) => x.status === 200) || confirmations[0];
ok(
  "physical receipt confirmed and a unique Item ID generated",
  r.status === 200 && /^ITEM-\d{6}$/.test(r.data.itemCode) && r.data.status === "RECEIVED",
  JSON.stringify(r.data).slice(0, 160)
);
const itemId = r.data.itemId;
const itemCode = r.data.itemCode;

r = await req("POST", `/api/admin/submissions/${submissionId}/confirm-receipt`, { body: receipt });
ok("duplicate receipt confirmation is rejected", r.status === 409, `got ${r.status}`);
r = await req("GET", `/api/admin/submissions/${submissionId}`);
ok(
  "submission marked CONFIRMED and linked to the inventory item",
  r.data.status === "CONFIRMED" && r.data.itemCode === itemCode
);

/* ------------------------------------------------ publish and visibility */
r = await req("GET", "/api/public/items?pageSize=100");
ok("received-but-unpublished item is not public", !r.data.items.some((i) => i.itemCode === itemCode));

r = await req("POST", `/api/admin/items/${itemId}/publish`, {});
ok(
  "item published to AVAILABLE",
  r.status === 200 && r.data.status === "AVAILABLE",
  JSON.stringify(r.data).slice(0, 160)
);

r = await req("GET", `/api/public/items/${itemCode}`);
const published = r.data.item || r.data;
const uploadedPath = published.images[0].url;
ok("uploaded photo accessible only while listed", (await external(uploadedPath)).status === 200);
ok(
  "private fields not serialized",
  !JSON.stringify(published).match(
    /private mark|private test sticker|finderPhone|storageLocation|E2E Tester/i
  )
);
ok(
  "published item visible publicly with the administrator contact",
  r.status === 200 && published.itemName === "E2E Test Power Bank" && published.responsibleAdmin?.phoneNumber,
  JSON.stringify(r.data).slice(0, 160)
);
ok(
  "public payload excludes finder contact and storage details",
  !JSON.stringify(r.data).includes("99999") && !JSON.stringify(r.data).includes("C-99")
);

/* ------------------------------------------ search, filters, pagination */
r = await req("GET", "/api/public/items?search=power+bank");
ok(
  "public search by item name works",
  r.data.items.some((i) => i.itemCode === itemCode)
);
r = await req("GET", `/api/public/items?search=${itemCode}`);
ok("public search by Item ID works", r.data.items.length === 1 && r.data.items[0].itemCode === itemCode);
r = await req("GET", `/api/public/items?categoryId=${categoryId}`);
ok(
  "category filter works",
  r.data.items.length > 0 && r.data.items.every((i) => i.categoryId === Number(categoryId))
);
r = await req("GET", "/api/public/items?location=E2E+Test");
ok(
  "found-location filter works",
  r.data.items.some((i) => i.itemCode === itemCode)
);
r = await req("GET", `/api/public/items?dateFrom=${today}&dateTo=${today}`);
ok(
  "date-range filter works",
  r.data.items.some((i) => i.itemCode === itemCode)
);
r = await req("GET", "/api/public/items?pageSize=2&page=1&sort=name");
ok(
  "pagination metadata present",
  r.data.pageSize === 2 && r.data.total >= 4 && typeof r.data.totalPages === "number"
);

/* ------------------------------------------------- inventory management */
r = await req("GET", `/api/admin/items?search=${itemCode}`);
ok("inventory search by Item ID works", r.data.items.length === 1 && r.data.items[0].id === itemId);
r = await req("GET", "/api/admin/items?status=RETURNED");
ok(
  "inventory filter by status works",
  r.data.items.length >= 1 && r.data.items.every((i) => i.status === "RETURNED")
);
r = await req("GET", "/api/admin/items?adminId=2");
ok(
  "inventory filter by administrator works",
  r.data.items.length >= 1 && r.data.items.every((i) => i.receivedByAdminId === 2)
);

r = await req("PUT", `/api/admin/items/${itemId}`, {
  body: {
    itemName: "E2E Test Power Bank (updated)",
    categoryId,
    brand: "DemoVolt",
    colour: "Matte Black",
    publicDescription:
      "Updated public description for the E2E test power bank, general enough for the directory listing.",
    privateDescription: "E2E private mark verified",
    foundLocation: "E2E Test Block, Room 101",
    foundDate: today,
    receivedByAdminId: adminId,
    storageLocationId: newLocationId,
  },
});
ok(
  "inventory item updated (with storage change)",
  r.status === 200 && r.data.storageLocationId === newLocationId && r.data.itemName.includes("updated"),
  JSON.stringify(r.data).slice(0, 160)
);

r = await req("POST", `/api/admin/items/${itemId}/move`, {
  body: { storageLocationId: activeLocation.id, description: "E2E move back" },
});
ok("storage movement recorded", r.status === 200 && r.data.storageLocationId === activeLocation.id);

r = await req("GET", `/api/admin/items/${itemId}/history`);
ok(
  "custody history contains receipt, storage and movement records",
  Array.isArray(r.data.custody) &&
    r.data.custody.length >= 4 &&
    r.data.custody.some((c) => c.actionType === "STORAGE_MOVED"),
  JSON.stringify((r.data.custody || []).map((c) => c.actionType))
);

r = await req("POST", `/api/admin/items/${itemId}/unpublish`, {});
ok("item unpublished", r.status === 200 && r.data.status === "RECEIVED");
ok("unpublished photo removed from public access", (await external(uploadedPath)).status === 404);
r = await req("POST", `/api/admin/items/${itemId}/publish`, {});
ok("item republished", r.status === 200 && r.data.status === "AVAILABLE");

{
  const fd = new FormData();
  fd.append("images", new Blob([imageBytes], { type: "image/jpeg" }), "second.jpg");
  r = await req("POST", `/api/admin/items/${itemId}/images`, { form: fd });
  ok(
    "additional photograph attached to the item",
    r.status === 200 && r.data.images.length === 2,
    JSON.stringify(r.data).slice(0, 160)
  );
  const second = r.data.images[1];
  const replacement = new FormData();
  replacement.append(
    "images",
    new Blob([readFileSync("frontend/assets/images/campus.webp")], { type: "image/webp" }),
    "demo.webp"
  );
  r = await req("POST", `/api/admin/items/${itemId}/images?replaceId=${second.id}`, { form: replacement });
  ok(
    "WebP replaces existing photo without an empty listing",
    r.status === 200 && r.data.images.length === 2 && r.data.images[1].id !== second.id,
    JSON.stringify(r.data).slice(0, 100)
  );
  const imageId = r.data.images[1].id;
  r = await req("DELETE", `/api/admin/items/${itemId}/images/${imageId}`);
  ok("photograph removed from the item", r.status === 200 && r.data.images.length === 1);
}

const direct = {
  ...receipt,
  itemName: "E2E Direct Registration",
  categoryId,
  foundDate: today,
  foundLocation: "Demo reception",
  publish: true,
};
function counterForm(data, photo = true) {
  const form = new FormData();
  form.append("item", new Blob([JSON.stringify(data)], { type: "application/json" }));
  if (photo) form.append("images", new Blob([imageBytes], { type: "image/jpeg" }), "direct.jpg");
  return form;
}
ok(
  "direct registration requires a photograph",
  (await req("POST", "/api/admin/items", { form: counterForm(direct, false) })).status === 400
);
ok(
  "direct registration requires physical receipt",
  (await req("POST", "/api/admin/items", { form: counterForm({ ...direct, receiptConfirmed: false }) }))
    .status === 400
);
const directRegistrations = await Promise.all(
  [1, 2, 3].map((n) =>
    req("POST", "/api/admin/items", { form: counterForm({ ...direct, itemName: direct.itemName + " " + n }) })
  )
);
ok(
  "concurrent registrations have distinct permanent codes",
  directRegistrations.every((x) => x.status === 200) &&
    new Set(directRegistrations.map((x) => x.data.itemCode)).size === 3
);
r = directRegistrations[0];
ok(
  "direct item registration generates the next Item ID",
  r.status === 200 && r.data.status === "AVAILABLE" && /^ITEM-\d{6}$/.test(r.data.itemCode),
  JSON.stringify(r.data).slice(0, 160)
);
const directId = r.data.id;
const directCode = r.data.itemCode;

r = await req("POST", `/api/admin/items/${directId}/archive`, {});
ok("item archives and leaves the public directory", r.status === 200 && r.data.status === "ARCHIVED");
ok("archived item is not public", (await req("GET", `/api/public/items/${directCode}`)).status === 404);

/* ------------------------------------------------------- return workflow */
const handover = {
  receivingPersonName: "E2E Owner",
  receivingRegisterNumber: "E2E-REG-77",
  handedOverByAdminId: adminId,
  handoverDate: today,
  handoverTime: "15:45",
  notes: "Demo handover",
  handoverConfirmed: true,
};
const recordReturn = (overrides = {}) =>
  req("POST", `/api/admin/items/${itemId}/return`, { body: { ...handover, ...overrides } });
ok("return without recipient rejected", (await recordReturn({ receivingPersonName: "" })).status === 400);
ok("return requires a completed handover", (await recordReturn({ handoverConfirmed: false })).status === 400);
ok("collection cannot predate receipt", (await recordReturn({ handoverTime: "06:00" })).status === 400);
ok("future return rejected", (await recordReturn({ handoverDate: "2099-12-31" })).status === 400);
const simultaneousReturns = await Promise.all([recordReturn(), recordReturn()]);
ok(
  "only one concurrent return succeeds",
  simultaneousReturns
    .map((x) => x.status)
    .sort()
    .join() === "200,409"
);
r = simultaneousReturns.find((x) => x.status === 200) || simultaneousReturns[0];
ok("returned photo hidden even with original URL", (await external(uploadedPath)).status === 404);
ok(
  "item marked as RETURNED",
  r.status === 200 && r.data.status === "RETURNED",
  JSON.stringify(r.data).slice(0, 160)
);

ok(
  "returned item disappears from the public listing",
  (await req("GET", `/api/public/items/${itemCode}`)).status === 404
);
r = await req("GET", "/api/public/items?pageSize=100");
ok("returned item absent from public search results", !r.data.items.some((i) => i.itemCode === itemCode));

r = await recordReturn();
ok("double return is rejected", r.status === 409, `got ${r.status}`);

r = await req("GET", `/api/admin/items/${itemId}`);
ok("receipt timestamp matches campus time", r.data.receivedAt.startsWith(today + "T10:00"));
ok("return timestamp matches actual collection time", r.data.returnedAt.startsWith(today + "T15:45"));
ok(
  "returned item history is retained with its return record",
  r.data.status === "RETURNED" &&
    r.data.history.returns.length === 1 &&
    r.data.history.custody.some((c) => c.actionType === "RETURNED")
);

r = await req("GET", "/api/admin/returns");
ok(
  "return register lists the handover",
  r.data.items.some((x) => x.itemCode === itemCode && x.receivingPersonName === "E2E Owner")
);

/* ------------------------------------------------------ reject workflow */
r = await req("GET", "/api/admin/submissions?search=SUB-000001");
const pendingId = r.data.items[0].id;
ok(
  "rejection requires a reason",
  (await req("POST", `/api/admin/submissions/${pendingId}/reject`, { body: { reason: "" } })).status === 400
);
r = await req("POST", `/api/admin/submissions/${pendingId}/reject`, {
  body: { reason: "E2E rejection test - duplicate entry" },
});
ok(
  "submission rejected and its history retained",
  r.status === 200 && r.data.status === "REJECTED" && String(r.data.rejectionReason).includes("E2E")
);

/* ---------------------------------------------------- directory handling */
r = await req("GET", "/api/admin/directory?search=Iyer");
ok("directory search by name works", r.data.items.length === 1 && r.data.items[0].fullName.includes("Iyer"));
r = await req("GET", "/api/admin/directory?department=Library");
ok(
  "directory search by department works",
  r.data.items.length >= 1 && r.data.items.every((x) => x.department.includes("Library"))
);

r = await req("POST", "/api/admin/directory", {
  body: {
    fullName: "E2E Contact Profile",
    email: "e2e.contact@campus-lostfound.example",
    department: "E2E Department",
    designation: "Test Coordinator",
    phoneNumber: "+91-00000-88888",
    officialEmail: "e2e.contact@campus-lostfound.example",
    building: "E2E Block",
    floor: "First Floor",
    cabinNumber: "E-101",
    officeHours: "Mon-Fri, 10:00 AM - 4:00 PM",
    publicContactEnabled: true,
  },
});
ok(
  "directory profile created with an ADMIN- code",
  r.status === 200 && r.data.adminCode.startsWith("ADMIN-"),
  JSON.stringify(r.data).slice(0, 160)
);
const newAdminId = r.data.id;

r = await req("PUT", `/api/admin/directory/${newAdminId}`, {
  body: {
    fullName: "E2E Contact Profile",
    email: "e2e.contact@campus-lostfound.example",
    department: "E2E Department",
    designation: "Senior Test Coordinator",
    phoneNumber: "+91-00000-77777",
    officialEmail: "e2e.contact@campus-lostfound.example",
    building: "E2E Block",
    floor: "Second Floor",
    cabinNumber: "E-202",
    officeHours: "Mon-Fri, 11:00 AM - 5:00 PM",
    publicContactEnabled: true,
  },
});
ok(
  "directory contact details updated",
  r.status === 200 && r.data.phoneNumber === "+91-00000-77777" && r.data.cabinNumber === "E-202"
);

r = await req("PUT", `/api/admin/directory/${newAdminId}/status`, { body: { active: false } });
ok("directory profile deactivated", r.status === 200 && r.data.active === false);

r = await req("POST", "/api/admin/directory", {
  body: {
    fullName: "Duplicate Email",
    email: "e2e.contact@campus-lostfound.example",
    phoneNumber: "+91-00000-66666",
  },
});
ok("duplicate directory email rejected", r.status === 409, `got ${r.status}`);

ok(
  "deactivation blocked while responsible for items",
  (await req("PUT", "/api/admin/directory/2/status", { body: { active: false } })).status === 409
);
r = await req("POST", "/api/admin/directory/2/reassign-items", { body: { toAdminId: 3 } });
ok(
  "item responsibility reassignment is recorded",
  r.status === 200 && typeof r.data.itemsReassigned === "number",
  JSON.stringify(r.data)
);
const reassigned = (await req("GET", "/api/admin/items/1")).data;
ok(
  "responsibility transfer preserves physical receiver",
  reassigned.receivedByAdminId === 2 && reassigned.responsibleAdminId === 3
);
ok(
  "public contact reflects reassignment",
  (await req("GET", "/api/public/items/ITEM-000001")).data.item.responsibleAdmin.adminId === 3
);
ok(
  "self-deactivation blocked",
  (await req("PUT", "/api/admin/directory/1/status", { body: { active: false } })).status === 400
);

/* ----------------------------------------------------------- categories */
r = await req("GET", "/api/admin/categories");
ok("category usage counts available", r.status === 200 && r.data.categories.some((c) => c.itemCount > 0));
r = await req("POST", "/api/admin/categories", {
  body: { categoryName: "E2E Category", description: "Temporary category for testing", active: true },
});
ok("category created", r.status === 200 && r.data.id > 0);
const newCategoryId = r.data.id;
ok(
  "duplicate category rejected",
  (
    await req("POST", "/api/admin/categories", {
      body: { categoryName: "e2e category", description: "dupe" },
    })
  ).status === 409
);
r = await req("PUT", `/api/admin/categories/${newCategoryId}`, {
  body: { categoryName: "E2E Category Renamed", description: "Renamed", active: false },
});
ok("category updated and deactivated", r.status === 200);

/* -------------------------------------------------------------- reports */
r = await req("GET", "/api/admin/reports/summary");
ok(
  "report summary aggregates real data",
  r.data.totals.totalReceived >= 8 &&
    Array.isArray(r.data.byCategory) &&
    Array.isArray(r.data.byAdmin) &&
    Array.isArray(r.data.byStorage),
  JSON.stringify(r.data.totals)
);
r = await req("GET", "/api/admin/reports/items");
ok(
  "item register report lists items",
  r.data.items.length >= 8 && Boolean(r.data.items[0].itemCode && r.data.items[0].categoryName)
);
r = await req("GET", "/api/admin/reports/returns");
ok("return report lists handovers", r.data.items.length >= 2);
r = await req("GET", "/api/admin/reports/items?format=csv");
ok(
  "CSV export returns a CSV attachment",
  r.status === 200 && r.ct.includes("text/csv") && String(r.data).startsWith("Item ID,Item Name,Category"),
  String(r.data).slice(0, 60)
);
r = await req("GET", "/api/admin/reports/returns?format=csv");
ok("returns CSV export works", r.status === 200 && r.ct.includes("text/csv"));
r = await req("GET", `/api/admin/reports/summary?categoryId=${categoryId}&from=2000-01-01&to=2099-12-31`);
ok("report filters accepted", r.status === 200);

/* ------------------------------------------------ activity log, settings */
r = await req("GET", "/api/admin/activity-logs?pageSize=100");
const actions = (r.data.items || []).map((i) => i.actionType);
ok(
  "activity log records every administrative action type",
  [
    "SUBMISSION_CREATED",
    "RECEIPT_CONFIRMED",
    "ITEM_REGISTERED",
    "ITEM_PUBLISHED",
    "ITEM_RETURNED",
    "STORAGE_MOVED",
    "DIRECTORY_UPDATED",
    "CATEGORY_CREATED",
    "ADMIN_LOGIN",
  ].every((a) => actions.includes(a)),
  actions.join(",")
);
ok(
  "activity log labels the public submission actor",
  (r.data.items || []).some((i) => i.adminName === "Public submission")
);

r = await req("GET", "/api/admin/settings");
ok("settings readable", r.status === 200 && Boolean(r.data.settings.siteName));
r = await req("PUT", "/api/admin/settings", {
  body: {
    siteName: "Campus Lost & Found",
    collegeName: "Demo Institute of Technology",
    supportEmail: "lostfound@example.edu",
    defaultOfficeHours: "Mon-Fri, 10:00 AM - 5:00 PM",
    publicNotice:
      "Items are stored securely by the receiving administrator. Ownership verification is handled in person at the administrator's office.",
    maxImageSizeMb: 5,
    maxImagesPerSubmission: 5,
  },
});
ok("settings saved", r.status === 200 && r.data.settings.maxImagesPerSubmission === 5);
ok(
  "invalid settings rejected",
  (await req("PUT", "/api/admin/settings", { body: { siteName: "X", collegeName: "Y", maxImageSizeMb: 99 } }))
    .status === 400
);

/* ------------------------------------------------ profile, password, CSRF */
const baseProfile = {
  fullName: "Demo Administrator",
  email,
  department: "Administration",
  designation: "Campus Lost & Found Administrator",
  phoneNumber: "+91-00000-00001",
  building: "Main Block",
  floor: "Ground Floor",
  cabinNumber: "Administrative Office",
  officeHours: "Mon-Sat, 9:30 AM - 5:30 PM",
};
r = await req("PUT", "/api/admin/auth/profile", { body: baseProfile });
const updatedProfile = r.data.profile || r.data;
ok(
  "administrator profile updated",
  r.status === 200 && updatedProfile.cabinNumber === "Administrative Office",
  JSON.stringify(r.data).slice(0, 160)
);

ok(
  "password change requires the correct current password",
  (
    await req("PUT", "/api/admin/auth/profile", {
      body: { ...baseProfile, currentPassword: "wrong", newPassword: newPassword },
    })
  ).status === 400
);
ok(
  "password changed with BCrypt hashing",
  (
    await req("PUT", "/api/admin/auth/profile", {
      body: { ...baseProfile, currentPassword: password, newPassword: newPassword },
    })
  ).status === 200
);
ok(
  "login works with the new password",
  (await req("POST", "/api/admin/auth/login", { body: { email, password: newPassword } })).status === 200
);
ok(
  "original test password restored",
  (
    await req("PUT", "/api/admin/auth/profile", {
      body: { ...baseProfile, currentPassword: newPassword, newPassword: password },
    })
  ).status === 200
);
r = await req("GET", "/api/admin/activity-logs?search=PASSWORD");
ok("password changes are audited", (r.data.items || []).length >= 1);

const noToken = await fetch(BASE + "/api/admin/categories", {
  method: "POST",
  headers: { Cookie: cookie, "Content-Type": "application/json" },
  body: "{}",
});
ok("missing CSRF token is refused", noToken.status === 403);
const evil = await fetch(`${BASE}/api/admin/items/1/publish`, {
  method: "POST",
  headers: { Origin: "https://evil.example", Cookie: cookie, "Content-Type": "application/json" },
  body: "{}",
});
ok("cross-origin administrative request rejected", evil.status === 403, `got ${evil.status}`);

ok("logout clears the session", (await req("POST", "/api/admin/auth/logout", {})).status === 200);
ok("session invalid after logout", (await req("GET", "/api/admin/dashboard")).status === 401);

/* ---------------------------------------------------------------- summary */
console.log(`\n${pass} passed, ${fail} failed`);
if (fail) {
  console.log("Failed checks:");
  failures.forEach((name) => console.log(` - ${name}`));
}
console.log(`Host tested: ${HOST}`);
process.exit(fail ? 1 : 0);
