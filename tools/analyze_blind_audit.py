#!/usr/bin/env python3
# -*- coding: utf-8 -*-
"""Анализ слепой проверки qwen3-vl:8b-instruct: доля распознанных слов против эталона
и флаги проблем (наложение/касание/нечитаемость) из ответов модели."""
from __future__ import annotations

import json
import os
import re
import sys

ROOT = os.path.abspath(os.path.join(os.path.dirname(__file__), ".."))
sys.path.insert(0, os.path.dirname(__file__))
import gen_journal_assets as g  # noqa: E402

RESULTS = os.path.join(ROOT, "tools", "blind_audit_results.jsonl")


def norm_tokens(text: str) -> list[str]:
    text = text.upper().replace("Ё", "Е").replace("—", "-").replace("–", "-").replace("−", "-")
    return re.findall(r"[A-ZА-Я0-9]+", text)


def expected(name: str) -> str | None:
    kind, rest = name.split(":", 1)
    lang, fname = rest.split("/", 1)
    ui = g.UI[lang]
    if kind == "hint":
        if fname == "unknown":
            return ui["coords_unknown"]
        k, lvl = fname.rsplit("_", 1)
        lvl = int(lvl)
        return g.KIND_INFO[k][lang]["hints"][lvl - 1] if lvl <= 4 else ui["coords"]
    if kind != "page":
        return None
    base = fname.replace(".png", "")
    if base == "cover":
        return " ".join([ui["cover_title_1"], ui["cover_title_2"], ui["cover_sub"]])
    if base in ("endpaper_left", "endpaper_right"):
        return ""
    if base.startswith("tool_"):
        tool = next(t for t in g.TOOL_PAGES if t["file"] == fname)
        text = tool[lang]
        return " ".join([text["title"], ui["recipe" if not tool["shapeless"] else "shapeless"],
                         ui["result"], text["story"]])
    if base.startswith("temple_"):
        parts = base.split("_")
        k = parts[1]
        variant = parts[2] if len(parts) > 2 else "open"
        info = g.KIND_INFO[k][lang]
        if variant == "locked":
            return " ".join([ui["locked_title"], ui["locked_line"], ui["locked_hint_1"], ui["locked_hint_2"]])
        out = [info["title"], info["desc"], info["reward_name"]]
        if variant in ("cleared", "opened"):
            out.append(ui["stamp_" + variant])
        return " ".join(out)
    return None


def main() -> None:
    rows = [json.loads(line) for line in open(RESULTS, encoding="utf-8") if line.strip()]
    print("records", len(rows))
    bad = []
    keywords = re.compile(
        r"(overlap|touch|touches|touching|cross|crosses|over the|collid|cut off|clipped|unreadable|illegible|hard to read|"
        r"too close|too small|cramped|налеза|пересека|касает|нечит|трудно читать|мелк)", re.I)
    no_issue = re.compile(r"(no text (overlap|touch|cross)|none|no overlap|do not overlap|does not overlap|not overlap|"
                          r"no issues|no problems|nothing overlap|all text is clearly readable|clearly readable)", re.I)
    for r in rows:
        exp = expected(r["name"])
        resp = r["response"]
        acc = None
        missing = []
        if exp is not None:
            exp_toks = norm_tokens(exp)
            resp_toks = set(norm_tokens(resp))
            if exp_toks:
                hit = [t for t in exp_toks if t in resp_toks]
                acc = len(hit) / len(exp_toks)
                missing = [t for t in exp_toks if t not in resp_toks]
            else:
                acc = 1.0
            r["acc"] = acc
            r["missing"] = missing
        r["illegible"] = "[ILLEGIBLE]" in resp or "ILLEGIBLE" in resp
        # second part after "2)" if present
        part2 = resp.split("2)", 1)[1] if "2)" in resp else resp
        r["flag2"] = bool(keywords.search(part2))
        r["no_issue"] = bool(no_issue.search(part2))
        if exp is not None and (acc is not None and acc < 0.85 or r["illegible"]):
            bad.append(r)
    pages = [r for r in rows if r["name"].startswith("page:")]
    hints = [r for r in rows if r["name"].startswith("hint:")]
    screens = [r for r in rows if r["name"].startswith("screen:")]
    for group, label in ((pages, "PAGES"), (hints, "HINTS"), (screens, "SCREENS")):
        accs = [r["acc"] for r in group if r.get("acc") is not None]
        print(f"\n== {label}: {len(group)} items; mean word recall vs reference: "
              f"{sum(accs)/len(accs):.2%}" if accs else f"\n== {label}: {len(group)}")
        flagged = [r for r in group if r.get("flag2") and not r.get("no_issue")]
        print("  flagged issues:", len(flagged), "illegible:", sum(1 for r in group if r.get("illegible")))
    print("\n== LOW RECALL / ILLEGIBLE (pages+hints, acc<0.85 or ILLEGIBLE) ==")
    for r in bad:
        print(f"{r['name']}: acc={r['acc']:.2f} illegible={r['illegible']} missing={r.get('missing', [])[:12]}")
    print("\n== FLAGGED COMMENTS (all groups, excluding clear 'no issues') ==")
    for r in rows:
        if r.get("flag2") and not r.get("no_issue"):
            part2 = r["response"].split("2)", 1)[1] if "2)" in r["response"] else r["response"]
            print(f"{r['name']}: {part2.strip()[:260]}")
    print("\n== SCREENS: [ILLEGIBLE] or low recall ==")
    for r in screens:
        if r.get("illegible"):
            print(f"{r['name']}: has [ILLEGIBLE]")


if __name__ == "__main__":
    main()
