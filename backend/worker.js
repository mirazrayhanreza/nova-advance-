// NOVA Backend Worker — 3D Isometric HQ Studio + Gemini /api/chat Proxy
// Deploy: cd backend && npx wrangler deploy
// Secret: npx wrangler secret put GEMINI_API_KEY

const CORS_HEADERS = {
  "Access-Control-Allow-Origin": "*",
  "Access-Control-Allow-Methods": "GET, POST, OPTIONS",
  "Access-Control-Allow-Headers": "Content-Type, Authorization, X-Gemini-Api-Key",
};

function jsonResponse(data, status = 200) {
  return new Response(JSON.stringify(data), {
    status,
    headers: {
      "Content-Type": "application/json; charset=utf-8",
      ...CORS_HEADERS,
    },
  });
}

async function handleChat(request, env) {
  try {
    const authHeader = request.headers.get("Authorization") || "";
    const bearerToken = authHeader.startsWith("Bearer ") ? authHeader.slice(7).trim() : "";
    const customGeminiHeader = (request.headers.get("X-Gemini-Api-Key") || "").trim();

    if (env.WORKER_AUTH_KEY && bearerToken !== env.WORKER_AUTH_KEY) {
      return jsonResponse({ error: "Unauthorized: invalid Worker Auth Key" }, 401);
    }

    const apiKey = (env.GEMINI_API_KEY || customGeminiHeader || (!env.WORKER_AUTH_KEY ? bearerToken : "")).trim();
    if (!apiKey) {
      return jsonResponse(
        {
          error:
            "Missing GEMINI_API_KEY. Set it via `wrangler secret put GEMINI_API_KEY` or send `X-Gemini-Api-Key` header.",
        },
        400
      );
    }

    const body = await request.json();
    const prompt = String(body.prompt || "").trim();
    if (!prompt) {
      return jsonResponse({ error: "Empty prompt" }, 400);
    }

    const systemPrompt =
      String(body.system || "").trim() ||
      'You are NOVA, a witty, sharp-minded female AI executive assistant. Always address the user as "Sir" in English or "স্যার" in Bengali. End every reply with [MOOD:HAPPY], [MOOD:FOCUSED], or [MOOD:LAUGHING].';

    const history = Array.isArray(body.history) ? body.history : [];
    const contents = [];
    for (const item of history.slice(-10)) {
      if (!item || !item.content) continue;
      contents.push({
        role: item.role === "user" ? "user" : "model",
        parts: [{ text: String(item.content) }],
      });
    }
    contents.push({
      role: "user",
      parts: [{ text: prompt }],
    });

    const payload = {
      systemInstruction: {
        parts: [{ text: systemPrompt }],
      },
      contents,
    };

    const models = ["gemini-3.5-flash-lite", "gemini-4-hydrogen"];
    let lastErr = "Upstream Gemini request failed";
    let lastStatus = 502;

    for (const model of models) {
      const upstream = await fetch(
        `https://generativelanguage.googleapis.com/v1beta/models/${model}:generateContent?key=${encodeURIComponent(
          apiKey
        )}`,
        {
          method: "POST",
          headers: { "Content-Type": "application/json" },
          body: JSON.stringify(payload),
        }
      );
      const rawText = await upstream.text();
      if (upstream.ok) {
        const parsed = JSON.parse(rawText);
        const reply =
          parsed?.candidates?.[0]?.content?.parts?.[0]?.text?.trim() || "";
        if (reply) {
          return jsonResponse({
            reply,
            model,
            source: "cloudflare-worker",
            timestamp: new Date().toISOString(),
          });
        }
      } else {
        lastStatus = upstream.status;
        lastErr = rawText.slice(0, 260);
        if (![404, 429, 500, 503, 504].includes(upstream.status)) {
          break;
        }
      }
    }

    return jsonResponse({ error: lastErr }, lastStatus);
  } catch (err) {
    return jsonResponse({ error: String(err?.message || err) }, 500);
  }
}

export default {
  async fetch(request, env) {
    const url = new URL(request.url);

    if (request.method === "OPTIONS") {
      return new Response(null, { status: 204, headers: CORS_HEADERS });
    }

    if (url.pathname === "/api/health") {
      return jsonResponse({
        status: "online",
        runtime: "Cloudflare Worker",
        worker: "NOVA HQ 3D Backend",
        hasGeminiSecret: Boolean(env.GEMINI_API_KEY),
        hasAuthLock: Boolean(env.WORKER_AUTH_KEY),
        models: ["gemini-3.5-flash-lite", "gemini-4-hydrogen"],
        timestamp: new Date().toISOString(),
      });
    }

    if (url.pathname === "/api/chat" && request.method === "POST") {
      return handleChat(request, env);
    }

    if (url.pathname === "/" || url.pathname === "/index.html") {
      return new Response(STUDIO_3D_HTML, {
        status: 200,
        headers: {
          "Content-Type": "text/html; charset=utf-8",
          "Cache-Control": "no-store",
        },
      });
    }

    return jsonResponse({ error: "Not found", path: url.pathname }, 404);
  },
};

export const STUDIO_3D_HTML = `<!DOCTYPE html>
<html lang="en">
<head>
<meta charset="UTF-8" />
<meta name="viewport" content="width=device-width, initial-scale=1.0" />
<title>NOVA HQ — 3D Isometric Designer & Backend Studio</title>
<style>
  :root {
    --bg: #f6f7f8;
    --surface: #ffffff;
    --border: #e4e7eb;
    --border-strong: #cbd2d9;
    --ink: #111827;
    --muted: #6b7280;
    --teal: #0f766e;
    --teal-soft: #e6f4f1;
    --teal-border: #14b8a6;
    --grid-bg: #245e54;
    --amber: #d97706;
    --coral: #e11d48;
    --blue: #2563eb;
    --violet: #7c3aed;
    --green: #16a34a;
    --shadow: 0 8px 24px rgba(15, 23, 42, 0.08);
    --radius: 12px;
  }
  * { box-sizing: border-box; }
  html, body {
    margin: 0; padding: 0; width: 100%; height: 100%;
    font-family: -apple-system, BlinkMacSystemFont, "Segoe UI", Roboto, Inter, sans-serif;
    color: var(--ink);
    background: var(--bg);
    overflow: hidden;
    user-select: none;
  }
  .app {
    display: flex; flex-direction: column; width: 100%; height: 100%;
  }
  /* Top Navigation Bar */
  .topbar {
    height: 52px; background: var(--surface); border-bottom: 1px solid var(--border);
    display: flex; align-items: center; justify-content: space-between;
    padding: 0 14px; gap: 10px; z-index: 20;
  }
  .brand-group { display: flex; align-items: center; gap: 8px; min-width: 0; }
  .logo-badge {
    width: 28px; height: 28px; border-radius: 7px;
    background: linear-gradient(135deg, #0f766e, #14b8a6);
    color: #fff; font-weight: 800; font-size: 13px;
    display: grid; place-items: center; flex-shrink: 0;
  }
  .select-pill {
    display: inline-flex; align-items: center; gap: 6px;
    background: #fff; border: 1px solid var(--border); border-radius: 8px;
    padding: 6px 10px; font-size: 12.5px; font-weight: 600; color: var(--ink);
    cursor: pointer; white-space: nowrap;
  }
  .select-pill select {
    border: none; background: transparent; font: inherit; color: inherit;
    outline: none; cursor: pointer;
  }
  .mode-tabs {
    display: inline-flex; background: #f3f4f6; border: 1px solid var(--border);
    border-radius: 10px; padding: 3px; gap: 2px;
  }
  .mode-tab {
    border: none; background: transparent; color: var(--muted);
    font-size: 12.5px; font-weight: 600; padding: 6px 12px; border-radius: 7px;
    cursor: pointer; display: inline-flex; align-items: center; gap: 6px;
    transition: all .15s ease;
  }
  .mode-tab.active {
    background: #fff; color: var(--ink);
    box-shadow: 0 1px 3px rgba(0,0,0,.08);
  }
  .top-actions { display: flex; align-items: center; gap: 8px; }
  .icon-btn {
    width: 32px; height: 32px; border-radius: 8px; border: 1px solid var(--border);
    background: #fff; color: var(--ink); cursor: pointer;
    display: grid; place-items: center; font-size: 14px;
  }
  .icon-btn:hover { background: #f9fafb; }
  .status-pill {
    display: inline-flex; align-items: center; gap: 6px;
    padding: 6px 10px; border-radius: 999px; font-size: 12px; font-weight: 600;
    background: var(--teal-soft); color: var(--teal); border: 1px solid #99f6e4;
    white-space: nowrap;
  }
  .dot { width: 7px; height: 7px; border-radius: 50%; background: currentColor; }
  .primary-btn {
    background: #ea580c; color: #fff; border: none; border-radius: 8px;
    padding: 7px 12px; font-size: 12.5px; font-weight: 600; cursor: pointer;
    display: inline-flex; align-items: center; gap: 6px;
  }
  .primary-btn:hover { background: #c2410c; }

  /* Workspace Grid */
  .workspace {
    flex: 1; display: flex; min-height: 0; position: relative;
  }
  .sidebar {
    width: 300px; background: var(--surface); border-right: 1px solid var(--border);
    display: flex; flex-direction: column; min-height: 0; z-index: 15;
    transition: margin-left .2s ease;
  }
  .sidebar.collapsed { margin-left: -300px; }
  .side-section { padding: 12px 14px; border-bottom: 1px solid var(--border); }
  .side-label {
    font-size: 10.5px; font-weight: 700; letter-spacing: .07em;
    color: var(--muted); text-transform: uppercase; margin-bottom: 8px;
  }
  .scenario-card {
    border: 1px solid var(--border); border-radius: 10px; padding: 9px 11px;
    margin-bottom: 7px; cursor: pointer; display: flex; align-items: center; gap: 10px;
    transition: all .15s ease; background: #fff;
  }
  .scenario-card.active {
    border-color: var(--teal); background: var(--teal-soft);
  }
  .radio-ring {
    width: 16px; height: 16px; border-radius: 50%; border: 2px solid #9ca3af;
    display: grid; place-items: center; flex-shrink: 0;
  }
  .scenario-card.active .radio-ring { border-color: var(--teal); }
  .scenario-card.active .radio-ring::after {
    content: ""; width: 8px; height: 8px; border-radius: 50%; background: var(--teal);
  }
  .scenario-title { font-size: 13px; font-weight: 600; color: var(--ink); }
  .scenario-sub { font-size: 11.5px; color: var(--muted); margin-top: 1px; }
  .dup-btn {
    width: 100%; border: 1px solid var(--border); background: #fff;
    border-radius: 8px; padding: 7px 10px; font-size: 12px; font-weight: 600;
    color: var(--ink); cursor: pointer; text-align: left;
  }
  .dup-btn:hover { background: #f9fafb; }

  .kpi-row {
    display: grid; grid-template-columns: repeat(3, 1fr); gap: 8px; margin-top: 8px;
  }
  .kpi-num { font-size: 20px; font-weight: 700; color: var(--ink); line-height: 1.1; }
  .kpi-cap { font-size: 11px; color: var(--muted); margin-top: 2px; }

  .roster-list {
    flex: 1; overflow-y: auto; padding: 8px 10px;
  }
  .roster-item {
    display: flex; align-items: center; justify-content: space-between;
    padding: 7px 8px; border-radius: 9px; cursor: pointer; gap: 8px;
    border: 1px solid transparent;
  }
  .roster-item:hover { background: #f3f4f6; }
  .roster-item.selected { background: var(--teal-soft); border-color: #99f6e4; }
  .avatar {
    width: 26px; height: 26px; border-radius: 50%; color: #fff;
    font-size: 10.5px; font-weight: 700; display: grid; place-items: center; flex-shrink: 0;
  }
  .roster-name { font-size: 12.5px; font-weight: 500; color: var(--ink); white-space: nowrap; overflow: hidden; text-overflow: ellipsis; }
  .move-tag {
    font-size: 10.5px; font-family: ui-monospace, SFMono-Regular, monospace;
    background: #f3f4f6; border: 1px solid var(--border); border-radius: 6px;
    padding: 2px 6px; color: #374151; white-space: nowrap; flex-shrink: 0;
  }
  .move-tag.new { color: var(--teal); background: var(--teal-soft); border-color: #99f6e4; }

  .side-footer {
    padding: 10px 14px; border-top: 1px solid var(--border); background: #fff;
  }
  .csv-btn {
    width: 100%; border: 1px solid var(--border); background: #fff; border-radius: 8px;
    padding: 8px 10px; font-size: 12px; font-weight: 600; cursor: pointer; color: var(--ink);
  }
  .csv-btn:hover { background: #f9fafb; }

  /* 3D Isometric Stage */
  .stage-wrap {
    flex: 1; position: relative; overflow: hidden;
    background: linear-gradient(180deg, #dde6e3 0%, #2b675c 24%, #245e54 100%);
  }
  canvas#isoCanvas {
    width: 100%; height: 100%; display: block; cursor: grab;
  }
  canvas#isoCanvas:active { cursor: grabbing; }

  .collapse-tab {
    position: absolute; left: 10px; top: 50%; transform: translateY(-50%);
    width: 26px; height: 42px; border-radius: 8px;
    background: rgba(255,255,255,0.95); border: 1px solid var(--border);
    box-shadow: var(--shadow); cursor: pointer; display: grid; place-items: center;
    font-weight: 700; color: var(--ink); z-index: 12;
  }

  .hud-bottom-left {
    position: absolute; left: 16px; bottom: 16px; display: flex; gap: 8px; z-index: 12;
  }
  .hud-pill {
    background: rgba(255,255,255,0.96); border: 1px solid var(--border);
    border-radius: 11px; padding: 4px; box-shadow: var(--shadow);
    display: inline-flex; align-items: center; gap: 2px;
  }
  .seg-btn {
    border: none; background: transparent; padding: 6px 11px; border-radius: 8px;
    font-size: 12.5px; font-weight: 600; color: var(--muted); cursor: pointer;
    display: inline-flex; align-items: center; gap: 5px;
  }
  .seg-btn.active {
    background: var(--teal-soft); color: var(--teal);
  }
  .hud-bottom-right {
    position: absolute; right: 16px; bottom: 16px; z-index: 12;
  }
  .cam-btn {
    width: 32px; height: 32px; border: none; background: transparent;
    border-radius: 8px; font-size: 15px; font-weight: 700; color: var(--ink); cursor: pointer;
  }
  .cam-btn:hover { background: #f3f4f6; }

  /* Floating Inspector / View Popover / Report Drawer */
  .inspector-card {
    position: absolute; top: 14px; right: 14px; width: 300px;
    background: rgba(255,255,255,0.97); border: 1px solid var(--border);
    border-radius: 14px; box-shadow: var(--shadow); padding: 13px; z-index: 14;
    backdrop-filter: blur(8px);
  }
  .inspector-head {
    display: flex; justify-content: space-between; align-items: center; margin-bottom: 8px;
  }
  .inspector-title { font-size: 13.5px; font-weight: 700; }
  .badge-chip {
    font-size: 11px; font-weight: 600; padding: 2px 8px; border-radius: 999px;
    background: var(--teal-soft); color: var(--teal);
  }
  .mini-grid {
    display: grid; grid-template-columns: 1fr 1fr; gap: 8px; margin: 8px 0;
  }
  .mini-box {
    background: #f8fafc; border: 1px solid var(--border); border-radius: 9px; padding: 7px 9px;
  }
  .mini-k { font-size: 10.5px; color: var(--muted); }
  .mini-v { font-size: 14px; font-weight: 700; margin-top: 2px; }
  .cmd-row { display: flex; gap: 6px; margin-top: 8px; }
  .cmd-input {
    flex: 1; border: 1px solid var(--border); border-radius: 8px; padding: 6px 9px;
    font-size: 12px; outline: none; min-width: 0;
  }
  .cmd-input:focus { border-color: var(--teal); }
  .cmd-btn {
    border: none; background: var(--teal); color: #fff; border-radius: 8px;
    padding: 6px 10px; font-size: 12px; font-weight: 600; cursor: pointer;
  }
  .cmd-btn.secondary { background: #111827; }
  .cmd-log {
    margin-top: 8px; max-height: 92px; overflow-y: auto;
    font-family: ui-monospace, monospace; font-size: 11px; line-height: 1.4;
    background: #0f172a; color: #e2e8f0; border-radius: 8px; padding: 7px 9px;
  }

  /* View Popover */
  .view-popover {
    position: absolute; left: 16px; bottom: 64px; width: 220px;
    background: #fff; border: 1px solid var(--border); border-radius: 12px;
    box-shadow: var(--shadow); padding: 10px 12px; z-index: 16; display: none;
  }
  .view-popover.open { display: block; }
  .toggle-row {
    display: flex; align-items: center; justify-content: space-between;
    padding: 5px 0; font-size: 12.5px; font-weight: 500;
  }

  /* Report Overlay Panel */
  .report-overlay {
    position: absolute; inset: 16px; background: rgba(255,255,255,0.97);
    border: 1px solid var(--border); border-radius: 16px; box-shadow: var(--shadow);
    z-index: 18; padding: 18px; display: none; flex-direction: column; gap: 14px;
    overflow-y: auto;
  }
  .report-overlay.open { display: flex; }
  .report-cards { display: grid; grid-template-columns: repeat(auto-fit, minmax(175px, 1fr)); gap: 12px; }
  .report-card {
    background: #f8fafc; border: 1px solid var(--border); border-radius: 12px; padding: 12px;
  }

  /* Bottom Status Bar */
  .statusbar {
    height: 34px; background: var(--surface); border-top: 1px solid var(--border);
    display: flex; align-items: center; justify-content: space-between;
    padding: 0 14px; font-size: 12px; color: var(--muted); z-index: 20;
  }
  .statusbar strong { color: var(--ink); }
  .metrics-line { display: flex; align-items: center; gap: 14px; overflow: hidden; white-space: nowrap; }

  @media (max-width: 860px) {
    .sidebar { width: 245px; }
    .inspector-card { width: 250px; }
  }
</style>
</head>
<body>
<div class="app">
  <header class="topbar">
    <div class="brand-group">
      <div class="logo-badge">N</div>
      <div class="select-pill">
        <span>NOVA HQ, 4th floor</span>
        <span style="color:#0f766e">• 3D</span>
      </div>
      <div class="select-pill">
        <select id="scenarioTopSelect">
          <option value="reshuffle">Peak Reshuffle (58)</option>
          <option value="today">Today Live Ops (53)</option>
        </select>
      </div>
    </div>

    <div class="mode-tabs">
      <button class="mode-tab" data-mode="layout">Layout</button>
      <button class="mode-tab" data-mode="seating">Seating</button>
      <button class="mode-tab active" data-mode="moves">Moves</button>
      <button class="mode-tab" data-mode="report">Report</button>
    </div>

    <div class="top-actions">
      <button class="icon-btn" id="btnUndo" title="Reset Rotation">↺</button>
      <div class="status-pill" id="backendStatusPill">
        <span class="dot"></span>
        <span id="backendStatusText">Connecting...</span>
      </div>
      <button class="primary-btn" id="btnAiTest">✦ AI Console</button>
    </div>
  </header>

  <div class="workspace">
    <aside class="sidebar" id="sidebar">
      <div class="side-section">
        <div class="side-label">Scenarios</div>
        <div class="scenario-card" data-scenario="today">
          <div class="radio-ring"></div>
          <div>
            <div class="scenario-title">Today — Live Ops</div>
            <div class="scenario-sub" id="todayCount">53 nodes active</div>
          </div>
        </div>
        <div class="scenario-card active" data-scenario="reshuffle">
          <div class="radio-ring"></div>
          <div>
            <div class="scenario-title">Peak Reshuffle</div>
            <div class="scenario-sub" id="reshuffleCount">58 nodes active</div>
          </div>
        </div>
        <button class="dup-btn" id="btnDuplicateScenario">❐ Duplicate scenario to test layout</button>
      </div>

      <div class="side-section">
        <div class="side-label">Moves & Routing</div>
        <div style="font-size:12px;color:var(--muted);">
          From <strong>Today</strong> → <strong>Peak Reshuffle</strong>
        </div>
        <div class="kpi-row">
          <div><div class="kpi-num" id="kpiMoves">14</div><div class="kpi-cap">move desks</div></div>
          <div><div class="kpi-num" id="kpiNew">5</div><div class="kpi-cap">get a first desk</div></div>
          <div><div class="kpi-num" id="kpiStay">39</div><div class="kpi-cap">stay put</div></div>
        </div>
      </div>

      <div class="roster-list" id="rosterList"></div>

      <div class="side-footer">
        <button class="csv-btn" id="btnExportCsv">↓ Download the move list (CSV)</button>
      </div>
    </aside>

    <main class="stage-wrap">
      <button class="collapse-tab" id="btnToggleSidebar" title="Toggle Sidebar">‹</button>
      <canvas id="isoCanvas"></canvas>

      <div class="inspector-card" id="inspectorCard">
        <div class="inspector-head">
          <div class="inspector-title" id="inspTitle">NOVA Core & Bridge</div>
          <span class="badge-chip" id="inspBadge">3D Live</span>
        </div>
        <div style="font-size:12px;color:var(--muted);" id="inspDesc">
          Click any room, desk, or agent node to inspect routing and send live commands.
        </div>
        <div class="mini-grid">
          <div class="mini-box">
            <div class="mini-k" id="metric1Label">CPU / Load</div>
            <div class="mini-v" id="metric1Val">--%</div>
          </div>
          <div class="mini-box">
            <div class="mini-k" id="metric2Label">RAM / WS</div>
            <div class="mini-v" id="metric2Val">--%</div>
          </div>
        </div>
        <div class="cmd-row">
          <input class="cmd-input" id="quickCmdInput" placeholder="Ask NOVA or type app/URL..." />
          <button class="cmd-btn" id="btnSendQuick">Run</button>
        </div>
        <div class="cmd-log" id="cmdLog">[NOVA 3D Studio] Isometric engine initialized.</div>
      </div>

      <div class="view-popover" id="viewPopover">
        <div class="side-label" style="margin-bottom:6px;">3D Viewport Layers</div>
        <label class="toggle-row"><span>Show Zone Labels</span><input type="checkbox" id="chkLabels" checked /></label>
        <label class="toggle-row"><span>Show 3D Move Arcs</span><input type="checkbox" id="chkArcs" checked /></label>
        <label class="toggle-row"><span>Show Cutaway Walls</span><input type="checkbox" id="chkWalls" checked /></label>
        <label class="toggle-row"><span>Blueprint Floor Grid</span><input type="checkbox" id="chkGrid" checked /></label>
      </div>

      <div class="hud-bottom-left">
        <div class="hud-pill">
          <button class="seg-btn" id="btnView2D">▦ 2D</button>
          <button class="seg-btn active" id="btnView3D">❖ 3D</button>
        </div>
        <div class="hud-pill">
          <button class="seg-btn" id="btnViewOpts">👁 View</button>
        </div>
      </div>

      <div class="hud-bottom-right">
        <div class="hud-pill">
          <button class="cam-btn" id="btnRotL" title="Rotate Left">↺</button>
          <button class="cam-btn" id="btnRotR" title="Rotate Right">↻</button>
          <button class="cam-btn" id="btnZoomOut" title="Zoom Out">−</button>
          <button class="cam-btn" id="btnZoomIn" title="Zoom In">+</button>
          <button class="cam-btn" id="btnFit" title="Fit View">⛶</button>
        </div>
      </div>

      <div class="report-overlay" id="reportOverlay">
        <div style="display:flex;justify-content:space-between;align-items:center;">
          <div>
            <h2 style="margin:0;font-size:18px;">NOVA HQ Utilization & Backend Report</h2>
            <div style="font-size:12.5px;color:var(--muted);">Real-time telemetry across workstation bays, agents, and backend runtime</div>
          </div>
          <button class="cmd-btn secondary" id="btnCloseReport">Back to 3D View</button>
        </div>
        <div class="report-cards" id="reportCards"></div>
        <div style="background:#f8fafc;border:1px solid var(--border);border-radius:12px;padding:12px;">
          <div style="font-size:13px;font-weight:700;margin-bottom:8px;">Test Backend AI (/api/chat)</div>
          <div style="display:flex;gap:8px;">
            <input class="cmd-input" id="aiPromptInput" placeholder="Ask NOVA backend (e.g. Status report, Sir)..." />
            <button class="cmd-btn" id="btnSendAi">Send to /api/chat</button>
          </div>
          <pre id="aiOutputBox" style="margin:10px 0 0;font-size:12px;white-space:pre-wrap;color:#1e293b;"></pre>
        </div>
      </div>
    </main>
  </div>

  <footer class="statusbar">
    <div class="metrics-line">
      <span><strong>58</strong> of <strong>71</strong> desks taken</span>
      <span><strong>1</strong> standby node</span>
      <span><strong>22</strong> meeting & voice seats</span>
      <span><strong>120 sq ft</strong> per station</span>
    </div>
    <div style="display:flex;align-items:center;gap:12px;">
      <span id="footerHostInfo">Backend Ready</span>
      <span style="color:#d97706;font-weight:600;">⚠ 5 checks nominal</span>
    </div>
  </footer>
</div>

<script>
(() => {
  const canvas = document.getElementById("isoCanvas");
  const ctx = canvas.getContext("2d");

  const state = {
    mode: "moves", // layout | seating | moves | report
    scenario: "reshuffle",
    is3D: true,
    rotStep: 0, // 0, 1, 2, 3 (90 deg steps)
    rotAngle: 0,
    targetRotAngle: 0,
    zoom: 1.0,
    panX: 0,
    panY: 0,
    dragging: false,
    lastMouse: { x: 0, y: 0 },
    selectedId: null,
    showLabels: true,
    showArcs: true,
    showWalls: true,
    showGrid: true,
    t: 0,
    backendStats: null,
  };

  // Floor dimensions in architectural units (24 x 16)
  const FLOOR_W = 24;
  const FLOOR_H = 16;

  const ZONES = [
    { id: "devbot", name: "Engineering • DevBot", count: "24/24", x: 0.4, y: 0.4, w: 7.4, h: 10.6, color: "#ef4444", floor: "#d7b48a", tint: "rgba(239,68,68,0.10)", role: "Coding & Dev Agent (HTML/JS/Python/PHP)" },
    { id: "quant", name: "Product • QuantAlpha", count: "4/4", x: 8.0, y: 0.4, w: 3.8, h: 4.5, color: "#3b82f6", floor: "#d7b48a", tint: "rgba(59,130,246,0.12)", role: "Advance Pro Trader (RSI/MACD/Fibonacci)" },
    { id: "droppulse", name: "Design • DropPulse", count: "3/3", x: 8.0, y: 5.1, w: 3.8, h: 3.1, color: "#f97316", floor: "#d7b48a", tint: "rgba(249,115,22,0.12)", role: "Dropship & Ad Studio" },
    { id: "cloudops", name: "Data • CloudOps", count: "4/4", x: 12.0, y: 0.4, w: 3.4, h: 3.9, color: "#22c55e", floor: "#d7b48a", tint: "rgba(34,197,94,0.12)", role: "Cloudflare & cPanel Monitor" },
    { id: "syslink", name: "SysLink • PC EXE", count: "10/12", x: 12.0, y: 4.5, w: 3.6, h: 6.5, color: "#ec4899", floor: "#d7b48a", tint: "rgba(236,72,153,0.11)", role: "Windows Bridge & WebSocket Port 8765" },
    { id: "kitchen", name: "Kitchen & café", count: "947 sq ft", x: 15.8, y: 0.4, w: 7.8, h: 5.4, color: "#64748b", floor: "#d5d8da", tint: null, role: "Breakout café & server cooling lounge" },
    { id: "reception", name: "Reception", count: "Core Entry", x: 16.2, y: 6.0, w: 4.2, h: 4.4, color: "#eab308", floor: "#d5d8da", tint: null, role: "NOVA Front Desk & Voice Lock Gate" },
    { id: "lounge", name: "Library lounge", count: "869 sq ft", x: 0.4, y: 11.2, w: 7.4, h: 4.4, color: "#f97316", floor: "#cfa97d", tint: null, role: "Voice Lab & Reading Lounge" },
    { id: "quiet", name: "Quiet room", count: "Voice Lock", x: 8.0, y: 11.2, w: 3.8, h: 4.4, color: "#14b8a6", floor: "#cfd5d8", tint: null, role: "Biometric Acoustic Calibration Bay" },
    { id: "dolores", name: "Dolores • API", count: "6 seats", x: 12.0, y: 11.2, w: 3.8, h: 4.4, color: "#0ea5e9", floor: "#c9d2d8", tint: null, role: "Gemini Worker & REST API Room" },
    { id: "presidio", name: "Presidio • WS", count: "8 seats", x: 16.0, y: 11.2, w: 3.8, h: 4.4, color: "#8b5cf6", floor: "#c9d2d8", tint: null, role: "Live WebSocket Telemetry Bay" },
    { id: "marina", name: "Marina • EXE", count: "4 seats", x: 20.0, y: 11.2, w: 3.6, h: 4.4, color: "#10b981", floor: "#c9d2d8", tint: null, role: "Desktop Automation Sandbox" }
  ];

  const ROSTER = [
    { id: "015b", name: "Zeno Sorensen", init: "ZS", color: "#84cc16", from: "new", to: "015b", zone: "syslink", fx: 3.2, fy: 4.4, tx: 13.6, ty: 6.8 },
    { id: "014b", name: "Anouk Yamada", init: "AY", color: "#eab308", from: "009b", to: "014b", zone: "syslink", fx: 9.6, fy: 6.2, tx: 13.2, ty: 8.5 },
    { id: "013a", name: "Benedikt Thackeray", init: "BT", color: "#3b82f6", from: "008a", to: "013a", zone: "quant", fx: 5.6, fy: 3.5, tx: 9.8, ty: 2.3 },
    { id: "013c", name: "Farid Pascoe", init: "FP", color: "#14b8a6", from: "008c", to: "013c", zone: "cloudops", fx: 4.8, fy: 7.4, tx: 13.6, ty: 2.2 },
    { id: "014c", name: "Henrik Jaramillo", init: "HJ", color: "#6366f1", from: "009c", to: "014c", zone: "syslink", fx: 9.5, fy: 3.2, tx: 14.3, ty: 5.5 },
    { id: "013b", name: "Ivo Engstrom", init: "IE", color: "#f59e0b", from: "008b", to: "013b", zone: "devbot", fx: 13.2, fy: 3.1, tx: 6.1, ty: 6.2 },
    { id: "006c", name: "Jun Valdivia", init: "JV", color: "#22c55e", from: "new", to: "006c", zone: "droppulse", fx: 17.5, fy: 7.6, tx: 9.9, ty: 6.6 },
    { id: "013d", name: "Mireya Castellanos", init: "MC", color: "#ec4899", from: "008d", to: "013d", zone: "devbot", fx: 6.4, fy: 8.8, tx: 2.8, ty: 2.5 },
    { id: "014a", name: "Tamsin Nakagawa", init: "TN", color: "#f97316", from: "009a", to: "014a", zone: "lounge", fx: 14.1, fy: 9.2, tx: 4.2, ty: 13.1 },
    { id: "006b", name: "Cosima Kowalczyk", init: "CK", color: "#ef4444", from: "new", to: "006b", zone: "reception", fx: 11.2, fy: 9.5, tx: 18.0, ty: 8.1 },
    { id: "006a", name: "Vesna Zamora", init: "VZ", color: "#fb7185", from: "new", to: "006a", zone: "dolores", fx: 5.0, fy: 5.5, tx: 13.8, ty: 13.2 }
  ];

  // Generate workstation desks inside main office bays
  const DESKS = [];
  for (let row = 0; row < 4; row++) {
    for (let col = 0; col < 3; col++) {
      DESKS.push({ id: "D-" + row + "-" + col, x: 1.4 + col * 2.1, y: 1.4 + row * 2.3, color: "#ef4444", zone: "devbot" });
    }
  }
  for (let row = 0; row < 2; row++) {
    for (let col = 0; col < 2; col++) {
      DESKS.push({ id: "Q-" + row + "-" + col, x: 8.8 + col * 1.8, y: 1.4 + row * 1.8, color: "#3b82f6", zone: "quant" });
      DESKS.push({ id: "DP-" + row + "-" + col, x: 8.8 + col * 1.8, y: 5.8 + row * 1.3, color: "#f97316", zone: "droppulse" });
    }
  }
  for (let row = 0; row < 2; row++) {
    for (let col = 0; col < 2; col++) {
      DESKS.push({ id: "C-" + row + "-" + col, x: 12.7 + col * 1.6, y: 1.2 + row * 1.6, color: "#22c55e", zone: "cloudops" });
    }
  }
  for (let row = 0; row < 3; row++) {
    for (let col = 0; col < 2; col++) {
      DESKS.push({ id: "S-" + row + "-" + col, x: 12.8 + col * 1.7, y: 5.3 + row * 1.9, color: "#ec4899", zone: "syslink" });
    }
  }

  function resize() {
    const rect = canvas.parentElement.getBoundingClientRect();
    const dpr = window.devicePixelRatio || 1;
    canvas.width = Math.max(1, Math.floor(rect.width * dpr));
    canvas.height = Math.max(1, Math.floor(rect.height * dpr));
    ctx.setTransform(dpr, 0, 0, dpr, 0, 0);
  }
  window.addEventListener("resize", resize);
  resize();

  function project(wx, wy, wz = 0) {
    // Center world around (FLOOR_W/2, FLOOR_H/2)
    const cx = wx - FLOOR_W / 2;
    const cy = wy - FLOOR_H / 2;
    const ca = Math.cos(state.rotAngle);
    const sa = Math.sin(state.rotAngle);
    const rx = cx * ca - cy * sa;
    const ry = cx * sa + cy * ca;

    const w = canvas.clientWidth;
    const h = canvas.clientHeight;
    const scale = Math.min(w, h) / 28 * state.zoom;

    if (!state.is3D) {
      return {
        x: w * 0.5 + state.panX + rx * scale * 1.08,
        y: h * 0.52 + state.panY + ry * scale * 1.08,
        depth: ry
      };
    }

    // Isometric projection (30 deg pitch)
    const isoX = (rx - ry) * 0.866;
    const isoY = (rx + ry) * 0.46 - wz * 0.92;
    return {
      x: w * 0.5 + state.panX + isoX * scale,
      y: h * 0.54 + state.panY + isoY * scale,
      depth: rx + ry
    };
  }

  function drawPoly(pts, fill, stroke = null, lineW = 1) {
    if (!pts.length) return;
    ctx.beginPath();
    ctx.moveTo(pts[0].x, pts[0].y);
    for (let i = 1; i < pts.length; i++) ctx.lineTo(pts[i].x, pts[i].y);
    ctx.closePath();
    if (fill) { ctx.fillStyle = fill; ctx.fill(); }
    if (stroke) { ctx.strokeStyle = stroke; ctx.lineWidth = lineW; ctx.stroke(); }
  }

  function drawBox(x, y, z, w, h, dz, topCol, leftCol, rightCol, strokeCol = "rgba(15,23,42,0.16)") {
    const p000 = project(x, y, z);
    const p100 = project(x + w, y, z);
    const p110 = project(x + w, y + h, z);
    const p010 = project(x, y + h, z);
    const p001 = project(x, y, z + dz);
    const p101 = project(x + w, y, z + dz);
    const p111 = project(x + w, y + h, z + dz);
    const p011 = project(x, y + h, z + dz);

    // Draw faces based on rotation quadrant so visible faces never invert
    const faces = [
      { pts: [p010, p110, p111, p011], col: leftCol, d: (p010.depth + p110.depth) * 0.5 },
      { pts: [p100, p110, p111, p101], col: rightCol, d: (p100.depth + p110.depth) * 0.5 },
      { pts: [p000, p100, p101, p001], col: rightCol, d: (p000.depth + p100.depth) * 0.5 },
      { pts: [p000, p010, p011, p001], col: leftCol, d: (p000.depth + p010.depth) * 0.5 },
    ].sort((a, b) => a.d - b.d);

    // Draw the two front-facing vertical faces (highest depth)
    drawPoly(faces[2].pts, faces[2].col, strokeCol, 0.7);
    drawPoly(faces[3].pts, faces[3].col, strokeCol, 0.7);
    // Top cap
    drawPoly([p001, p101, p111, p011], topCol, strokeCol, 0.8);
  }

  function drawBlueprintGrid() {
    if (!state.showGrid) return;
    const min = -14, max = 38;
    for (let i = min; i <= max; i++) {
      const isMajor = i % 4 === 0;
      ctx.strokeStyle = isMajor ? "rgba(180,235,220,0.22)" : "rgba(180,235,220,0.09)";
      ctx.lineWidth = isMajor ? 1.2 : 0.7;
      let a = project(i, min, -0.35), b = project(i, max, -0.35);
      ctx.beginPath(); ctx.moveTo(a.x, a.y); ctx.lineTo(b.x, b.y); ctx.stroke();
      a = project(min, i, -0.35); b = project(max, i, -0.35);
      ctx.beginPath(); ctx.moveTo(a.x, a.y); ctx.lineTo(b.x, b.y); ctx.stroke();
    }
  }

  function drawFloorAndZones() {
    // Drop shadow beneath slab
    if (state.is3D) {
      const s0 = project(-0.2, -0.2, -0.42);
      const s1 = project(FLOOR_W + 0.5, -0.2, -0.42);
      const s2 = project(FLOOR_W + 0.5, FLOOR_H + 0.5, -0.42);
      const s3 = project(-0.2, FLOOR_H + 0.5, -0.42);
      drawPoly([s0, s1, s2, s3], "rgba(6, 26, 22, 0.42)");
    }

    // Thick architectural floor slab
    drawBox(0, 0, -0.35, FLOOR_W, FLOOR_H, 0.35, "#e2ddd0", "#b8b09c", "#9e9682", "rgba(0,0,0,0.2)");

    // Individual zone flooring & subtle department color wash
    for (const z of ZONES) {
      const p0 = project(z.x, z.y, 0.01);
      const p1 = project(z.x + z.w, z.y, 0.01);
      const p2 = project(z.x + z.w, z.y + z.h, 0.01);
      const p3 = project(z.x, z.y + z.h, 0.01);
      const isSelected = state.selectedId === z.id;
      drawPoly([p0, p1, p2, p3], z.floor, isSelected ? "#0f766e" : "rgba(0,0,0,0.08)", isSelected ? 2.5 : 0.8);
      if (z.tint) {
        drawPoly([p0, p1, p2, p3], z.tint);
      }
      if (isSelected) {
        drawPoly([p0, p1, p2, p3], "rgba(20,184,166,0.18)");
      }
    }
  }

  function drawWalls() {
    if (!state.showWalls) return;
    const wallH = state.is3D ? 1.55 : 0.18;
    const t = 0.22;
    const wallSegments = [
      // Outer perimeter
      { x: 0, y: 0, w: FLOOR_W, h: t, glass: false },
      { x: 0, y: 0, w: t, h: FLOOR_H, glass: false },
      { x: FLOOR_W - t, y: 0, w: t, h: FLOOR_H, glass: false },
      { x: 0, y: FLOOR_H - t, w: FLOOR_W, h: t, glass: false },
      // Inner divider walls (corridor + conference glass rooms)
      { x: 0.2, y: 11.0, w: 11.6, h: 0.14, glass: false },
      { x: 11.8, y: 11.0, w: 11.8, h: 0.12, glass: true },
      { x: 7.8, y: 11.1, w: 0.14, h: 4.7, glass: false },
      { x: 11.8, y: 11.1, w: 0.12, h: 4.7, glass: true },
      { x: 15.8, y: 11.1, w: 0.12, h: 4.7, glass: true },
      { x: 19.8, y: 11.1, w: 0.12, h: 4.7, glass: true },
      { x: 15.6, y: 0.2, w: 0.14, h: 5.7, glass: false },
    ];

    wallSegments.sort((a, b) => {
      const da = project(a.x + a.w / 2, a.y + a.h / 2, 0).depth;
      const db = project(b.x + b.w / 2, b.y + b.h / 2, 0).depth;
      return da - db;
    });

    for (const seg of wallSegments) {
      if (seg.glass) {
        drawBox(
          seg.x, seg.y, 0, seg.w, seg.h, wallH * 0.92,
          "rgba(191,235,229,0.72)", "rgba(125,200,190,0.45)", "rgba(95,175,165,0.52)",
          "rgba(51,65,85,0.45)"
        );
      } else {
        drawBox(
          seg.x, seg.y, 0, seg.w, seg.h, wallH,
          "#f4f0e6", "#dcd6c8", "#c7c0b0",
          "rgba(71,85,105,0.28)"
        );
      }
    }
  }

  function drawFurniture() {
    const items = [];

    // Workstations with monitors and seated agent figures
    DESKS.forEach((d, idx) => {
      items.push({
        depth: project(d.x + 0.5, d.y + 0.4, 0).depth,
        draw: () => {
          // Desk top
          drawBox(d.x, d.y, 0.42, 1.25, 0.65, 0.08, "#f3e5d0", "#d4b48c", "#bc9b74");
          // Legs
          drawBox(d.x + 0.06, d.y + 0.06, 0, 0.08, 0.08, 0.42, "#475569", "#334155", "#1e293b");
          drawBox(d.x + 1.1, d.y + 0.48, 0, 0.08, 0.08, 0.42, "#475569", "#334155", "#1e293b");
          // Glowing Monitor
          drawBox(d.x + 0.36, d.y + 0.14, 0.50, 0.52, 0.08, 0.34, "#1e293b", "#0f172a", "#38bdf8");
          // Chair + Agent figure
          const occupied = state.scenario === "reshuffle" || idx % 5 !== 0;
          if (occupied) {
            drawBox(d.x + 0.42, d.y + 0.72, 0.18, 0.38, 0.36, 0.25, "#334155", "#1e293b", "#0f172a");
            // Head + torso
            drawBox(d.x + 0.48, d.y + 0.74, 0.43, 0.26, 0.24, 0.32, d.color, d.color, d.color);
            const head = project(d.x + 0.61, d.y + 0.86, 0.88);
            ctx.beginPath();
            ctx.arc(head.x, head.y, 4.2 * state.zoom, 0, Math.PI * 2);
            ctx.fillStyle = "#f5d0b5";
            ctx.fill();
            ctx.strokeStyle = "rgba(15,23,42,0.25)";
            ctx.lineWidth = 0.8;
            ctx.stroke();
          }
        }
      });
    });

    // Lounge orange sofa & rug
    items.push({
      depth: project(3.5, 13.3, 0).depth,
      draw: () => {
        const r0 = project(1.5, 12.1, 0.02), r1 = project(6.0, 12.1, 0.02), r2 = project(6.0, 14.8, 0.02), r3 = project(1.5, 14.8, 0.02);
        drawPoly([r0, r1, r2, r3], "#e5a97c", "rgba(0,0,0,0.08)");
        drawBox(2.2, 12.6, 0, 2.2, 0.72, 0.42, "#ea580c", "#c2410c", "#9a3412");
        drawBox(2.6, 13.6, 0, 1.3, 0.6, 0.24, "#e2c799", "#bfa070", "#a6885b");
      }
    });

    // Kitchen counter & tables
    items.push({
      depth: project(19.0, 2.8, 0).depth,
      draw: () => {
        drawBox(16.5, 0.8, 0, 5.8, 0.85, 0.65, "#f8fafc", "#cbd5e1", "#94a3b8");
        drawBox(17.5, 2.8, 0, 1.5, 1.5, 0.45, "#e2c799", "#c7a97b", "#ad8f63");
        drawBox(20.4, 2.8, 0, 1.5, 1.5, 0.45, "#e2c799", "#c7a97b", "#ad8f63");
      }
    });

    // Reception desk
    items.push({
      depth: project(18.0, 7.6, 0).depth,
      draw: () => {
        drawBox(17.1, 7.1, 0, 2.3, 0.85, 0.72, "#f1f5f9", "#d97706", "#b45309");
      }
    });

    // Conference tables + server racks in glass bays
    [13.8, 17.8, 21.8].forEach((cx, i) => {
      items.push({
        depth: project(cx, 13.3, 0).depth,
        draw: () => {
          drawBox(cx - 0.9, 12.4, 0, 1.8, 2.0, 0.48, "#e5e7eb", "#cbd5e1", "#94a3b8");
          if (i === 2) {
            // Live Server Rack in Marina EXE room
            drawBox(cx + 0.6, 11.6, 0, 0.7, 0.7, 1.25, "#1e293b", "#0f172a", "#0ea5e9");
          }
        }
      });
    });

    // Potted greenery accents
    [[0.9, 11.7], [7.2, 14.9], [16.6, 6.4], [11.2, 10.3]].forEach(([px, py]) => {
      items.push({
        depth: project(px, py, 0).depth,
        draw: () => {
          drawBox(px, py, 0, 0.45, 0.45, 0.32, "#b45309", "#92400e", "#78350f");
          const c = project(px + 0.22, py + 0.22, 0.52);
          ctx.beginPath();
          ctx.arc(c.x, c.y, 9.5 * state.zoom, 0, Math.PI * 2);
          ctx.fillStyle = "#15803d";
          ctx.fill();
          ctx.beginPath();
          ctx.arc(c.x - 3 * state.zoom, c.y - 3 * state.zoom, 6.5 * state.zoom, 0, Math.PI * 2);
          ctx.fillStyle = "#22c55e";
          ctx.fill();
        }
      });
    });

    items.sort((a, b) => a.depth - b.depth);
    items.forEach(it => it.draw());
  }

  function drawMoveArcs() {
    if (!state.showArcs || (state.mode !== "moves" && state.mode !== "seating")) return;
    ROSTER.forEach((m, idx) => {
      const p0 = project(m.fx, m.fy, 0.45);
      const p1 = project(m.tx, m.ty, 0.55);
      const mx = (m.fx + m.tx) * 0.5;
      const my = (m.fy + m.ty) * 0.5;
      const peak = project(mx, my, 3.2 + (idx % 3) * 0.75);
      const isSelected = state.selectedId === m.id;

      ctx.save();
      ctx.beginPath();
      ctx.moveTo(p0.x, p0.y);
      ctx.quadraticCurveTo(peak.x, peak.y, p1.x, p1.y);
      ctx.strokeStyle = isSelected ? "#0ea5e9" : "rgba(244, 114, 128, 0.72)";
      ctx.lineWidth = isSelected ? 3.0 : 1.7;
      ctx.setLineDash([6, 4]);
      ctx.lineDashOffset = -state.t * 28;
      ctx.stroke();

      // Animated traveling pulse dot
      const u = ((state.t * 0.42 + idx * 0.11) % 1);
      const bx = (1 - u) * (1 - u) * p0.x + 2 * (1 - u) * u * peak.x + u * u * p1.x;
      const by = (1 - u) * (1 - u) * p0.y + 2 * (1 - u) * u * peak.y + u * u * p1.y;
      ctx.setLineDash([]);
      ctx.beginPath();
      ctx.arc(bx, by, isSelected ? 5 : 3.2, 0, Math.PI * 2);
      ctx.fillStyle = isSelected ? "#38bdf8" : "#fda4af";
      ctx.fill();

      // Target glow dot
      ctx.beginPath();
      ctx.arc(p1.x, p1.y, isSelected ? 6 : 3.8, 0, Math.PI * 2);
      ctx.fillStyle = m.color;
      ctx.fill();
      ctx.strokeStyle = "#fff";
      ctx.lineWidth = 1.4;
      ctx.stroke();
      ctx.restore();
    });
  }

  function drawLabels() {
    if (!state.showLabels) return;
    ctx.save();
    ctx.font = "600 11.5px -apple-system, BlinkMacSystemFont, Segoe UI, sans-serif";
    for (const z of ZONES) {
      const p = project(z.x + z.w * 0.5, z.y + z.h * 0.5, state.is3D ? 1.85 : 0.25);
      const text = z.name + "  " + z.count;
      const tw = ctx.measureText(text).width;
      const pw = tw + 26;
      const ph = 24;
      const rx = p.x - pw * 0.5;
      const ry = p.y - ph * 0.5;

      ctx.shadowColor = "rgba(15, 23, 42, 0.16)";
      ctx.shadowBlur = 8;
      ctx.shadowOffsetY = 2;
      ctx.fillStyle = state.selectedId === z.id ? "#ecfdf5" : "rgba(255,255,255,0.96)";
      ctx.beginPath();
      ctx.roundRect(rx, ry, pw, ph, 999);
      ctx.fill();

      ctx.shadowBlur = 0;
      ctx.strokeStyle = state.selectedId === z.id ? "#0f766e" : "rgba(15,23,42,0.10)";
      ctx.lineWidth = state.selectedId === z.id ? 1.6 : 1;
      ctx.stroke();

      // Colored indicator dot
      ctx.beginPath();
      ctx.arc(rx + 11, ry + ph * 0.5, 4, 0, Math.PI * 2);
      ctx.fillStyle = z.color;
      ctx.fill();

      ctx.fillStyle = "#111827";
      ctx.textBaseline = "middle";
      ctx.fillText(text, rx + 20, ry + ph * 0.5 + 0.5);
      z._screen = { x: rx, y: ry, w: pw, h: ph };
    }
    ctx.restore();
  }

  function render() {
    const w = canvas.clientWidth;
    const h = canvas.clientHeight;
    ctx.clearRect(0, 0, w, h);

    // Smooth rotation easing
    state.rotAngle += (state.targetRotAngle - state.rotAngle) * 0.16;
    state.t += 0.016;

    drawBlueprintGrid();
    drawFloorAndZones();
    drawWalls();
    drawFurniture();
    drawMoveArcs();
    drawLabels();

    requestAnimationFrame(render);
  }
  requestAnimationFrame(render);

  // Roster Rendering
  const rosterEl = document.getElementById("rosterList");
  function renderRoster() {
    rosterEl.innerHTML = "";
    ROSTER.forEach(item => {
      const row = document.createElement("div");
      row.className = "roster-item" + (state.selectedId === item.id ? " selected" : "");
      row.innerHTML =
        '<div style="display:flex;align-items:center;gap:8px;min-width:0;">' +
          '<div class="avatar" style="background:' + item.color + '">' + item.init + '</div>' +
          '<div class="roster-name">' + item.name + '</div>' +
        '</div>' +
        '<span class="move-tag ' + (item.from === "new" ? "new" : "") + '">' + item.from + ' › ' + item.to + '</span>';
      row.onclick = () => selectEntity(item.id, item.name, "Seat " + item.from + " → " + item.to, "Assigned to " + item.zone.toUpperCase() + " bay");
      rosterEl.appendChild(row);
    });
  }
  renderRoster();

  function selectEntity(id, title, badge, desc) {
    state.selectedId = id;
    document.getElementById("inspTitle").textContent = title;
    document.getElementById("inspBadge").textContent = badge;
    document.getElementById("inspDesc").textContent = desc;
    renderRoster();
  }

  // Canvas Interaction (Pan, Zoom, Hit-Test Zone Pills)
  canvas.addEventListener("mousedown", e => {
    state.dragging = true;
    state.moved = false;
    state.lastMouse = { x: e.clientX, y: e.clientY };
  });
  window.addEventListener("mousemove", e => {
    if (!state.dragging) return;
    const dx = e.clientX - state.lastMouse.x;
    const dy = e.clientY - state.lastMouse.y;
    if (Math.abs(dx) > 2 || Math.abs(dy) > 2) state.moved = true;
    state.panX += dx;
    state.panY += dy;
    state.lastMouse = { x: e.clientX, y: e.clientY };
  });
  window.addEventListener("mouseup", e => {
    if (state.dragging && !state.moved) {
      const rect = canvas.getBoundingClientRect();
      const mx = e.clientX - rect.left;
      const my = e.clientY - rect.top;
      for (const z of ZONES) {
        if (z._screen && mx >= z._screen.x && mx <= z._screen.x + z._screen.w && my >= z._screen.y && my <= z._screen.y + z._screen.h) {
          selectEntity(z.id, z.name, z.count, z.role);
          break;
        }
      }
    }
    state.dragging = false;
  });
  canvas.addEventListener("wheel", e => {
    e.preventDefault();
    const factor = e.deltaY < 0 ? 1.08 : 0.92;
    state.zoom = Math.max(0.55, Math.min(2.2, state.zoom * factor));
  }, { passive: false });

  // Toolbar Controls
  document.getElementById("btnView2D").onclick = () => {
    state.is3D = false;
    document.getElementById("btnView2D").classList.add("active");
    document.getElementById("btnView3D").classList.remove("active");
  };
  document.getElementById("btnView3D").onclick = () => {
    state.is3D = true;
    document.getElementById("btnView3D").classList.add("active");
    document.getElementById("btnView2D").classList.remove("active");
  };
  document.getElementById("btnRotL").onclick = () => { state.targetRotAngle -= Math.PI / 2; };
  document.getElementById("btnRotR").onclick = () => { state.targetRotAngle += Math.PI / 2; };
  document.getElementById("btnUndo").onclick = () => { state.targetRotAngle = 0; state.panX = 0; state.panY = 0; state.zoom = 1; };
  document.getElementById("btnZoomIn").onclick = () => { state.zoom = Math.min(2.2, state.zoom * 1.15); };
  document.getElementById("btnZoomOut").onclick = () => { state.zoom = Math.max(0.55, state.zoom * 0.87); };
  document.getElementById("btnFit").onclick = () => { state.panX = 0; state.panY = 0; state.zoom = 1.0; };

  document.getElementById("btnToggleSidebar").onclick = () => {
    const sb = document.getElementById("sidebar");
    sb.classList.toggle("collapsed");
    document.getElementById("btnToggleSidebar").textContent = sb.classList.contains("collapsed") ? "›" : "‹";
  };

  document.getElementById("btnViewOpts").onclick = () => {
    document.getElementById("viewPopover").classList.toggle("open");
  };
  document.getElementById("chkLabels").onchange = e => { state.showLabels = e.target.checked; };
  document.getElementById("chkArcs").onchange = e => { state.showArcs = e.target.checked; };
  document.getElementById("chkWalls").onchange = e => { state.showWalls = e.target.checked; };
  document.getElementById("chkGrid").onchange = e => { state.showGrid = e.target.checked; };

  // Mode Tabs & Report Overlay
  const reportOverlay = document.getElementById("reportOverlay");
  document.querySelectorAll(".mode-tab").forEach(btn => {
    btn.onclick = () => {
      document.querySelectorAll(".mode-tab").forEach(b => b.classList.remove("active"));
      btn.classList.add("active");
      state.mode = btn.dataset.mode;
      reportOverlay.classList.toggle("open", state.mode === "report");
      if (state.mode === "report") renderReportCards();
    };
  });
  document.getElementById("btnCloseReport").onclick = () => {
    document.querySelector('.mode-tab[data-mode="moves"]').click();
  };
  document.getElementById("btnAiTest").onclick = () => {
    document.querySelector('.mode-tab[data-mode="report"]').click();
  };

  // Scenarios & CSV Export
  function setScenario(sc) {
    state.scenario = sc;
    document.getElementById("scenarioTopSelect").value = sc;
    document.querySelectorAll(".scenario-card").forEach(c => {
      c.classList.toggle("active", c.dataset.scenario === sc);
    });
    document.getElementById("kpiMoves").textContent = sc === "reshuffle" ? "14" : "4";
    document.getElementById("kpiNew").textContent = sc === "reshuffle" ? "5" : "1";
    document.getElementById("kpiStay").textContent = sc === "reshuffle" ? "39" : "48";
  }
  document.querySelectorAll(".scenario-card").forEach(c => {
    c.onclick = () => setScenario(c.dataset.scenario);
  });
  document.getElementById("scenarioTopSelect").onchange = e => setScenario(e.target.value);
  document.getElementById("btnDuplicateScenario").onclick = () => {
    appendLog("[Planner] Scenario snapshot duplicated locally.");
  };
  document.getElementById("btnExportCsv").onclick = () => {
    const rows = ["Name,From,To,Zone"].concat(ROSTER.map(r => '"' + r.name + '",' + r.from + "," + r.to + "," + r.zone));
    const blob = new Blob([rows.join("\\n")], { type: "text/csv;charset=utf-8;" });
    const a = document.createElement("a");
    a.href = URL.createObjectURL(blob);
    a.download = "nova_hq_moves_" + state.scenario + ".csv";
    a.click();
    appendLog("[Export] Downloaded nova_hq_moves_" + state.scenario + ".csv");
  };

  function appendLog(msg) {
    const box = document.getElementById("cmdLog");
    box.textContent = (box.textContent + "\\n" + msg).split("\\n").slice(-6).join("\\n");
    box.scrollTop = box.scrollHeight;
  }

  // Live Backend / PC Telemetry Polling
  async function refreshTelemetry() {
    try {
      const res = await fetch("/api/stats");
      if (res.ok) {
        const data = await res.json();
        state.backendStats = data;
        document.getElementById("backendStatusText").textContent = "EXE Bridge • WS :" + (data.ws_port || 8765);
        document.getElementById("metric1Label").textContent = "PC CPU";
        document.getElementById("metric1Val").textContent = (data.cpu_percent ?? 0) + "%";
        document.getElementById("metric2Label").textContent = "PC RAM • Clients";
        document.getElementById("metric2Val").textContent = (data.memory_percent ?? 0) + "% • " + (data.ws_clients ?? 0);
        document.getElementById("footerHostInfo").textContent = (data.os || "Windows") + " • ws://" + (data.lan_ip || "localhost") + ":8765";
        return;
      }
    } catch (_) {}

    try {
      const hRes = await fetch("/api/health");
      if (hRes.ok) {
        const hData = await hRes.json();
        state.backendStats = hData;
        document.getElementById("backendStatusText").textContent = "Worker Online";
        document.getElementById("metric1Label").textContent = "Runtime";
        document.getElementById("metric1Val").textContent = "CF Edge";
        document.getElementById("metric2Label").textContent = "Gemini Secret";
        document.getElementById("metric2Val").textContent = hData.hasGeminiSecret ? "Ready" : "Key Header";
        document.getElementById("footerHostInfo").textContent = "Cloudflare Worker • /api/chat active";
      }
    } catch (_) {
      document.getElementById("backendStatusText").textContent = "Standalone 3D";
    }
  }
  refreshTelemetry();
  setInterval(refreshTelemetry, 3000);

  // Quick Command / Chat Trigger
  document.getElementById("btnSendQuick").onclick = async () => {
    const val = document.getElementById("quickCmdInput").value.trim();
    if (!val) return;
    document.getElementById("quickCmdInput").value = "";
    // Try local PC Bridge /api/command first if available
    if (state.backendStats && state.backendStats.ws_port) {
      const r = await fetch("/api/command", {
        method: "POST",
        headers: { "Content-Type": "application/json" },
        body: JSON.stringify({ action: val.startsWith("http") ? "open_app" : "custom_exec", payload: val })
      });
      const j = await r.json();
      appendLog("[EXE] " + JSON.stringify(j));
      return;
    }
    // Otherwise test Worker /api/chat
    appendLog("[You] " + val);
    const res = await fetch("/api/chat", {
      method: "POST",
      headers: { "Content-Type": "application/json" },
      body: JSON.stringify({ prompt: val })
    });
    const j = await res.json();
    appendLog("[NOVA] " + (j.reply || j.error || "No response"));
  };

  function renderReportCards() {
    const el = document.getElementById("reportCards");
    const cards = [
      { k: "Active Workstations", v: "58 / 71 (82%)", s: "5 specialist agent bays" },
      { k: "Backend Mode", v: state.backendStats?.ws_port ? "Windows EXE + WS" : "Cloudflare Worker", s: state.backendStats?.os || "Global Edge" },
      { k: "Floor Density", v: "120 sq ft / desk", s: "22 acoustic & voice seats" },
      { k: "Routing Latency", v: "Nominal (<35ms)", s: "Live isometric sync" },
    ];
    el.innerHTML = cards.map(c =>
      '<div class="report-card"><div class="mini-k">' + c.k + '</div><div style="font-size:18px;font-weight:700;margin:4px 0;">' + c.v + '</div><div style="font-size:11.5px;color:var(--muted);">' + c.s + '</div></div>'
    ).join("");
  }

  document.getElementById("btnSendAi").onclick = async () => {
    const input = document.getElementById("aiPromptInput").value.trim();
    if (!input) return;
    const out = document.getElementById("aiOutputBox");
    out.textContent = "Querying /api/chat ...";
    try {
      const res = await fetch("/api/chat", {
        method: "POST",
        headers: { "Content-Type": "application/json" },
        body: JSON.stringify({ prompt: input })
      });
      const data = await res.json();
      out.textContent = data.reply || data.error || JSON.stringify(data, null, 2);
    } catch (err) {
      out.textContent = "Error: " + err.message;
    }
  };
})();
</script>
</body>
</html>`;
