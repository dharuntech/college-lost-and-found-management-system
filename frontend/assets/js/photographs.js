/* Shared photo picker. Object URLs live only as long as a preview; files are sent as multipart data. */
(function () {
  const { esc, icon } = window.LF;
  const types = "image/jpeg,image/png,image/webp";
  const template = `<div class="photo-picker">
    <label class="file-target"><span class="file-icon">${icon("upload", 27)}</span>
      <span><b>Choose photos</b> or drop them here</span><span class="hint" data-limit></span>
      <input id="images" type="file" aria-label="Upload item photographs" name="images" accept="${types}" multiple>
    </label>
    <div class="error-text" role="alert" data-file-error></div>
    <div class="previews" data-previews></div>
  </div>`;

  function attach(host, settings = {}, existing = 0) {
    host.innerHTML = template;
    const files = [];
    const max = Number(settings.maxImagesPerSubmission || 5) - existing;
    const size = Number(settings.maxImageSizeMb || 5);
    const input = host.querySelector("input");
    const previews = host.querySelector("[data-previews]");
    const target = host.querySelector("label");
    const error = host.querySelector("[data-file-error]");
    const hint = host.querySelector("[data-limit]");
    const urls = [];
    function clean() {
      urls.splice(0).forEach((url) => URL.revokeObjectURL(url));
    }
    function render() {
      clean();
      hint.textContent = `${files.length} of ${max} • JPG, PNG or WEBP • ${size} MB each`;
      previews.innerHTML = files
        .map((file, i) => {
          const url = URL.createObjectURL(file);
          urls.push(url);
          return `<div class="photo-tile"><img src="${url}" alt="${esc(file.name)}">
          <button type="button" data-remove="${i}" aria-label="Remove ${esc(file.name)}">${icon("close", 16)}</button>
          <button type="button" data-replace="${i}">Replace</button></div>`;
        })
        .join("");
    }
    function add(incoming, replace) {
      error.textContent = "";
      for (const file of Array.from(incoming)) {
        if (replace == null && files.length >= max) {
          error.textContent = `You can select up to ${max} photos.`;
          break;
        }
        if (!types.split(",").includes(file.type) || !/\.(jpe?g|webp|png)$/i.test(file.name)) {
          error.textContent = "Choose a JPG, JPEG, PNG or WEBP image.";
          continue;
        }
        if (file.size > size * 1024 * 1024 || !file.size) {
          error.textContent = `Choose a non-empty photo up to ${size} MB.`;
          continue;
        }
        if (replace == null) files.push(file);
        else files[replace] = file;
      }
      render();
    }
    input.addEventListener("change", () => {
      add(input.files);
      input.value = "";
    });
    previews.addEventListener("click", (e) => {
      const button = e.target.closest("button");
      if (!button) return;
      if (button.hasAttribute("data-remove")) {
        files.splice(Number(button.dataset.remove), 1);
        error.textContent = "";
        render();
      } else {
        const temp = document.createElement("input");
        temp.type = "file";
        temp.accept = types;
        temp.addEventListener("change", () => add(temp.files, Number(button.dataset.replace)));
        temp.click();
      }
    });
    ["dragover", "dragleave", "drop"].forEach((name) =>
      target.addEventListener(name, (e) => {
        e.preventDefault();
        target.classList.toggle("dragging", name === "dragover");
        if (name === "drop") add(e.dataTransfer.files);
      })
    );
    render();
    return {
      clean,
      append(body) {
        if (!files.length) {
          input.focus();
          throw new Error("Attach at least one photograph of the item.");
        }
        body.delete("images");
        for (const file of files) body.append("images", file, file.name);
        return body;
      },
    };
  }
  window.LFPhotos = { attach };
})();
