// Small helpers for the forms. Every form still works, and is still checked
// on the server, when this file does not load.

const MAX_FILES = 5;
const MAX_FILE_BYTES = 5 * 1024 * 1024;

// Ask before an action that is hard to undo.
document.addEventListener("submit", (event) => {
  const question = event.submitter?.dataset.confirm ?? event.target.dataset.confirm;
  if (question && !window.confirm(question)) {
    event.preventDefault();
  }
});

// Show "Saving..." and stop a second click.
document.addEventListener("submit", (event) => {
  const button = event.submitter;
  if (event.defaultPrevented || event.target.method !== "post" || !button) {
    return;
  }
  // The delay lets the browser send the clicked button's value first.
  setTimeout(() => {
    button.dataset.label = button.textContent;
    button.textContent = "Saving...";
    event.target.querySelectorAll("button[type=submit]").forEach((other) => (other.disabled = true));
  });
});

// The Back button can bring back a page whose buttons are still disabled.
window.addEventListener("pageshow", (event) => {
  if (!event.persisted) {
    return;
  }
  document.querySelectorAll("button[type=submit]:disabled").forEach((button) => {
    button.disabled = false;
    button.textContent = button.dataset.label ?? button.textContent;
  });
});

document.querySelectorAll("[data-print]").forEach((button) => {
  button.addEventListener("click", () => window.print());
});

document.querySelectorAll("[data-show-password]").forEach((button) => {
  const field = document.getElementById(button.dataset.showPassword);
  button.addEventListener("click", () => {
    const show = field.type === "password";
    field.type = show ? "text" : "password";
    button.textContent = show ? "Hide password" : "Show password";
  });
});

document.querySelectorAll("input[type=file]").forEach((input) => {
  input.addEventListener("change", () => {
    const files = [...input.files];
    let problem = "";
    if (files.length > MAX_FILES) {
      problem = `Choose up to ${MAX_FILES} files.`;
    } else if (files.some((file) => file.size > MAX_FILE_BYTES)) {
      problem = "Each file can be up to 5 MB.";
    }
    input.setCustomValidity(problem);
    input.reportValidity();
  });
});
