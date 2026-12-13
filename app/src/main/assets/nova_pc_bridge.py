import asyncio
import json
import os
import platform
import subprocess
import webbrowser

import psutil
import pyautogui
import websockets

HOST = "0.0.0.0"
PORT = 8765


def handle_command(data: dict) -> dict:
    action = data.get("action", "")
    payload = str(data.get("payload", "")).strip()

    if action == "system_stats":
        return {
            "status": "ok",
            "os": f"{platform.system()} {platform.release()}",
            "cpu_percent": psutil.cpu_percent(interval=0.2),
            "memory_percent": psutil.virtual_memory().percent,
        }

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


async def client_handler(websocket):
    print(f"[NOVA PC Bridge] Connected: {websocket.remote_address}")
    await websocket.send(json.dumps({"status": "connected", "host": platform.node()}))
    async for message in websocket:
        try:
            data = json.loads(message)
            result = handle_command(data)
        except Exception as exc:
            result = {"status": "error", "message": str(exc)}
        await websocket.send(json.dumps(result))


async def main():
    print(f"[NOVA PC Bridge] Listening on ws://{HOST}:{PORT}")
    async with websockets.serve(client_handler, HOST, PORT):
        await asyncio.Future()


if __name__ == "__main__":
    asyncio.run(main())
