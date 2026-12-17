/* Shared admin shell, data controls and form builders. No directory or inventory data lives in the browser after sign-out. */
(function () {
  "use strict";
  const {
    api,
    esc,
    icon,
    toast,
    emptyState,
    loadingBlock,
    qs,
    fmtDateTime,
    renderPagination,
    options,
    debounce,
    statusBadge,
    formModal,
    confirmDialog,
  } = window.LF;
  const id = (key) => document.getElementById(key);
  const view = id("view");
  const page = document.body.dataset.page;
  const params = new URLSearchParams(location.search);
  const nav = [
    ["dashboard", "Dashboard", "grid"],
    ["submissions", "Pending Submissions", "inbox"],
    ["inventory", "Found Items Inventory", "box"],
    ["returns", "Item Returns", "return"],
    ["directory", "Admin / Faculty", "people", "faculty-directory"],
    ["storage", "Storage Locations", "shelf"],
    ["categories", "Categories", "tag"],
    ["reports", "Reports & Analytics", "reports"],
    ["activity-logs", "Activity Logs", "activity"],
    ["settings", "Settings", "settings"],
  ];
  const pages = {};
  const state = { profile: null, staff: [], categories: [], storage: [], settings: {}, offset: 0 };
  const now = () => new Date(Date.now() + state.offset).toISOString().slice(0, 16);
  function handleError(e) {
    if (e.status === 401) location.replace("/admin-login.html?expired=1");
    throw e;
  }
  const A = Object.fromEntries(
    ["get", "post", "put", "del", "postForm"].map((method) => [
      method,
      (path, ...args) => api[method]("/api/admin" + path, ...args).catch(handleError),
    ])
  );
  const url = (module, recordId) =>
    `/admin/${module}.html${recordId !== undefined ? "?id=" + encodeURIComponent(recordId) : ""}`;
  const staffAvailable = (a) => a.active && a.publicContactEnabled;
  const address = (l) =>
    [
      l.locationCode,
      l.building,
      l.floor,
      l.room,
      l.cabinet && "Cabinet " + l.cabinet,
      l.shelf && "Shelf " + l.shelf,
      l.locker && "Locker " + l.locker,
      l.box && "Box " + l.box,
    ]
      .filter(Boolean)
      .join(" · ");
  const itemAddress = (i) =>
    address({
      locationCode: i.locationCode,
      building: i.storageBuilding,
      floor: i.storageFloor,
      room: i.storageRoom,
      cabinet: i.storageCabinet,
      shelf: i.storageShelf,
      locker: i.storageLocker,
      box: i.storageBox,
    });
  const asOptions = (items, fn) => items.map((record) => ({ id: record.id, label: fn(record) }));
  const categoryOptions = (value = "", placeholder = "Select a category", all = false) =>
    options(
      state.categories.filter((c) => all || c.active || String(c.id) === String(value)),
      "id",
      "categoryName",
      value,
      placeholder
    );
  const staffOptions = (value = "", placeholder = "Select an administrator", filter = staffAvailable) =>
    options(
      asOptions(state.staff.filter(filter), (a) => `${a.fullName} — ${a.department}`),
      "id",
      "label",
      value,
      placeholder
    );
  const storageOptions = (value = "", placeholder = "Select a storage location", filter = (l) => l.active) =>
    options(asOptions(state.storage.filter(filter), address), "id", "label", value, placeholder);
  async function lookups(...names) {
    const loaders = {
      staff: async () => (state.staff = (await A.get("/directory")).items),
      categories: async () => (state.categories = (await A.get("/categories")).categories),
      storage: async () => (state.storage = (await A.get("/storage")).locations),
    };
    await Promise.all(names.map((n) => loaders[n]()));
  }
  function link(label, href, kind = "outline", ico = "", small = true) {
    return `<a class="btn btn-${kind}${small ? " btn-sm" : ""}" href="${esc(href)}">${ico ? icon(ico, 17) : ""}${esc(label)}</a>`;
  }
  function button(label, action, itemId = "", kind = "outline", ico = "", small = true) {
    return `<button class="btn btn-${kind}${small ? " btn-sm" : ""}" type="button" data-command="${esc(action)}" data-id="${esc(itemId)}">${ico ? icon(ico, 17) : ""}${esc(label)}</button>`;
  }
  function panel(title, body, tools = "", extra = "") {
    return `<section class="card ${extra}"><div class="card-head"><h2>${esc(title)}</h2>${tools}</div>${body}</section>`;
  }
  function table(headers, rows, empty = "No matching records", hint = "") {
    if (!rows.length) return emptyState(empty, hint);
    return `<div class="table-wrap"><table class="data"><thead><tr>${headers.map((h) => `<th scope="col">${esc(h)}</th>`).join("")}</tr></thead>
      <tbody>${rows.map((cols) => `<tr>${cols.map((content, i) => `<td data-label="${esc(headers[i])}"><div>${content ?? "—"}</div></td>`).join("")}</tr>`).join("")}</tbody></table></div>`;
  }
  function details(entries) {
    return `<dl class="kv">${entries.map(([label, value]) => `<div><dt>${esc(label)}</dt><dd>${esc(value || "—")}</dd></div>`).join("")}</dl>`;
  }
  function cell(primary, secondary = "") {
    return `<strong>${esc(primary)}</strong>${secondary ? `<small>${esc(secondary)}</small>` : ""}`;
  }
  const thumb = (item, secondary) =>
    `<div class="thumb-line">${item.coverImageUrl ? `<img class="thumb" src="${esc(item.coverImageUrl)}" alt="">` : ""}<div>${cell(item.itemName, secondary || item.itemCode || item.submissionReference)}</div></div>`;
  const stat = (name, value, ico, theme = "") =>
    `<div class="stat ${theme}"><span class="stat-icon">${icon(ico, 21)}</span><div><span>${esc(name)}</span><strong>${Number(value || 0).toLocaleString()}</strong></div></div>`;
  function bars(rows, nameKey = "name", numberKey = "count") {
    const max = Math.max(1, ...rows.map((r) => r[numberKey]));
    return rows.length
      ? `<div class="bar-chart">${rows.map((r) => `<div class="bar-row"><span title="${esc(r[nameKey])}">${esc(r[nameKey])}</span><div class="bar-track"><div style="width:${(r[numberKey] / max) * 100}%"></div></div><strong>${Number(r[numberKey])}</strong></div>`).join("")}</div>`
      : emptyState("No records in this period");
  }
  const auditList = (rows) =>
    rows.length
      ? `<ul class="audit-list">${rows.map((row) => `<li><strong>${esc(row.actionType.replaceAll("_", " ").toLowerCase())}</strong><p>${esc(row.description)}</p><small>${esc(row.adminName || row.performedBy || "Public submission")} · ${fmtDateTime(row.timestamp || row.eventTimestamp)}</small></li>`).join("")}</ul>`
      : emptyState("No activity recorded");
  function field(name, label, value = "", type = "text", attributes = "", wide = false, required = true) {
    const attr = `name="${esc(name)}" ${required ? "required" : ""} ${attributes}`;
    const control =
      type === "textarea"
        ? `<textarea ${attr}>${esc(value)}</textarea>`
        : type === "select"
          ? `<select ${attr}>${value}</select>`
          : `<input type="${type}" ${attr} value="${esc(value)}">`;
    return `<label class="field ${wide ? "span-2" : ""}"><span class="field-label">${esc(label)}${required ? ' <span class="req">*</span>' : ""}</span>${control}</label>`;
  }
  function checkbox(name, label, checked = false, required = false) {
    return `<label class="check-row span-2"><input name="${esc(name)}" type="checkbox" ${checked ? "checked" : ""} ${required ? "required" : ""}><span>${esc(label)}${required ? " *" : ""}</span></label>`;
  }
  function formObject(form) {
    const data = Object.fromEntries(new FormData(form));
    for (const input of form.querySelectorAll("input[type=checkbox]")) data[input.name] = input.checked;
    return data;
  }
  const selectFilter = (name, title, contents) =>
    `<label class="filter-select"><span class="sr-only">${esc(title)}</span><select name="${esc(name)}" aria-label="${esc(title)}">${contents}</select></label>`;
  const searchBox = (placeholder = "Search") =>
    `<label class="input-wrap search-input">${icon("search", 18)}<input type="search" name="search" placeholder="${esc(placeholder)}" aria-label="${esc(placeholder)}" maxlength="120"></label>`;
  const resetButton = '<button type="reset" class="btn btn-ghost btn-sm">Reset</button>';
  async function safe(action) {
    try {
      return await action();
    } catch (e) {
      toast(e.message || "Something went wrong. Please try again.", "error");
    }
  }
  function bindActions(host, actions) {
    host.querySelectorAll("[data-command]").forEach((node) => {
      const fn = actions[node.dataset.command];
      if (!fn) return;
      node.onclick = async () => {
        node.disabled = true;
        await safe(() => fn(Number(node.dataset.id), node));
        node.disabled = false;
      };
    });
  }
  // Replace only the result area so typing, selections and keyboard focus survive an update.
  function listing({
    form,
    host,
    paging,
    endpoint,
    extra = {},
    key = "items",
    render,
    actions,
    pageSize = 10,
    meta,
  }) {
    let pageNumber = 1,
      version = 0;
    async function load(first = false) {
      if (first === true) pageNumber = 1;
      const seq = ++version;
      const filters = form ? formObject(form) : {};
      host.setAttribute("aria-busy", "true");
      if (!host.innerHTML) host.innerHTML = loadingBlock("Loading records…");
      try {
        const response = await A.get(
          endpoint + qs({ ...extra, ...filters, ...(paging ? { page: pageNumber, pageSize } : {}) })
        );
        if (seq !== version) return;
        const rows = response[key] || [];
        if (paging && pageNumber > 1 && !rows.length) return load(true);
        host.innerHTML = render(rows, response);
        meta?.(response);
        if (actions) bindActions(host, actions(rows, load));
        if (paging)
          renderPagination(paging, response, (n) => {
            pageNumber = n;
            load();
            host.scrollIntoView({ block: "start" });
          });
      } catch (e) {
        if (seq === version) {
          host.innerHTML = emptyState("Unable to load records", e.message);
          if (paging) paging.innerHTML = "";
        }
      } finally {
        if (seq === version) host.removeAttribute("aria-busy");
      }
    }
    if (form) {
      form.onsubmit = (e) => {
        e.preventDefault();
        load(true);
      };
      form.addEventListener("reset", () => setTimeout(() => load(true)));
      form
        .querySelectorAll("select,input[type=date]")
        .forEach((control) => (control.onchange = () => load(true)));
      form
        .querySelectorAll("input[type=search]")
        .forEach((control) => (control.oninput = debounce(() => load(true), 280)));
    }
    load();
    return load;
  }
  async function submitDialog({
    title,
    html,
    submitLabel = "Save changes",
    danger = false,
    wide = true,
    onOpen,
    send,
    success,
    done,
  }) {
    const ok = await formModal({ title, html, submitLabel, danger, wide, onOpen, onSubmit: send });
    if (ok) {
      if (success) toast(success, "success");
      await done?.();
    }
  }
  async function signOut() {
    await A.post("/auth/logout", {});
    location.replace("/admin-login.html?logout=1");
  }
  function shell() {
    const sidebar = id("sidebar");
    const current = { "submission-details": "submissions", "item-details": "inventory" }[page] || page;
    sidebar.innerHTML = `<a class="brand" href="/admin/dashboard.html"><img src="/assets/images/logo.svg" alt=""><span>Campus<em>Find</em></span></a>
      <nav aria-label="Admin navigation">${nav
        .map(
          (
            [key, label, ico, module],
            i
          ) => `${[0, 4, 7].includes(i) ? `<div class="nav-section">${{ 0: "Workspace", 4: "Management", 7: "Administration" }[i]}</div>` : ""}
        <a href="${url(module || key)}" ${key === current ? 'aria-current="page"' : ""}>${icon(ico, 19)}${esc(label)}</a>`
        )
        .join("")}</nav>
      <div class="sidebar-foot"><button id="logout" type="button">${icon("logout", 19)} Logout</button></div>`;
    id("logout").onclick = () => safe(signOut);
    const p = state.profile;
    id("topbar").innerHTML =
      `<div class="top-heading"><button type="button" id="navToggle" class="icon-btn" aria-label="Show admin navigation" aria-expanded="false">${icon("menu", 24)}</button>
      <h1>${esc(document.body.dataset.title)}</h1></div>
      <div class="top-actions"><a class="public-link" href="/" target="_blank" rel="noopener">View public site ${icon("out", 16)}</a>
      <a class="profile-link" href="/admin/settings.html" title="My profile"><span class="avatar">${esc(
        p.fullName
          .split(/\s+/)
          .slice(0, 2)
          .map((t) => t[0])
          .join("")
      )}</span><div>${cell(p.fullName, p.adminCode)}</div></a></div>`;
    const toggle = id("navToggle");
    function close() {
      document.querySelector(".sidebar-scrim")?.remove();
      sidebar.classList.remove("open");
      toggle.setAttribute("aria-expanded", "false");
    }
    toggle.onclick = () => {
      if (sidebar.classList.contains("open")) return close();
      const scrim = document.createElement("button");
      scrim.className = "sidebar-scrim";
      scrim.setAttribute("aria-label", "Close menu");
      scrim.onclick = close;
      document.body.appendChild(scrim);
      sidebar.classList.add("open");
      toggle.setAttribute("aria-expanded", "true");
    };
    document.onkeydown = (e) => {
      if (e.key === "Escape") close();
    };
  }
  async function boot() {
    try {
      const [profile, settings] = await Promise.all([A.get("/auth/profile"), api.get("/api/public/stats")]);
      state.profile = profile;
      state.settings = settings;
      state.offset = Date.parse(settings.campusTime + "Z") - Date.now();
      shell();
      await pages[page]();
    } catch (e) {
      view.innerHTML = `<div class="card">${emptyState("This page could not be loaded", e.message)}</div>`;
    }
  }
  window.LFAdmin = {
    A,
    params,
    page,
    pages,
    view,
    id,
    now,
    state,
    url,
    staffAvailable,
    address,
    itemAddress,
    asOptions,
    categoryOptions,
    staffOptions,
    storageOptions,
    lookups,
    link,
    button,
    panel,
    table,
    details,
    cell,
    thumb,
    stat,
    bars,
    auditList,
    field,
    checkbox,
    formObject,
    selectFilter,
    searchBox,
    resetButton,
    safe,
    bindActions,
    listing,
    submitDialog,
    signOut,
    shell,
  };
  document.addEventListener("DOMContentLoaded", boot);
  window.addEventListener("pageshow", (e) => {
    if (e.persisted) location.reload();
  });
})();
