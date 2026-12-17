# Chrome DevTools MCP Connection Fix Report

**Date:** 2026-12-08
**Scope:** MCP Configuration Only (No FoodFly backend, frontend, MySQL, or Razorpay files were modified; Phase 6 NOT started)

---

## 1. Previous Configuration

- **Global Antigravity MCP Config Path:** `C:\Users\Jayakumar\.gemini\config\mcp_config.json` (documented in `~/.gemini/config/mcp_config.json`).
- **Previous Contents:** Empty file (`0` bytes, no `mcpServers` entries).
- **Built-in Browser Subagent Behavior:** Antigravity's built-in `browser` subagent uses its internal `chrome_devtools` MCP integration, which attempts to auto-discover `C:\Users\Jayakumar\AppData\Local\Google\Chrome\User Data\DevToolsActivePort` and failed with `ENOENT` because Chrome on port `9222` is not writing `DevToolsActivePort` into the default Chrome profile directory.

---

## 2. Updated Configuration

Verified via `npx -y chrome-devtools-mcp@latest --help` that `chrome-devtools-mcp` supports `-u, --browserUrl` / `--browser-url=<url>` to connect to an existing debuggable Chrome instance.

Updated `C:\Users\Jayakumar\.gemini\config\mcp_config.json` to:

```json
{
  "mcpServers": {
    "chrome-devtools": {
      "command": "npx",
      "args": [
        "-y",
        "chrome-devtools-mcp@latest",
        "--browser-url=http://127.0.0.1:9222"
      ]
    }
  }
}
```

---

## 3. MCP Restart, Attachment & Verification Results

- **Chrome Debugging Endpoint (`http://127.0.0.1:9222/json/version`):** **REACHABLE** (`Browser: Chrome/158.0.8127.108`, `webSocketDebuggerUrl: ws://127.0.0.1:9222/devtools/browser/24388972-2a85-4135-aab1-7e6838f40c16`).
- **FoodFly Frontend (`http://localhost:5173/`):** **ACCESSIBLE** (`HTTP 200`).
- **MCP Server Restart & Browser Attachment in Current Session:** **PENDING ANTIGRAVITY RESTART / MCP RELOAD**
  - Antigravity loads and injects `mcpServers` from `C:\Users\Jayakumar\.gemini\config\mcp_config.json` at startup / MCP reload. An agent inside an active conversation cannot restart Antigravity itself or reload its own MCP client list mid-turn.
  - **Action Required:** Restart Antigravity (or reload MCP servers in Antigravity's MCP/Plugins settings) without closing the Chrome process on port `9222`, then verify `chrome-devtools` tools (`list_pages`, `new_page` to `http://localhost:5173/`) are active in the new session.
  - **Note on Built-in `browser` Subagent:** If the built-in `browser` subagent continues using Antigravity's internal `chrome_devtools` (`DevToolsActivePort`) rather than the user-configured `chrome-devtools` MCP server in `mcp_config.json`, either invoke the `chrome-devtools` MCP tools directly after restarting Antigravity, or enable `chrome://inspect/#remote-debugging` on the default Chrome profile so `DevToolsActivePort` is also present.
