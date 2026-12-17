/* Optional end-to-end browser verification. Use only a disposable local MySQL demo deployment. */
const { chromium } = require(process.env.PLAYWRIGHT || "playwright");
const assert = require("node:assert/strict");
const base = process.env.BASE_URL || "http://127.0.0.1:8080";
const email = process.env.SEED_ADMIN_EMAIL,
  password = process.env.SEED_ADMIN_PASSWORD;
if (
  process.env.RUN_MYSQL_TESTS !== "true" ||
  !password ||
  !email ||
  !["localhost", "127.0.0.1"].includes(new URL(base).hostname)
) {
  throw Error(
    "Use a local disposable instance and set RUN_MYSQL_TESTS=true, SEED_ADMIN_EMAIL and SEED_ADMIN_PASSWORD."
  );
}
const name = "Browser test / " + Date.now();
const img = (n) => "database/photos/seed-" + n + ".jpg";
const log = (msg) => console.log("PASS ", msg);
(async () => {
  const browser = await chromium.launch({ headless: true });
  const mobile = await browser.newPage({
    viewport: { width: 390, height: 844 },
    permissions: ["clipboard-read", "clipboard-write"],
  });
  const admin = await browser.newPage({ viewport: { width: 1310, height: 860 } });
  const errors = [];
  for (const page of [mobile, admin]) {
    page.setDefaultTimeout(7000);
    page.on("pageerror", (e) => errors.push(e.message));
    page.on("response", (r) => {
      if (r.status() >= 500) errors.push(`${r.status()} ${r.url()}`);
    });
  }
  const open = async (p, url) => {
    await p.goto(base + url, { waitUntil: "networkidle" });
    assert(
      await p.evaluate(() => document.body.scrollWidth <= innerWidth + 1),
      url + " overflowed horizontally"
    );
  };
  const dialog = admin.locator("dialog[open]");
  const formField = (key) => dialog.locator(`[name="${key}"]`);
  const command = (cmd) => admin.locator(`[data-command="${cmd}"]`).first().click();
  async function save(url) {
    const pending = admin.waitForResponse(
      (r) => r.url().includes("/api/admin/" + url) && r.request().method() !== "GET"
    );
    await dialog.locator("[data-submit]").click();
    const result = await pending;
    assert(result.ok(), `${url} ${result.status()}`);
    await dialog.waitFor({ state: "hidden" });
    if (url === "submissions/" || url === "storage") return result.json();
  }
  try {
    const stats = await (await mobile.request.get(base + "/api/public/stats")).json();
    const foundDate = new Date(Date.parse(stats.campusTime + "Z") - 86400000).toISOString().slice(0, 10);
    await open(mobile, "/");
    assert.equal(await mobile.locator(".item-card").count(), 4);
    await mobile.fill("[name=search]", "backpack");
    await mobile.click(".hero-search button");
    await mobile.getByText("1 available item", { exact: true }).waitFor();
    await mobile.locator(".item-card a").first().click();
    await mobile.locator("#copyPhone").waitFor();
    assert.equal(await mobile.locator(".contact .btn-primary").getAttribute("href"), "tel:+910000000003");
    await mobile.click("#copyPhone");
    assert.equal(await mobile.evaluate(() => navigator.clipboard.readText()), "+91-00000-00003");
    await mobile.click('a[href="#office"]');
    assert.match(await mobile.innerText("#office"), /L-012/);
    await mobile.click('[data-photo="1"]');
    assert.match(await mobile.locator("#photo").getAttribute("src"), /seed-18/);
    await mobile.click("#enlarge");
    await mobile.keyboard.press("Escape");
    log("mobile search, gallery, telephone link, copy and office information");
    await open(mobile, "/found-items.html");
    await mobile.locator('#pagination [data-page="2"]').first().click();
    await mobile.waitForFunction(
      () => document.querySelector("#pagination button.active")?.textContent === "2"
    );
    await mobile.getByRole("button", { name: "Bags", exact: true }).click();
    await mobile.getByText("1 available item", { exact: true }).waitFor();
    await mobile.click("#filterToggle");
    await mobile.fill("#location", "No such hall");
    await mobile.locator("#clearEmpty").waitFor();
    await mobile.click("#clearEmpty");
    await mobile.locator(".item-card").first().waitFor();
    log("directory pagination, category selection, empty results and clearing filters");
    await mobile.click(".submit-link");
    await mobile.waitForSelector("#submitBtn:enabled");
    await mobile.fill("#itemName", name);
    await mobile.selectOption("#categoryId", "1");
    await mobile.fill("#description", "Portable headphones with cushioned ear pads.");
    await mobile.fill("#identifyingDetails", "Private sticker on the inside.");
    await mobile.fill("#foundLocation", "Library");
    await mobile.fill("#foundDate", foundDate);
    await mobile.fill("#foundTime", "09:00");
    await mobile.setInputFiles("#images", [img(12), img(10)]);
    await mobile.locator('[data-remove="1"]').click();
    const chooser = mobile.waitForEvent("filechooser");
    await mobile.click('[data-replace="0"]');
    await (await chooser).setFiles(img(8));
    await mobile.setInputFiles("#images", img(12));
    assert.equal(await mobile.locator(".photo-tile").count(), 2);
    await mobile.fill("#finderName", "Test Finder");
    await mobile.fill("#finderPhone", "+91-00000-10000");
    await mobile.fill("#finderDepartment", "Testing");
    await mobile.selectOption("#selectedAdminId", "3");
    assert.match(await mobile.innerText("#adminInfo"), /Librarian/);
    await mobile.check("[name=alreadyHandedOver]");
    await mobile.click("#submitBtn");
    await mobile.waitForSelector("#refNumber:visible");
    const reference = await mobile.innerText("#refNumber");
    assert.match(reference, /^SUB-\d+$/);
    log("multi-photo preview, replacement, removal, staff choice and reference");
    await open(admin, "/admin/dashboard.html");
    assert(admin.url().includes("admin-login.html"));
    await admin.fill("#email", email);
    await admin.fill("#password", password);
    await admin.click("#loginBtn");
    await admin.waitForSelector(".stats");
    await admin.locator('.sidebar a[href$="submissions.html"]').click();
    await admin.locator("tr").filter({ hasText: reference }).getByText("Review").click();
    await admin.getByText("Test Finder", { exact: true }).waitFor();
    await command("confirm");
    await formField("storageLocationId").selectOption("2");
    assert.equal(await formField("receiptConfirmed").isChecked(), false);
    await formField("receiptConfirmed").check();
    const received = await save("submissions/");
    assert.equal(received.status, "RECEIVED");
    await admin.getByText("Open " + received.itemCode).click();
    await admin.locator("[data-command=publish]").waitFor();
    const publicLink = "/item-details.html?code=" + received.itemCode;
    await open(mobile, publicLink);
    assert.match(await mobile.innerText("#detail"), /not currently available/);
    await command("publish");
    await dialog.locator("[data-confirm]").click();
    await admin.locator("[data-command=unpublish]").waitFor();
    await open(mobile, publicLink);
    assert.match(await mobile.innerText(".contact"), /Fernandes/);
    assert.doesNotMatch(await mobile.innerText("#detail"), /Test Finder|Private sticker|LOC-00|10000/);
    log("protected login, review, receipt, registration and explicit publication");
    await command("move");
    await formField("storageLocationId").selectOption("1");
    await save("items/");
    await admin
      .locator(".audit-list strong")
      .filter({ hasText: /storage moved/i })
      .first()
      .waitFor();
    await command("replace-photo");
    await dialog.locator("[type=file]").setInputFiles(img(7));
    await save("items/");
    await admin.waitForFunction(() => document.querySelector("#currentImage")?.complete);
    await command("return");
    await formField("receivingPersonName").fill("Demo recipient");
    await formField("handoverConfirmed").check();
    await save("items/");
    await admin.getByText("Demo recipient", { exact: true }).waitFor();
    await open(mobile, publicLink);
    assert.match(await mobile.innerText("#detail"), /not currently available/);
    await open(admin, "/admin/returns.html?history=1");
    assert.match(await admin.innerText("#returnContent"), /Demo recipient/);
    log("photograph management, movement, return, history and removal from public view");
    await open(admin, "/admin/inventory.html");
    await command("register");
    await formField("itemName").fill("Direct " + name);
    await formField("categoryId").selectOption("4");
    await formField("foundLocation").fill("Library");
    await formField("foundDate").fill(foundDate);
    await formField("receivedByAdminId").selectOption("3");
    await formField("publicDescription").fill("A plain navy school bag.");
    await dialog.locator("[type=file]").setInputFiles(img(2));
    await formField("storageLocationId").selectOption("2");
    await formField("receiptConfirmed").check();
    await save("items");
    await admin.waitForURL("**/admin/item-details.html?id=*");
    await admin.getByText("Direct " + name, { exact: true }).waitFor();
    log("direct registration with a required photograph");
    const directId = new URL(admin.url()).searchParams.get("id");
    await open(admin, "/admin/categories.html");
    await command("new");
    await formField("categoryName").fill("Browser category");
    await save("categories");
    const categoryRow = admin.locator("tr").filter({ hasText: "Browser category" });
    await categoryRow.getByRole("button", { name: "Deactivate" }).click();
    await dialog.locator("[data-confirm]").click();
    await categoryRow.getByText("Inactive").waitFor();
    assert(
      !(await (await mobile.request.get(base + "/api/public/categories")).json()).categories.some(
        (c) => c.categoryName === "Browser category"
      )
    );
    log("category creation and deactivation reflected in submission choices");
    await open(admin, "/admin/storage.html");
    await command("new");
    await formField("building").fill("Browser annex");
    await formField("floor").fill("Ground");
    await formField("room").fill("Reception");
    const place = await save("storage");
    const storageRow = admin.locator("tr").filter({ hasText: place.locationCode });
    await storageRow.getByRole("button", { name: "Assign item" }).click();
    await formField("itemId").selectOption(directId);
    await save("items/");
    await storageRow.getByRole("button", { name: "View" }).click();
    await dialog.getByText("Direct " + name, { exact: true }).waitFor();
    await dialog
      .locator(".audit-list")
      .getByText(/storage moved/i)
      .first()
      .waitFor();
    await dialog.locator(".modal-foot [data-close]").click();
    log("physical location creation, assignment and movement history");
    await open(admin, "/admin/faculty-directory.html");
    const librarian = admin.locator("tr").filter({ hasText: "ADMIN-0003" });
    await librarian.getByRole("button", { name: "Edit" }).click();
    await formField("phoneNumber").fill("+91-00000-00083");
    await formField("cabinNumber").fill("Demo 83");
    await save("directory/");
    await open(mobile, "/item-details.html?code=ITEM-000013");
    assert.equal(await mobile.locator(".contact .btn-primary").getAttribute("href"), "tel:+910000000083");
    assert.match(await mobile.innerText("#office"), /Demo 83/);
    log("directory edits immediately update the public phone and office");
    await open(admin, "/admin/settings.html");
    await admin.fill("#settingsForm [name=publicNotice]", "Demo office pickup only.");
    await admin.click("#settingsForm button[type=submit]");
    await admin.getByText("Application settings saved.", { exact: true }).waitFor();
    await open(mobile, "/");
    assert.match(await mobile.innerText("#siteFooter"), /Demo office pickup only/);
    log("settings persist across browser contexts");
    for (const route of ["activity-logs", "reports"]) {
      await open(admin, `/admin/${route}.html`);
      assert.doesNotMatch(
        await admin.innerText("#view"),
        /Unable to load|could not be loaded|Could not create/
      );
    }
    const download = admin.waitForEvent("download");
    await admin.getByText("Export returns CSV").click();
    assert.match((await download).suggestedFilename(), /returns-report\.csv$/);
    await admin.click("#logout");
    await admin.waitForURL("**/admin-login.html?logout=1");
    assert.deepEqual(errors, []);
    log("all remaining modules, CSV download, logout, no browser errors");
  } catch (e) {
    console.log("Current page:", admin.url(), mobile.url());
    console.log(
      "Form errors:",
      await admin.locator(".form-error:visible").allTextContents(),
      await mobile.locator(".form-error:visible").allTextContents()
    );
    throw e;
  } finally {
    await browser.close();
  }
})().catch((e) => {
  console.error(e);
  process.exit(1);
});
