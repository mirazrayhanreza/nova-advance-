"""
Standalone local Python backend server for NOVA 3D Isometric Studio.
Serves the exact 3D Studio UI extracted from backend/worker.js along with
/api/health and /api/chat endpoints on http://0.0.0.0:8766.
"""

from http.server import BaseHTTPRequestHandler, ThreadingHTTPServer
import json
import os
import re
import urllib.request
import urllib.error
import webbrowser
from pathlib import Path

PORT = int(os.environ.get("NOVA_PORT", "8766"))


def load_studio_html() -> str:
    worker_path = Path(__file__).with_name("worker.js")
    raw = worker_path.read_text(encoding="utf-8")
    match = re.search(r"export const STUDIO_3D_HTML = `(.*)`;\s*$", raw, re.DOTALL)
    if not match:
        return "<h1>NOVA 3D Studio</h1><p>worker.js template not found.</p>"
    return match.group(1).replace("\\`", "`").replace("\\\\n", "\\n")


STUDIO_HTML = load_studio_html()


class NovaBackendHandler(BaseHTTPRequestHandler):
    def _send_json(self, data: dict, status: int = 200) -> None:
        body = json.dumps(data).encode("utf-8")
        self.send_response(status)
        self.send_header("Content-Type", "application/json; charset=utf-8")
        self.send_header("Access-Control-Allow-Origin", "*")
        self.send_header("Access-Control-Allow-Methods", "GET, POST, OPTIONS")
        self.send_header("Access-Control-Allow-Headers", "Content-Type, Authorization, X-Gemini-Api-Key")
        self.send_header("Content-Length", str(len(body)))
        self.end_headers()
        self.wfile.write(body)

    def do_OPTIONS(self):
        self._send_json({}, 204)

    def do_GET(self):
        if self.path == "/api/health":
            self._send_json(
                {
                    "status": "online",
                    "runtime": "Local Python Backend",
                    "hasGeminiSecret": bool(os.environ.get("GEMINI_API_KEY")),
                    "hasAuthLock": bool(os.environ.get("WORKER_AUTH_KEY")),
                    "models": ["gemini-3.5-flash-lite", "gemini-4-hydrogen"],
                }
            )
            return

        if self.path in ("/", "/index.html"):
            body = STUDIO_HTML.encode("utf-8")
            self.send_response(200)
            self.send_header("Content-Type", "text/html; charset=utf-8")
            self.send_header("Cache-Control", "no-store")
            self.send_header("Content-Length", str(len(body)))
            self.end_headers()
            self.wfile.write(body)
            return

        self._send_json({"error": "Not found"}, 404)

    def do_POST(self):
        if self.path != "/api/chat":
            self._send_json({"error": "Not found"}, 404)
            return

        length = int(self.headers.get("Content-Length", "0"))
        raw = self.rfile.read(length).decode("utf-8") if length > 0 else "{}"
        try:
            body = json.loads(raw)
        except Exception:
            self._send_json({"error": "Invalid JSON"}, 400)
            return

        api_key = (
            os.environ.get("GEMINI_API_KEY", "").strip()
            or self.headers.get("X-Gemini-Api-Key", "").strip()
        )
        if not api_key:
            self._send_json(
                {"error": "Set GEMINI_API_KEY env var or pass X-Gemini-Api-Key header."},
                400,
            )
            return

        prompt = str(body.get("prompt", "")).strip()
        if not prompt:
            self._send_json({"error": "Empty prompt"}, 400)
            return

        payload = json.dumps(
            {
                "contents": [{"role": "user", "parts": [{"text": prompt}]}],
            }
        ).encode("utf-8")

        url = f"https://generativelanguage.googleapis.com/v1beta/models/gemini-3.5-flash-lite:generateContent?key={api_key}"
        req = urllib.request.Request(
            url,
            data=payload,
            headers={"Content-Type": "application/json"},
            method="POST",
        )
        try:
            with urllib.request.urlopen(req, timeout=30) as resp:
                parsed = json.loads(resp.read().decode("utf-8"))
                reply = parsed["candidates"][0]["content"]["parts"][0]["text"]
                self._send_json({"reply": reply, "source": "local-backend"})
        except urllib.error.HTTPError as err:
            self._send_json({"error": err.read().decode("utf-8", errors="ignore")}, err.code)
        except Exception as exc:
            self._send_json({"error": str(exc)}, 500)


if __name__ == "__main__":
    server = ThreadingHTTPServer(("0.0.0.0", PORT), NovaBackendHandler)
    print(f"[NOVA Backend 3D] Serving at http://127.0.0.1:{PORT}")
    try:
        webbrowser.open(f"http://127.0.0.1:{PORT}")
    except Exception:
        pass
    try:
        server.serve_forever()
    except KeyboardInterrupt:
        print("\n[NOVA Backend 3D] Stopped.")
