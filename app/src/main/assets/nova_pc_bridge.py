import asyncio
from http.server import BaseHTTPRequestHandler, ThreadingHTTPServer
import json
import os
import platform
import shutil
import socket
import subprocess
import threading
import time
import urllib.error
import urllib.request
import webbrowser

import psutil
import pyautogui
import websockets

HOST = "0.0.0.0"
WS_PORT = 8765
HTTP_PORT = 8766

CONNECTED_CLIENTS = set()
RECENT_EVENTS = []
EVENTS_LOCK = threading.Lock()


def add_event(entry: str) -> None:
    stamp = time.strftime("%H:%M:%S")
    with EVENTS_LOCK:
        RECENT_EVENTS.append(f"[{stamp}] {entry}")
        if len(RECENT_EVENTS) > 40:
            del RECENT_EVENTS[:-40]


def get_local_ip() -> str:
    try:
        sock = socket.socket(socket.AF_INET, socket.SOCK_DGRAM)
        sock.connect(("8.8.8.8", 80))
        ip = sock.getsockname()[0]
        sock.close()
        return ip
    except Exception:
        return "127.0.0.1"


def collect_stats() -> dict:
    return {
        "status": "ok",
        "os": f"{platform.system()} {platform.release()}",
        "host": platform.node(),
        "lan_ip": get_local_ip(),
        "ws_port": WS_PORT,
        "http_port": HTTP_PORT,
        "cpu_percent": psutil.cpu_percent(interval=0.1),
        "memory_percent": psutil.virtual_memory().percent,
        "ws_clients": len(CONNECTED_CLIENTS),
        "recent_events": list(RECENT_EVENTS[-8:]),
    }


def open_studio_window() -> None:
    url = f"http://127.0.0.1:{HTTP_PORT}"
    if platform.system() == "Windows":
        candidates = [
            shutil.which("msedge"),
            shutil.which("chrome"),
            os.path.expandvars(r"%ProgramFiles(x86)%\Microsoft\Edge\Application\msedge.exe"),
            os.path.expandvars(r"%ProgramFiles%\Microsoft\Edge\Application\msedge.exe"),
            os.path.expandvars(r"%ProgramFiles%\Google\Chrome\Application\chrome.exe"),
        ]
        for exe in candidates:
            if exe and os.path.exists(exe):
                try:
                    subprocess.Popen([exe, f"--app={url}", "--window-size=1320,820"])
                    return
                except Exception:
                    pass
    try:
        webbrowser.open(url)
    except Exception:
        pass


def handle_command(data: dict) -> dict:
    action = str(data.get("action", "")).strip()
    payload = str(data.get("payload", "")).strip()
    add_event(f"CMD {action}: {payload or '-'}")

    if action == "system_stats":
        return collect_stats()

    if action == "launch_3d_studio":
        open_studio_window()
        return {"status": "ok", "studio_url": f"http://127.0.0.1:{HTTP_PORT}"}

    if action == "open_app":
        if payload.startswith(("http://", "https://")):
            webbrowser.open(payload)
            return {"status": "ok", "opened_url": payload}
        if platform.system() == "Windows":
            subprocess.Popen(f'start "" "{payload}"', shell=True)
        else:
            subprocess.Popen([payload])
        return {"status": "ok", "opened_app": payload}

    if action == "type_text":
        pyautogui.write(payload, interval=0.02)
        return {"status": "ok", "typed": payload}

    if action == "custom_exec":
        if payload.startswith(("http://", "https://")):
            webbrowser.open(payload)
            return {"status": "ok", "opened_url": payload}
        return {"status": "received", "echo": payload}

    return {"status": "unknown_action", "action": action}


STUDIO_3D_HTML = r"""<!DOCTYPE html>
<html lang="en">
<head>
<meta charset="UTF-8" />
<meta name="viewport" content="width=device-width, initial-scale=1.0" />
<title>NOVA HQ — 3D Isometric PC Bridge & Studio</title>
<style>
  :root {
    --bg: #f6f7f8;
    --surface: #ffffff;
    --border: #e4e7eb;
    --ink: #111827;
    --muted: #6b7280;
    --teal: #0f766e;
    --teal-soft: #e6f4f1;
    --shadow: 0 8px 24px rgba(15, 23, 42, 0.08);
  }
  * { box-sizing: border-box; }
  html, body {
    margin: 0; padding: 0; width: 100%; height: 100%;
    font-family: -apple-system, BlinkMacSystemFont, "Segoe UI", Roboto, sans-serif;
    color: var(--ink); background: var(--bg); overflow: hidden; user-select: none;
  }
  .app { display: flex; flex-direction: column; width: 100%; height: 100%; }
  .topbar {
    height: 52px; background: var(--surface); border-bottom: 1px solid var(--border);
    display: flex; align-items: center; justify-content: space-between; padding: 0 14px; gap: 10px; z-index: 20;
  }
  .brand-group { display: flex; align-items: center; gap: 8px; }
  .logo-badge {
    width: 28px; height: 28px; border-radius: 7px;
    background: linear-gradient(135deg, #0f766e, #14b8a6);
    color: #fff; font-weight: 800; font-size: 13px; display: grid; place-items: center;
  }
  .select-pill {
    display: inline-flex; align-items: center; gap: 6px;
    background: #fff; border: 1px solid var(--border); border-radius: 8px;
    padding: 6px 10px; font-size: 12.5px; font-weight: 600;
  }
  .select-pill select { border: none; background: transparent; font: inherit; color: inherit; outline: none; cursor: pointer; }
  .mode-tabs {
    display: inline-flex; background: #f3f4f6; border: 1px solid var(--border);
    border-radius: 10px; padding: 3px; gap: 2px;
  }
  .mode-tab {
    border: none; background: transparent; color: var(--muted);
    font-size: 12.5px; font-weight: 600; padding: 6px 12px; border-radius: 7px; cursor: pointer;
  }
  .mode-tab.active { background: #fff; color: var(--ink); box-shadow: 0 1px 3px rgba(0,0,0,.08); }
  .top-actions { display: flex; align-items: center; gap: 8px; }
  .icon-btn {
    width: 32px; height: 32px; border-radius: 8px; border: 1px solid var(--border);
    background: #fff; cursor: pointer; display: grid; place-items: center; font-size: 14px;
  }
  .status-pill {
    display: inline-flex; align-items: center; gap: 6px; padding: 6px 10px;
    border-radius: 999px; font-size: 12px; font-weight: 600;
    background: var(--teal-soft); color: var(--teal); border: 1px solid #99f6e4;
  }
  .dot { width: 7px; height: 7px; border-radius: 50%; background: currentColor; }
  .primary-btn {
    background: #ea580c; color: #fff; border: none; border-radius: 8px;
    padding: 7px 12px; font-size: 12.5px; font-weight: 600; cursor: pointer;
  }
  .workspace { flex: 1; display: flex; min-height: 0; position: relative; }
  .sidebar {
    width: 300px; background: var(--surface); border-right: 1px solid var(--border);
    display: flex; flex-direction: column; min-height: 0; z-index: 15; transition: margin-left .2s ease;
  }
  .sidebar.collapsed { margin-left: -300px; }
  .side-section { padding: 12px 14px; border-bottom: 1px solid var(--border); }
  .side-label {
    font-size: 10.5px; font-weight: 700; letter-spacing: .07em;
    color: var(--muted); text-transform: uppercase; margin-bottom: 8px;
  }
  .scenario-card {
    border: 1px solid var(--border); border-radius: 10px; padding: 9px 11px;
    margin-bottom: 7px; cursor: pointer; display: flex; align-items: center; gap: 10px; background: #fff;
  }
  .scenario-card.active { border-color: var(--teal); background: var(--teal-soft); }
  .radio-ring {
    width: 16px; height: 16px; border-radius: 50%; border: 2px solid #9ca3af;
    display: grid; place-items: center; flex-shrink: 0;
  }
  .scenario-card.active .radio-ring { border-color: var(--teal); }
  .scenario-card.active .radio-ring::after {
    content: ""; width: 8px; height: 8px; border-radius: 50%; background: var(--teal);
  }
  .scenario-title { font-size: 13px; font-weight: 600; }
  .scenario-sub { font-size: 11.5px; color: var(--muted); margin-top: 1px; }
  .dup-btn, .csv-btn {
    width: 100%; border: 1px solid var(--border); background: #fff; border-radius: 8px;
    padding: 8px 10px; font-size: 12px; font-weight: 600; cursor: pointer; color: var(--ink);
  }
  .kpi-row { display: grid; grid-template-columns: repeat(3, 1fr); gap: 8px; margin-top: 8px; }
  .kpi-num { font-size: 20px; font-weight: 700; line-height: 1.1; }
  .kpi-cap { font-size: 11px; color: var(--muted); margin-top: 2px; }
  .roster-list { flex: 1; overflow-y: auto; padding: 8px 10px; }
  .roster-item {
    display: flex; align-items: center; justify-content: space-between;
    padding: 7px 8px; border-radius: 9px; cursor: pointer; gap: 8px; border: 1px solid transparent;
  }
  .roster-item:hover { background: #f3f4f6; }
  .roster-item.selected { background: var(--teal-soft); border-color: #99f6e4; }
  .avatar {
    width: 26px; height: 26px; border-radius: 50%; color: #fff;
    font-size: 10.5px; font-weight: 700; display: grid; place-items: center; flex-shrink: 0;
  }
  .roster-name { font-size: 12.5px; font-weight: 500; white-space: nowrap; overflow: hidden; text-overflow: ellipsis; }
  .move-tag {
    font-size: 10.5px; font-family: ui-monospace, monospace; background: #f3f4f6;
    border: 1px solid var(--border); border-radius: 6px; padding: 2px 6px; white-space: nowrap;
  }
  .move-tag.new { color: var(--teal); background: var(--teal-soft); border-color: #99f6e4; }
  .side-footer { padding: 10px 14px; border-top: 1px solid var(--border); background: #fff; }
  .stage-wrap {
    flex: 1; position: relative; overflow: hidden;
    background: linear-gradient(180deg, #dde6e3 0%, #2b675c 24%, #245e54 100%);
  }
  canvas#isoCanvas { width: 100%; height: 100%; display: block; cursor: grab; }
  canvas#isoCanvas:active { cursor: grabbing; }
  .collapse-tab {
    position: absolute; left: 10px; top: 50%; transform: translateY(-50%);
    width: 26px; height: 42px; border-radius: 8px; background: rgba(255,255,255,0.95);
    border: 1px solid var(--border); box-shadow: var(--shadow); cursor: pointer;
    display: grid; place-items: center; font-weight: 700; z-index: 12;
  }
  .hud-bottom-left { position: absolute; left: 16px; bottom: 16px; display: flex; gap: 8px; z-index: 12; }
  .hud-bottom-right { position: absolute; right: 16px; bottom: 16px; z-index: 12; }
  .hud-pill {
    background: rgba(255,255,255,0.96); border: 1px solid var(--border);
    border-radius: 11px; padding: 4px; box-shadow: var(--shadow); display: inline-flex; gap: 2px;
  }
  .seg-btn {
    border: none; background: transparent; padding: 6px 11px; border-radius: 8px;
    font-size: 12.5px; font-weight: 600; color: var(--muted); cursor: pointer;
  }
  .seg-btn.active { background: var(--teal-soft); color: var(--teal); }
  .cam-btn {
    width: 32px; height: 32px; border: none; background: transparent;
    border-radius: 8px; font-size: 15px; font-weight: 700; cursor: pointer;
  }
  .inspector-card {
    position: absolute; top: 14px; right: 14px; width: 310px;
    background: rgba(255,255,255,0.97); border: 1px solid var(--border);
    border-radius: 14px; box-shadow: var(--shadow); padding: 13px; z-index: 14;
  }
  .inspector-head { display: flex; justify-content: space-between; align-items: center; margin-bottom: 8px; }
  .inspector-title { font-size: 13.5px; font-weight: 700; }
  .badge-chip {
    font-size: 11px; font-weight: 600; padding: 2px 8px; border-radius: 999px;
    background: var(--teal-soft); color: var(--teal);
  }
  .mini-grid { display: grid; grid-template-columns: 1fr 1fr; gap: 8px; margin: 8px 0; }
  .mini-box { background: #f8fafc; border: 1px solid var(--border); border-radius: 9px; padding: 7px 9px; }
  .mini-k { font-size: 10.5px; color: var(--muted); }
  .mini-v { font-size: 14px; font-weight: 700; margin-top: 2px; }
  .cmd-row { display: flex; gap: 6px; margin-top: 8px; }
  .cmd-input {
    flex: 1; border: 1px solid var(--border); border-radius: 8px;
    padding: 6px 9px; font-size: 12px; outline: none; min-width: 0;
  }
  .cmd-btn {
    border: none; background: var(--teal); color: #fff; border-radius: 8px;
    padding: 6px 10px; font-size: 12px; font-weight: 600; cursor: pointer;
  }
  .cmd-log {
    margin-top: 8px; max-height: 98px; overflow-y: auto; font-family: ui-monospace, monospace;
    font-size: 11px; line-height: 1.4; background: #0f172a; color: #e2e8f0; border-radius: 8px; padding: 7px 9px;
  }
  .view-popover {
    position: absolute; left: 16px; bottom: 64px; width: 220px; background: #fff;
    border: 1px solid var(--border); border-radius: 12px; box-shadow: var(--shadow);
    padding: 10px 12px; z-index: 16; display: none;
  }
  .view-popover.open { display: block; }
  .toggle-row { display: flex; align-items: center; justify-content: space-between; padding: 5px 0; font-size: 12.5px; }
  .report-overlay {
    position: absolute; inset: 16px; background: rgba(255,255,255,0.97);
    border: 1px solid var(--border); border-radius: 16px; box-shadow: var(--shadow);
    z-index: 18; padding: 18px; display: none; flex-direction: column; gap: 14px; overflow-y: auto;
  }
  .report-overlay.open { display: flex; }
  .report-cards { display: grid; grid-template-columns: repeat(auto-fit, minmax(175px, 1fr)); gap: 12px; }
  .report-card { background: #f8fafc; border: 1px solid var(--border); border-radius: 12px; padding: 12px; }
  .statusbar {
    height: 34px; background: var(--surface); border-top: 1px solid var(--border);
    display: flex; align-items: center; justify-content: space-between; padding: 0 14px; font-size: 12px; color: var(--muted);
  }
  .statusbar strong { color: var(--ink); }
  .metrics-line { display: flex; align-items: center; gap: 14px; white-space: nowrap; overflow: hidden; }
</style>
</head>
<body>
<div class="app">
  <header class="topbar">
    <div class="brand-group">
      <div class="logo-badge">N</div>
      <div class="select-pill">NOVA HQ • PC Bridge 3D</div>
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
      <button class="icon-btn" id="btnUndo" title="Reset Camera">↺</button>
      <div class="status-pill"><span class="dot"></span><span id="backendStatusText">PC EXE Online</span></div>
      <button class="primary-btn" id="btnQuickStats">⚡ Sys Stats</button>
    </div>
  </header>

  <div class="workspace">
    <aside class="sidebar" id="sidebar">
      <div class="side-section">
        <div class="side-label">Scenarios</div>
        <div class="scenario-card" data-scenario="today">
          <div class="radio-ring"></div>
          <div><div class="scenario-title">Today — Live Ops</div><div class="scenario-sub">53 workstations active</div></div>
        </div>
        <div class="scenario-card active" data-scenario="reshuffle">
          <div class="radio-ring"></div>
          <div><div class="scenario-title">Peak Reshuffle</div><div class="scenario-sub">58 workstations active</div></div>
        </div>
        <button class="dup-btn" id="btnDuplicateScenario">❐ Duplicate scenario snapshot</button>
      </div>

      <div class="side-section">
        <div class="side-label">Moves & Routing</div>
        <div style="font-size:12px;color:var(--muted);">From <strong>Today</strong> → <strong>Peak Reshuffle</strong></div>
        <div class="kpi-row">
          <div><div class="kpi-num" id="kpiMoves">14</div><div class="kpi-cap">move desks</div></div>
          <div><div class="kpi-num" id="kpiNew">5</div><div class="kpi-cap">new bridges</div></div>
          <div><div class="kpi-num" id="kpiStay">39</div><div class="kpi-cap">stay put</div></div>
        </div>
      </div>

      <div class="roster-list" id="rosterList"></div>

      <div class="side-footer">
        <button class="csv-btn" id="btnExportCsv">↓ Download move list (CSV)</button>
      </div>
    </aside>

    <main class="stage-wrap">
      <button class="collapse-tab" id="btnToggleSidebar">‹</button>
      <canvas id="isoCanvas"></canvas>

      <div class="inspector-card">
        <div class="inspector-head">
          <div class="inspector-title" id="inspTitle">SysLink • Windows EXE</div>
          <span class="badge-chip" id="inspBadge">WS :8765</span>
        </div>
        <div style="font-size:12px;color:var(--muted);" id="inspDesc">
          Run apps, type text, or inspect live PC telemetry directly from this 3D studio.
        </div>
        <div class="mini-grid">
          <div class="mini-box"><div class="mini-k">PC CPU Load</div><div class="mini-v" id="metric1Val">--%</div></div>
          <div class="mini-box"><div class="mini-k">RAM • Android WS</div><div class="mini-v" id="metric2Val">--%</div></div>
        </div>
        <div class="cmd-row">
          <input class="cmd-input" id="quickCmdInput" placeholder="App name (notepad / https://...)" />
          <button class="cmd-btn" id="btnSendQuick">Open</button>
        </div>
        <div class="cmd-log" id="cmdLog">[NOVA EXE] WebSocket :8765 & 3D Studio :8766 active.</div>
      </div>

      <div class="view-popover" id="viewPopover">
        <div class="side-label" style="margin-bottom:6px;">3D Viewport Layers</div>
        <label class="toggle-row"><span>Zone Labels</span><input type="checkbox" id="chkLabels" checked /></label>
        <label class="toggle-row"><span>3D Move Arcs</span><input type="checkbox" id="chkArcs" checked /></label>
        <label class="toggle-row"><span>Cutaway Walls</span><input type="checkbox" id="chkWalls" checked /></label>
        <label class="toggle-row"><span>Blueprint Grid</span><input type="checkbox" id="chkGrid" checked /></label>
      </div>

      <div class="hud-bottom-left">
        <div class="hud-pill">
          <button class="seg-btn" id="btnView2D">▦ 2D</button>
          <button class="seg-btn active" id="btnView3D">❖ 3D</button>
        </div>
        <div class="hud-pill"><button class="seg-btn" id="btnViewOpts">👁 View</button></div>
      </div>

      <div class="hud-bottom-right">
        <div class="hud-pill">
          <button class="cam-btn" id="btnRotL">↺</button>
          <button class="cam-btn" id="btnRotR">↻</button>
          <button class="cam-btn" id="btnZoomOut">−</button>
          <button class="cam-btn" id="btnZoomIn">+</button>
          <button class="cam-btn" id="btnFit">⛶</button>
        </div>
      </div>

      <div class="report-overlay" id="reportOverlay">
        <div style="display:flex;justify-content:space-between;align-items:center;">
          <div>
            <h2 style="margin:0;font-size:18px;">NOVA Windows EXE Telemetry & Control</h2>
            <div style="font-size:12.5px;color:var(--muted);">Live hardware metrics and Android WebSocket bridge status</div>
          </div>
          <button class="cmd-btn" id="btnCloseReport">Back to 3D View</button>
        </div>
        <div class="report-cards" id="reportCards"></div>
      </div>
    </main>
  </div>

  <footer class="statusbar">
    <div class="metrics-line">
      <span><strong>58</strong> of <strong>71</strong> desks taken</span>
      <span><strong>1</strong> standby node</span>
      <span><strong>22</strong> meeting seats</span>
      <span><strong>120 sq ft</strong> per desk</span>
    </div>
    <div style="display:flex;align-items:center;gap:12px;">
      <span id="footerHostInfo">Initializing LAN IP...</span>
      <span style="color:#d97706;font-weight:600;">⚠ Bridge Nominal</span>
    </div>
  </footer>
</div>

<script>
(() => {
  const canvas = document.getElementById("isoCanvas");
  const ctx = canvas.getContext("2d");
  const state = {
    mode: "moves", scenario: "reshuffle", is3D: true,
    rotAngle: 0, targetRotAngle: 0, zoom: 1.0, panX: 0, panY: 0,
    dragging: false, moved: false, lastMouse: { x: 0, y: 0 },
    selectedId: null, showLabels: true, showArcs: true, showWalls: true, showGrid: true, t: 0, stats: null
  };
  const FLOOR_W = 24, FLOOR_H = 16;
  const ZONES = [
    { id: "devbot", name: "Engineering • DevBot", count: "24/24", x: 0.4, y: 0.4, w: 7.4, h: 10.6, color: "#ef4444", floor: "#d7b48a", tint: "rgba(239,68,68,0.10)", role: "Coding & Dev Agent" },
    { id: "quant", name: "Product • QuantAlpha", count: "4/4", x: 8.0, y: 0.4, w: 3.8, h: 4.5, color: "#3b82f6", floor: "#d7b48a", tint: "rgba(59,130,246,0.12)", role: "Advance Pro Trader" },
    { id: "droppulse", name: "Design • DropPulse", count: "3/3", x: 8.0, y: 5.1, w: 3.8, h: 3.1, color: "#f97316", floor: "#d7b48a", tint: "rgba(249,115,22,0.12)", role: "Dropship & Ad Studio" },
    { id: "cloudops", name: "Data • CloudOps", count: "4/4", x: 12.0, y: 0.4, w: 3.4, h: 3.9, color: "#22c55e", floor: "#d7b48a", tint: "rgba(34,197,94,0.12)", role: "Cloudflare & cPanel Monitor" },
    { id: "syslink", name: "SysLink • PC EXE", count: "10/12", x: 12.0, y: 4.5, w: 3.6, h: 6.5, color: "#ec4899", floor: "#d7b48a", tint: "rgba(236,72,153,0.11)", role: "Windows Bridge Port 8765" },
    { id: "kitchen", name: "Kitchen & café", count: "947 sq ft", x: 15.8, y: 0.4, w: 7.8, h: 5.4, color: "#64748b", floor: "#d5d8da", tint: null, role: "Breakout café lounge" },
    { id: "reception", name: "Reception", count: "Core Entry", x: 16.2, y: 6.0, w: 4.2, h: 4.4, color: "#eab308", floor: "#d5d8da", tint: null, role: "NOVA Voice Lock Gate" },
    { id: "lounge", name: "Library lounge", count: "869 sq ft", x: 0.4, y: 11.2, w: 7.4, h: 4.4, color: "#f97316", floor: "#cfa97d", tint: null, role: "Voice Lab & Reading Lounge" },
    { id: "quiet", name: "Quiet room", count: "Voice Lock", x: 8.0, y: 11.2, w: 3.8, h: 4.4, color: "#14b8a6", floor: "#cfd5d8", tint: null, role: "Biometric Acoustic Bay" },
    { id: "dolores", name: "Dolores • API", count: "6 seats", x: 12.0, y: 11.2, w: 3.8, h: 4.4, color: "#0ea5e9", floor: "#c9d2d8", tint: null, role: "Gemini Worker Room" },
    { id: "presidio", name: "Presidio • WS", count: "8 seats", x: 16.0, y: 11.2, w: 3.8, h: 4.4, color: "#8b5cf6", floor: "#c9d2d8", tint: null, role: "WebSocket Telemetry Bay" },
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
  const DESKS = [];
  for (let r = 0; r < 4; r++) for (let c = 0; c < 3; c++) DESKS.push({ x: 1.4 + c * 2.1, y: 1.4 + r * 2.3, color: "#ef4444" });
  for (let r = 0; r < 2; r++) for (let c = 0; c < 2; c++) {
    DESKS.push({ x: 8.8 + c * 1.8, y: 1.4 + r * 1.8, color: "#3b82f6" });
    DESKS.push({ x: 8.8 + c * 1.8, y: 5.8 + r * 1.3, color: "#f97316" });
    DESKS.push({ x: 12.7 + c * 1.6, y: 1.2 + r * 1.6, color: "#22c55e" });
  }
  for (let r = 0; r < 3; r++) for (let c = 0; c < 2; c++) DESKS.push({ x: 12.8 + c * 1.7, y: 5.3 + r * 1.9, color: "#ec4899" });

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
    const cx = wx - FLOOR_W / 2, cy = wy - FLOOR_H / 2;
    const ca = Math.cos(state.rotAngle), sa = Math.sin(state.rotAngle);
    const rx = cx * ca - cy * sa, ry = cx * sa + cy * ca;
    const w = canvas.clientWidth, h = canvas.clientHeight;
    const scale = Math.min(w, h) / 28 * state.zoom;
    if (!state.is3D) {
      return { x: w * 0.5 + state.panX + rx * scale * 1.08, y: h * 0.52 + state.panY + ry * scale * 1.08, depth: ry };
    }
    return { x: w * 0.5 + state.panX + (rx - ry) * 0.866 * scale, y: h * 0.54 + state.panY + ((rx + ry) * 0.46 - wz * 0.92) * scale, depth: rx + ry };
  }
  function drawPoly(pts, fill, stroke = null, lw = 1) {
    ctx.beginPath(); ctx.moveTo(pts[0].x, pts[0].y);
    for (let i = 1; i < pts.length; i++) ctx.lineTo(pts[i].x, pts[i].y);
    ctx.closePath();
    if (fill) { ctx.fillStyle = fill; ctx.fill(); }
    if (stroke) { ctx.strokeStyle = stroke; ctx.lineWidth = lw; ctx.stroke(); }
  }
  function drawBox(x, y, z, w, h, dz, topCol, leftCol, rightCol, strokeCol = "rgba(15,23,42,0.16)") {
    const p000 = project(x, y, z), p100 = project(x + w, y, z), p110 = project(x + w, y + h, z), p010 = project(x, y + h, z);
    const p001 = project(x, y, z + dz), p101 = project(x + w, y, z + dz), p111 = project(x + w, y + h, z + dz), p011 = project(x, y + h, z + dz);
    const faces = [
      { pts: [p010, p110, p111, p011], col: leftCol, d: (p010.depth + p110.depth) * 0.5 },
      { pts: [p100, p110, p111, p101], col: rightCol, d: (p100.depth + p110.depth) * 0.5 },
      { pts: [p000, p100, p101, p001], col: rightCol, d: (p000.depth + p100.depth) * 0.5 },
      { pts: [p000, p010, p011, p001], col: leftCol, d: (p000.depth + p010.depth) * 0.5 },
    ].sort((a, b) => a.d - b.d);
    drawPoly(faces[2].pts, faces[2].col, strokeCol, 0.7);
    drawPoly(faces[3].pts, faces[3].col, strokeCol, 0.7);
    drawPoly([p001, p101, p111, p011], topCol, strokeCol, 0.8);
  }
  function render() {
    const w = canvas.clientWidth, h = canvas.clientHeight;
    ctx.clearRect(0, 0, w, h);
    state.rotAngle += (state.targetRotAngle - state.rotAngle) * 0.16;
    state.t += 0.016;
    if (state.showGrid) {
      for (let i = -14; i <= 38; i++) {
        const maj = i % 4 === 0;
        ctx.strokeStyle = maj ? "rgba(180,235,220,0.22)" : "rgba(180,235,220,0.09)";
        ctx.lineWidth = maj ? 1.2 : 0.7;
        let a = project(i, -14, -0.35), b = project(i, 38, -0.35);
        ctx.beginPath(); ctx.moveTo(a.x, a.y); ctx.lineTo(b.x, b.y); ctx.stroke();
        a = project(-14, i, -0.35); b = project(38, i, -0.35);
        ctx.beginPath(); ctx.moveTo(a.x, a.y); ctx.lineTo(b.x, b.y); ctx.stroke();
      }
    }
    if (state.is3D) drawPoly([project(-0.2,-0.2,-0.42), project(FLOOR_W+0.5,-0.2,-0.42), project(FLOOR_W+0.5,FLOOR_H+0.5,-0.42), project(-0.2,FLOOR_H+0.5,-0.42)], "rgba(6,26,22,0.42)");
    drawBox(0, 0, -0.35, FLOOR_W, FLOOR_H, 0.35, "#e2ddd0", "#b8b09c", "#9e9682", "rgba(0,0,0,0.2)");
    for (const z of ZONES) {
      const pts = [project(z.x,z.y,0.01), project(z.x+z.w,z.y,0.01), project(z.x+z.w,z.y+z.h,0.01), project(z.x,z.y+z.h,0.01)];
      const sel = state.selectedId === z.id;
      drawPoly(pts, z.floor, sel ? "#0f766e" : "rgba(0,0,0,0.08)", sel ? 2.5 : 0.8);
      if (z.tint) drawPoly(pts, z.tint);
    }
    if (state.showWalls) {
      const wallH = state.is3D ? 1.55 : 0.18, t = 0.22;
      const segs = [
        { x: 0, y: 0, w: FLOOR_W, h: t, glass: false }, { x: 0, y: 0, w: t, h: FLOOR_H, glass: false },
        { x: FLOOR_W - t, y: 0, w: t, h: FLOOR_H, glass: false }, { x: 0, y: FLOOR_H - t, w: FLOOR_W, h: t, glass: false },
        { x: 0.2, y: 11.0, w: 11.6, h: 0.14, glass: false }, { x: 11.8, y: 11.0, w: 11.8, h: 0.12, glass: true },
        { x: 7.8, y: 11.1, w: 0.14, h: 4.7, glass: false }, { x: 11.8, y: 11.1, w: 0.12, h: 4.7, glass: true },
        { x: 15.8, y: 11.1, w: 0.12, h: 4.7, glass: true }, { x: 19.8, y: 11.1, w: 0.12, h: 4.7, glass: true },
        { x: 15.6, y: 0.2, w: 0.14, h: 5.7, glass: false }
      ].sort((a,b) => project(a.x+a.w/2,a.y+a.h/2,0).depth - project(b.x+b.w/2,b.y+b.h/2,0).depth);
      for (const s of segs) {
        if (s.glass) drawBox(s.x,s.y,0,s.w,s.h,wallH*0.92,"rgba(191,235,229,0.72)","rgba(125,200,190,0.45)","rgba(95,175,165,0.52)","rgba(51,65,85,0.45)");
        else drawBox(s.x,s.y,0,s.w,s.h,wallH,"#f4f0e6","#dcd6c8","#c7c0b0","rgba(71,85,105,0.28)");
      }
    }
    const items = [];
    DESKS.forEach((d, idx) => items.push({
      depth: project(d.x + 0.5, d.y + 0.4, 0).depth,
      draw: () => {
        drawBox(d.x, d.y, 0.42, 1.25, 0.65, 0.08, "#f3e5d0", "#d4b48c", "#bc9b74");
        drawBox(d.x + 0.36, d.y + 0.14, 0.50, 0.52, 0.08, 0.34, "#1e293b", "#0f172a", "#38bdf8");
        if (state.scenario === "reshuffle" || idx % 5 !== 0) {
          drawBox(d.x + 0.48, d.y + 0.74, 0.43, 0.26, 0.24, 0.32, d.color, d.color, d.color);
          const head = project(d.x + 0.61, d.y + 0.86, 0.88);
          ctx.beginPath(); ctx.arc(head.x, head.y, 4.2 * state.zoom, 0, Math.PI * 2);
          ctx.fillStyle = "#f5d0b5"; ctx.fill();
        }
      }
    }));
    items.push({ depth: project(3.5,13.3,0).depth, draw: () => {
      drawPoly([project(1.5,12.1,0.02),project(6,12.1,0.02),project(6,14.8,0.02),project(1.5,14.8,0.02)], "#e5a97c");
      drawBox(2.2,12.6,0,2.2,0.72,0.42,"#ea580c","#c2410c","#9a3412");
    }});
    items.push({ depth: project(19,2.8,0).depth, draw: () => {
      drawBox(16.5,0.8,0,5.8,0.85,0.65,"#f8fafc","#cbd5e1","#94a3b8");
      drawBox(17.5,2.8,0,1.5,1.5,0.45,"#e2c799","#c7a97b","#ad8f63");
      drawBox(20.4,2.8,0,1.5,1.5,0.45,"#e2c799","#c7a97b","#ad8f63");
    }});
    items.push({ depth: project(18,7.6,0).depth, draw: () => drawBox(17.1,7.1,0,2.3,0.85,0.72,"#f1f5f9","#d97706","#b45309") });
    [13.8,17.8,21.8].forEach((cx,i) => items.push({ depth: project(cx,13.3,0).depth, draw: () => {
      drawBox(cx-0.9,12.4,0,1.8,2.0,0.48,"#e5e7eb","#cbd5e1","#94a3b8");
      if (i===2) drawBox(cx+0.6,11.6,0,0.7,0.7,1.25,"#1e293b","#0f172a","#0ea5e9");
    }}));
    items.sort((a, b) => a.depth - b.depth).forEach(it => it.draw());

    if (state.showArcs && (state.mode === "moves" || state.mode === "seating")) {
      ROSTER.forEach((m, idx) => {
        const p0 = project(m.fx, m.fy, 0.45), p1 = project(m.tx, m.ty, 0.55);
        const peak = project((m.fx + m.tx) * 0.5, (m.fy + m.ty) * 0.5, 3.2 + (idx % 3) * 0.75);
        const sel = state.selectedId === m.id;
        ctx.save();
        ctx.beginPath(); ctx.moveTo(p0.x, p0.y); ctx.quadraticCurveTo(peak.x, peak.y, p1.x, p1.y);
        ctx.strokeStyle = sel ? "#0ea5e9" : "rgba(244,114,128,0.72)";
        ctx.lineWidth = sel ? 3 : 1.7; ctx.setLineDash([6,4]); ctx.lineDashOffset = -state.t * 28; ctx.stroke();
        const u = ((state.t * 0.42 + idx * 0.11) % 1);
        const bx = (1-u)*(1-u)*p0.x + 2*(1-u)*u*peak.x + u*u*p1.x;
        const by = (1-u)*(1-u)*p0.y + 2*(1-u)*u*peak.y + u*u*p1.y;
        ctx.setLineDash([]); ctx.beginPath(); ctx.arc(bx, by, sel ? 5 : 3.2, 0, Math.PI * 2);
        ctx.fillStyle = sel ? "#38bdf8" : "#fda4af"; ctx.fill();
        ctx.restore();
      });
    }
    if (state.showLabels) {
      ctx.save();
      ctx.font = "600 11.5px -apple-system, BlinkMacSystemFont, Segoe UI, sans-serif";
      for (const z of ZONES) {
        const p = project(z.x + z.w * 0.5, z.y + z.h * 0.5, state.is3D ? 1.85 : 0.25);
        const text = z.name + "  " + z.count;
        const pw = ctx.measureText(text).width + 26, ph = 24, rx = p.x - pw * 0.5, ry = p.y - ph * 0.5;
        ctx.shadowColor = "rgba(15,23,42,0.16)"; ctx.shadowBlur = 8; ctx.shadowOffsetY = 2;
        ctx.fillStyle = state.selectedId === z.id ? "#ecfdf5" : "rgba(255,255,255,0.96)";
        ctx.beginPath(); ctx.roundRect(rx, ry, pw, ph, 999); ctx.fill();
        ctx.shadowBlur = 0; ctx.strokeStyle = state.selectedId === z.id ? "#0f766e" : "rgba(15,23,42,0.10)"; ctx.stroke();
        ctx.beginPath(); ctx.arc(rx + 11, ry + ph * 0.5, 4, 0, Math.PI * 2); ctx.fillStyle = z.color; ctx.fill();
        ctx.fillStyle = "#111827"; ctx.textBaseline = "middle"; ctx.fillText(text, rx + 20, ry + ph * 0.5 + 0.5);
        z._screen = { x: rx, y: ry, w: pw, h: ph };
      }
      ctx.restore();
    }
    requestAnimationFrame(render);
  }
  requestAnimationFrame(render);

  const rosterEl = document.getElementById("rosterList");
  function renderRoster() {
    rosterEl.innerHTML = "";
    ROSTER.forEach(item => {
      const row = document.createElement("div");
      row.className = "roster-item" + (state.selectedId === item.id ? " selected" : "");
      row.innerHTML = '<div style="display:flex;align-items:center;gap:8px;min-width:0;"><div class="avatar" style="background:' + item.color + '">' + item.init + '</div><div class="roster-name">' + item.name + '</div></div><span class="move-tag ' + (item.from === "new" ? "new" : "") + '">' + item.from + ' › ' + item.to + '</span>';
      row.onclick = () => {
        state.selectedId = item.id;
        document.getElementById("inspTitle").textContent = item.name;
        document.getElementById("inspBadge").textContent = item.from + " → " + item.to;
        document.getElementById("inspDesc").textContent = "Bay: " + item.zone.toUpperCase();
        renderRoster();
      };
      rosterEl.appendChild(row);
    });
  }
  renderRoster();

  canvas.addEventListener("mousedown", e => { state.dragging = true; state.moved = false; state.lastMouse = { x: e.clientX, y: e.clientY }; });
  window.addEventListener("mousemove", e => {
    if (!state.dragging) return;
    const dx = e.clientX - state.lastMouse.x, dy = e.clientY - state.lastMouse.y;
    if (Math.abs(dx) > 2 || Math.abs(dy) > 2) state.moved = true;
    state.panX += dx; state.panY += dy; state.lastMouse = { x: e.clientX, y: e.clientY };
  });
  window.addEventListener("mouseup", e => {
    if (state.dragging && !state.moved) {
      const r = canvas.getBoundingClientRect(), mx = e.clientX - r.left, my = e.clientY - r.top;
      for (const z of ZONES) {
        if (z._screen && mx >= z._screen.x && mx <= z._screen.x + z._screen.w && my >= z._screen.y && my <= z._screen.y + z._screen.h) {
          state.selectedId = z.id;
          document.getElementById("inspTitle").textContent = z.name;
          document.getElementById("inspBadge").textContent = z.count;
          document.getElementById("inspDesc").textContent = z.role;
          renderRoster();
          break;
        }
      }
    }
    state.dragging = false;
  });
  canvas.addEventListener("wheel", e => { e.preventDefault(); state.zoom = Math.max(0.55, Math.min(2.2, state.zoom * (e.deltaY < 0 ? 1.08 : 0.92))); }, { passive: false });

  document.getElementById("btnView2D").onclick = () => { state.is3D = false; btnView2D.classList.add("active"); btnView3D.classList.remove("active"); };
  document.getElementById("btnView3D").onclick = () => { state.is3D = true; btnView3D.classList.add("active"); btnView2D.classList.remove("active"); };
  document.getElementById("btnRotL").onclick = () => { state.targetRotAngle -= Math.PI / 2; };
  document.getElementById("btnRotR").onclick = () => { state.targetRotAngle += Math.PI / 2; };
  document.getElementById("btnUndo").onclick = () => { state.targetRotAngle = 0; state.panX = 0; state.panY = 0; state.zoom = 1; };
  document.getElementById("btnZoomIn").onclick = () => { state.zoom = Math.min(2.2, state.zoom * 1.15); };
  document.getElementById("btnZoomOut").onclick = () => { state.zoom = Math.max(0.55, state.zoom * 0.87); };
  document.getElementById("btnFit").onclick = () => { state.panX = 0; state.panY = 0; state.zoom = 1; };
  document.getElementById("btnToggleSidebar").onclick = () => {
    const sb = document.getElementById("sidebar"); sb.classList.toggle("collapsed");
    document.getElementById("btnToggleSidebar").textContent = sb.classList.contains("collapsed") ? "›" : "‹";
  };
  document.getElementById("btnViewOpts").onclick = () => document.getElementById("viewPopover").classList.toggle("open");
  document.getElementById("chkLabels").onchange = e => state.showLabels = e.target.checked;
  document.getElementById("chkArcs").onchange = e => state.showArcs = e.target.checked;
  document.getElementById("chkWalls").onchange = e => state.showWalls = e.target.checked;
  document.getElementById("chkGrid").onchange = e => state.showGrid = e.target.checked;

  document.querySelectorAll(".mode-tab").forEach(btn => {
    btn.onclick = () => {
      document.querySelectorAll(".mode-tab").forEach(b => b.classList.remove("active"));
      btn.classList.add("active"); state.mode = btn.dataset.mode;
      document.getElementById("reportOverlay").classList.toggle("open", state.mode === "report");
      if (state.mode === "report" && state.stats) renderReportCards(state.stats);
    };
  });
  document.getElementById("btnCloseReport").onclick = () => document.querySelector('.mode-tab[data-mode="moves"]').click();
  function setScenario(sc) {
    state.scenario = sc; document.getElementById("scenarioTopSelect").value = sc;
    document.querySelectorAll(".scenario-card").forEach(c => c.classList.toggle("active", c.dataset.scenario === sc));
    document.getElementById("kpiMoves").textContent = sc === "reshuffle" ? "14" : "4";
    document.getElementById("kpiNew").textContent = sc === "reshuffle" ? "5" : "1";
    document.getElementById("kpiStay").textContent = sc === "reshuffle" ? "39" : "48";
  }
  document.querySelectorAll(".scenario-card").forEach(c => c.onclick = () => setScenario(c.dataset.scenario));
  document.getElementById("scenarioTopSelect").onchange = e => setScenario(e.target.value);
  document.getElementById("btnExportCsv").onclick = () => {
    const rows = ["Name,From,To,Zone"].concat(ROSTER.map(r => '"' + r.name + '",' + r.from + "," + r.to + "," + r.zone));
    const a = document.createElement("a");
    a.href = URL.createObjectURL(new Blob([rows.join("\n")], { type: "text/csv" }));
    a.download = "nova_pc_bridge_" + state.scenario + ".csv"; a.click();
  };

  function renderReportCards(s) {
    document.getElementById("reportCards").innerHTML = [
      { k: "Host OS", v: s.os || "Windows", s: s.host || "Local PC" },
      { k: "CPU Usage", v: (s.cpu_percent ?? 0) + "%", s: "Live psutil probe" },
      { k: "Memory Usage", v: (s.memory_percent ?? 0) + "%", s: "Active RAM load" },
      { k: "Android Bridge", v: (s.ws_clients ?? 0) + " connected", s: "ws://" + s.lan_ip + ":" + s.ws_port }
    ].map(c => '<div class="report-card"><div class="mini-k">' + c.k + '</div><div style="font-size:18px;font-weight:700;margin:4px 0;">' + c.v + '</div><div style="font-size:11.5px;color:var(--muted);">' + c.s + '</div></div>').join("");
  }

  async function refreshStats() {
    try {
      const r = await fetch("/api/stats");
      if (!r.ok) return;
      const s = await r.json();
      state.stats = s;
      document.getElementById("metric1Val").textContent = s.cpu_percent + "%";
      document.getElementById("metric2Val").textContent = s.memory_percent + "% • " + s.ws_clients + " WS";
      document.getElementById("footerHostInfo").textContent = s.os + " • ws://" + s.lan_ip + ":" + s.ws_port + " • http://" + s.lan_ip + ":" + s.http_port;
      if (s.recent_events && s.recent_events.length) {
        const box = document.getElementById("cmdLog");
        box.textContent = s.recent_events.join("\n");
        box.scrollTop = box.scrollHeight;
      }
      if (state.mode === "report") renderReportCards(s);
    } catch (_) {}
  }
  refreshStats();
  setInterval(refreshStats, 2000);

  async function sendBridgeCmd(action, payload) {
    const r = await fetch("/api/command", {
      method: "POST", headers: { "Content-Type": "application/json" },
      body: JSON.stringify({ action, payload })
    });
    const j = await r.json();
    addLocalLog("[EXE] " + JSON.stringify(j));
    refreshStats();
  }
  function addLocalLog(line) {
    const box = document.getElementById("cmdLog");
    box.textContent = (box.textContent + "\n" + line).split("\n").slice(-8).join("\n");
    box.scrollTop = box.scrollHeight;
  }
  document.getElementById("btnSendQuick").onclick = () => {
    const v = document.getElementById("quickCmdInput").value.trim();
    if (!v) return;
    document.getElementById("quickCmdInput").value = "";
    sendBridgeCmd("open_app", v);
  };
  document.getElementById("btnQuickStats").onclick = () => sendBridgeCmd("system_stats", "");
})();
</script>
</body>
</html>
"""


class BridgeHttpHandler(BaseHTTPRequestHandler):
    def log_message(self, format, *args):
        return

    def _send_json(self, data: dict, status: int = 200) -> None:
        body = json.dumps(data).encode("utf-8")
        self.send_response(status)
        self.send_header("Content-Type", "application/json; charset=utf-8")
        self.send_header("Access-Control-Allow-Origin", "*")
        self.send_header("Access-Control-Allow-Methods", "GET, POST, OPTIONS")
        self.send_header("Access-Control-Allow-Headers", "Content-Type")
        self.send_header("Content-Length", str(len(body)))
        self.end_headers()
        self.wfile.write(body)

    def do_OPTIONS(self):
        self._send_json({}, 204)

    def do_GET(self):
        if self.path == "/api/stats":
            self._send_json(collect_stats())
            return
        if self.path in ("/", "/index.html"):
            body = STUDIO_3D_HTML.encode("utf-8")
            self.send_response(200)
            self.send_header("Content-Type", "text/html; charset=utf-8")
            self.send_header("Cache-Control", "no-store")
            self.send_header("Content-Length", str(len(body)))
            self.end_headers()
            self.wfile.write(body)
            return
        self._send_json({"error": "Not found"}, 404)

    def do_POST(self):
        if self.path == "/api/command":
            length = int(self.headers.get("Content-Length", "0"))
            raw = self.rfile.read(length).decode("utf-8") if length > 0 else "{}"
            try:
                data = json.loads(raw)
                res = handle_command(data)
                self._send_json(res)
            except Exception as exc:
                self._send_json({"status": "error", "message": str(exc)}, 400)
            return
        self._send_json({"error": "Not found"}, 404)


def run_http_server() -> None:
    server = ThreadingHTTPServer((HOST, HTTP_PORT), BridgeHttpHandler)
    server.serve_forever()


async def client_handler(websocket):
    CONNECTED_CLIENTS.add(websocket)
    add_event(f"Android Connected: {websocket.remote_address}")
    print(f"[NOVA PC Bridge] Connected: {websocket.remote_address}")
    try:
        await websocket.send(json.dumps({"status": "connected", "host": platform.node(), "studio_port": HTTP_PORT}))
        async for message in websocket:
            try:
                data = json.loads(message)
                result = handle_command(data)
            except Exception as exc:
                result = {"status": "error", "message": str(exc)}
            await websocket.send(json.dumps(result))
    finally:
        CONNECTED_CLIENTS.discard(websocket)
        add_event(f"Android Disconnected: {websocket.remote_address}")


async def ws_main():
    async with websockets.serve(client_handler, HOST, WS_PORT):
        await asyncio.Future()


def launch_desktop_control_window(lan_ip: str) -> None:
    try:
        import tkinter as tk
    except Exception:
        threading.Event().wait()
        return

    try:
        root = tk.Tk()
    except Exception:
        threading.Event().wait()
        return

    root.title("NOVA PC Bridge • 3D Studio")
    root.geometry("420x250")
    root.configure(bg="#0f172a")
    root.resizable(False, False)

    tk.Label(
        root, text="NOVA HQ • Windows PC Bridge", fg="#2dd4bf", bg="#0f172a",
        font=("Segoe UI", 13, "bold")
    ).pack(pady=(14, 4))

    ws_url = f"ws://{lan_ip}:{WS_PORT}"
    studio_url = f"http://127.0.0.1:{HTTP_PORT}"

    tk.Label(
        root, text=f"Android WebSocket: {ws_url}", fg="#e2e8f0", bg="#0f172a",
        font=("Consolas", 10)
    ).pack(pady=2)
    tk.Label(
        root, text=f"3D Studio Backend: {studio_url}", fg="#94a3b8", bg="#0f172a",
        font=("Consolas", 9)
    ).pack(pady=2)

    telemetry_var = tk.StringVar(value="CPU: --%  |  RAM: --%  |  Clients: 0")
    tk.Label(
        root, textvariable=telemetry_var, fg="#f8fafc", bg="#1e293b",
        font=("Segoe UI", 10, "bold"), padx=12, pady=8
    ).pack(fill="x", padx=22, pady=12)

    btn_row = tk.Frame(root, bg="#0f172a")
    btn_row.pack(pady=4)

    def copy_ws():
        root.clipboard_clear()
        root.clipboard_append(ws_url)

    tk.Button(
        btn_row, text="Open 3D Studio", command=open_studio_window,
        bg="#0f766e", fg="#ffffff", relief="flat", padx=14, pady=7,
        font=("Segoe UI", 10, "bold"), cursor="hand2"
    ).pack(side="left", padx=6)

    tk.Button(
        btn_row, text="Copy LAN WS URL", command=copy_ws,
        bg="#334155", fg="#ffffff", relief="flat", padx=12, pady=7,
        font=("Segoe UI", 10), cursor="hand2"
    ).pack(side="left", padx=6)

    def poll_stats():
        try:
            cpu = psutil.cpu_percent(interval=None)
            ram = psutil.virtual_memory().percent
            telemetry_var.set(f"CPU: {cpu:.0f}%  |  RAM: {ram:.0f}%  |  Android WS: {len(CONNECTED_CLIENTS)}")
        except Exception:
            pass
        root.after(1800, poll_stats)

    root.after(500, poll_stats)
    root.mainloop()


if __name__ == "__main__":
    lan_ip = get_local_ip()
    add_event(f"Bridge started on ws://{lan_ip}:{WS_PORT} & http://127.0.0.1:{HTTP_PORT}")
    print("================================================")
    print("  NOVA HQ — 3D Isometric Desktop Studio & Bridge")
    print(f"  3D Studio UI : http://127.0.0.1:{HTTP_PORT}")
    print(f"  Wi-Fi LAN WS : ws://{lan_ip}:{WS_PORT}")
    print("================================================")

    threading.Thread(target=run_http_server, daemon=True).start()
    threading.Thread(target=lambda: asyncio.run(ws_main()), daemon=True).start()
    threading.Timer(0.9, open_studio_window).start()

    try:
        launch_desktop_control_window(lan_ip)
    except KeyboardInterrupt:
        print("\n[NOVA PC Bridge] Stopped.")
