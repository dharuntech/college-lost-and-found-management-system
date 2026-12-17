/* Campus Lost & Found — shared frontend helpers (vanilla JavaScript). */
(function () {
  "use strict";

  const STATUS_LABELS = {
    SUBMITTED: "Awaiting receipt",
    CONFIRMED: "Confirmed",
    REJECTED: "Rejected",
    RECEIVED: "Received",
    AVAILABLE: "Available",
    RETURNED: "Returned",
    ARCHIVED: "Archived",
    OPEN: "Open",
    MATCH_REPORTED: "Match reported",
    READY_FOR_COLLECTION: "Ready for collection",
    CLOSED: "Closed",
  };

  function icon(name, size = 20) {
    return `<svg class="icon" aria-hidden="true" width="${size}" height="${size}"><use href="/assets/images/icons.svg#${esc(name)}"></use></svg>`;
  }

  function esc(value) {
    return String(value === null || value === undefined ? "" : value).replace(
      /[&<>"']/g,
      (c) => ({ "&": "&amp;", "<": "&lt;", ">": "&gt;", '"': "&quot;", "'": "&#39;" })[c]
    );
  }

  function fmtDate(value) {
    if (!value) return "—";
    const d = new Date(
      typeof value === "string" && /^\d{4}-\d{2}-\d{2}$/.test(value) ? `${value}T12:00:00` : value
    );
    if (Number.isNaN(d.getTime())) return esc(value);
    return d.toLocaleDateString("en-US", { day: "numeric", month: "short", year: "numeric" });
  }

  function fmtDateTime(value) {
    if (!value) return "—";
    const d = new Date(
      typeof value === "string" && /^\d{4}-\d{2}-\d{2}$/.test(value) ? `${value}T12:00:00` : value
    );
    if (Number.isNaN(d.getTime())) return esc(value);
    return `${fmtDate(d)}, ${d.toLocaleTimeString("en-GB", { hour: "2-digit", minute: "2-digit" })}`;
  }

  function fmtTime(value) {
    if (!value) return "";
    const [h, m] = String(value).split(":");
    const hour = Number(h);
    if (Number.isNaN(hour)) return esc(value);
    const suffix = hour >= 12 ? "PM" : "AM";
    const display = hour % 12 === 0 ? 12 : hour % 12;
    return `${display}:${m || "00"} ${suffix}`;
  }

  function statusBadge(status) {
    if (!status) return "";
    return `<span class="badge" data-status="${esc(status)}">${esc(STATUS_LABELS[status] || status)}</span>`;
  }

  function activeBadge(active) {
    return active
      ? '<span class="badge" data-status="ACTIVE">Active</span>'
      : '<span class="badge" data-status="INACTIVE">Inactive</span>';
  }

  function qs(params) {
    const search = new URLSearchParams();
    Object.entries(params || {}).forEach(([key, value]) => {
      if (value !== "" && value !== null && value !== undefined) search.set(key, value);
    });
    const text = search.toString();
    return text ? `?${text}` : "";
  }

  class ApiError extends Error {
    constructor(message, status, details) {
      super(message);
      this.status = status;
      this.details = details || null;
    }
  }

  async function request(url, options) {
    const opts = Object.assign({ credentials: "same-origin" }, options || {});
    if (opts.method && opts.method !== "GET") {
      // Spring may renew the CSRF cookie after an authenticated request. Never replay a write.
      const token = await request("/api/public/csrf");
      opts.headers = { ...opts.headers, [token.headerName]: token.token };
    }
    if (opts.body && !(opts.body instanceof FormData)) {
      opts.headers = Object.assign({ "Content-Type": "application/json" }, opts.headers || {});
      opts.body = JSON.stringify(opts.body);
    }
    let response;
    try {
      response = await fetch(url, opts);
    } catch (error) {
      throw new ApiError("Network error. Please check your connection and try again.", 0, null);
    }
    const contentType = response.headers.get("content-type") || "";
    let payload = null;
    if (contentType.includes("application/json")) {
      payload = await response.json().catch(() => ({}));
    } else {
      payload = await response.text().catch(() => "");
    }
    if (!response.ok) {
      const first = Object.entries(payload?.details || {})[0];
      const message = first
        ? `${first[0].replace(/([A-Z])/g, " $1").toLowerCase()}: ${first[1]}`
        : payload?.error || `Request failed with status ${response.status}.`;
      throw new ApiError(message, response.status, payload && payload.details);
    }
    return payload;
  }

  const api = {
    get: (url) => request(url),
    post: (url, body) => request(url, { method: "POST", body: body === undefined ? {} : body }),
    put: (url, body) => request(url, { method: "PUT", body: body === undefined ? {} : body }),
    patch: (url, body) => request(url, { method: "PATCH", body: body === undefined ? {} : body }),
    del: (url) => request(url, { method: "DELETE" }),
    postForm: (url, formData) => request(url, { method: "POST", body: formData }),
  };

  /* ------------------------------------------------------------------ toasts */
  function toast(message, type) {
    let host = document.querySelector(".toast-host");
    if (!host) {
      host = document.createElement("div");
      host.className = "toast-host";
      host.setAttribute("role", "status");
      host.setAttribute("aria-live", "polite");
      document.body.appendChild(host);
    }
    const item = document.createElement("div");
    item.className = `toast ${type === "error" ? "error" : type === "success" ? "success" : ""}`;
    item.textContent = message;
    host.appendChild(item);
    window.setTimeout(() => item.remove(), 4800);
  }

  /* ------------------------------------------------------------------ modals */
  function openModal(config) {
    const backdrop = document.createElement("dialog");
    backdrop.className = "modal-backdrop";
    backdrop.setAttribute("aria-labelledby", "dialog-title");
    backdrop.innerHTML = `<div class="modal ${config.wide ? "wide" : ""}">
        <div class="modal-head"><h3 id="dialog-title">${esc(config.title)}</h3><button class="icon-btn" type="button" data-close aria-label="Close">${icon("close")}</button></div>
        <div class="modal-body">${config.body || ""}</div>
        ${config.footer ? `<div class="modal-foot">${config.footer}</div>` : ""}
      </div>`;
    document.body.appendChild(backdrop);
    const close = () => backdrop.close();
    backdrop.addEventListener(
      "close",
      () => {
        backdrop.remove();
        config.onClose?.();
      },
      { once: true }
    );
    backdrop.addEventListener("click", (event) => {
      if (event.target === backdrop || event.target.closest("[data-close]")) close();
    });
    backdrop.showModal();
    return { element: backdrop, close };
  }

  function confirmDialog(config) {
    return new Promise((resolve) => {
      const modal = openModal({
        onClose: () => resolve(false),
        title: config.title || "Please confirm",
        body: `<p style="margin:0">${esc(config.message || "Are you sure?")}</p>`,
        footer: `<button class="btn btn-outline" type="button" data-cancel>Cancel</button>
                 <button class="btn ${config.danger ? "btn-danger" : "btn-primary"}" type="button" data-confirm>${esc(config.confirmLabel || "Confirm")}</button>`,
      });
      modal.element.querySelector("[data-cancel]").addEventListener("click", () => {
        modal.close();
        resolve(false);
      });
      modal.element.querySelector("[data-confirm]").addEventListener("click", () => {
        modal.close();
        resolve(true);
      });
    });
  }

  /**
   * Opens a modal containing a form. `onSubmit(data, form)` may be async and
   * throw to keep the modal open with an error message.
   */
  function formModal(config) {
    return new Promise((resolve) => {
      const modal = openModal({
        onClose: () => resolve(false),
        title: config.title,
        wide: config.wide,
        body: `<form id="modal-form">
                 <div class="form-error hidden" data-error></div>
                 ${config.html}
               </form>`,
        footer: `<button class="btn btn-outline" type="button" data-cancel>Cancel</button>
                 <button class="btn ${config.danger ? "btn-danger" : "btn-primary"}" type="submit" form="modal-form" data-submit>${esc(config.submitLabel || "Save")}</button>`,
      });
      const form = modal.element.querySelector("#modal-form");
      const errorBox = modal.element.querySelector("[data-error]");
      const submitBtn = modal.element.querySelector("[data-submit]");
      config.onOpen?.(form, modal.element);
      modal.element.querySelector("[data-cancel]").addEventListener("click", () => {
        modal.close();
        resolve(false);
      });
      form.addEventListener("submit", async (event) => {
        event.preventDefault();
        errorBox.classList.add("hidden");
        submitBtn.disabled = true;
        try {
          const data = {};
          new FormData(form).forEach((value, key) => {
            if (typeof value === "string") data[key] = value;
          });
          form.querySelectorAll('input[type="checkbox"]').forEach((input) => {
            data[input.name] = input.checked;
          });
          await config.onSubmit(data, form);
          modal.close();
          resolve(true);
        } catch (error) {
          errorBox.textContent = error.message || "The action could not be completed.";
          errorBox.classList.remove("hidden");
          errorBox.scrollIntoView({ block: "nearest" });
        } finally {
          submitBtn.disabled = false;
        }
      });
    });
  }

  /* ---------------------------------------------------------------- helpers */
  function options(items, valueKey, labelKey, selected, placeholder) {
    const head = placeholder ? `<option value="">${esc(placeholder)}</option>` : "";
    return (
      head +
      (items || [])
        .map((item) => {
          const value = item[valueKey];
          const isSelected = String(selected ?? "") === String(value) ? " selected" : "";
          return `<option value="${esc(value)}"${isSelected}>${esc(item[labelKey])}</option>`;
        })
        .join("")
    );
  }

  function emptyState(title, text) {
    return `<div class="empty"><strong>${esc(title)}</strong><span>${esc(text || "")}</span></div>`;
  }

  function loadingBlock(text) {
    return `<div class="loading-block"><div class="spinner"></div><span>${esc(text || "Loading…")}</span></div>`;
  }

  function renderPagination(container, meta, onGo) {
    if (!container) return;
    const { page, totalPages, total } = meta;
    if (!total || totalPages <= 1) {
      container.innerHTML = "";
      return;
    }
    const buttons = [];
    buttons.push(
      `<button type="button" data-page="${page - 1}" ${page <= 1 ? "disabled" : ""} aria-label="Previous page">&lsaquo;</button>`
    );
    const from = Math.max(1, page - 2);
    const to = Math.min(totalPages, page + 2);
    if (from > 1)
      buttons.push(
        `<button type="button" data-page="1">1</button>${from > 2 ? '<span class="muted">…</span>' : ""}`
      );
    for (let i = from; i <= to; i += 1) {
      buttons.push(
        `<button type="button" data-page="${i}" class="${i === page ? "active" : ""}">${i}</button>`
      );
    }
    if (to < totalPages)
      buttons.push(
        `${to < totalPages - 1 ? '<span class="muted">…</span>' : ""}<button type="button" data-page="${totalPages}">${totalPages}</button>`
      );
    buttons.push(
      `<button type="button" data-page="${page + 1}" ${page >= totalPages ? "disabled" : ""} aria-label="Next page">&rsaquo;</button>`
    );
    container.innerHTML = `${buttons.join("")}<span class="muted" style="font-size:.82rem;margin-left:8px">${total} items</span>`;
    container.querySelectorAll("button[data-page]").forEach((button) => {
      button.addEventListener("click", () => onGo(Number(button.dataset.page)));
    });
  }

  function debounce(fn, wait) {
    let timer = null;
    return function debounced(...args) {
      window.clearTimeout(timer);
      timer = window.setTimeout(() => fn.apply(this, args), wait);
    };
  }

  function copyText(text) {
    if (navigator.clipboard && window.isSecureContext) {
      return navigator.clipboard.writeText(text);
    }
    return new Promise((resolve, reject) => {
      const area = document.createElement("textarea");
      area.value = text;
      area.style.position = "fixed";
      area.style.opacity = "0";
      document.body.appendChild(area);
      area.select();
      try {
        if (!document.execCommand("copy")) throw new Error("Copy not supported");
        resolve();
      } catch (error) {
        reject(error);
      } finally {
        area.remove();
      }
    });
  }

  async function hydrateBranding() {
    try {
      const stats = await api.get("/api/public/branding");
      document.querySelectorAll("[data-contact]").forEach((el) => {
        if (stats.supportEmail) {
          el.href = `mailto:${stats.supportEmail}`;
          el.textContent = stats.supportEmail;
        } else el.remove();
      });
      document.querySelectorAll("[data-brand-college]").forEach((el) => {
        el.textContent = stats.collegeName;
      });
      document.querySelectorAll("[data-brand-site]").forEach((el) => {
        el.textContent = stats.siteName;
      });
      document.querySelectorAll("[data-brand-email]").forEach((el) => {
        el.textContent = stats.supportEmail;
      });
      document.querySelectorAll("[data-brand-notice]").forEach((el) => {
        el.textContent = stats.publicNotice;
      });
      document.querySelectorAll("[data-brand-hours]").forEach((el) => {
        el.textContent = stats.defaultOfficeHours;
      });
      return stats;
    } catch (error) {
      return null;
    }
  }

  window.LF = {
    icon,
    api,
    ApiError,
    esc,
    fmtDate,
    fmtDateTime,
    fmtTime,
    statusBadge,
    activeBadge,
    qs,
    toast,
    openModal,
    confirmDialog,
    formModal,
    options,
    emptyState,
    loadingBlock,
    renderPagination,
    debounce,
    copyText,
    hydrateBranding,
    STATUS_LABELS,
  };
})();
