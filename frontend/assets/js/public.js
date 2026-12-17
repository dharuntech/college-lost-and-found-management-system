/* Public pages · vanilla JavaScript and same-origin Fetch. */
(function () {
  "use strict";
  const {
    api,
    esc,
    fmtDate,
    fmtDateTime,
    icon,
    qs,
    statusBadge,
    toast,
    debounce,
    loadingBlock,
    emptyState,
    renderPagination,
    options,
    copyText,
  } = window.LF;
  const byId = (id) => document.getElementById(id);
  const page = document.body.dataset.page;
  const params = new URLSearchParams(location.search);
  const isAuthPage = page === "login" || page === "admin-login";
  const brand = `<a class="brand" href="${isAuthPage ? "/login.html" : "/student/dashboard.html"}" aria-label="CampusFind home"><img src="/assets/images/logo.svg" alt="" width="36" height="40"><span>Campus<em>Find</em></span></a>`;

  function renderHeader(studentProfile) {
    const login = `<a class="login-link ${page === "admin-login" ? "is-current" : ""}" href="/admin-login.html">${icon("shield", 19)} Admin Login</a>`;
    if (isAuthPage) {
      if (page === "login") {
        byId("siteHeader").innerHTML = `<div class="container header-inner">
          <div class="login-header-brand">
            ${brand}
            <span class="header-sep" aria-hidden="true"></span>
            <span class="header-subtitle">Campus Lost &amp; Found</span>
          </div>
        </div>`;
        return;
      }
      byId("siteHeader").innerHTML = `<div class="container header-inner">
        ${brand}
        <div class="header-actions"><a class="login-link" href="/login.html">${icon("user", 19)} Student / Role Login</a></div>
      </div>`;
      return;
    }
    const isStudent = Boolean(studentProfile);
    const links = isStudent
      ? `
        <a href="/student/dashboard.html" ${page === "student-dashboard" ? 'aria-current="page"' : ""}>Dashboard</a>
        <a href="/found-items.html" ${["found-items", "item-details"].includes(page) ? 'aria-current="page"' : ""}>Found Items</a>
        <a href="/student/lost-items.html" ${["lost-items", "report-lost-item", "lost-report-details"].includes(page) ? 'aria-current="page"' : ""}>Lost Items</a>
        <a href="/submit-found-item.html" ${page === "submit" ? 'aria-current="page"' : ""}>Submit Found Item</a>
        <a href="/student/notifications.html" ${page === "student-notifications" ? 'aria-current="page"' : ""}>Notifications <span id="navNotifBadge" class="ref-pill" style="display:none;padding:1px 7px;font-size:0.74rem;margin-left:3px"></span></a>
        <a href="/student/profile.html" ${page === "student-profile" ? 'aria-current="page"' : ""}>My Profile</a>`
      : `
        <a href="/found-items.html" ${["found-items", "item-details"].includes(page) ? 'aria-current="page"' : ""}>Found Items</a>
        <a href="/submit-found-item.html" ${page === "submit" ? 'aria-current="page"' : ""}>Submit Found Item</a>
        <a href="/admin/dashboard.html">Admin Portal</a>`;
    const actionBtn = isStudent
      ? `<button type="button" class="login-link" id="studentLogoutBtn" style="border:0;background:transparent;cursor:pointer">${icon("logout", 19)} Logout</button>`
      : login;
    byId("siteHeader").innerHTML = `<div class="container header-inner">
      ${brand}<nav class="header-nav" aria-label="Main navigation">${links}</nav>
      <div class="header-actions">${actionBtn}
        <a class="btn btn-primary submit-link" href="/submit-found-item.html">${icon("plus", 19)}<span>Submit <span class="mobile-omit">Found </span>Item</span></a>
        <button type="button" id="menuToggle" class="icon-btn" aria-expanded="false" aria-label="Open navigation" aria-controls="mobileNav">${icon("menu", 25)}</button>
      </div>
    </div><nav class="mobile-nav" id="mobileNav" hidden aria-label="Mobile navigation">${links}${actionBtn}</nav>`;

    const toggle = byId("menuToggle");
    const nav = byId("mobileNav");
    if (toggle && nav) {
      function menu(open) {
        nav.hidden = !open;
        toggle.setAttribute("aria-expanded", String(open));
        toggle.setAttribute("aria-label", open ? "Close navigation" : "Open navigation");
        toggle.innerHTML = icon(open ? "close" : "menu", 25);
      }
      toggle.onclick = () => menu(nav.hidden);
      document.addEventListener("click", (e) => {
        if (!nav.hidden && (!e.target.closest("#siteHeader") || e.target.closest("a"))) menu(false);
      });
      document.addEventListener("keydown", (e) => {
        if (e.key === "Escape" && !nav.hidden) {
          menu(false);
          toggle.focus();
        }
      });
    }
    document.querySelectorAll("#studentLogoutBtn").forEach((btn) => {
      btn.onclick = async () => {
        try {
          await api.post("/api/student/auth/logout", {});
        } catch {}
        location.replace("/login.html?logout=1");
      };
    });
  }

  renderHeader(null);
  byId("siteFooter").innerHTML =
    `<div class="container footer-grid"><div><div class="footer-brand">${brand}</div>
    <p><span data-brand-site>Campus Lost &amp; Found</span> · <span data-brand-college>Campus services</span></p></div>
    <div class="footer-info"><span data-brand-notice></span><a data-contact></a></div></div>`;
  document.querySelectorAll("[data-icon]").forEach((el) => {
    el.innerHTML = icon(el.dataset.icon);
  });
  function updateNav() {
    if (page !== "home") return;
    document.querySelectorAll("[data-home],[data-how]").forEach((el) => {
      const selected = el.hasAttribute("data-how") === (location.hash === "#how-it-works");
      if (selected) el.setAttribute("aria-current", "page");
      else el.removeAttribute("aria-current");
    });
  }
  updateNav();
  window.addEventListener("hashchange", updateNav);
  const settings = window.LF.hydrateBranding();

  const categories = {
    Electronics: "laptop",
    Bags: "bag",
    Watches: "watch",
    "ID Cards": "id",
    Keys: "key",
    Accessories: "tag",
    Books: "book",
  };
  function itemCard(item, compact = false) {
    const name = esc(item.itemName);
    return `<article class="item-card">
      <a class="card-link" href="/item-details.html?code=${encodeURIComponent(item.itemCode)}" aria-label="View details: ${name}">
        <div class="item-photo">
          <img src="${esc(item.coverImageUrl)}" alt="${name}" ${compact ? "" : 'loading="lazy"'}>
          ${statusBadge(item.status)}
          ${item.imageCount > 1 ? `<span class="photo-count">${icon("camera", 14)} ${item.imageCount}</span>` : ""}
        </div>
        <div class="item-body">
          ${compact ? "" : `<span class="category-label">${esc(item.categoryName)}</span>`}
          <h3>${name}</h3>
          ${compact ? "" : `<p class="item-description">${esc(item.publicDescription)}</p>`}
          <div class="item-meta">
            <span>${icon("pin", 16)}<span title="${esc(item.foundLocation)}">${esc(item.foundLocation)}</span></span>
            <span>${icon("calendar", 16)}${fmtDate(item.foundDate)}</span>
          </div>
          <div class="item-foot"><span>${esc(item.itemCode)}</span><span>View Details ${icon("arrow", 16)}</span></div>
        </div>
      </a>
    </article>`;
  }
  async function home() {
    const grid = byId("latestItems");
    try {
      const { items } = await api.get("/api/public/items?pageSize=4&sort=newest");
      grid.innerHTML = items.length
        ? items.map((item) => itemCard(item, true)).join("")
        : emptyState(
            "No items available yet",
            "New items appear here once a staff member confirms receipt and publishes them."
          );
    } catch (error) {
      grid.innerHTML = emptyState("Could not load recent items", error.message);
    }
  }

  async function directory() {
    const results = byId("items"),
      pagination = byId("pagination"),
      count = byId("resultCount"),
      filters = byId("filters");
    const state = {
      page: Math.max(1, Number.parseInt(params.get("page"), 10) || 1),
      categoryId: params.get("categoryId") || "",
    };
    const fields = ["search", "location", "dateFrom", "dateTo", "sort"];
    fields.forEach((k) => {
      if (params.get(k)) byId(k).value = params.get(k);
    });
    const categoryHost = byId("categories");
    function showAdvanced(show) {
      byId("filterToggle").setAttribute("aria-expanded", String(show));
      byId("advanced").hidden = !show;
    }
    showAdvanced(["dateFrom", "dateTo", "location"].some((k) => byId(k).value));
    byId("filterToggle").onclick = () => showAdvanced(byId("advanced").hidden);
    const allCategories = await api
      .get("/api/public/categories?listing=true")
      .then((d) => d.categories)
      .catch(() => []);
    if (!allCategories.some((c) => String(c.id) === state.categoryId)) state.categoryId = "";
    function drawCategories() {
      const pinned = Object.keys(categories)
        .map((name) => allCategories.find((c) => c.categoryName === name))
        .filter(Boolean);
      const extras = allCategories.filter((c) => !pinned.includes(c));
      const activeMore = extras.some((c) => String(c.id) === state.categoryId);
      categoryHost.innerHTML =
        [{ id: "", categoryName: "All items" }, ...pinned]
          .map(
            (c) =>
              `<button type="button" class="category-pill" aria-pressed="${String(c.id) === state.categoryId}" data-category="${c.id}">${icon(categories[c.categoryName] || "grid", 17)}${esc(c.categoryName)}</button>`
          )
          .join("") +
        (extras.length
          ? `<label class="category-pill more-categories ${activeMore ? "selected" : ""}"><select aria-label="More categories" id="categoryId">${options(extras, "id", "categoryName", state.categoryId, "More")}</select></label>`
          : "");
    }
    let sequence = 0;
    function query() {
      const values = { ...state };
      fields.forEach((k) => {
        values[k] = byId(k).value.trim();
      });
      return values;
    }
    async function load(firstPage = false, scroll = false) {
      const index = ++sequence;
      if (firstPage) state.page = 1;
      const values = query();
      const { search, sort, categoryId, dateFrom, dateTo, location: area } = values;
      const extraCount = [area, dateFrom, dateTo].filter(Boolean).length;
      byId("filterCount").textContent = extraCount ? `(${extraCount})` : "";
      byId("resetBtn").hidden = !(categoryId || extraCount || search || sort !== "newest");
      const display = {
        ...values,
        sort: sort === "newest" ? "" : sort,
        page: state.page === 1 ? "" : state.page,
      };
      history.replaceState(null, "", "/found-items.html" + qs(display));
      pagination.innerHTML = "";
      if (dateFrom && dateTo && dateFrom > dateTo) {
        showAdvanced(true);
        count.textContent = "Check the date range";
        results.innerHTML = emptyState("Invalid date range", "“Found from” must be on or before “Found to”.");
        return;
      }
      results.setAttribute("aria-busy", "true");
      if (!results.children.length) results.innerHTML = loadingBlock("Searching found items…");
      try {
        const data = await api.get("/api/public/items" + qs({ ...values, pageSize: 8 }));
        if (index !== sequence) return;
        if (!data.items.length && state.page > 1) return load(true);
        count.textContent = `${data.total} available item${data.total === 1 ? "" : "s"}`;
        results.innerHTML = data.items.length
          ? data.items.map((i) => itemCard(i)).join("")
          : `<div class="empty directory-empty">${icon("search", 36)}<strong>No matching items</strong>Try a different name or change the filters.<br><button class="btn btn-outline" type="button" id="clearEmpty">Show all items</button></div>`;
        if (byId("clearEmpty")) byId("clearEmpty").onclick = reset;
        renderPagination(pagination, data, (next) => {
          state.page = next;
          load(false, true);
        });
        if (scroll) byId("resultsHeader").scrollIntoView({ block: "start" });
      } catch (e) {
        if (index === sequence) {
          count.textContent = "Search unavailable";
          results.innerHTML = emptyState("Could not load found items", e.message);
        }
      } finally {
        if (index === sequence) results.removeAttribute("aria-busy");
      }
    }
    function reset() {
      fields.forEach((k) => {
        byId(k).value = k === "sort" ? "newest" : "";
      });
      state.categoryId = "";
      showAdvanced(false);
      drawCategories();
      load(true);
    }
    drawCategories();
    categoryHost.onclick = (e) => {
      const button = e.target.closest("[data-category]");
      if (!button) return;
      state.categoryId = button.dataset.category;
      drawCategories();
      load(true);
    };
    categoryHost.onchange = (e) => {
      state.categoryId = e.target.value;
      drawCategories();
      load(true);
    };
    filters.addEventListener("submit", (e) => {
      e.preventDefault();
      load(true);
    });
    byId("clearExtra").onclick = () => {
      ["location", "dateFrom", "dateTo"].forEach((k) => {
        byId(k).value = "";
      });
      load(true);
    };
    byId("resetBtn").onclick = reset;
    byId("sort").onchange = () => load(true);
    const live = debounce(() => load(true), 300);
    byId("search").addEventListener("input", live);
    byId("location").addEventListener("input", live);
    ["dateFrom", "dateTo"].forEach((k) => {
      byId(k).onchange = () => load(true);
    });
    await load();
  }

  function copyButton(button, value, message) {
    button.addEventListener("click", async () => {
      try {
        await copyText(value);
        toast(message, "success");
      } catch {
        toast(`Copy manually: ${value}`, "error");
      }
    });
  }
  function pair(title, value) {
    return `<div><dt>${esc(title)}</dt><dd>${esc(value || "—")}</dd></div>`;
  }
  async function details() {
    const host = byId("detail");
    const back = byId("backItems");
    if (document.referrer) {
      const ref = new URL(document.referrer);
      if (ref.origin === location.origin && ref.pathname === "/found-items.html") back.href = ref.href;
    }
    const code = params.get("code");
    host.innerHTML = loadingBlock("Loading item details…");
    try {
      if (!code) throw new Error("Select an item in the Found Items directory first.");
      const { item } = await api.get(`/api/public/items/${encodeURIComponent(code)}`);
      const { images, responsibleAdmin: a } = item;
      const stats = await settings;
      document.title = `${item.itemName} · CampusFind`;
      const tel = `tel:${a.phoneNumber.replace(/[^0-9+]/g, "")}`;
      const hours = a.officeHours || stats?.defaultOfficeHours;
      host.innerHTML = `<div class="detail-grid">
        <div class="card detail-item">
          <button type="button" class="gallery-main" aria-label="Enlarge photograph" id="enlarge"><img id="photo" src="${esc(images[0].url)}" alt="${esc(item.itemName)}"><span>${icon("search", 18)}</span></button>
          ${images.length > 1 ? `<div class="gallery-thumbs">${images.map((img, i) => `<button type="button" data-photo="${i}" aria-label="View photograph ${i + 1}" aria-pressed="${i === 0}"><img src="${esc(img.url)}" alt=""></button>`).join("")}</div>` : ""}
          <div class="detail-about">
            <div class="row">${statusBadge(item.status)} <span class="item-id">${esc(item.itemCode)}</span></div>
            <h1>${esc(item.itemName)}</h1><p>${esc(item.publicDescription)}</p>
            <dl class="info-grid">${pair("Category", item.categoryName)}${pair("Found location", item.foundLocation)}${pair("Date found", fmtDate(item.foundDate))}${item.brand ? pair("Brand", item.brand) : ""}${item.colour ? pair("Colour", item.colour) : ""}</dl>
          </div>
        </div>
        <div class="stack detail-aside">
          <section class="card contact">
            <h2>Responsible Administrator</h2>
            <div class="contact-profile"><div class="contact-avatar">${icon("user", 25)}</div><div><h3>${esc(a.fullName)}</h3><p>${esc(a.designation)} · ${esc(a.department)}</p></div></div>
            <div class="contact-line">${icon("phone", 18)} <a href="${esc(tel)}">${esc(a.phoneNumber)}</a><button class="icon-btn" type="button" id="copyPhone" title="Copy Contact Number" aria-label="Copy Contact Number">${icon("copy", 18)}</button></div>
            ${a.email ? `<div class="contact-line">${icon("mail", 18)}<a href="mailto:${esc(a.email)}">${esc(a.email)}</a></div>` : ""}
            <a class="btn btn-primary btn-block" href="${esc(tel)}">${icon("phone", 18)} Call Admin</a>
            <a class="btn btn-outline btn-block" href="#office">${icon("pin", 18)} View Office Location</a>
          </section>
          <section id="office" class="card office-card" tabindex="-1"><h2>Office Location</h2>
            <dl class="info-grid">${pair("Building", a.building)}${pair("Floor", a.floor)}${pair("Office / Cabin", a.cabinNumber)}${hours ? pair("Office hours", hours) : ""}</dl>
          </section>
          <div class="form-note note-icon">${icon("info")}<p>Quote <strong>${esc(item.itemCode)}</strong> when calling or visiting. The administrator will check ownership and hand the item back in person.</p></div>
        </div>
      </div>`;
      document.querySelectorAll("[data-photo]").forEach((b) => {
        b.onclick = () => {
          byId("photo").src = images[Number(b.dataset.photo)].url;
          document
            .querySelectorAll("[data-photo]")
            .forEach((other) => other.setAttribute("aria-pressed", String(b === other)));
        };
      });
      byId("enlarge").onclick = () =>
        window.LF.openModal({
          title: item.itemName,
          wide: true,
          body: `<img class="enlarged" alt="${esc(item.itemName)}" src="${esc(byId("photo").src)}">`,
        });
      copyButton(byId("copyPhone"), a.phoneNumber, "Contact number copied.");
    } catch (e) {
      host.innerHTML = `<div class="card">${emptyState("Item unavailable", e.message)}</div>`;
    }
  }

  async function submit() {
    const form = byId("submitForm"),
      errorBox = byId("formError"),
      button = byId("submitBtn");
    const admins = byId("selectedAdminId"),
      info = byId("adminInfo");
    try {
      const [stats, categories, staff] = await Promise.all([
        settings,
        api.get("/api/public/categories"),
        api.get("/api/public/admins"),
      ]);
      const picker = window.LFPhotos.attach(byId("picker"), stats || {});
      byId("foundDate").max = stats?.campusTime?.slice(0, 10) || new Date().toISOString().slice(0, 10);
      byId("categoryId").innerHTML = options(
        categories.categories,
        "id",
        "categoryName",
        "",
        "Select a category"
      );
      const lostReportId = params.get("lostReportId");
      if (lostReportId && /^\d+$/.test(lostReportId)) {
        try {
          const { report } = await api.get(`/api/student/lost-reports/${lostReportId}`);
          if (report && report.canReportMatch) {
            const banner = byId("linkedLostBanner");
            if (banner) {
              banner.hidden = false;
              byId("linkedLostText").textContent =
                `Reporting a match for Lost Report ${report.reportReference} · ${report.itemName}`;
            }
            if (byId("itemName") && !byId("itemName").value) byId("itemName").value = report.itemName;
            if (byId("categoryId") && report.categoryId) byId("categoryId").value = String(report.categoryId);
          }
        } catch {}
      }
      admins.innerHTML = options(
        staff.admins.map((a) => ({ ...a, label: `${a.fullName} — ${a.department}` })),
        "adminId",
        "label",
        "",
        "Select the person who received the item"
      );
      admins.onchange = () => {
        const contact = staff.admins.find((a) => String(a.adminId) === admins.value);
        info.hidden = !contact;
        if (!contact) return;
        info.innerHTML = `<strong>${esc(contact.fullName)}</strong> · ${esc(contact.designation)}<br>${esc(contact.department)}<br>${esc([contact.building, contact.floor, contact.cabinNumber].join(" · "))}`;
      };
      if (!staff.admins.length || !categories.categories.length) {
        throw new Error(
          "No staff contacts or categories are accepting submissions right now. Please contact the campus office."
        );
      }
      button.disabled = false;
      form.onsubmit = async (e) => {
        e.preventDefault();
        if (button.disabled) return;
        errorBox.classList.add("hidden");
        button.disabled = true;
        const label = button.innerHTML;
        button.textContent = "Submitting…";
        try {
          if (
            !/^\+?[0-9 ()-]+$/.test(byId("finderPhone").value) ||
            !/^\d{6,16}$/.test(byId("finderPhone").value.replace(/\D/g, ""))
          ) {
            byId("finderPhone").focus();
            throw new Error("Enter a valid contact number with 6 to 16 digits.");
          }
          const data = picker.append(new FormData(form));
          data.set("alreadyHandedOver", String(form.elements.alreadyHandedOver.checked));
          if (lostReportId && /^\d+$/.test(lostReportId)) data.set("lostReportId", lostReportId);
          const result = await api.postForm("/api/public/found-submissions", data);
          byId("formCard").hidden = true;
          byId("refNumber").textContent = result.submissionReference;
          byId("successMessage").textContent = result.message;
          byId("successPanel").hidden = false;
          copyButton(byId("copyRef"), result.submissionReference, "Reference copied.");
          picker.clean();
          form.reset();
          window.scrollTo(0, 0);
        } catch (error) {
          errorBox.textContent = error.message;
          errorBox.classList.remove("hidden");
          errorBox.scrollIntoView({ block: "nearest" });
        } finally {
          button.disabled = false;
          button.innerHTML = label;
        }
      };
    } catch (e) {
      errorBox.textContent = e.message;
      errorBox.classList.remove("hidden");
      form.prepend(errorBox);
    }
  }

  function loginForm() {
    const form = byId("loginForm"),
      password = byId("password"),
      error = byId("loginError"),
      btn = byId("loginBtn");
    const reveal = byId("reveal");
    if (params.has("logout")) toast("You have been signed out.");
    if (params.has("expired")) toast("Sign in to access the administrator portal.");
    reveal.onclick = () => {
      const show = password.type === "password";
      password.type = show ? "text" : "password";
      reveal.setAttribute("aria-label", show ? "Hide password" : "Show password");
      reveal.innerHTML = icon(show ? "eye-off" : "eye");
    };
    form.onsubmit = async (e) => {
      e.preventDefault();
      if (btn.disabled) return;
      error.classList.add("hidden");
      btn.disabled = true;
      btn.textContent = "Signing in…";
      try {
        await api.post("/api/admin/auth/login", {
          fullName: byId("fullName").value.trim(),
          email: byId("email").value.trim(),
          password: password.value,
        });
        location.replace("/admin/dashboard.html");
      } catch (e) {
        error.classList.remove("hidden");
        error.textContent = e.message;
        btn.disabled = false;
        btn.innerHTML = "Login to Admin Portal " + icon("arrow");
      }
    };
  }

  function loginPage() {
    const tabStudent = byId("tabStudent"),
      tabAdmin = byId("tabAdmin"),
      panelStudent = byId("panelStudent"),
      panelAdmin = byId("panelAdmin");
    if (params.has("logout")) toast("You have been signed out.");
    if (params.has("expired")) toast("Please sign in to continue.");

    function selectRole(role) {
      const isStudent = role === "student";
      tabStudent.setAttribute("aria-selected", String(isStudent));
      tabAdmin.setAttribute("aria-selected", String(!isStudent));
      panelStudent.hidden = !isStudent;
      panelAdmin.hidden = isStudent;
    }
    if (params.get("mode") === "admin") selectRole("admin");
    tabStudent.onclick = () => selectRole("student");
    tabAdmin.onclick = () => selectRole("admin");

    const sForm = byId("studentLoginForm"),
      sError = byId("studentLoginError"),
      sBtn = byId("studentLoginBtn");
    sForm.onsubmit = async (e) => {
      e.preventDefault();
      if (sBtn.disabled) return;
      sError.classList.add("hidden");
      sBtn.disabled = true;
      sBtn.textContent = "Signing in…";
      try {
        await api.post("/api/student/auth/login", {
          fullName: byId("studentName").value.trim(),
          email: byId("studentEmail").value.trim(),
        });
        location.replace("/student/dashboard.html");
      } catch (err) {
        sError.textContent = err.message;
        sError.classList.remove("hidden");
        sBtn.disabled = false;
        sBtn.innerHTML = "Continue as Student " + icon("arrow");
      }
    };

    const aForm = byId("adminLoginForm"),
      aError = byId("adminLoginError"),
      signInBtn = byId("adminSignInBtn"),
      pwInput = byId("adminPassword"),
      reveal = byId("revealAdminPw");

    reveal.onclick = () => {
      const show = pwInput.type === "password";
      pwInput.type = show ? "text" : "password";
      reveal.setAttribute("aria-label", show ? "Hide password" : "Show password");
      reveal.innerHTML = icon(show ? "eye-off" : "eye");
    };

    aForm.onsubmit = async (e) => {
      e.preventDefault();
      if (signInBtn.disabled) return;
      aError.classList.add("hidden");
      signInBtn.disabled = true;
      signInBtn.textContent = "Signing in…";
      try {
        await api.post("/api/admin/auth/login", {
          fullName: byId("adminName").value.trim(),
          email: byId("adminEmail").value.trim(),
          password: pwInput.value,
        });
        location.replace("/admin/dashboard.html");
      } catch (err) {
        aError.textContent = err.message;
        aError.classList.remove("hidden");
        signInBtn.disabled = false;
        signInBtn.innerHTML = "Login to Admin Portal " + icon("arrow");
      }
    };
  }

  function renderSubmissionsTable(rows, limit) {
    const list = limit ? rows.slice(0, limit) : rows;
    if (!list.length) {
      return emptyState(
        "No found-item submissions yet",
        "When you turn in an item to campus staff and submit its details, it will appear here."
      );
    }
    return `<table class="campus-table">
      <thead><tr><th>Reference</th><th>Item</th><th>Category</th><th>Found Date</th><th>Custodian</th><th>Status</th></tr></thead>
      <tbody>${list
        .map(
          (s) => `<tr>
            <td><strong>${esc(s.submissionReference)}</strong>${s.itemCode ? `<div style="font-size:0.78rem;color:var(--sub)">${esc(s.itemCode)}</div>` : ""}</td>
            <td>${esc(s.itemName)}</td>
            <td>${esc(s.categoryName)}</td>
            <td>${fmtDate(s.foundDate)}</td>
            <td>${esc(s.selectedAdminName)}</td>
            <td>${statusBadge(s.submissionStatus)}</td>
          </tr>`
        )
        .join("")}</tbody>
    </table>`;
  }

  function renderLostReportsTable(rows, limit) {
    const list = limit ? rows.slice(0, limit) : rows;
    if (!list.length) {
      return emptyState(
        "No lost item reports yet",
        "If you misplace something on campus, click Report Lost Item to log it."
      );
    }
    return `<table class="campus-table">
      <thead><tr><th>Reference</th><th>Item</th><th>Category</th><th>Lost Date</th><th>Status</th><th>Action</th></tr></thead>
      <tbody>${list
        .map(
          (r) => `<tr>
            <td><strong>${esc(r.reportReference)}</strong>${r.itemCode ? `<div style="font-size:0.78rem;color:var(--ok)">${esc(r.itemCode)}</div>` : ""}</td>
            <td>${esc(r.itemName)}</td>
            <td>${esc(r.categoryName)}</td>
            <td>${fmtDate(r.lostDate)}</td>
            <td>${statusBadge(r.status)}</td>
            <td><a class="text-link" href="/student/lost-report-details.html?id=${r.id}">Details</a></td>
          </tr>`
        )
        .join("")}</tbody>
    </table>`;
  }

  function renderNotificationsList(list, compact = false) {
    if (!list.length) {
      return emptyState("No notifications yet", "Updates about your lost item reports will appear here.");
    }
    return `<div style="display:grid;gap:12px">${list
      .map(
        (n) => `<div style="padding:14px 16px;border-radius:12px;border:1px solid ${n.isRead ? "var(--line)" : "#bfd4ff"};background:${n.isRead ? "#fff" : "#f4f8ff"}">
          <div style="display:flex;flex-wrap:wrap;justify-content:space-between;gap:8px;align-items:center">
            <strong>${esc(n.title)}</strong>
            <span style="font-size:0.8rem;color:var(--sub)">${fmtDateTime(n.createdAt)}</span>
          </div>
          <p style="margin:6px 0 8px;color:var(--text);font-size:0.92rem">${esc(n.message)}</p>
          <div style="display:flex;flex-wrap:wrap;gap:12px;align-items:center;font-size:0.84rem">
            ${n.lostReportId ? `<a class="text-link" href="/student/lost-report-details.html?id=${n.lostReportId}">View ${esc(n.reportReference)}</a>` : ""}
            ${!compact && !n.isRead ? `<button type="button" class="text-btn" data-mark-read="${n.id}">Mark as read</button>` : ""}
          </div>
        </div>`
      )
      .join("")}</div>`;
  }

  async function studentDashboard(profile) {
    if (params.has("denied")) toast("Administrator access is restricted to staff accounts.", "error");
    if (profile) {
      byId("studentRefBadge").textContent = profile.studentReference;
      byId("studentWelcome").textContent = `Welcome, ${profile.fullName}`;
      byId("studentSubtitle").textContent =
        `${profile.email}${profile.department ? " · " + profile.department : ""}`;
    }
    home();
    const notifBox = byId("dashNotificationsBox");
    if (notifBox) {
      try {
        const { unreadCount, notifications } = await api.get("/api/student/notifications");
        const pill = byId("dashUnreadPill");
        if (pill && unreadCount > 0) {
          pill.textContent = `${unreadCount} unread`;
          pill.style.display = "inline-flex";
        }
        notifBox.innerHTML = renderNotificationsList((notifications || []).slice(0, 3), true);
      } catch (err) {
        notifBox.innerHTML = emptyState("Could not load notifications", err.message);
      }
    }
    const lostBox = byId("studentLostReportsBox");
    if (lostBox) {
      try {
        const { reports } = await api.get("/api/student/lost-reports/mine");
        lostBox.innerHTML = renderLostReportsTable(reports || [], 5);
      } catch (err) {
        lostBox.innerHTML = emptyState("Could not load lost reports", err.message);
      }
    }
    const box = byId("studentSubmissionsBox");
    try {
      const { submissions } = await api.get("/api/student/submissions");
      box.innerHTML = renderSubmissionsTable(submissions || [], 5);
    } catch (err) {
      box.innerHTML = emptyState("Could not load submissions", err.message);
    }
  }

  async function lostItemsPage() {
    const grid = byId("lostItemsGrid"),
      paging = byId("lostPagination"),
      countEl = byId("lostResultCount"),
      form = byId("lostFilters"),
      catSel = byId("lostCategory");
    let pageNum = Math.max(1, Number.parseInt(params.get("page"), 10) || 1);
    const cats = await api.get("/api/public/categories").then((d) => d.categories).catch(() => []);
    catSel.innerHTML = options(cats, "id", "categoryName", params.get("categoryId") || "", "All categories");
    if (params.get("search")) byId("lostSearch").value = params.get("search");
    if (params.get("location")) byId("lostLocation").value = params.get("location");

    async function load(resetPage = false) {
      if (resetPage) pageNum = 1;
      grid.innerHTML = loadingBlock("Loading lost item reports…");
      try {
        const data = await api.get(
          "/api/student/lost-reports" +
            qs({
              page: pageNum,
              pageSize: 9,
              search: byId("lostSearch").value.trim(),
              categoryId: catSel.value,
              location: byId("lostLocation").value.trim(),
            })
        );
        countEl.textContent = `${data.total} active lost item report${data.total === 1 ? "" : "s"}`;
        grid.innerHTML = data.items.length
          ? data.items
              .map(
                (r) => `<article class="item-card" style="display:flex;flex-direction:column;justify-content:space-between">
                  <a class="card-link" href="/student/lost-report-details.html?id=${r.id}" style="flex:1">
                    ${r.photoUrl ? `<div class="item-photo"><img src="${esc(r.photoUrl)}" alt="${esc(r.itemName)}" loading="lazy">${statusBadge(r.status)}</div>` : `<div style="padding:16px 18px 0;display:flex;justify-content:space-between;align-items:center"><span class="category-label">${esc(r.categoryName)}</span>${statusBadge(r.status)}</div>`}
                    <div class="item-body">
                      ${r.photoUrl ? `<span class="category-label">${esc(r.categoryName)}</span>` : ""}
                      <h3>${esc(r.itemName)}</h3>
                      <p class="item-description">${esc(r.description)}</p>
                      <div class="item-meta">
                        <span>${icon("pin", 16)}<span>${esc(r.lostLocation)}</span></span>
                        <span>${icon("calendar", 16)}${fmtDate(r.lostDate)}</span>
                      </div>
                      <div class="item-foot"><span>${esc(r.reportReference)}</span><span>View Details ${icon("arrow", 16)}</span></div>
                    </div>
                  </a>
                  ${r.canReportMatch ? `<div style="padding:0 18px 16px"><a class="btn btn-primary btn-block" href="/submit-found-item.html?lostReportId=${r.id}">I Found This Item</a></div>` : ""}
                </article>`
              )
              .join("")
          : emptyState("No matching lost reports", "Try clearing your filters or report a lost item.");
        renderPagination(paging, data, (n) => {
          pageNum = n;
          load(false);
        });
      } catch (err) {
        grid.innerHTML = emptyState("Could not load lost reports", err.message);
      }
    }
    form.onsubmit = (e) => {
      e.preventDefault();
      load(true);
    };
    catSel.onchange = () => load(true);
    byId("lostSearch").oninput = debounce(() => load(true), 280);
    byId("lostLocation").oninput = debounce(() => load(true), 280);
    load(false);
  }

  async function reportLostItemPage() {
    const form = byId("lostReportForm"),
      errBox = byId("lostReportError"),
      btn = byId("lostSubmitBtn"),
      photoInput = byId("lostPhotoInput"),
      preview = byId("lostPhotoPreview");
    byId("lostDateInput").max = new Date().toISOString().slice(0, 10);
    const cats = await api.get("/api/public/categories").then((d) => d.categories).catch(() => []);
    byId("lostCategoryId").innerHTML = options(cats, "id", "categoryName", "", "Select a category");

    photoInput.onchange = () => {
      const f = photoInput.files?.[0];
      if (!f) {
        preview.style.display = "none";
        return;
      }
      const reader = new FileReader();
      reader.onload = () => {
        preview.src = reader.result;
        preview.style.display = "block";
      };
      reader.readAsDataURL(f);
    };

    form.onsubmit = async (e) => {
      e.preventDefault();
      if (btn.disabled) return;
      errBox.classList.add("hidden");
      btn.disabled = true;
      btn.textContent = "Submitting…";
      try {
        const res = await api.postForm("/api/student/lost-reports", new FormData(form));
        byId("lostFormCard").hidden = true;
        byId("lostRefNumber").textContent = res.reportReference;
        byId("lostSuccessMessage").textContent = res.message;
        byId("lostSuccessPanel").hidden = false;
        window.scrollTo(0, 0);
      } catch (err) {
        errBox.textContent = err.message;
        errBox.classList.remove("hidden");
      } finally {
        btn.disabled = false;
        btn.textContent = "Submit Lost Report";
      }
    };
  }

  async function lostReportDetailsPage() {
    const host = byId("lostReportDetailHost");
    const reportId = params.get("id");
    if (!reportId || !/^\d+$/.test(reportId)) {
      host.innerHTML = emptyState("Report not found", "Invalid lost report identifier.");
      return;
    }
    async function load() {
      try {
        const { report: r } = await api.get(`/api/student/lost-reports/${reportId}`);
        const c = r.adminContact;
        host.innerHTML = `<div style="margin-bottom:18px"><a class="text-link" href="/student/lost-items.html">${icon("back", 17)} Back to Lost Items</a></div>
          <div class="profile-grid">
            <section class="card">
              <div style="display:flex;justify-content:space-between;align-items:center;gap:10px;margin-bottom:12px">
                <span class="ref-pill">${esc(r.reportReference)}</span>
                ${statusBadge(r.status)}
              </div>
              <h1 style="margin:0 0 8px">${esc(r.itemName)}</h1>
              <p style="color:var(--sub);margin:0 0 16px">${esc(r.categoryName)}${r.brand ? " · " + esc(r.brand) : ""}${r.colour ? " · " + esc(r.colour) : ""}</p>
              ${r.photoUrl ? `<img src="${esc(r.photoUrl)}" alt="${esc(r.itemName)}" style="width:100%;max-height:320px;object-fit:cover;border-radius:12px;margin-bottom:16px;border:1px solid var(--line)">` : ""}
              <p style="margin:0 0 16px">${esc(r.description)}</p>
              <dl class="profile-meta">
                <div><dt>Lost location</dt><dd>${esc(r.lostLocation)}</dd></div>
                <div><dt>Lost date</dt><dd>${fmtDate(r.lostDate)}${r.lostTime ? " · " + esc(r.lostTime) : ""}</dd></div>
                ${r.owner && r.privateIdentifyingDetails ? `<div><dt>Private identifying details</dt><dd>${esc(r.privateIdentifyingDetails)}</dd></div>` : ""}
                ${r.owner && r.itemCode ? `<div><dt>Registered Item Reference</dt><dd><strong>${esc(r.itemCode)}</strong></dd></div>` : ""}
              </dl>
              <div class="btn-row" style="margin-top:20px">
                ${r.canReportMatch ? `<a class="btn btn-primary" href="/submit-found-item.html?lostReportId=${r.id}">I Found This Item</a>` : ""}
                ${r.canClose ? `<button type="button" class="btn btn-outline" id="closeLostReportBtn">Close Report</button>` : ""}
              </div>
            </section>
            <section class="card">
              <h2 style="margin-top:0">Custody &amp; Collection Status</h2>
              ${
                r.status === "OPEN"
                  ? `<p style="color:var(--sub)">This report is active. If another student finds this item and hands it over to campus staff, you will receive an in-app notification here.</p>`
                  : r.status === "MATCH_REPORTED"
                    ? `<p>A possible match has been reported and handed over to <strong>${esc(c?.fullName || "the selected administrator")}</strong>. Physical receipt confirmation by the administrator is pending.</p>`
                    : r.status === "READY_FOR_COLLECTION" && c
                      ? `<p style="color:var(--ok);font-weight:600">Confirmed! Your item (${esc(r.itemCode || "")}) is ready for in-person collection.</p>
                         <dl class="profile-meta">
                           <div><dt>Administrator</dt><dd>${esc(c.fullName)}</dd></div>
                           <div><dt>Department</dt><dd>${esc(c.department)} · ${esc(c.designation)}</dd></div>
                           <div><dt>Phone</dt><dd>${c.phoneNumber ? `<a href="tel:${esc(c.phoneNumber)}">${esc(c.phoneNumber)}</a>` : "—"}</dd></div>
                           <div><dt>Email</dt><dd>${c.email ? `<a href="mailto:${esc(c.email)}">${esc(c.email)}</a>` : "—"}</dd></div>
                           <div><dt>Office</dt><dd>${esc([c.building, c.floor, c.cabinNumber].filter(Boolean).join(" · "))}</dd></div>
                           ${c.officeHours ? `<div><dt>Office hours</dt><dd>${esc(c.officeHours)}</dd></div>` : ""}
                         </dl>`
                      : `<p style="color:var(--sub)">Current status: ${statusBadge(r.status)}</p>`
              }
            </section>
          </div>`;
        const closeBtn = byId("closeLostReportBtn");
        if (closeBtn) {
          closeBtn.onclick = async () => {
            closeBtn.disabled = true;
            try {
              await api.post(`/api/student/lost-reports/${r.id}/close`, {});
              toast("Lost item report closed.", "success");
              load();
            } catch (err) {
              toast(err.message, "error");
              closeBtn.disabled = false;
            }
          };
        }
      } catch (err) {
        host.innerHTML = emptyState("Could not load report", err.message);
      }
    }
    load();
  }

  async function notificationsPage() {
    const host = byId("notificationsHost"),
      markAllBtn = byId("markAllReadBtn");
    async function load() {
      try {
        const { unreadCount, notifications } = await api.get("/api/student/notifications");
        byId("notifSummary").textContent =
          unreadCount > 0
            ? `You have ${unreadCount} unread notification${unreadCount === 1 ? "" : "s"}.`
            : "All notifications are read.";
        host.innerHTML = renderNotificationsList(notifications || [], false);
        const badge = byId("navNotifBadge");
        if (badge) {
          if (unreadCount > 0) {
            badge.textContent = String(unreadCount);
            badge.style.display = "inline-flex";
          } else badge.style.display = "none";
        }
        host.querySelectorAll("[data-mark-read]").forEach((btn) => {
          btn.onclick = async () => {
            btn.disabled = true;
            await api.patch(`/api/student/notifications/${btn.dataset.markRead}/read`, {});
            load();
          };
        });
      } catch (err) {
        host.innerHTML = emptyState("Could not load notifications", err.message);
      }
    }
    markAllBtn.onclick = async () => {
      markAllBtn.disabled = true;
      await api.patch("/api/student/notifications/read-all", {});
      toast("All notifications marked as read.", "success");
      markAllBtn.disabled = false;
      load();
    };
    load();
  }

  async function studentProfile(profile) {
    const form = byId("studentProfileForm"),
      errBox = byId("profileError"),
      saveBtn = byId("saveProfileBtn");

    function fill(p) {
      byId("profileRef").textContent = p.studentReference;
      byId("metaEmail").textContent = p.email;
      byId("metaStatus").innerHTML = statusBadge(p.accountStatus);
      byId("metaVerified").textContent = p.emailVerified ? "Verified" : "Pending verification";
      byId("metaCreated").textContent = fmtDateTime(p.createdAt);
      byId("metaLastLogin").textContent = fmtDateTime(p.lastLoginAt);
      byId("profFullName").value = p.fullName || "";
      byId("profDepartment").value = p.department || "";
      byId("profRegisterNumber").value = p.registerNumber || "";
    }

    if (profile) fill(profile);
    else {
      const res = await api.get("/api/student/profile");
      fill(res.profile);
    }

    form.onsubmit = async (e) => {
      e.preventDefault();
      if (saveBtn.disabled) return;
      errBox.classList.add("hidden");
      saveBtn.disabled = true;
      saveBtn.textContent = "Saving…";
      try {
        const res = await api.put("/api/student/profile", {
          fullName: byId("profFullName").value.trim(),
          department: byId("profDepartment").value.trim(),
          registerNumber: byId("profRegisterNumber").value.trim(),
        });
        fill(res.profile);
        renderHeader(res.profile);
        toast("Profile updated.", "success");
      } catch (err) {
        errBox.textContent = err.message;
        errBox.classList.remove("hidden");
      } finally {
        saveBtn.disabled = false;
        saveBtn.textContent = "Save Profile";
      }
    };

    const box = byId("profileSubmissionsBox");
    try {
      const { submissions } = await api.get("/api/student/submissions");
      box.innerHTML = renderSubmissionsTable(submissions || [], 0);
    } catch (err) {
      box.innerHTML = emptyState("Could not load submissions", err.message);
    }
  }

  (async function boot() {
    let student = null;
    if (!isAuthPage) {
      try {
        const res = await api.get("/api/student/profile");
        student = res.profile || null;
        if (student) {
          renderHeader(student);
          api
            .get("/api/student/notifications")
            .then(({ unreadCount }) => {
              const badge = byId("navNotifBadge");
              if (badge && unreadCount > 0) {
                badge.textContent = String(unreadCount);
                badge.style.display = "inline-flex";
              }
            })
            .catch(() => {});
        }
      } catch {}
    }
    if (page === "submit" && student) {
      const fn = byId("finderName"),
        fd = byId("finderDepartment"),
        fr = byId("finderRegisterNumber");
      if (fn && !fn.value) fn.value = student.fullName || "";
      if (fd && !fd.value && student.department) fd.value = student.department;
      if (fr && !fr.value && student.registerNumber) fr.value = student.registerNumber;
    }
    ({
      home,
      login: loginPage,
      "student-dashboard": () => studentDashboard(student),
      "student-profile": () => studentProfile(student),
      "lost-items": lostItemsPage,
      "report-lost-item": reportLostItemPage,
      "lost-report-details": lostReportDetailsPage,
      "student-notifications": notificationsPage,
      "found-items": directory,
      "item-details": details,
      submit,
      "admin-login": loginForm,
    })[page]?.();
  })();
})();
