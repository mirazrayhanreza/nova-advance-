import asyncio
import json
import platform
import socket
import subprocess
import webbrowser

import psutil
import pyautogui
import websockets

HOST = "0.0.0.0"
PORT = 8765


def get_local_ip() -> str:
    try:
        sock = socket.socket(socket.AF_INET, socket.SOCK_DGRAM)
        sock.connect(("8.8.8.8", 80))
        ip = sock.getsockname()[0]
        sock.close()
        return ip
    except Exception:
        return "127.0.0.1"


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
    lan_ip = get_local_ip()
    print("========================================")
    print("  NOVA Windows PC Bridge (SysLink WS)")
    print(f"  Localhost : ws://localhost:{PORT}")
    print(f"  Wi-Fi LAN : ws://{lan_ip}:{PORT}")
    print("========================================")
    async with websockets.serve(client_handler, HOST, PORT):
        await asyncio.Future()


if __name__ == "__main__":
    try:
        asyncio.run(main())
    except KeyboardInterrupt:
        print("\n[NOVA PC Bridge] Stopped.")
    except Exception as err:
        print(f"\n[NOVA PC Bridge] Error: {err}")
        input("Press Enter to exit...")
