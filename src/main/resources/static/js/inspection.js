// The inspection form: adding and removing defect rows, and the optional AI suggestion.

const rows = document.getElementById("defect-rows");
const emptyRow = document.getElementById("defect-row");
const form = rows.closest("form");

function addRow() {
  // Numbers only go up, so two rows never share a name. The server skips the gaps.
  const next = Number(rows.dataset.next);
  rows.dataset.next = next + 1;
  const holder = document.createElement("div");
  holder.innerHTML = emptyRow.innerHTML.replaceAll("INDEX", next);
  const row = holder.firstElementChild;
  rows.append(row);
  return row;
}

document.getElementById("add-defect").addEventListener("click", () => {
  addRow().querySelector("select").focus();
});

rows.addEventListener("click", (event) => {
  if (event.target.matches("[data-remove-row]")) {
    event.target.closest(".defect-row").remove();
  }
  if (event.target.matches("[data-accept]")) {
    event.target.closest("[data-suggestion]").remove();
  }
});

// Changing a suggested value also counts as checking it.
rows.addEventListener("change", (event) => {
  if (event.target.matches("select")) {
    event.target.closest(".defect-row").querySelector("[data-suggestion]")?.remove();
  }
});

form.addEventListener("submit", (event) => {
  const unchecked = rows.querySelector("[data-suggestion]");
  if (unchecked) {
    event.preventDefault();
    unchecked.querySelector("button").focus();
  }
});

const suggestButton = document.getElementById("suggest");

suggestButton?.addEventListener("click", async () => {
  const answer = document.getElementById("suggest-answer");
  const notes = document.getElementById("notes").value.trim();
  if (!notes) {
    answer.textContent = "Write the inspection notes first.";
    return;
  }
  suggestButton.disabled = true;
  answer.textContent = "Reading the notes...";
  try {
    const body = new URLSearchParams({
      workId: suggestButton.dataset.work,
      notes,
      _csrf: form.elements._csrf.value,
    });
    const response = await fetch("/ai/defect-suggestion", { method: "POST", body });
    if (!response.ok) {
      throw new Error("No suggestion");
    }
    showSuggestion(await response.json());
    answer.textContent = "";
  } catch {
    answer.textContent = "No suggestion is available now. Choose the defect type yourself.";
  } finally {
    suggestButton.disabled = false;
  }
});

function showSuggestion(suggestion) {
  const isEmpty = (row) => [...row.querySelectorAll("select")].slice(0, 2).every((select) => !select.value);
  const row = [...rows.children].find(isEmpty) ?? addRow();
  row.querySelector("[name$='.category']").value = suggestion.category;
  row.querySelector("[name$='.severity']").value = suggestion.severity;

  row.querySelector("[data-suggestion]")?.remove();
  const note = document.createElement("p");
  note.dataset.suggestion = "";
  note.className = "message message-warning";
  note.textContent = "Suggestion - please check. ";
  const accept = document.createElement("button");
  accept.type = "button";
  accept.className = "link-button";
  accept.dataset.accept = "";
  accept.textContent = "Accept suggestion";
  note.append(accept);
  row.querySelector("legend").after(note);
  accept.focus();
}
