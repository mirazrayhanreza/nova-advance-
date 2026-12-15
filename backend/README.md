# NOVA 3D Backend & Windows EXE Studio

This directory contains the **NOVA 3D Isometric HQ & Backend Studio**:

## 1. Cloudflare Worker Backend (`worker.js`)
- Serves the interactive **3D Isometric NOVA HQ Designer** on `/`
- Exposes `POST /api/chat` (Gemini API proxy for the Android APK)
- Exposes `GET /api/health` (live edge status)

### Deploy to Cloudflare Workers
```bash
cd backend
npx wrangler login
npx wrangler secret put GEMINI_API_KEY
# Optional auth key for Android Settings -> Worker Auth:
npx wrangler secret put WORKER_AUTH_KEY
npx wrangler deploy
```

## 2. Local Python Backend (`server.py`)
```bash
export GEMINI_API_KEY="your_key_here"
python3 backend/server.py
```
Opens `http://127.0.0.1:8766` with the 3D Isometric Studio.

## 3. Windows Desktop EXE (`NOVA_PC_Bridge.exe`)
Built automatically by GitHub Actions from `app/src/main/assets/nova_pc_bridge.py`:
- Starts the Android SysLink WebSocket Bridge on `ws://0.0.0.0:8765`
- Starts the local 3D Isometric Desktop Studio on `http://127.0.0.1:8766`
- Opens a standalone 3D desktop window + compact control panel.
