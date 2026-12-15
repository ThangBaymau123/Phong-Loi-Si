"""Verify and package a clean Gradle stageRelease build using Python 3.10+."""
import hashlib
import json
import re
import shutil
import sys
import zipfile
from pathlib import Path

ROOT = Path(__file__).resolve().parents[1]
STAGE = ROOT / "build/stage"
OUTPUT = ROOT / "build/release"
ASSETS = "assets/phongloisi/"
API_HASH = "45eaea339da225d036151f1781566fd57359679f565e4677e040e448617db86d"


def check(condition, message):
    if not condition:
        raise SystemExit(message)


def digest(path):
    return hashlib.sha256(path.read_bytes()).hexdigest()


def verify_mod(path):
    with zipfile.ZipFile(path) as jar:
        check(jar.testzip() is None, "Corrupt mod JAR")
        names = set(jar.namelist())
        meta = json.loads(jar.read("fabric.mod.json"))
        check(meta["id"] == "phongloisi", "Unexpected mod ID")
        version = meta["version"]
        check(re.fullmatch(r"\d+\.\d+\.\d+\+mc1\.21\.1", version), "Bad build version")
        check(path.name == f"phong-loi-si-{version}.jar", "Wrong artifact name")
        check(meta["depends"]["minecraft"] == "1.21.1", "Minecraft version mismatch")
        check(not any("Smoke" in n or "OrbitMixin" in n for n in names), "Smoke code in release")
        for side in ("main", "client"):
            entries = meta["entrypoints"][side]
            check(len(entries) == 1 and entries[0].replace(".", "/") + ".class" in names,
                  f"Invalid {side} entrypoint")
        cfg = json.loads(jar.read("phongloisi.client.mixins.json"))
        check(len(cfg["client"]) == 3 and cfg["refmap"] in names, "Invalid client mixins")
        for item in ["models/near.bin", "models/far.bin", "models/rift.bin", "textures/entity/wings.png",
                     "textures/item/phong_loi_si.png", "models/item/phong_loi_si.json", "icon.png"]:
            check(jar.getinfo(ASSETS + item).file_size > 0, "Missing " + item)
        events = json.loads(jar.read(ASSETS + "sounds.json"))
        audio = {sound.split(":")[1] for event in events.values() for sound in event["sounds"]}
        check(len(audio) == 10, "Expected ten sound files")
        for sound in audio:
            check(jar.read(ASSETS + f"sounds/{sound}.ogg").startswith(b"OggS"), "Invalid sound")
        for lang in ("vi_vn", "en_us"):
            labels = json.loads(jar.read(ASSETS + f"lang/{lang}.json"))
            check(all(e["subtitle"] in labels for e in events.values()), "Missing subtitles")
        recipe = json.loads(jar.read("data/phongloisi/recipe/phong_loi_si.json"))
        check(recipe["result"]["id"] == "phongloisi:phong_loi_si", "Invalid recipe")
        return version.split("+")[0]


def main():
    mod, = (STAGE / "mods").glob("phong-loi-si-*.jar")
    api, = (STAGE / "mods").glob("fabric-api-*.jar")
    version = verify_mod(mod)
    if len(sys.argv) > 1:
        check(sys.argv[1] == "v" + version, "Tag does not match fabric.mod.json")
    check(digest(api) == API_HASH, "Unexpected Fabric API binary")
    with zipfile.ZipFile(api) as jar:
        check("LICENSE-fabric-api" in jar.namelist(), "Missing Fabric API license")
    guide = STAGE / "HUONG-DAN.txt"
    check(mod.name in guide.read_text(encoding="utf-8-sig"), "Stale install guide")
    OUTPUT.mkdir(parents=True, exist_ok=True)
    standalone = OUTPUT / mod.name
    shutil.copyfile(mod, standalone)
    bundle = OUTPUT / f"Phong-Loi-Si-{version}-Fabric-1.21.1.zip"
    with zipfile.ZipFile(bundle, "w") as z:
        for file in (guide, mod, api):
            entry = zipfile.ZipInfo(file.relative_to(STAGE).as_posix())
            entry.create_system = 3
            entry.external_attr = 0o100644 << 16
            z.writestr(entry, file.read_bytes(), compress_type=zipfile.ZIP_DEFLATED)
    with zipfile.ZipFile(bundle) as z:
        check(z.testzip() is None and len(z.namelist()) == 3, "Invalid ZIP")
        check(z.read("mods/" + mod.name) == standalone.read_bytes(), "Different JARs")
    sums = "".join(f"{digest(p)}  {p.name}\n" for p in (standalone, bundle))
    (OUTPUT / "SHA256SUMS.txt").write_bytes(sums.encode("ascii"))
    print(sums, end="")


if __name__ == "__main__":
    main()
