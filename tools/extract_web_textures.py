"""Извлекает официальные 16×16 текстуры блоков Minecraft для веб-просмотрщика.

Источник — локальный клиентский jar Minecraft 26.3 (fabric-loom cache). Для каждого
блока из JSON-шаблонов храмов читается модель (cube_all / cube_column / cube_bottom_top),
из неё берутся top/side/bottom-текстуры; анимированные полосы обрезаются до первого кадра.
Результат: web/temple-viewer/textures/*.png и web/temple-viewer/texture_map.json.
"""
import glob
import io
import json
import os
import zipfile
from PIL import Image

ROOT = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
STRUCT = os.path.join(ROOT, "src", "main", "resources", "data", "antiquarium", "structure")
OUT_DIR = os.path.join(ROOT, "web", "temple-viewer")
TEX_DIR = os.path.join(OUT_DIR, "textures")
MAP_PATH = os.path.join(OUT_DIR, "texture_map.json")
JAR_CANDIDATES = [
    os.environ.get("MINECRAFT_CLIENT_JAR", ""),
    r"C:\Users\g-ele\.gradle\caches\fabric-loom\26.3\minecraft-client.jar",
]


def find_jar():
    for path in JAR_CANDIDATES:
        if path and os.path.isfile(path):
            return path
    raise SystemExit("Minecraft client jar not found; set MINECRAFT_CLIENT_JAR")


def resolve_textures(z, names, block):
    model_path = f"assets/minecraft/models/block/{block}.json"
    if model_path not in names:
        raise SystemExit(f"model not found for {block}")
    model = json.loads(z.read(model_path).decode("utf-8"))
    tex = model.get("textures", {})
    parent = model.get("parent", "")
    if "all" in tex:
        ref = tex["all"]
        return {"top": ref, "side": ref, "bottom": ref}
    if "end" in tex and "side" in tex:
        return {"top": tex["end"], "side": tex["side"], "bottom": tex["end"]}
    if "top" in tex and "side" in tex and "bottom" in tex:
        return {"top": tex["top"], "side": tex["side"], "bottom": tex["bottom"]}
    raise SystemExit(f"unsupported model for {block}: parent={parent} textures={tex}")


def main():
    jar = find_jar()
    z = zipfile.ZipFile(jar)
    names = set(z.namelist())
    blocks = set()
    for path in glob.glob(os.path.join(STRUCT, "*.json")):
        data = json.load(open(path, encoding="utf-8"))
        for block_id in data["palette"].values():
            blocks.add(block_id.split(":", 1)[1])
    os.makedirs(TEX_DIR, exist_ok=True)
    mapping = {}
    saved = {}
    for block in sorted(blocks):
        refs = resolve_textures(z, names, block)
        entry = {}
        for face in ("top", "side", "bottom"):
            ref = refs[face]
            if not ref.startswith("minecraft:"):
                raise SystemExit(f"non-vanilla texture {ref} for {block}")
            tex_rel = ref.split(":", 1)[1] + ".png"
            jar_path = "assets/minecraft/textures/" + tex_rel
            if jar_path not in names:
                raise SystemExit(f"texture missing in jar: {jar_path} (block {block})")
            file_name = os.path.basename(tex_rel)
            entry[face] = "textures/" + file_name
            if file_name not in saved:
                raw = z.read(jar_path)
                img = Image.open(io.BytesIO(raw)).convert("RGBA")
                if img.width != 16:
                    raise SystemExit(f"unexpected texture width {img.width} for {file_name}")
                if img.height > 16:
                    img = img.crop((0, 0, 16, 16))
                img.save(os.path.join(TEX_DIR, file_name))
                saved[file_name] = {
                    "source": jar_path,
                    "animated_strip": Image.open(io.BytesIO(raw)).height > 16,
                }
        mapping[block] = {
            "id": "minecraft:" + block,
            "textures": entry,
            "source_files": {face: saved[os.path.basename(refs[face].split(":", 1)[1] + ".png")]["source"]
                             for face in ("top", "side", "bottom")},
        }
    with open(MAP_PATH, "w", encoding="utf-8", newline="\n") as f:
        json.dump(mapping, f, ensure_ascii=False, indent=2, sort_keys=True)
        f.write("\n")
    print(f"extracted {len(saved)} official textures for {len(mapping)} blocks from {jar}")
    print("textures dir:", TEX_DIR)


if __name__ == "__main__":
    main()
