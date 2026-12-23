# Shared Browser Rule Architecture

## Shared rule contract

`SharedBrowserRule` is the versioned, normalized description of an existing
NetGate rule. It carries:

- `schemaVersion`
- stable rule `id`
- source filter-list identity and title
- rule type and action
- host and optional URL path fragment
- resource-type conditions
- essential-service flag
- `AdBlockProvenance`

The contract does not change VPN enforcement. It only describes rules for
optional browser integrations.

## Compiler responsibilities

`BrowserRuleCompiler` converts `SharedBrowserRule` values into a
browser-specific format. It:

- preserves rule meaning
- preserves exception precedence
- preserves essential-service protections
- preserves provenance
- reports unsupported rules instead of broadening them
- reports target limitations

Samsung Internet supports domain and exception rules in this phase.
Firefox Android also supports URL path and resource-type conditions.

## Provenance flow

Provenance travels from the shared rule to each `CompiledBrowserRule`. Browser
adapters must not replace or fabricate provenance.

## Browser adapter boundaries

`BrowserAdapter` is a small versioned interface. It reports capabilities,
compiles and applies a rule set, rolls back to a previous version, and reports
unsupported rules. Browser-specific code stays behind this interface.

## Compatibility limitations

- Samsung Internet does not receive URL path or resource-type rules in this
  phase.
- Cosmetic rules are not supported.
- Unsupported rules are reported, not reinterpreted.
- No browser integration is implemented in this phase.

## Versioning and rollback

Rule sets carry a schema version and a version string. Adapters report the
applied version and can roll back to a previous version.
## Browser diagnostics foundation (Phase 3.5)

`BrowserDiagnosticEvent` is the versioned diagnostic record for optional browser
integrations. It supports `BLOCKED`, `ALLOWED`, `UNSUPPORTED`, and `ERROR`.

The hub stores normalized hostnames only. It never stores full URLs, query
strings, headers, bodies, cookies, or authentication data. Storage is bounded,
expiring, thread-safe, and disabled by default.

Browser diagnostics are metadata only. They never affect enforcement. A
streaming candidate is never treated as proof of an advertisement.

## Samsung Internet adapter (Phase 3.6)

`SamsungBrowserAdapter` generates Adblock Plus filter syntax for Samsung
Internet. Samsung Internet consumes these filters through a validated
content-provider integration.

Verified platform requirements:
- Content provider authority must be `<package>.contentBlocker.contentProvider`.
- Manifest permission `com.samsung.android.sbrowser.permission.CONTENTBLOCKER`.
- Manifest metadata `com.samsung.android.sbrowser.contentBlocker.interfaceVersion`
  with value `API_1.0`.
- Samsung validation and registration are required before public use.
- Filter syntax follows Adblock Plus filters.

Supported in this phase:
- Initial rule generation.
- Exported filter text.
- Validation before publishing an update.
- Rollback to a previously generated rule set.
- Explicit unsupported-rule reporting.

Unsupported in this phase:
- Samsung URL path rules.
- Resource-type conditions.
- Cosmetic rules.
- Automatic browser-side activation.
- Silent permission or setting changes.

Activation is user-controlled in Samsung Internet settings. NetGate cannot
enable or control Samsung Internet automatically.

## Firefox for Android adapter (Phase 3.7)

`FirefoxBrowserAdapter` generates verified Firefox webRequest rule artifacts.
Firefox Android supports event-page WebExtensions with blocking `webRequest`,
but it does not support native messaging to the NetGate app.

Compatibility boundary:
- Firefox for Android support requires Firefox 128.0 or later.
- The extension uses Manifest V3 with an event page.
- The extension uses blocking `webRequest`, which Firefox retains in MV3.

Manifest permissions:
- `webRequest`: required to observe requests.
- `webRequestBlocking`: required to cancel requests synchronously.
- `storage`: required to store imported rules across event-page restarts.
- `<all_urls>` host permission: required to apply rules to all visited hosts.

Verified capabilities:
- `webRequest` and `webRequestBlocking`.
- Event-page background scripts (`"persistent": false`).
- Manifest V3 with Firefox-compatible event pages.
- Blocking responses through `onBeforeRequest`.
- Storage-based rule import through an extension options page.

Rule delivery:
- NetGate exports a JSON array of compiled rules. Each entry may be a rule
  string or an object containing a `rule` property.
- The user installs the extension and imports the exported file manually.
- Imported rules are validated before storage. Invalid imports keep the
  previously stored rules.
- There is no direct native bridge and no external server.

Manual activation:
- The user installs the extension in Firefox for Android.
- The user opens the extension options page and imports the exported JSON.
- NetGate cannot install, enable, or control Firefox automatically.

Unsupported in this phase:
- Native messaging.
- Silent installation or activation.
- Automatic synchronization or cloud synchronization.
- Chrome, Edge, Brave, or Vivaldi support.
- Cosmetic rules.

## Phase 3.8 cross-browser validation

### Capability matrix

| Browser | Integration type | Supported rules | Activation |
| :--- | :--- | :--- | :--- |
| Samsung Internet | Adapter plus Adblock Plus export | Domain and exception rules | Manual in Samsung Internet settings |
| Firefox Android | Event-page WebExtension | Domain, URL path, and resource-type rules | Manual extension install and JSON import |
| Chrome Android | VPN-level filtering only | No direct browser rule integration | Not applicable |
| Edge Android | VPN-level filtering only | No verified direct integration | Not applicable |
| Brave | VPN-level filtering only | No verified direct integration | Not applicable |
| Vivaldi | VPN-level filtering only | No verified direct integration | Not applicable |

### Validation evidence

- Shared rule identity, provenance, allow/exception/essential precedence, and unsupported reporting are covered by `BrowserRuleCompilerTest`.
- Samsung behavior is covered by `SamsungBrowserAdapterTest`.
- Firefox behavior is covered by `FirefoxBrowserAdapterTest` and `FirefoxBrowserExtensionTest`.
- Browser diagnostics defaults, bounds, expiry, and privacy behavior are covered by `BrowserDiagnosticsTest`.
- Focused unit tests, `:app:compileDebugKotlin`, and `:app:lintDebug` passed.
- Firefox manifest requires version 128.0 or later and declares `webRequest`, `webRequestBlocking`, `storage`, and `<all_urls>`.

### Limitations

- Browser adapters generate rules only. They do not replace VPN filtering.
- No native messaging, silent installation, silent activation, or automatic synchronization exists.
- Samsung does not support URL path, resource-type, or cosmetic rules in this phase.
- Firefox supports host, URL path, and resource-type rules, but import and activation are manual.
- Diagnostics are disabled by default and never affect enforcement.
- No TLS interception or certificate installation is performed.

### Outstanding work

- Samsung validation and registration before public use.
- Firefox extension packaging and store submission.
- Verified integration paths for Chrome, Edge, Brave, and Vivaldi.
- Cosmetic rule support, if ever added, must be explicit and non-broadening.
- UI surfaces for exporting and importing browser rule artifacts.
