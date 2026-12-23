let rules = [];

function ruleText(rule) {
  if (typeof rule === "string") {
    return rule;
  }
  if (rule && typeof rule.rule === "string") {
    return rule.rule;
  }
  if (rule && typeof rule.text === "string") {
    return rule.text;
  }
  return "";
}

async function refreshRules() {
  try {
    const stored = await browser.storage.local.get("rules");
    if (Array.isArray(stored.rules)) {
      rules = stored.rules;
      return;
    }
  } catch (error) {
    console.error("NetGate: failed to read stored rules", error);
  }

  try {
    const response = await fetch(browser.runtime.getURL("rules.json"));
    const data = await response.json();
    if (Array.isArray(data)) {
      rules = data;
    }
  } catch (error) {
    console.error("NetGate: failed to load bundled rules", error);
    rules = [];
  }
}

function hostMatches(hostname, target) {
  return hostname === target || hostname.endsWith("." + target);
}

function parseTarget(target) {
  const slashIndex = target.indexOf("/");
  if (slashIndex < 0) {
    return { host: target, path: "" };
  }
  return {
    host: target.slice(0, slashIndex),
    path: target.slice(slashIndex)
  };
}

function ruleMatches(rule, details) {
  const text = ruleText(rule);
  const parts = String(text).split("|");
  if (parts.length < 2) {
    return false;
  }

  const remainder = parts[1];
  const colonIndex = remainder.indexOf(":");
  const target = colonIndex >= 0 ? remainder.slice(0, colonIndex) : remainder;
  const resourceTypes = colonIndex >= 0
    ? remainder.slice(colonIndex + 1).split(",").map((value) => value.trim()).filter(Boolean)
    : [];

  let parsedUrl;
  try {
    parsedUrl = new URL(details.url);
  } catch (error) {
    return false;
  }

  const parsedTarget = parseTarget(target);
  if (!parsedTarget.host) {
    return false;
  }
  if (!hostMatches(parsedUrl.hostname, parsedTarget.host)) {
    return false;
  }
  if (parsedTarget.path && !parsedUrl.pathname.startsWith(parsedTarget.path)) {
    return false;
  }

  if (resourceTypes.length > 0 && resourceTypes.indexOf("any") === -1 && resourceTypes.indexOf(details.type) === -1) {
    return false;
  }

  return true;
}

function decisionFor(details) {
  let allow = false;
  let block = false;

  for (const rule of rules) {
    if (!ruleMatches(rule, details)) {
      continue;
    }
    const text = ruleText(rule);
    if (String(text).startsWith("allow|")) {
      allow = true;
    } else if (String(text).startsWith("block|")) {
      block = true;
    }
  }

  if (allow) {
    return "allow";
  }
  if (block) {
    return "block";
  }
  return "allow";
}

browser.webRequest.onBeforeRequest.addListener(
  (details) => {
    if (decisionFor(details) === "block") {
      return { cancel: true };
    }
    return {};
  },
  { urls: ["<all_urls>"] },
  ["blocking"]
);

browser.runtime.onInstalled.addListener(() => {
  refreshRules();
});

browser.runtime.onStartup.addListener(() => {
  refreshRules();
});

refreshRules();
