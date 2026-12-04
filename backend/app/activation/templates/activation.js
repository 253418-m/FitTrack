const form = document.querySelector("#activation-form");
if (form) {
  const toggle = form.querySelector("#show-password");
  const fields = ["#password", "#confirmation"].map((id) => form.querySelector(id));
  const submit = form.querySelector('button[type="submit"]');
  toggle.hidden = false;
  toggle.addEventListener("click", () => {
    const showing = toggle.getAttribute("aria-pressed") === "true";
    for (const field of fields) field.type = showing ? "password" : "text";
    toggle.setAttribute("aria-pressed", String(!showing));
    toggle.textContent = showing ? "Mostrar contraseñas" : "Ocultar contraseñas";
  });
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
