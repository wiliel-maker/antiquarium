#!/usr/bin/env python3
# -*- coding: utf-8 -*-
"""Слепая проверка читаемости страниц и экранов Antiquarium локальной vision-моделью
qwen3-vl:8b-instruct (модель не знает ожидаемого текста: только изображение и общий вопрос).
Результаты: tools/blind_audit_results.jsonl (по строке на изображение)."""
from __future__ import annotations

import base64
import glob
import io
import json
import os
import sys
import time

import requests
from PIL import Image

ROOT = os.path.abspath(os.path.join(os.path.dirname(__file__), ".."))
JOURNAL = os.path.join(ROOT, "src", "main", "resources", "assets", "antiquarium", "textures", "gui", "journal")
OUT = os.path.join(ROOT, "tools", "blind_audit_results.jsonl")
MODEL = "qwen3-vl:8b-instruct"
PROMPT = ("Look only at the image and judge it as a UI page. "
          "1) Transcribe the visible text line by line exactly as you see it; do not guess or correct; "
          "write [ILLEGIBLE] for words you cannot read confidently. "
          "2) State briefly whether any text overlaps/touches a border, decorative line, icon or other text, "
          "or whether any text is hard to read. Keep part 2 under 30 words.")

session = requests.Session()
session.trust_env = False


def ask(path: str, scale: float = 1.0, max_side: int = 1000, num_predict: int = 450) -> str:
    im = Image.open(path).convert("RGB")
    if scale != 1.0:
        im = im.resize((int(im.width * scale), int(im.height * scale)), Image.LANCZOS)
    if max(im.size) > max_side:
        k = max_side / max(im.size)
        im = im.resize((int(im.width * k), int(im.height * k)), Image.LANCZOS)
    buf = io.BytesIO()
    im.save(buf, format="PNG")
    payload = {
        "model": MODEL,
        "prompt": PROMPT,
        "images": [base64.b64encode(buf.getvalue()).decode()],
        "stream": False,
        "options": {"temperature": 0.0, "num_predict": num_predict},
    }
    resp = session.post("http://127.0.0.1:11434/api/generate", json=payload, timeout=300)
    body = resp.json()
    if "response" not in body:
        raise RuntimeError(str(body)[:200])
    return body["response"]


def collect() -> list[tuple[str, str, float, int]]:
    items: list[tuple[str, str, float, int]] = []
    for lang in ("ru", "en"):
        names = ["cover.png", "endpaper_left.png", "endpaper_right.png",
                 "tool_field_probe.png", "tool_trowel.png", "tool_brush.png", "tool_survey_goggles.png"]
        kinds = ("barrow", "sun", "tide", "jade", "frost", "ember", "void")
        for kind in kinds:
            names += [f"temple_{kind}.png", f"temple_{kind}_locked.png",
                      f"temple_{kind}_cleared.png", f"temple_{kind}_opened.png"]
        for needle in names:
            p = os.path.join(JOURNAL, lang, needle)
            if os.path.isfile(p):
                items.append((f"page:{lang}/{needle}", p, 1.0, 450))
        for kind in kinds:
            for lvl in range(1, 6):
                p = os.path.join(JOURNAL, lang, f"hint_{kind}_{lvl}.png")
                items.append((f"hint:{lang}/{kind}_{lvl}", p, 2.0, 220))
        p = os.path.join(JOURNAL, lang, "hint_unknown.png")
        items.append((f"hint:{lang}/unknown", p, 2.0, 220))
    ru = sorted(glob.glob(os.path.join(ROOT, "run", "final_ru", "*.png")))
    en = sorted(glob.glob(os.path.join(ROOT, "run", "final_en", "*.png")))
    pick = [0, 5, 6, 7, 8, 9, 10, 11, 12, 13, 14, 15, 16, 17, 19, 23, 24, 25, 26, 27, 28, 29]
    for label, files in (("ru", ru), ("en", en)):
        if len(files) < 30:
            print("WARN: expected 30 screenshots, got", len(files), label)
        for idx in pick:
            if idx < len(files):
                items.append((f"screen:{label}/{idx:02d}", files[idx], 1.0, 450))
    return items


def main() -> None:
    items = collect()
    print("items", len(items), flush=True)
    done = 0
    with open(OUT, "w", encoding="utf-8") as fh:
        for name, path, scale, predict in items:
            t0 = time.time()
            try:
                out = ask(path, scale=scale, num_predict=predict)
            except Exception as exc:  # noqa: BLE001
                out = f"[ERROR] {exc}"
            rec = {"name": name, "path": os.path.relpath(path, ROOT), "seconds": round(time.time() - t0, 2),
                   "response": out}
            fh.write(json.dumps(rec, ensure_ascii=False) + "\n")
            fh.flush()
            done += 1
            if done % 10 == 0:
                print(f"done {done}/{len(items)}", flush=True)
    print("ALL DONE", len(items), flush=True)


if __name__ == "__main__":
    main()
