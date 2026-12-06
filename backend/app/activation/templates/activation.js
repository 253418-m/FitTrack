const form = document.querySelector("#activation-form");
if (form) {
  const submit = form.querySelector('button[type="submit"]');
  for (const toggle of form.querySelectorAll(".visibility")) {
    const field = document.getElementById(toggle.getAttribute("aria-controls"));
    toggle.hidden = false;
    toggle.addEventListener("click", () => {
      const showing = toggle.getAttribute("aria-pressed") === "true";
      field.type = showing ? "password" : "text";
      toggle.setAttribute("aria-pressed", String(!showing));
    });
  }
  form.addEventListener("submit", () => {
    submit.disabled = true;
    form.querySelector("#progress").textContent = "Activando la cuenta…";
  });
  window.addEventListener("pageshow", () => {
    submit.disabled = false;
    form.querySelector("#progress").textContent = "";
  });
  document.querySelector(".alert")?.focus();
}
