#!/usr/bin/env python3
# -*- coding: utf-8 -*-
"""Отправка GIF/фото в Telegram через VPN-прокси v2rayN (127.0.0.1:10808)
от имени бота из ~/.telegram-bot-mcp (того же, что подключён в MCP tgbot)."""
from __future__ import annotations

import mimetypes
import os
import sys
from pathlib import Path

import requests

CHAT_ID = int(os.environ.get("TG_CHAT_ID", "5784562855"))
PROXY = os.environ.get("TG_PROXY", "http://127.0.0.1:10808")


def load_token() -> str:
    env = Path.home() / ".telegram-bot-mcp" / ".env"
    for line in env.read_text(encoding="utf-8").splitlines():
        if line.startswith("TG_BOT_TOKEN="):
            return line.split("=", 1)[1].strip().strip('"').strip("'")
    raise RuntimeError("TG_BOT_TOKEN not found")


def session() -> requests.Session:
    s = requests.Session()
    s.proxies = {"http": PROXY, "https": PROXY}
    s.trust_env = False
    return s


def send_text(text: str, chat_id: int = CHAT_ID) -> str:
    token = load_token()
    s = session()
    resp = s.post(f"https://api.telegram.org/bot{token}/sendMessage",
                  data={"chat_id": str(chat_id), "text": text, "parse_mode": "HTML",
                        "disable_web_page_preview": "true"}, timeout=60)
    body = resp.json()
    if not body.get("ok"):
        raise RuntimeError(f"Telegram error: {body.get('description')}")
    return f"ok message_id={body['result'].get('message_id')} chat={chat_id} method=sendMessage"


def send(kind: str, path: str, caption: str = "", chat_id: int = CHAT_ID) -> str:
    if kind == "text":
        return send_text(path, chat_id)
    token = load_token()
    s = session()
    p = Path(path)
    if not p.is_file():
        raise FileNotFoundError(path)
    ext = p.suffix.lower()
    if kind == "animation":
        method, field = "sendAnimation", "animation"
    elif kind == "photo":
        method, field = "sendPhoto", "photo"
    elif kind == "video":
        method, field = "sendVideo", "video"
    else:
        method, field = "sendDocument", "document"
    mime = mimetypes.guess_type(p.name)[0] or "application/octet-stream"
    with p.open("rb") as fh:
        files = {field: (p.name, fh, mime)}
        data = {"chat_id": str(chat_id)}
        if caption:
            data["caption"] = caption
            data["parse_mode"] = "HTML"
        resp = s.post(f"https://api.telegram.org/bot{token}/{method}", data=data, files=files, timeout=180)
    try:
        body = resp.json()
    except Exception:
        raise RuntimeError(f"Telegram HTTP {resp.status_code}: {resp.text[:200]}")
    if not body.get("ok"):
        raise RuntimeError(f"Telegram error: {body.get('description')}")
    result = body["result"]
    return f"ok message_id={result.get('message_id')} chat={chat_id} method={method} file={p.name} size={p.stat().st_size}"


if __name__ == "__main__":
    if len(sys.argv) < 3:
        print("usage: send_tg_vpn.py <animation|photo|video|document> <file> [caption]")
        sys.exit(2)
    print(send(sys.argv[1], sys.argv[2], sys.argv[3] if len(sys.argv) > 3 else ""))
