function ruleText(entry) {
  if (typeof entry === "string") {
    return entry;
  }
  if (entry && typeof entry.rule === "string") {
    return entry.rule;
  }
  if (entry && typeof entry.text === "string") {
    return entry.text;
  }
  return "";
}

function validHost(host) {
  if (!host) {
    return false;
  }
  if (host.indexOf(" ") >= 0 || host.indexOf("\n") >= 0 || host.indexOf("*") >= 0) {
    return false;
  }
  if (host.startsWith("/") || host.endsWith("/")) {
    return false;
  }
  return true;
}

function validPath(path) {
  if (!path) {
    return true;
  }
  if (path.indexOf(" ") >= 0 || path.indexOf("\n") >= 0 || path.indexOf("*") >= 0) {
    return false;
  }
  return path.startsWith("/");
}

function validateEntry(entry) {
  const text = ruleText(entry);
  if (!text || (text.indexOf("block|") !== 0 && text.indexOf("allow|") !== 0)) {
    return "Rule must start with block| or allow|.";
  }
  if (text.indexOf(" ") >= 0 || text.indexOf("\n") >= 0) {
    return "Rule must not contain whitespace.";
  }
  if (text.indexOf("*") >= 0) {
    return "Rule must not contain wildcards.";
  }

  const remainder = text.slice(text.indexOf("|") + 1);
  const colonIndex = remainder.indexOf(":");
  const target = colonIndex >= 0 ? remainder.slice(0, colonIndex) : remainder;
  if (!target) {
    return "Rule target is missing.";
  }

  const slashIndex = target.indexOf("/");
  let host = target;
  let path = "";
  if (slashIndex >= 0) {
    host = target.slice(0, slashIndex);
    path = target.slice(slashIndex);
  }
  if (!validHost(host)) {
    return "Rule hostname is invalid or broadened.";
  }
  if (path && !validPath(path)) {
    return "Rule path is invalid or broadened.";
  }
  if (slashIndex >= 0 && !host) {
    return "Path-only rules are not allowed.";
  }

  if (colonIndex >= 0) {
    const types = remainder.slice(colonIndex + 1).split(",").map((value) => value.trim()).filter(Boolean);
    for (const type of types) {
      if (type.indexOf(" ") >= 0 || type.indexOf("*") >= 0) {
        return "Resource type is invalid.";
      }
    }
  }

  return null;
}

document.getElementById("import").addEventListener("click", async () => {
  const status = document.getElementById("status");
  const input = document.getElementById("file");
  const file = input.files && input.files[0];

  if (!file) {
    status.textContent = "Choose a JSON file first.";
    return;
  }

  let parsed;
  try {
    const text = await file.text();
    parsed = JSON.parse(text);
  } catch (error) {
    status.textContent = "Import failed: " + error.message;
    return;
  }

  if (!Array.isArray(parsed)) {
    status.textContent = "Import failed: Rule file must contain a JSON array.";
    return;
  }

  if (parsed.length === 0) {
    status.textContent = "Import failed: Rule array must not be empty.";
    return;
  }

  for (let i = 0; i < parsed.length; i += 1) {
    const error = validateEntry(parsed[i]);
    if (error) {
      status.textContent = "Import failed at entry " + (i + 1) + ": " + error;
      return;
    }
  }

  try {
    await browser.storage.local.set({ rules: parsed });
    status.textContent = "Imported " + parsed.length + " rules.";
  } catch (error) {
    status.textContent = "Import failed: " + error.message;
  }
});
