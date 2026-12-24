#!/usr/bin/env python3
# -*- coding: utf-8 -*-
"""Помощник живого прохождения (для модели-игрока): скриншоты 1280×720 для чтения,
клики с координатами в этом же масштабе (реальный экран 2560×1440 = ×2),
ввод текста/клавиш/чата, удержание клавиш."""
from __future__ import annotations

import ctypes
import glob
import os
import shutil
import subprocess
import sys
import time

from PIL import Image

ROOT = os.path.abspath(os.path.join(os.path.dirname(__file__), ".."))
REMOTE = os.path.join(os.path.expanduser("~"), ".opencode-remote")
SHOTS = os.path.join(REMOTE, "shots")
EVIDENCE = os.path.join(ROOT, "run", "play_evidence")
os.makedirs(EVIDENCE, exist_ok=True)
PS = ["powershell", "-NoProfile", "-ExecutionPolicy", "Bypass", "-File"]
VIEW_W, VIEW_H = 1280, 720
SCALE = 2  # 2560/1280


def ps(script: str, *args: str) -> str:
    cmd = PS + [os.path.join(REMOTE, script), *args]
    out = subprocess.run(cmd, capture_output=True, text=True, timeout=120)
    return (out.stdout or "") + (out.stderr or "")


def activate() -> None:
    print(ps("windows.ps1", "-Action", "activate", "-Title", "Minecraft NeoForge").strip())


def shot(name: str = "") -> str:
    activate()
    time.sleep(0.25)
    before = set(glob.glob(os.path.join(SHOTS, "screen-*.png")))
    out = ps("screenshot.ps1")
    path = ""
    for token in out.split():
        if token.startswith("PATH="):
            path = token[5:].strip()
    if not path or not os.path.isfile(path):
        newest = max(glob.glob(os.path.join(SHOTS, "screen-*.png")), key=os.path.getmtime)
        path = newest
    safe = "".join(ch if ch.isalnum() or ch in "_-" else "_" for ch in (name or time.strftime("shot_%H%M%S")))
    dst = os.path.join(EVIDENCE, safe + ".png")
    shutil.copy(path, dst)
    view = Image.open(dst).convert("RGB").resize((VIEW_W, VIEW_H), Image.LANCZOS)
    vpath = os.path.join(EVIDENCE, safe + "_view.png")
    view.save(vpath)
    print(f"EVIDENCE={dst}")
    print(f"VIEW={vpath}  (координаты для click/rclick/move = пиксели этого VIEW; помощник сам умножит на {SCALE})")
    return vpath


def mouse(action: str, vx: int, vy: int) -> None:
    activate()
    time.sleep(0.15)
    print(ps("mouse.ps1", "-Action", action, "-X", str(vx * SCALE), "-Y", str(vy * SCALE)).strip())


def move(vx: int, vy: int) -> None:
    mouse("move", vx, vy)


def key_text(text: str) -> None:
    activate()
    time.sleep(0.12)
    print(ps("key.ps1", "-Text", text).strip())


def key_keys(keys: str) -> None:
    activate()
    time.sleep(0.12)
    print(ps("key.ps1", "-Keys", keys).strip())


def chat(text: str, open_delay: float = 0.45, after_enter: float = 0.35) -> None:
    activate()
    time.sleep(0.15)
    ps("key.ps1", "-Text", "t")
    time.sleep(open_delay)
    ps("key.ps1", "-Text", text)
    time.sleep(0.15)
    ps("key.ps1", "-Keys", "{ENTER}")
    time.sleep(after_enter)
    print(f"CHAT_SENT={text}")


VK = {"w": 0x57, "a": 0x41, "s": 0x53, "d": 0x44, "space": 0x20, "shift": 0x10, "ctrl": 0x11,
      "e": 0x45, "t": 0x54, "q": 0x51, "esc": 0x1B, "tab": 0x09}


def hold(key: str, ms: int) -> None:
    activate()
    time.sleep(0.15)
    vk = VK.get(key.lower())
    if vk is None:
        print("unknown key", key)
        return
    user32 = ctypes.windll.user32
    user32.keybd_event(vk, 0, 0, 0)
    time.sleep(ms / 1000.0)
    user32.keybd_event(vk, 0, 2, 0)
    print(f"HELD {key} {ms}ms")


def wheel(amount: int) -> None:
    activate()
    time.sleep(0.15)
    print(ps("mouse.ps1", "-Action", "scroll", "-Amount", str(amount)).strip())


def main() -> None:
    if len(sys.argv) < 2:
        print(__doc__)
        return
    cmd = sys.argv[1]
    if cmd == "activate":
        activate()
    elif cmd == "shot":
        shot(sys.argv[2] if len(sys.argv) > 2 else "")
    elif cmd in ("click", "rightclick", "rclick", "doubleclick", "dclick", "leftdown", "leftup"):
        action = {"rclick": "rightclick", "dclick": "doubleclick"}.get(cmd, cmd)
        mouse(action, int(sys.argv[2]), int(sys.argv[3]))
    elif cmd == "move":
        move(int(sys.argv[2]), int(sys.argv[3]))
    elif cmd == "wheel":
        wheel(int(sys.argv[2]))
    elif cmd == "key":
        key_text(sys.argv[2])
    elif cmd == "keys":
        key_keys(sys.argv[2])
    elif cmd == "chat":
        chat(sys.argv[2])
    elif cmd == "hold":
        hold(sys.argv[2], int(sys.argv[3]))
    else:
        print("unknown command", cmd)
        print(__doc__)


if __name__ == "__main__":
    main()
