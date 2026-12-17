/* Dashboard, submission review, physical inventory and return register. */
(function () {
  "use strict";
  const {
    esc,
    icon,
    fmtDate,
    fmtDateTime,
    fmtTime,
    statusBadge,
    toast,
    emptyState,
    options,
    openModal,
    confirmDialog,
  } = window.LF;
  const {
    A,
    view,
    pages,
    params,
    id,
    state,
    now,
    url,
    lookups,
    link,
    button,
    panel,
    table,
    stat,
    bars,
    auditList,
    details,
    cell,
    thumb,
    itemAddress,
    field,
    checkbox,
    selectFilter,
    categoryOptions,
    staffOptions,
    storageOptions,
    searchBox,
    resetButton,
    listing,
    bindActions,
    submitDialog,
  } = window.LFAdmin;
  const itemLink = (itemId, label = "View") => link(label, url("item-details", itemId));
  const submissionLink = (submissionId, label = "Review") =>
    link(label, url("submission-details", submissionId));
  const block = (body) => `<div class="btn-row">${body}</div>`;
  const summary = (rows, render, message) =>
    rows?.length
      ? `<ul class="summary-list">${rows.map((i) => `<li>${render(i)}</li>`).join("")}</ul>`
      : emptyState(message);
  const today = () => now().slice(0, 10);
  const readOnly = (i) => ["RETURNED", "ARCHIVED"].includes(i.status);
  const renderStatus = (entries, selected) =>
    options(
      entries.map(([id, name]) => ({ id, name })),
      "id",
      "name",
      selected
    );

  pages.dashboard = async () => {
    const d = await A.get("/dashboard"),
      s = d.stats;
    const quick =
      link(`Pending submissions (${s.pendingConfirmations})`, url("submissions"), "outline", "inbox", false) +
      link("Record a return", url("returns"), "outline", "return", false) +
      button("Register item", "register", "", "primary", "plus", false);
    view.innerHTML = `<div class="stats">
      ${stat("Total submissions", s.totalSubmissions, "inbox")}${stat("Pending receipts", s.pendingConfirmations, "clock", "gold")}
      ${stat("Items received", s.totalItemsReceived, "box")}${stat("Available items", s.availableItems, "check-circle", "green")}
      ${stat("Returned items", s.returnedItems, "return", "green")}${stat("Archived items", s.archivedItems, "shelf", "slate")}
      ${stat("Admin & faculty", s.totalAdmins, "people")}${stat("Storage locations", s.totalLocations, "office", "slate")}
    </div>
    <section class="quick card"><h2>Quick actions</h2>${block(quick)}</section>
    <div class="grid grid-2 equal">
      ${panel(
        "Awaiting physical receipt",
        summary(
          d.pendingConfirmations,
          (r) => thumb(r, `${r.submissionReference} · ${r.adminName}`) + submissionLink(r.id),
          "No pending receipts"
        ),
        link("View all", url("submissions"), "ghost", "arrow")
      )}
      ${panel(
        "Recently registered",
        summary(
          d.recentlyRegistered,
          (r) => thumb(r, `${r.itemCode} · ${fmtDate(r.receivedAt)}`) + itemLink(r.id),
          "No registrations yet"
        ),
        link("Inventory", url("inventory"), "ghost", "arrow")
      )}
      ${panel(
        "Recent submissions",
        summary(
          d.recentSubmissions,
          (r) =>
            `<a href="${url("submission-details", r.id)}">${thumb(r, `${r.submissionReference} · ${fmtDate(r.submittedAt)}`)}</a>${statusBadge(r.status)}`,
          "No submissions yet"
        ),
        link("View all", url("submissions") + "?status=all", "ghost", "arrow")
      )}
      ${panel(
        "Recently returned",
        summary(
          d.recentlyReturned,
          (r) =>
            `<div>${cell(r.itemName, `${r.itemCode} · ${fmtDate(r.handoverDate)} · ${r.handedOverByName}`)}</div>${itemLink(r.itemId)}`,
          "No returns yet"
        ),
        link("History", url("returns") + "?history=1", "ghost", "arrow")
      )}
    </div>
    <div class="grid grid-2">
      ${panel("Items by category", bars(d.byCategory, "categoryName"))}
      <div class="stack">${panel("Inventory status", bars(d.statusDistribution.map((r) => ({ ...r, name: window.LF.STATUS_LABELS[r.status] }))))}
      ${panel("Storage occupancy", bars(d.storageOccupancy.map((r) => ({ name: `${r.locationCode} · ${r.building}`, count: r.itemCount }))), link("Locations", url("storage"), "ghost", "arrow"))}</div>
    </div>
    ${panel("Recent activity", auditList(d.recentActivity), link("Activity log", url("activity-logs"), "ghost", "arrow"))}`;
    bindActions(view, { register: () => register() });
  };

  function overview(i) {
    const status = i.status === "SUBMITTED" ? "Awaiting receipt" : window.LF.STATUS_LABELS[i.status];
    return `<div class="modal-summary">${i.coverImageUrl ? `<a href="${esc(i.coverImageUrl)}" target="_blank" rel="noopener"><img class="thumb" src="${esc(i.coverImageUrl)}" alt="View photograph"></a>` : ""}
      <div><strong>${esc(i.itemName)}</strong><p>${esc(i.itemCode || i.submissionReference)} · ${esc(i.categoryName)} · ${esc(status)}</p>
      <p>${esc(i.adminName)} · Found ${fmtDate(i.foundDate)} at ${esc(i.foundLocation)}</p>
      ${i.locationCode ? `<span class="hint">${esc(itemAddress(i))}</span>` : ""}</div></div>`;
  }
  const text = (name, label, val = "", wide = false, required = false, attrs = "") =>
    field(name, label, val, "text", attrs, wide, required);
  const desc = (name, label, val = "", required = false) =>
    field(
      name,
      label,
      val,
      "textarea",
      `maxlength="2000" ${required ? 'minlength="10"' : ""}`,
      true,
      required
    );
  const storageSelect = (current = "") =>
    field("storageLocationId", "Storage location", storageOptions(current), "select", "", true);
  function receiptFields(minDate = "") {
    return `${storageSelect()}${field("receivedAt", "Actual receipt date & time", now(), "datetime-local", `max="${now()}" ${minDate ? `min="${esc(minDate)}"` : ""}`, true)}
      ${checkbox("receiptConfirmed", "I confirm the item was physically received and is securely stored.", false, true)}
      ${checkbox("publish", "Publish this listing now. Otherwise, keep it as Received.")}`;
  }
  function itemFields(i = {}, submission = false) {
    const handler = submission ? i.selectedAdminId : i.responsibleAdminId;
    return `${text("itemName", "Item name", i.itemName, false, true, 'maxlength="180"')}
      ${field("categoryId", "Category", categoryOptions(i.categoryId), "select")}
      ${text("brand", "Brand", i.brand, false, false, 'maxlength="120"')}${text("colour", "Colour", i.colour, false, false, 'maxlength="80"')}
      ${text("foundLocation", "Found location", i.foundLocation, false, true, 'maxlength="255"')}
      ${field("foundDate", "Date found", i.foundDate || "", "date", `max="${today()}"`)}
      ${submission ? field("foundTime", "Approximate time found", i.foundTime, "time") : ""}
      ${field(submission ? "selectedAdminId" : "receivedByAdminId", submission ? "Receiving administrator" : "Responsible administrator", staffOptions(handler), "select", "", !submission)}
      ${desc(submission ? "description" : "publicDescription", "Description", submission ? i.description : i.publicDescription, true)}
      ${
        submission
          ? `${text("identifyingDetails", "Identifying details (private)", i.identifyingDetails, true, false, 'maxlength="500"')}
          ${text("finderName", "Finder name", i.finderName, true, true, 'maxlength="150"')}${desc("internalNotes", "Internal notes", i.internalNotes)}`
          : ""
      }`;
  }
  async function editSubmission(i, done) {
    await lookups("categories", "staff");
    await submitDialog({
      title: `Edit ${i.submissionReference}`,
      html: `<div class="form-grid">${itemFields(i, true)}</div>`,
      send: (data) => A.put("/submissions/" + i.id, data),
      success: "Submission updated.",
      done,
    });
  }
  async function reject(i, done) {
    await submitDialog({
      title: `Reject ${i.submissionReference}`,
      wide: false,
      danger: true,
      submitLabel: "Reject submission",
      html: `<p class="form-note">This record will remain in your submission history.</p>${field("reason", "Reason for rejection", "", "textarea", 'minlength="4" maxlength="1000"')}`,
      send: (data) => A.post(`/submissions/${i.id}/reject`, data),
      success: "Submission rejected and retained in history.",
      done,
    });
  }
  async function receive(i, done) {
    await lookups("storage");
    if (!state.storage.some((l) => l.active))
      throw new Error("Add an active location in Storage Locations first.");
    let result;
    await submitDialog({
      title: "Confirm physical receipt",
      submitLabel: "Confirm receipt & register",
      html: `${overview(i)}<p class="form-note">Review the description and photos before publishing. The permanent item ID is assigned on confirmation.</p>
        <input type="hidden" name="receivedByAdminId" value="${i.selectedAdminId}">
        <div class="form-grid">${desc("publicDescription", "Description", i.description, true)}
        ${text("receiptNote", "Receipt note", "", true, false, 'maxlength="500"')}
        ${receiptFields(i.foundDate + "T" + (i.foundTime || "00:00"))}</div>`,
      send: async (data) => {
        result = await A.post(`/submissions/${i.id}/confirm-receipt`, data);
      },
      done: () => {
        toast(`Registered ${result.itemCode} · ${window.LF.STATUS_LABELS[result.status]}`, "success");
        return done();
      },
    });
  }
  function gallery(record, allowEdit = false) {
    const images = record.images || [];
    if (!images.length) return emptyState("No photographs attached");
    return `<button class="photo-main" type="button" id="photoMain" aria-label="Enlarge item photograph"><img id="currentImage" src="${esc(images[0].url)}" alt="${esc(record.itemName)}">${icon("search", 32)}</button>
      ${images.length > 1 ? `<div class="record-photos">${images.map((img, index) => `<button type="button" aria-label="Photo ${index + 1}" data-index="${index}" class="${index === 0 ? "selected" : ""}"><img alt="" src="${esc(img.url)}"></button>`).join("")}</div>` : ""}
      ${allowEdit ? `<div class="btn-row photo-controls">${images.length < state.settings.maxImagesPerSubmission ? button("Add photos", "add-photo", "", "outline", "plus") : ""}${button("Replace", "replace-photo")}${images.length > 1 ? button("Remove", "delete-photo", "", "danger") : ""}</div>` : ""}`;
  }
  function bindGallery(record, done) {
    if (!record.images?.length) return;
    let selected = record.images[0];
    const btns = view.querySelectorAll("[data-index]");
    btns.forEach((b) => {
      b.onclick = () => {
        selected = record.images[Number(b.dataset.index)];
        id("currentImage").src = selected.url;
        btns.forEach((other) => other.classList.toggle("selected", other === b));
      };
    });
    id("photoMain").onclick = () =>
      openModal({
        title: record.itemName,
        wide: true,
        body: `<img class="dialog-image" src="${esc(selected.url)}" alt="${esc(record.itemName)}">`,
      });
    if (!done) return;
    async function upload(replace) {
      const count = replace ? 1 : state.settings.maxImagesPerSubmission - record.images.length;
      let picker;
      try {
        await submitDialog({
          title: replace ? "Replace selected photo" : "Add photographs",
          wide: false,
          submitLabel: replace ? "Replace photo" : "Upload photographs",
          html: `<div data-photos></div>`,
          onOpen: (form) => {
            picker = window.LFPhotos.attach(form.querySelector("[data-photos]"), {
              ...state.settings,
              maxImagesPerSubmission: count,
            });
          },
          send: () =>
            A.postForm(
              `/items/${record.id}/images${replace ? "?replaceId=" + selected.id : ""}`,
              picker.append(new FormData())
            ),
          success: "Photographs updated.",
          done,
        });
      } finally {
        picker?.clean();
      }
    }
    bindActions(view, {
      "add-photo": () => upload(false),
      "replace-photo": () => upload(true),
      "delete-photo": async () => {
        if (
          !(await confirmDialog({
            title: "Remove photograph?",
            message: "Remove the selected photograph from the listing?",
            danger: true,
            confirmLabel: "Remove",
          }))
        )
          return;
        await A.del(`/items/${record.id}/images/${selected.id}`);
        toast("Photograph removed.", "success");
        await done();
      },
    });
  }

  pages.submissions = async () => {
    await lookups("staff");
    const statuses = [
      ["SUBMITTED", "Awaiting receipt"],
      ["", "All submissions"],
      ["CONFIRMED", "Confirmed"],
      ["REJECTED", "Rejected"],
    ];
    view.innerHTML = `<div class="page-tools"><p>Confirm receipt only after the physical item is in staff custody.</p></div>
      <form class="toolbar" id="submissionFilters">${searchBox("Search reference, item, finder or location")}
        ${selectFilter("status", "Submission status", renderStatus(statuses, params.get("status") === "all" ? "" : params.get("status") || "SUBMITTED"))}
        ${selectFilter(
          "selectedAdminId",
          "Receiving administrator",
          staffOptions("", "All administrators", () => true)
        )}${resetButton}
      </form><div class="card card-flush" id="submissionsHost"></div><div class="pagination" id="paging"></div>`;
    listing({
      form: id("submissionFilters"),
      host: id("submissionsHost"),
      paging: id("paging"),
      endpoint: "/submissions",
      render: (rows) =>
        table(
          [
            "Submission / Item",
            "Category",
            "Finder",
            "Found",
            "Received by",
            "Submitted",
            "Status",
            "Actions",
          ],
          rows.map((r) => [
            thumb(r),
            esc(r.categoryName),
            esc(r.finderName),
            fmtDate(r.foundDate),
            esc(r.adminName),
            fmtDate(r.submittedAt),
            statusBadge(r.status),
            block(submissionLink(r.id, r.status === "SUBMITTED" ? "Review" : "View")),
          ]),
          "No submissions found",
          "Try a different status or administrator."
        ),
    });
  };
  pages["submission-details"] = async () => {
    const s = await A.get("/submissions/" + encodeURIComponent(params.get("id") || "0"));
    const pending = s.status === "SUBMITTED";
    const actions = pending
      ? button("Edit details", "edit", "", "outline", "edit") +
        button("Reject", "reject", "", "danger") +
        button("Confirm physical receipt", "confirm", "", "primary", "check", false)
      : s.itemId
        ? link("Open " + s.itemCode, url("item-details", s.itemId), "primary", "box", false)
        : "";
    view.innerHTML = `<div class="record-actions">${link("Submissions", url("submissions"), "ghost", "back")}${block(actions)}</div>
      <section class="record-heading"><h2>${esc(s.itemName)}</h2><div class="row"><span class="code-chip">${esc(s.submissionReference)}</span>${statusBadge(s.status)}</div></section>
      <div class="record-grid">
        <div class="stack">${panel("Item photographs", gallery(s))}
        ${panel(
          "Finder · private",
          details([
            ["Name", s.finderName],
            ["Register number", s.finderRegisterNumber],
            ["Department", s.finderDepartment],
            ["Phone", s.finderPhone],
          ])
        )}</div>
        <div class="stack">${panel(
          "Submitted details",
          details([
            ["Category", s.categoryName],
            ["Brand", s.brand],
            ["Colour", s.colour],
            ["Location", s.foundLocation],
            ["Found", `${fmtDate(s.foundDate)} · ${fmtTime(s.foundTime)}`],
            ["Description", s.description],
            ["Identifying details", s.identifyingDetails],
          ])
        )}
        ${panel(
          "Receipt & notes",
          details([
            ["Selected recipient", s.adminName],
            ["Submitted", fmtDateTime(s.submittedAt)],
            ["Internal notes", s.internalNotes],
            ...(s.rejectionReason ? [["Reason for rejection", s.rejectionReason]] : []),
            ...(s.receivedConfirmationAt ? [["Confirmed", fmtDateTime(s.receivedConfirmationAt)]] : []),
          ])
        )}
        ${
          s.linkedLostReport
            ? panel(
                "Linked Lost Item Report",
                details([
                  ["Lost Report Ref", s.linkedLostReport.reportReference],
                  ["Lost Item Name", s.linkedLostReport.itemName],
                  ["Category", s.linkedLostReport.categoryName],
                  ["Lost Description", s.linkedLostReport.description],
                  ["Lost Location", s.linkedLostReport.lostLocation],
                  [
                    "Lost Date",
                    `${fmtDate(s.linkedLostReport.lostDate)}${s.linkedLostReport.lostTime ? " · " + fmtTime(s.linkedLostReport.lostTime) : ""}`,
                  ],
                  ["Private Identifying Details", s.linkedLostReport.privateIdentifyingDetails],
                  [
                    "Report Owner",
                    `${s.linkedLostReport.ownerName} (${s.linkedLostReport.ownerReference})`,
                  ],
                  ["Finder Submission Ref", s.submissionReference],
                  ["Selected Administrator", s.adminName],
                ]) +
                  (s.linkedLostReport.photoUrl
                    ? `<div style="margin-top:12px"><div style="font-size:0.82rem;color:var(--sub);margin-bottom:6px">Lost Report Photograph</div><a href="${esc(s.linkedLostReport.photoUrl)}" target="_blank" rel="noopener"><img src="${esc(s.linkedLostReport.photoUrl)}" alt="Lost item report photo" style="max-height:150px;border-radius:8px;border:1px solid var(--line)"></a></div>`
                    : "")
              )
            : ""
        }</div>
      </div>`;
    const done = () => pages["submission-details"]();
    bindGallery(s);
    bindActions(view, {
      confirm: () => receive(s, done),
      edit: () => editSubmission(s, done),
      reject: () => reject(s, done),
    });
  };

  async function register() {
    await lookups("staff", "storage", "categories");
    if (!state.staff.some(window.LFAdmin.staffAvailable))
      throw new Error("Set up an active public staff contact first.");
    if (!state.storage.some((l) => l.active)) throw new Error("Add an active storage location first.");
    let created, picker;
    try {
      await submitDialog({
        title: "Register a found item",
        submitLabel: "Register item",
        html: `<p class="form-note">Use this form for an item received directly at the office. If the finder submitted it online, use Pending Submissions instead.</p>
          <div class="form-grid">${itemFields()}<div class="span-2" data-photos></div>${receiptFields()}</div>`,
        onOpen: (form) => {
          picker = window.LFPhotos.attach(form.querySelector("[data-photos]"), state.settings);
        },
        send: async (data) => {
          const body = picker.append(new FormData());
          body.append("item", new Blob([JSON.stringify(data)], { type: "application/json" }));
          created = await A.postForm("/items", body);
        },
        done: () => location.assign(url("item-details", created.id)),
      });
    } finally {
      picker?.clean();
    }
  }
  async function editItem(i, done) {
    await lookups("staff", "storage", "categories");
    await submitDialog({
      title: `Edit ${i.itemCode}`,
      html: `<div class="form-grid">${itemFields(i)}${storageSelect(i.storageLocationId)}</div>`,
      send: (data) => A.put(`/items/${i.id}`, data),
      success: "Item updated. Changes are in the activity log.",
      done,
    });
  }
  async function move(i, done) {
    await lookups("storage");
    const locations = storageOptions(
      "",
      "Select a different location",
      (l) => l.active && l.id !== i.storageLocationId
    );
    await submitDialog({
      title: `Move ${i.itemCode}`,
      submitLabel: "Record movement",
      wide: false,
      html: `${overview(i)}${field("storageLocationId", "New storage location", locations, "select")}${text("description", "Movement note", "", true, false, 'maxlength="500"')}`,
      send: (data) => A.post(`/items/${i.id}/move`, data),
      success: "Movement recorded in the custody history.",
      done,
    });
  }
  async function returnItem(i, done) {
    await lookups("staff");
    const time = now();
    let activeStream = null;
    function stopCamera() {
      if (activeStream) {
        activeStream.getTracks().forEach((t) => t.stop());
        activeStream = null;
      }
    }
    await submitDialog({
      title: `Mark as returned · ${i.itemCode}`,
      submitLabel: "Record physical return",
      html: `${overview(i)}<div class="form-grid">
        ${text("receivingPersonName", "Receiving person’s name", "", false, true, 'maxlength="180"')}
        ${text("receivingRegisterNumber", "Register number", "", false, true, 'maxlength="60"')}
        ${text("receivingDepartment", "Department", "", false, true, 'maxlength="120"')}
        ${text("receivingPhone", "Contact number", "", false, true, 'maxlength="40" placeholder="e.g. 9876543210"')}
        ${field("handoverDate", "Actual collection date", time.slice(0, 10), "date", `min="${i.receivedAt.slice(0, 10)}" max="${time.slice(0, 10)}"`)}
        ${field("handoverTime", "Actual collection time", time.slice(11), "time")}
        ${field(
          "handedOverByAdminId",
          "Handed over by",
          staffOptions(i.responsibleAdminId, "Select a staff member", (a) => a.active),
          "select",
          "",
          true
        )}
        <div class="field full">
          <label>Student ID Verification (Upload ID Card Photo, Scan QR Code, or Confirm Below)</label>
          <div class="form-grid" style="margin-top:6px">
            <div class="field">
              <label for="idCardPhotoInput">Option 1: Upload / Capture ID Card Photo</label>
              <input id="idCardPhotoInput" type="file" name="idCardPhoto" accept="image/jpeg,image/png,image/webp" capture="environment">
              <img id="idCardPreview" alt="ID card preview" style="display:none;margin-top:8px;max-height:130px;border-radius:8px;border:1px solid var(--line)">
            </div>
            <div class="field">
              <label for="qrCodeDataInput">Option 2: Scan ID QR Code</label>
              <div style="display:flex;gap:8px;align-items:center">
                <input id="qrCodeDataInput" type="text" name="qrCodeData" maxlength="255" placeholder="Scan or enter QR code value">
                <button type="button" class="btn btn-outline" id="scanQrBtn" style="white-space:nowrap">Scan QR</button>
              </div>
              <video id="qrVideo" playsinline muted style="display:none;margin-top:8px;width:100%;max-height:150px;border-radius:8px;background:#000"></video>
              <div id="qrStatus" class="form-note" style="margin-top:4px"></div>
            </div>
          </div>
        </div>
        ${checkbox("idCardVerified", "I have verified the student ID card and confirmed the real owner in person (use if ID upload/QR scan is unavailable).", false, false)}
        ${desc("notes", "Administrative notes (private)")}
        ${checkbox("handoverConfirmed", "The item has already been physically handed over to the receiving person.", false, true)}
        </div>`,
      onOpen: (form, modalEl) => {
        const photoInput = form.querySelector("#idCardPhotoInput");
        const preview = form.querySelector("#idCardPreview");
        photoInput.onchange = () => {
          const file = photoInput.files && photoInput.files[0];
          if (!file) {
            preview.style.display = "none";
            preview.removeAttribute("src");
            return;
          }
          const reader = new FileReader();
          reader.onload = () => {
            preview.src = reader.result;
            preview.style.display = "block";
          };
          reader.readAsDataURL(file);
        };

        const scanBtn = form.querySelector("#scanQrBtn");
        const video = form.querySelector("#qrVideo");
        const qrInput = form.querySelector("#qrCodeDataInput");
        const qrStatus = form.querySelector("#qrStatus");

        modalEl.addEventListener("close", stopCamera);
        scanBtn.onclick = async () => {
          if (activeStream) {
            stopCamera();
            video.style.display = "none";
            scanBtn.textContent = "Scan QR";
            qrStatus.textContent = "";
            return;
          }
          if (!navigator.mediaDevices || !navigator.mediaDevices.getUserMedia) {
            qrStatus.textContent = "Camera access is unavailable. Enter or scan the QR value into the box.";
            return;
          }
          try {
            activeStream = await navigator.mediaDevices.getUserMedia({ video: { facingMode: "environment" } });
            video.srcObject = activeStream;
            video.style.display = "block";
            await video.play();
            scanBtn.textContent = "Stop";
            if (!("BarcodeDetector" in window)) {
              qrStatus.textContent = "Live QR decoding is not supported in this browser. Use a handheld scanner or upload ID photo.";
              return;
            }
            qrStatus.textContent = "Point camera at the student ID QR code…";
            const detector = new window.BarcodeDetector({ formats: ["qr_code"] });
            const tick = async () => {
              if (!activeStream) return;
              try {
                const codes = await detector.detect(video);
                if (codes && codes.length) {
                  qrInput.value = codes[0].rawValue || "";
                  qrStatus.textContent = "QR code captured.";
                  stopCamera();
                  video.style.display = "none";
                  scanBtn.textContent = "Scan QR";
                  return;
                }
              } catch {}
              requestAnimationFrame(tick);
            };
            requestAnimationFrame(tick);
          } catch (err) {
            qrStatus.textContent = "Could not start camera. Upload an ID photo or check the verification box.";
          }
        };
      },
      send: (data, form) => {
        stopCamera();
        const phone = String(data.receivingPhone || "").trim();
        if (!/^\+?[0-9 ()-]+$/.test(phone) || !/^\d{6,16}$/.test(phone.replace(/\D/g, ""))) {
          throw new Error("Enter a valid contact number with 6 to 16 digits.");
        }
        const photoFile = form.querySelector("#idCardPhotoInput")?.files?.[0];
        const qrValue = String(data.qrCodeData || "").trim();
        if (!photoFile && !qrValue && !data.idCardVerified) {
          throw new Error("Upload an ID card photo, scan a QR code, or check the ID card verification box.");
        }
        const fd = new FormData(form);
        fd.set("idCardVerified", String(Boolean(form.elements.idCardVerified?.checked)));
        fd.set("handoverConfirmed", String(Boolean(form.elements.handoverConfirmed?.checked)));
        return A.postForm(`/items/${i.id}/return`, fd);
      },
      success: `${i.itemCode} was returned and is no longer publicly listed.`,
      done,
    });
  }
  async function transition(i, action, done) {
    const [label, message] = {
      publish: ["Publish listing", "Publish this stored item with its administrator’s contact details?"],
      unpublish: [
        "Unpublish listing",
        "Remove this listing from public search? The item will remain in custody as Received.",
      ],
      archive: [
        "Archive item",
        "Archive this record and remove the listing? The item and its history will become read-only.",
      ],
    }[action];
    const ok = await confirmDialog({
      title: `${label} · ${i.itemCode}`,
      message,
      confirmLabel: label,
      danger: action !== "publish",
    });
    if (!ok) return;
    await A.post(`/items/${i.id}/${action}`, {});
    toast("Item status updated.", "success");
    await done();
  }
  function visibilityButton(i) {
    return i.status === "RECEIVED"
      ? button("Publish", "publish", i.id, "primary")
      : i.status === "AVAILABLE"
        ? button("Unpublish", "unpublish", i.id)
        : "";
  }
  pages.inventory = async () => {
    await lookups("categories", "storage", "staff");
    const statuses = [
      ["", "All statuses"],
      ["RECEIVED", "Received"],
      ["AVAILABLE", "Available"],
      ["RETURNED", "Returned"],
      ["ARCHIVED", "Archived"],
    ];
    const sorting = [
      ["newest", "Newest registered"],
      ["oldest", "Oldest registered"],
      ["code", "Item ID"],
      ["name", "Item name"],
    ];
    view.innerHTML = `<div class="page-tools"><p>Manage publications, private storage and custody history.</p>${button("Register item", "register", "", "primary", "plus", false)}</div>
      <form class="toolbar" id="inventoryFilters">
        ${searchBox("Search by item name or ID")}${selectFilter("status", "Status", renderStatus(statuses, params.get("status")))}
        ${selectFilter("categoryId", "Category", categoryOptions("", "All categories", true))}${selectFilter("sort", "Sort inventory", renderStatus(sorting, "newest"))}
        <button id="more" class="btn btn-outline" type="button" aria-expanded="false">${icon("filters", 16)} Filters</button>${resetButton}
        <div class="filter-panel" id="moreFilters" hidden>
          ${field(
            "adminId",
            "Responsible administrator",
            staffOptions("", "All administrators", () => true),
            "select",
            "",
            false,
            false
          )}
          ${field("storageLocationId", "Storage", options(state.storage, "id", "locationCode", "", "All locations"), "select", "", false, false)}
          ${field("dateFrom", "Found from", "", "date", "", false, false)}${field("dateTo", "Found to", "", "date", "", false, false)}
        </div>
      </form><div class="card card-flush" id="inventoryHost"></div><div class="pagination" id="paging"></div>`;
    const toggle = () => {
      id("moreFilters").hidden = !id("moreFilters").hidden;
      id("more").setAttribute("aria-expanded", String(!id("moreFilters").hidden));
    };
    id("more").onclick = toggle;
    const filters = id("inventoryFilters");
    for (const key of ["storageLocationId", "adminId", "categoryId"]) {
      if (params.get(key)) {
        filters.elements[key].value = params.get(key);
        if (key !== "categoryId" && id("moreFilters").hidden) toggle();
      }
    }
    bindActions(view, { register: () => register() });
    listing({
      form: filters,
      host: id("inventoryHost"),
      paging: id("paging"),
      endpoint: "/items",
      render: (rows) =>
        table(
          ["Item / ID", "Found", "Administrator", "Storage / Receipt", "Status", "Actions"],
          rows.map((i) => [
            thumb(i),
            cell(i.categoryName, `${fmtDate(i.foundDate)} · ${i.foundLocation}`),
            cell(i.adminName, i.receivedByName !== i.adminName ? "Received by " + i.receivedByName : ""),
            cell(i.locationCode, fmtDate(i.receivedAt)),
            statusBadge(i.status),
            block(itemLink(i.id) + visibilityButton(i)),
          ]),
          "No matching inventory",
          "Change the filters or register an item received at your office."
        ),
      actions: (rows, done) => ({
        publish: (n) =>
          transition(
            rows.find((i) => i.id === n),
            "publish",
            done
          ),
        unpublish: (n) =>
          transition(
            rows.find((i) => i.id === n),
            "unpublish",
            done
          ),
      }),
    });
  };
  pages["item-details"] = async () => {
    const i = await A.get("/items/" + encodeURIComponent(params.get("id") || "0"));
    const h = i.history,
      editable = !readOnly(i);
    const operations = editable
      ? button("Edit item", "edit", "", "outline", "edit") +
        button("Move item", "move") +
        visibilityButton(i) +
        button("Archive", "archive") +
        button("Mark as Returned", "return", "", "ok", "return")
      : "";
    view.innerHTML = `<div class="record-actions">${link("Inventory", url("inventory"), "ghost", "back")}${block(operations)}</div>
      <div class="record-heading"><h2>${esc(i.itemName)}</h2><div class="row"><span class="code-chip">${esc(i.itemCode)}</span>${statusBadge(i.status)}
        ${i.status === "AVAILABLE" ? link("View listing", "/item-details.html?code=" + i.itemCode, "outline", "out") : ""}</div></div>
      <div class="record-grid"><div class="stack">
        ${panel("Photographs", gallery(i, editable))}
        ${panel(
          "Item information",
          details([
            ["Category", i.categoryName],
            ["Brand", i.brand],
            ["Colour", i.colour],
            ["Found on", fmtDate(i.foundDate)],
            ["Location", i.foundLocation],
            ["Description", i.publicDescription],
          ])
        )}
      </div><div class="stack">
        ${panel(
          "Custody record",
          details([
            ["Received by", i.receivedByName],
            ["Responsible admin", i.adminName],
            [i.returnedAt ? "Last storage" : "Storage (private)", itemAddress(i)],
            ["Receipt date", fmtDateTime(i.receivedAt)],
            ["Latest publication", fmtDateTime(i.publishedAt)],
            ["Registered", fmtDateTime(i.createdAt)],
            ["Source", i.submissionReference || "Counter registration"],
          ]),
          i.sourceSubmissionId ? submissionLink(i.sourceSubmissionId, "View submission") : ""
        )}
        ${
          h.returns.length
            ? panel(
                "Physical return",
                h.returns
                  .map(
                    (r) =>
                      details([
                        ["Collected", `${fmtDate(r.handoverDate)} · ${fmtTime(r.handoverTime)}`],
                        ["Received by", r.receivingPersonName],
                        ["Register number", r.receivingRegisterNumber],
                        ["Department", r.receivingDepartment],
                        ["Contact number", r.receivingPhone],
                        ["QR code", r.qrCodeData],
                        ["ID verified", r.idCardVerified ? "Yes (admin verified)" : "—"],
                        ["Handed over by", r.handedOverByName],
                        ["Private notes", r.notes],
                      ]) +
                      (r.idCardPhotoUrl
                        ? `<div style="margin-top:12px"><div style="font-size:0.82rem;color:var(--sub);margin-bottom:6px">Student ID Card Photo</div><a href="${esc(r.idCardPhotoUrl)}" target="_blank" rel="noopener"><img src="${esc(r.idCardPhotoUrl)}" alt="Receiving person ID card" style="max-height:160px;border-radius:8px;border:1px solid var(--line)"></a></div>`
                        : "")
                  )
                  .join("")
              )
            : ""
        }
        ${panel("Custody history", auditList(h.custody.map((r) => ({ ...r, description: r.description + (r.previousLocation && r.newLocation && r.previousLocation !== r.newLocation ? ` (${r.previousLocation} → ${r.newLocation})` : "") }))))}
      </div></div>
      ${panel("Item activity", auditList(h.activity))}`;
    const done = () => pages["item-details"]();
    bindGallery(i, editable ? done : null);
    bindActions(view, {
      edit: () => editItem(i, done),
      move: () => move(i, done),
      publish: () => transition(i, "publish", done),
      unpublish: () => transition(i, "unpublish", done),
      archive: () => transition(i, "archive", done),
      return: () => returnItem(i, done),
    });
  };

  pages.returns = async () => {
    view.innerHTML = `<div class="tabs" role="tablist"><button id="custodyTab" role="tab">In custody</button><button id="historyTab" role="tab">Return history</button></div>
      <div class="page-tools"><p id="returnIntro"></p></div><div class="card card-flush" id="returnContent"></div>`;
    function show(historyTab) {
      id("custodyTab").setAttribute("aria-selected", String(!historyTab));
      id("historyTab").setAttribute("aria-selected", String(historyTab));
      id("returnIntro").textContent = historyTab
        ? "Completed physical handovers. Open the item for its full custody record."
        : "Record a return only after the item has been handed over in person.";
      window.history.replaceState(null, "", url("returns") + (historyTab ? "?history=1" : ""));
      id("returnContent").innerHTML =
        `<form class="toolbar" id="returnFilters">${searchBox(historyTab ? "Search by item name, ID or recipient" : "Search by item name or ID")}${resetButton}</form><div id="returnHost"></div><div class="pagination" id="returnPaging"></div>`;
      listing({
        form: id("returnFilters"),
        host: id("returnHost"),
        paging: id("returnPaging"),
        endpoint: historyTab ? "/returns" : "/items",
        extra: historyTab ? {} : { inCustody: true },
        render: (rows) =>
          historyTab
            ? table(
                ["Item / ID", "Recipient", "Collected", "Handed over by", "Notes", "Actions"],
                rows.map((r) => [
                  thumb(r),
                  cell(
                    r.receivingPersonName,
                    [r.receivingRegisterNumber, r.receivingDepartment, r.receivingPhone]
                      .filter(Boolean)
                      .join(" · ")
                  ),
                  cell(fmtDate(r.handoverDate), fmtTime(r.handoverTime)),
                  esc(r.handedOverByName),
                  esc(r.notes || "—"),
                  itemLink(r.itemId, "History"),
                ]),
                "No returns found"
              )
            : table(
                ["Item / ID", "Status", "Administrator", "Storage", "Actions"],
                rows.map((i) => [
                  thumb(i),
                  statusBadge(i.status),
                  esc(i.adminName),
                  cell(i.locationCode, i.storageRoom),
                  block(itemLink(i.id) + button("Mark as Returned", "return", i.id, "ok")),
                ]),
                "No items in custody"
              ),
        actions: (rows, done) => ({
          return: (n) =>
            returnItem(
              rows.find((i) => i.id === n),
              done
            ),
        }),
      });
    }
    id("custodyTab").onclick = () => show(false);
    id("historyTab").onclick = () => show(true);
    show(params.has("history"));
  };
})();
