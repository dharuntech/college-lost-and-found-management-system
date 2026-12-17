/* Administrator directory, physical storage, categories, reports and settings. */
(function () {
  "use strict";
  const {
    esc,
    icon,
    fmtDate,
    fmtDateTime,
    statusBadge,
    activeBadge,
    toast,
    emptyState,
    loadingBlock,
    options,
    qs,
    openModal,
    confirmDialog,
    debounce,
  } = window.LF;
  const {
    A,
    id,
    view,
    pages,
    state,
    url,
    lookups,
    staffAvailable,
    address,
    link,
    button,
    panel,
    table,
    details,
    cell,
    stat,
    bars,
    auditList,
    field,
    checkbox,
    formObject,
    selectFilter,
    searchBox,
    resetButton,
    categoryOptions,
    listing,
    bindActions,
    safe,
    submitDialog,
    signOut,
    shell,
  } = window.LFAdmin;
  const btns = (content) => `<div class="btn-row">${content}</div>`;
  const listFrame = (
    title,
    action,
    filters
  ) => `<div class="page-tools"><p>${esc(title)}</p>${button(action, "new", "", "primary", "plus", false)}</div>
    <form class="toolbar" id="filters">${filters}${resetButton}</form><div class="card card-flush" id="listHost"></div>`;
  const dialog = (title, body) =>
    openModal({
      title,
      body,
      wide: true,
      footer: '<button class="btn btn-primary" type="button" data-close>Close</button>',
    });
  const itemList = (items) =>
    table(
      ["Item", "Status", "Found", "Actions"],
      items.map((i) => [
        cell(i.itemName, i.itemCode),
        statusBadge(i.status),
        fmtDate(i.foundDate),
        link("View", url("item-details", i.id)),
      ]),
      "No items here"
    );
  const text = (name, label, value, required = true, max = 120, wide = false) =>
    field(name, label, value, "text", `maxlength="${max}"`, wide, required);
  const notes = (value) =>
    field("description", "Description", value, "textarea", 'maxlength="500"', true, false);
  const toggleButton = (row) =>
    button(row.active ? "Deactivate" : "Activate", "toggle", row.id, row.active ? "outline" : "ok");
  function contactFields(profile = {}, self = false) {
    const required = !self;
    return `${text("fullName", "Full name", profile.fullName, true, 150)}
      ${field("email", "Account email (private)", profile.email, "email", 'maxlength="190" autocomplete="off"')}
      ${text("department", "Department", profile.department, required)}${text("designation", "Designation", profile.designation, required)}
      ${field("phoneNumber", "Official phone", profile.phoneNumber, "tel", 'maxlength="40"', false, required)}
      ${field("officialEmail", "Public email (optional)", profile.officialEmail, "email", 'maxlength="190"', false, false)}
      ${text("building", "College building", profile.building, required)}${text("floor", "Floor", profile.floor, required, 60)}
      ${text("cabinNumber", "Office / cabin number", profile.cabinNumber, required, 60)}${text("officeHours", "Office hours (optional)", profile.officeHours, false)}
      ${checkbox("publicContactEnabled", "Show this profile to visitors and accept found items.", profile.publicContactEnabled !== false)}`;
  }
  async function directoryForm(profile, done) {
    const create = !profile;
    await submitDialog({
      title: create ? "Add admin / faculty member" : "Edit " + profile.adminCode,
      submitLabel: create ? "Create profile" : "Save changes",
      html: `<p class="form-note">Only official contact details and the office address are shared with visitors. The account email is private.</p>
        <div class="form-grid">${contactFields(profile || {})}
        ${
          create
            ? `${checkbox("portalAccess", "Grant this person administrative portal access.")}
          <div class="span-2" data-password hidden>${field("password", "Initial password (12+ characters)", "", "password", 'minlength="12" maxlength="72" autocomplete="new-password"', true, false)}</div>`
            : ""
        }</div>`,
      onOpen: (form) => {
        if (!create) return;
        const portal = form.elements.portalAccess,
          pw = form.elements.password;
        portal.onchange = () => {
          form.querySelector("[data-password]").hidden = !portal.checked;
          pw.required = portal.checked;
          if (!portal.checked) pw.value = "";
        };
      },
      send: (data) => (create ? A.post("/directory", data) : A.put("/directory/" + profile.id, data)),
      success: "Contact profile saved.",
      done,
    });
  }
  async function showProfile(n) {
    const a = await A.get("/directory/" + n);
    dialog(
      a.fullName,
      details([
        ["Admin ID", a.adminCode],
        ["Account email", a.email],
        ["Department", a.department],
        ["Designation", a.designation],
        ["Official phone", a.phoneNumber],
        ["Official email", a.officialEmail],
        ["Building", a.building],
        ["Floor", a.floor],
        ["Office / cabin", a.cabinNumber],
        ["Office hours", a.officeHours],
        ["Portal access", a.role === "FACULTY" ? "Contact only" : "Administrator"],
        ["Status", a.active ? "Active" : "Inactive"],
        ["Directory listing", a.publicContactEnabled ? "Public" : "Private"],
      ]) + `<h3 class="modal-subtitle">Items in custody</h3>${itemList(a.items)}`
    );
  }
  async function reassign(row, done) {
    await lookups("staff");
    const others = state.staff.filter((a) => a.id !== row.id && staffAvailable(a));
    if (!others.length) throw new Error("Add another active public contact first.");
    await submitDialog({
      title: "Transfer responsibility",
      wide: false,
      submitLabel: "Reassign",
      html: `<p class="form-note">Transfer all open items and pending submissions from ${esc(row.fullName)}. The original inventory receiver and all past returns remain unchanged.</p>
        ${field("toAdminId", "New responsible administrator", options(others, "id", "fullName", "", "Select a staff member"), "select")}`,
      send: async (data) => {
        const result = await A.post(`/directory/${row.id}/reassign-items`, data);
        toast(
          `Transferred ${result.itemsReassigned} items and ${result.submissionsReassigned} pending submissions.`,
          "success"
        );
      },
      done,
    });
  }
  pages.directory = async () => {
    view.innerHTML = listFrame(
      "Maintain the staff contacts shown on item listings.",
      "Add profile",
      searchBox("Search name, email or department") +
        selectFilter("department", "Department", '<option value="">All departments</option>')
    );
    const load = listing({
      form: id("filters"),
      host: id("listHost"),
      endpoint: "/directory",
      render: (rows) =>
        table(
          ["Admin / Faculty", "Department", "Official contact", "Open items", "Account", "Actions"],
          rows.map((a) => [
            cell(a.fullName, a.adminCode),
            cell(a.department, a.designation),
            cell(a.phoneNumber || "No phone", [a.building, a.cabinNumber].filter(Boolean).join(" · ")),
            cell(`${a.itemCount} in custody`, `${a.pendingCount} pending`),
            `${activeBadge(a.active)}<small>${a.role === "FACULTY" ? "Contact only" : "Portal admin"}${a.publicContactEnabled ? "" : " · Private"}</small>`,
            `<div class="directory-actions">${button("View", "view", a.id)}${button("Edit", "edit", a.id)}${a.id !== state.profile.id ? toggleButton(a) : ""}${a.itemCount + a.pendingCount ? button("Reassign", "reassign", a.id) : ""}</div>`,
          ]),
          "No profiles found"
        ),
      meta: (response) => {
        const field = id("filters").elements.department;
        field.innerHTML = options(
          response.departments.map((name) => ({ name })),
          "name",
          "name",
          field.value,
          "All departments"
        );
      },
      actions: (rows, done) => {
        const find = (n) => rows.find((a) => a.id === n);
        return {
          view: showProfile,
          edit: (n) => directoryForm(find(n), done),
          reassign: (n) => reassign(find(n), done),
          toggle: async (n) => {
            const a = find(n),
              verb = a.active ? "Deactivate" : "Activate";
            const proceed = await confirmDialog({
              title: `${verb} ${a.fullName}?`,
              message: a.active
                ? "Reassign any open items first. Historical associations will be retained."
                : "This profile will be reactivated.",
              danger: a.active,
              confirmLabel: verb,
            });
            if (proceed) {
              await A.put(`/directory/${n}/status`, { active: !a.active });
              toast("Account status updated.", "success");
              await done();
            }
          },
        };
      },
    });
    bindActions(view, { new: () => directoryForm(null, load) });
  };

  async function storageForm(row, done) {
    const l = row || {};
    await submitDialog({
      title: row ? `Edit ${l.locationCode}` : "Add storage location",
      submitLabel: row ? "Save changes" : "Add location",
      html: `<p class="form-note">Storage addresses are private. Use the inventory movement action when moving a physical item.</p>
        <div class="form-grid">${text("building", "Building", l.building)}${text("floor", "Floor", l.floor, true, 60)}
        ${text("room", "Room", l.room)}${text("cabinet", "Cabinet", l.cabinet, false, 60)}${text("shelf", "Shelf", l.shelf, false, 60)}
        ${text("locker", "Locker", l.locker, false, 60)}${text("box", "Box", l.box, false, 60)}${notes(l.description)}
        ${row ? checkbox("active", "Location accepts item assignments.", l.active) : ""}</div>`,
      send: (data) => (row ? A.put("/storage/" + l.id, data) : A.post("/storage", data)),
      success: "Storage location saved.",
      done,
    });
  }
  async function locationDetails(n) {
    const l = await A.get("/storage/" + n);
    dialog(
      l.locationCode + " · " + l.building,
      details([
        ["Full address", address(l)],
        ["Description", l.description],
        ["Status", l.active ? "Active" : "Inactive"],
      ]) +
        `<h3 class="modal-subtitle">Items stored here</h3>${itemList(l.items)}
      <h3 class="modal-subtitle">Storage history</h3>${auditList(l.history.map((h) => ({ ...h, description: h.itemCode + " · " + h.description })))}`
    );
  }
  async function assignLocation(l, done) {
    const find = async (search) => {
      const result = await A.get("/items" + qs({ search, inCustody: true, pageSize: 50 }));
      const choices = result.items
        .filter((i) => i.storageLocationId !== l.id)
        .map((i) => ({ id: i.id, label: `${i.itemCode} · ${i.itemName} (${i.locationCode})` }));
      return options(choices, "id", "label", "", choices.length ? "Select an item" : "No matching items");
    };
    const items = await find("");
    await submitDialog({
      title: "Move to " + l.locationCode,
      wide: false,
      submitLabel: "Record movement",
      html: `<p class="form-note">Destination: ${esc(address(l))}</p>${field("lookup", "Find an item", "", "search", 'placeholder="Item ID or name"', false, false)}
        ${field("itemId", "Item currently in custody", items, "select")}${text("description", "Movement note", "", false, 500, true)}`,
      onOpen: (form) => {
        const input = form.elements.lookup,
          select = form.elements.itemId;
        input.oninput = debounce(async () => {
          const q = input.value;
          const choices = await safe(() => find(q));
          if (input.value === q && choices) select.innerHTML = choices;
        }, 250);
      },
      send: (data) =>
        A.post(`/items/${data.itemId}/move`, { storageLocationId: l.id, description: data.description }),
      success: "Storage movement recorded.",
      done,
    });
  }
  pages.storage = async () => {
    view.innerHTML = listFrame(
      "Exact storage details are available only to authorized staff.",
      "Add location",
      searchBox("Search by location code, building, room or cabinet") +
        selectFilter(
          "active",
          "Location status",
          '<option value="">All locations</option><option value="true">Active</option><option value="false">Inactive</option>'
        )
    );
    const load = listing({
      form: id("filters"),
      host: id("listHost"),
      endpoint: "/storage",
      key: "locations",
      render: (rows) =>
        table(
          ["Location", "Storage address", "Items", "Status", "Actions"],
          rows.map((l) => [
            cell(l.locationCode, l.description),
            cell(
              [l.building, l.floor, l.room].filter(Boolean).join(" · "),
              [
                l.cabinet && "Cabinet " + l.cabinet,
                l.shelf && "Shelf " + l.shelf,
                l.locker && "Locker " + l.locker,
                l.box && "Box " + l.box,
              ]
                .filter(Boolean)
                .join(" · ")
            ),
            l.itemCount,
            activeBadge(l.active),
            `<div class="directory-actions">${button("View", "view", l.id)}${button("Edit", "edit", l.id)}${l.active ? button("Assign item", "assign", l.id) : ""}${toggleButton(l)}</div>`,
          ]),
          "No locations found",
          "Add an active location before confirming receipts."
        ),
      actions: (rows, done) => {
        const find = (n) => rows.find((l) => l.id === n);
        return {
          view: locationDetails,
          edit: (n) => storageForm(find(n), done),
          assign: (n) => assignLocation(find(n), done),
          toggle: async (n) => {
            const l = find(n),
              verb = l.active ? "Deactivate" : "Activate";
            if (
              !(await confirmDialog({
                title: `${verb} ${l.locationCode}?`,
                message: l.active
                  ? "A location must be empty before deactivation."
                  : "Allow new assignments here?",
                confirmLabel: verb,
                danger: l.active,
              }))
            )
              return;
            await A.put("/storage/" + l.id, { ...l, active: !l.active });
            toast("Location status updated.", "success");
            await done();
          },
        };
      },
    });
    bindActions(view, { new: () => storageForm(null, load) });
  };

  async function categoryForm(c, done) {
    await submitDialog({
      title: c ? "Edit category" : "Add category",
      submitLabel: c ? "Save changes" : "Add category",
      wide: false,
      html: `${text("categoryName", "Category name", c?.categoryName)}${notes(c?.description)}${c ? checkbox("active", "Available for new submissions", c.active) : ""}`,
      send: (data) => (c ? A.put("/categories/" + c.id, data) : A.post("/categories", data)),
      success: "Category saved.",
      done,
    });
  }
  pages.categories = async () => {
    view.innerHTML = `<div class="page-tools"><p>Inactive categories stay linked to existing records but cannot be used for new submissions.</p>${button("Add category", "new", "", "primary", "plus", false)}</div>
      <div class="card card-flush" id="listHost"></div>`;
    const load = listing({
      host: id("listHost"),
      endpoint: "/categories",
      key: "categories",
      render: (rows) =>
        table(
          ["Category", "Description", "Inventory", "Available", "Submissions", "Status", "Actions"],
          rows.map((c) => [
            cell(c.categoryName),
            esc(c.description || "—"),
            `<a href="${url("inventory")}?categoryId=${c.id}">${Number(c.itemCount)} items</a>`,
            c.availableCount,
            c.submissionCount,
            activeBadge(c.active),
            btns(button("Edit", "edit", c.id) + toggleButton(c)),
          ]),
          "No categories found"
        ),
      actions: (rows, done) => {
        const find = (n) => rows.find((c) => c.id === n);
        return {
          edit: (n) => categoryForm(find(n), done),
          toggle: async (n) => {
            const c = find(n);
            if (
              !(await confirmDialog({
                title: `${c.active ? "Deactivate" : "Activate"} ${c.categoryName}?`,
                message: `The ${c.itemCount} associated inventory records and ${c.submissionCount} submissions will be preserved.`,
                confirmLabel: c.active ? "Deactivate" : "Activate",
                danger: c.active,
              }))
            )
              return;
            await A.put("/categories/" + n, {
              categoryName: c.categoryName,
              description: c.description,
              active: !c.active,
            });
            toast("Category updated.", "success");
            await done();
          },
        };
      },
    });
    bindActions(view, { new: () => categoryForm(null, load) });
  };

  function monthlyChart(rows) {
    if (!rows.length) return emptyState("No activity in this period");
    const biggest = Math.max(1, ...rows.flatMap((r) => [r.received, r.returned]));
    return `<div class="report-months">${rows
      .map(
        (r) =>
          `<div><strong>${esc(r.month)}</strong><div class="bar-chart">${["received", "returned"]
            .map(
              (k) =>
                `<div class="bar-row"><span>${k === "received" ? "Received" : "Returned"}</span><div class="bar-track"><div style="width:${(Number(r[k]) / biggest) * 100}%"></div></div><strong>${Number(r[k])}</strong></div>`
            )
            .join("")}</div></div>`
      )
      .join("")}</div>`;
  }
  pages.reports = async () => {
    await lookups("categories");
    view.innerHTML = `<form class="toolbar extra" id="filters">
      ${field("from", "From date", "", "date", "", false, false)}${field("to", "To date", "", "date", "", false, false)}
      ${field("categoryId", "Category", categoryOptions("", "All categories", true), "select", "", false, false)}
      <button class="btn btn-primary" type="submit">Run report</button>${resetButton}</form>
      <div id="reportHost" class="stack"></div>`;
    const form = id("filters"),
      host = id("reportHost");
    let version = 0;
    async function run() {
      const seq = ++version;
      const filter = formObject(form);
      const query = qs(filter);
      if (filter.to && filter.from && filter.to < filter.from) {
        host.innerHTML = emptyState("Invalid date range", "Choose an end date on or after the start date.");
        return;
      }
      host.innerHTML = loadingBlock("Preparing reports…");
      try {
        const [summary, result] = await Promise.all([
          A.get("/reports/summary" + query),
          A.get("/reports/items" + query),
        ]);
        if (seq !== version) return;
        const t = summary.totals;
        const download = (kind) =>
          `<a class="btn btn-outline btn-sm" href="/api/admin/reports/${kind}${qs({ ...filter, format: "csv" })}" download>Export ${kind} CSV</a>`;
        host.innerHTML = `<div class="page-tools"><p class="report-note">Inventory uses receipt dates. Return totals and return exports use actual collection dates.</p>${btns(download("items") + download("returns"))}</div>
          <div class="stats">${stat("Items received", t.totalReceived, "box")}${stat("Available", t.totalAvailable, "check-circle", "green")}${stat("Returned", t.totalReturned, "return")}${stat("Remaining inventory", t.totalUnclaimed, "shelf", "gold")}</div>
          <div class="grid grid-2 equal">
            ${panel("Monthly inventory trends", monthlyChart(summary.trend))}
            ${panel(
              "Items by category",
              bars(
                summary.byCategory.filter((r) => r.count > 0),
                "categoryName"
              )
            )}
            ${panel(
              "Items by administrator",
              bars(
                summary.byAdmin.filter((r) => r.count > 0),
                "adminName"
              )
            )}
            ${panel("Items by storage location", bars(summary.byStorage.filter((r) => r.count > 0).map((r) => ({ name: `${r.locationCode} · ${r.building}`, count: r.count }))))}
          </div>
          ${panel(
            "Item register (" + result.items.length + ")",
            table(
              ["Item", "Category", "Received", "Responsible admin", "Storage", "Status", "Returned"],
              result.items.map((i) => [
                cell(i.itemName, i.itemCode),
                esc(i.categoryName),
                fmtDate(i.receivedAt),
                esc(i.responsibleAdmin),
                esc(i.storageLocation),
                statusBadge(i.status),
                fmtDate(i.returnedAt),
              ]),
              "No items received in this period"
            ),
            '<span class="hint">Private administrator report</span>',
            "card-flush"
          )}`;
      } catch (e) {
        if (seq === version) host.innerHTML = emptyState("Could not create the report", e.message);
      }
    }
    form.onsubmit = (e) => {
      e.preventDefault();
      run();
    };
    form.onreset = () => setTimeout(run);
    form.onchange = run;
    await run();
  };
  pages["activity-logs"] = async () => {
    view.innerHTML = `<form class="toolbar" id="filters">${searchBox("Search by administrator, record ID or description")}
      ${selectFilter("actionType", "Action type", '<option value="">All actions</option>')}${resetButton}</form>
      <div id="logsHost" class="card card-flush"></div><div class="pagination" id="logPagination"></div>
      <p class="hint">This audit trail is read-only. Dates and times are shown in campus time.</p>`;
    listing({
      form: id("filters"),
      host: id("logsHost"),
      paging: id("logPagination"),
      endpoint: "/activity-logs",
      pageSize: 20,
      meta: (data) => {
        const select = id("filters").elements.actionType;
        select.innerHTML = options(
          data.actionTypes.map((a) => ({ key: a, label: a.replaceAll("_", " ") })),
          "key",
          "label",
          select.value,
          "All actions"
        );
      },
      render: (rows) =>
        table(
          ["Action ID", "Administrator", "Action / Record", "Description", "Time"],
          rows.map((r) => [
            "#" + r.id,
            cell(r.adminName, r.adminUserId ? "Admin #" + r.adminUserId : ""),
            cell(
              r.actionType.replaceAll("_", " ").toLowerCase(),
              `${r.entityType.replaceAll("_", " ")} · ${r.entityId}`
            ),
            esc(r.description),
            fmtDateTime(r.timestamp),
          ]),
          "No matching activity"
        ),
    });
  };
  pages.settings = async () => {
    const data = await A.get("/settings"),
      p = state.profile,
      s = data.settings;
    const adminForm = (name, inside, label) =>
      `<form id="${name}"><div class="form-grid">${inside}</div><div class="form-error hidden" role="alert"></div><button type="submit" class="btn btn-primary">${esc(label)}</button></form>`;
    const profile = adminForm("profileForm", contactFields(p, true), "Save profile");
    const passwords = adminForm(
      "passwordForm",
      field(
        "currentPassword",
        "Current password",
        "",
        "password",
        'autocomplete="current-password" maxlength="72"',
        true
      ) +
        field(
          "newPassword",
          "New password",
          "",
          "password",
          'autocomplete="new-password" minlength="12" maxlength="72"',
          true
        ) +
        `<p class="hint span-2">Use at least 12 characters. Changing your password signs out other devices.</p>`,
      "Update password"
    );
    const config = adminForm(
      "settingsForm",
      text("siteName", "Application name", s.siteName) +
        text("collegeName", "College name", s.collegeName, true, 180) +
        field("supportEmail", "Support email", s.supportEmail, "email", 'maxlength="190"', false, false) +
        text("defaultOfficeHours", "Default office hours", s.defaultOfficeHours, false) +
        field("maxImageSizeMb", "Max photo size (1–10 MB)", s.maxImageSizeMb, "number", 'min="1" max="10"') +
        field(
          "maxImagesPerSubmission",
          "Max photos per item (1–5)",
          s.maxImagesPerSubmission,
          "number",
          'min="1" max="5"'
        ) +
        field("publicNotice", "Footer notice", s.publicNotice, "textarea", 'maxlength="600"', true, false),
      "Save application settings"
    );
    view.innerHTML = `<div class="grid grid-2">
        ${panel("My profile", `<p class="hint">Enable your public profile after filling in the office location, role, department and phone.</p>${profile}`)}
        <div class="stack">${panel("Change password", passwords)}
          ${panel(
            "Accounts & storage",
            details([
              ["My account", p.adminCode],
              ["Portal admins", String(data.counts.portalAdmins)],
              ["Staff profiles", String(data.counts.admins)],
            ]) +
              `<div class="modal-subtitle"></div>` +
              btns(
                link("Manage accounts", url("faculty-directory")) +
                  link("Manage storage", url("storage")) +
                  button("Logout", "logout", "", "danger")
              )
          )}
        </div></div>${panel("Application settings", config)}`;
    function save(name, fn, message) {
      const form = id(name);
      form.onsubmit = async (e) => {
        e.preventDefault();
        const submit = form.querySelector("button[type=submit]");
        const error = form.querySelector(".form-error");
        error.classList.add("hidden");
        submit.disabled = true;
        try {
          await fn(formObject(form));
          toast(message, "success");
        } catch (err) {
          error.textContent = err.message;
          error.classList.remove("hidden");
        } finally {
          submit.disabled = false;
        }
      };
    }
    save(
      "profileForm",
      async (input) => {
        state.profile = await A.put("/auth/profile", input);
        shell();
      },
      "Profile saved."
    );
    save(
      "passwordForm",
      async (input) => {
        await A.put("/auth/profile", { ...state.profile, ...input });
        id("passwordForm").reset();
      },
      "Password updated."
    );
    save(
      "settingsForm",
      async (input) => {
        const updated = await A.put("/settings", input);
        Object.assign(state.settings, updated.settings);
      },
      "Application settings saved."
    );
    bindActions(view, { logout: signOut });
  };
})();
