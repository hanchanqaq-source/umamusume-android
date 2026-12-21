r"""Build the local test APK on Windows x64 with Python and the Android SDK.

    python build_android.py --setup
    .venv\Scripts\python.exe android\prepare_ocr.py
    python build_android.py

Only --setup downloads tools. Keep .build/signing private and back it up if
future builds must upgrade the same installation without losing app data.
"""

import argparse
import hashlib
import os
from pathlib import Path
import secrets
import shutil
import subprocess
import tempfile
import urllib.request
import xml.etree.ElementTree as ET
import zipfile


ROOT = Path(__file__).resolve().parent
BUILD = ROOT / ".build"
SRC = ROOT / "android"
APK = ROOT / "dist" / "UmaFarm-android.apk"
OCR = BUILD / "ocr"
JDK = BUILD / "jdk-17"
SDK = BUILD / "android-sdk"
TOOLS = SDK / "build-tools" / "35.0.1"
PLATFORM = SDK / "platforms" / "android-35"
ANDROID_JAR = PLATFORM / "android.jar"
ANDROID_NS = "{http://schemas.android.com/apk/res/android}"

# SHA-256 of the pinned official archives. Google SDK downloads were also
# checked against Google's android/repository/repository2-3.xml.
PACKAGES = (
    (
        JDK,
        "https://corretto.aws/downloads/resources/17.0.21.1.2/"
        "amazon-corretto-17.0.21.1.2-windows-x64-jdk.zip",
        "2c8f079d861a42574718085186dccd0a15376dd6922f6abd395b4be436d780c2",
    ),
    (
        PLATFORM,
        "https://dl.google.com/android/repository/platform-35_r02.zip",
        "0988cacad01b38a18a47bac14a0695f246bc76c1b06c0eeb8eb0dc825ab0c8e0",
    ),
    (
        TOOLS,
        "https://dl.google.com/android/repository/build-tools_r35.0.1_windows.zip",
        "79748cb4ab64b61fa678af21639985c7e394d874a4e31f082f4026d5c57e01a3",
    ),
)


def sha256(path):
    digest = hashlib.sha256()
    with path.open("rb") as f:
        for chunk in iter(lambda: f.read(1024 * 1024), b""):
            digest.update(chunk)
    return digest.hexdigest()


def setup():
    print("Android SDK terms: https://developer.android.com/studio/terms")
    cache = BUILD / "downloads"
    cache.mkdir(parents=True, exist_ok=True)
    for target, url, expected in PACKAGES:
        if target.exists():
            continue
        archive = cache / url.rsplit("/", 1)[1]
        with tempfile.TemporaryDirectory(dir=BUILD) as tmp:
            work = Path(tmp)
            if not archive.exists() or sha256(archive) != expected:
                print("Downloading", archive.name, flush=True)
                partial = work / "download.zip"
                with urllib.request.urlopen(url, timeout=120) as data, partial.open("wb") as f:
                    shutil.copyfileobj(data, f)
                if sha256(partial) != expected:
                    raise SystemExit(f"SHA-256 mismatch: {url}")
                partial.replace(archive)
            print("Extracting", archive.name, flush=True)
            with zipfile.ZipFile(archive) as package:
                package.extractall(work)
            folder, = work.iterdir()
            target.parent.mkdir(parents=True, exist_ok=True)
            folder.rename(target)


def run(*args, env=None):
    subprocess.run(args, cwd=ROOT, check=True, env=env)


def check_tools():
    for item in (JDK / "bin/java.exe", JDK / "bin/javac.exe", JDK / "bin/keytool.exe",
                 TOOLS / "aapt2.exe", TOOLS / "zipalign.exe", TOOLS / "lib/d8.jar",
                 TOOLS / "lib/apksigner.jar", TOOLS / "core-lambda-stubs.jar", ANDROID_JAR):
        if not item.is_file():
            raise SystemExit(f"Missing {item}. Run python build_android.py --setup first.")


def sign_and_check(work):
    signing = BUILD / "signing"
    key = signing / "local.p12"
    password = signing / "password.txt"
    if not signing.exists():
        # Publish the pair together. Never silently replace an existing key.
        tmp = work / "signing"
        tmp.mkdir()
        secret = secrets.token_hex(24)
        (tmp / password.name).write_text(secret, encoding="ascii")
        run(JDK / "bin/keytool.exe", "-J-Dfile.encoding=UTF-8", "-genkeypair", "-noprompt",
            "-storetype", "PKCS12",
            "-keystore", tmp / key.name, "-storepass:env", "UMAFARM_PASS",
            "-alias", "local", "-keyalg", "RSA", "-keysize", "3072",
            "-validity", "10000", "-dname", "CN=UmaFarm Local Test",
            env=dict(os.environ, UMAFARM_PASS=secret))
        tmp.rename(signing)
    if not key.is_file() or not password.is_file():
        raise SystemExit("Incomplete .build/signing. Restore both files from your backup.")

    aligned, signed = work / "aligned.apk", work / APK.name
    signer = (JDK / "bin/java.exe", "-jar", TOOLS / "lib/apksigner.jar")
    run(TOOLS / "zipalign.exe", "-P", "16", "4", work / "base.apk", aligned)
    run(*signer, "sign", "--ks", key, "--ks-key-alias", "local", "--ks-pass",
        f"file:{password}", "--v4-signing-enabled", "false", "--out", signed, aligned)
    run(*signer, "verify", "--verbose", "--print-certs", signed)
    run(TOOLS / "zipalign.exe", "-c", "-P", "16", "4", signed)
    return signed


def add_portraits(out):
    """Optional offline pack. Never include arbitrary files from the private working directory."""
    directory = BUILD / "portraits"
    roster = directory / "roster.tsv"
    if not roster.is_file():
        return
    data = roster.read_text(encoding="utf-8-sig")
    lines = data.splitlines()
    if not 1 <= len(lines) <= 2048:
        raise ValueError("Invalid roster size")
    seen = set()
    for line in lines:
        fields = line.split("\t")
        key = fields[0]
        if (len(fields) != 6 or len(key) != 6 or not key.isascii() or not key.isdigit()
                or key in seen or not fields[1] or not fields[2]
                or fields[5] not in ("-1", "0", "1", "2", "3", "4", "5")):
            raise ValueError("Invalid portrait entry")
        seen.add(key)
        # Include templates for future pulls. Only confirmed ownership is selectable.
        image = directory / (key + ".png")
        if image.is_file():
            png = image.read_bytes()
            if (not png.startswith(b"\x89PNG\r\n\x1a\n") or len(png) > 2_000_000
                    or not all(0 < int.from_bytes(png[i:i+4], "big") <= 1024 for i in (16, 20))):
                raise ValueError("Expected a small PNG portrait")
            out.writestr(zipfile.ZipInfo("assets/portraits/" + image.name), png)
    traits = directory / "aptitudes.tsv"
    if traits.is_file():
        selected = {}
        for row in traits.read_text(encoding="ascii").splitlines():
            key, values = row.split("\t")
            if key in seen:
                if key in selected or len(values) != 10 or not set(values) <= set("SABCDEFG"):
                    raise ValueError("Invalid base aptitude")
                selected[key] = values
        payload = "".join(k + "\t" + v + "\n" for k, v in sorted(selected.items()))
        out.writestr(zipfile.ZipInfo("assets/portraits/aptitudes.tsv"), payload.encode("ascii"))
    out.writestr(zipfile.ZipInfo("assets/portraits/roster.tsv"), data.encode("utf-8"), compress_type=zipfile.ZIP_DEFLATED)


def add_materials(out):
    """Optional local item artwork. Use explicit IDs, never include the whole directory."""
    directory = BUILD / "items"
    ids = {1, 4, 7, 10, 13, 32, 34, 35, 44, 58, 59, *range(69, 93), 95, 96, 97, 110, *range(116, 121),
           *range(101, 107), 134, 168, 175, 176, 177, 179}
    for key in sorted(ids):
        image = directory / f"{key}.png"
        if not image.is_file():
            continue
        png = image.read_bytes()
        if (not png.startswith(b"\x89PNG\r\n\x1a\n") or len(png) > 500000
                or not all(0 < int.from_bytes(png[i:i+4], "big") <= 512 for i in (16, 20))):
            raise ValueError("Expected a small PNG material icon")
        out.writestr(zipfile.ZipInfo("assets/items/" + image.name), png)


def build(work, abi=None):
    manifest = SRC / "AndroidManifest.xml"
    doc = ET.parse(manifest)
    minimum = doc.find("uses-sdk").attrib[ANDROID_NS + "minSdkVersion"]
    app_sources = sorted((SRC / "src").rglob("*.java"))
    if not app_sources:
        raise SystemExit("No Java sources in android/src.")
    assets = OCR / "assets"
    runtime = OCR / "classes.jar"
    # Keep the portable APK by default. On dedicated devices ship only the matching runtime.
    targets = (abi,) if abi else ("arm64-v8a", "x86_64")
    libraries = [OCR / "jni" / arch / lib for arch in targets
                 for lib in ("libonnxruntime.so", "libonnxruntime4j_jni.so")]
    models = [assets / "ocr" / name for name in ("rec.onnx", "keys.txt", "caption.onnx", "caption.txt")]
    required = [runtime, *libraries, *models]
    if not libraries or not all(p.is_file() for p in required) or not (assets / "licenses").is_dir():
        raise SystemExit(r"Run .venv\Scripts\python.exe android\prepare_ocr.py first.")

    resources = work / "resources.zip"
    base = work / "base.apk"
    generated, classes, dex = (work / d for d in ("gen", "classes", "dex"))
    for folder in (generated, classes, dex):
        folder.mkdir()
    run(TOOLS / "aapt2.exe", "compile", "--dir", SRC / "res", "-o", resources)
    run(TOOLS / "aapt2.exe", "link", "-I", ANDROID_JAR, "--manifest", manifest,
        "--java", generated, "-o", base, resources)
    boot = os.pathsep.join(map(str, (ANDROID_JAR, TOOLS / "core-lambda-stubs.jar")))
    run(JDK / "bin/javac.exe", "-J-Dfile.encoding=UTF-8", "-encoding", "UTF-8",
        "-proc:none", "-source", "8", "-target", "8", "-bootclasspath", boot, "-classpath", runtime,
        "-d", classes, *app_sources, *sorted(generated.rglob("*.java")))
    # D8 accepts an archive of .class files. Fixed timestamps keep rebuilds stable.
    jar = work / "app.jar"
    with zipfile.ZipFile(jar, "w") as out:
        for file in sorted(classes.rglob("*.class")):
            out.writestr(zipfile.ZipInfo(file.relative_to(classes).as_posix()), file.read_bytes())
    run(JDK / "bin/java.exe", "-cp", TOOLS / "lib/d8.jar", "com.android.tools.r8.D8",
        "--release", "--min-api", minimum, "--lib", ANDROID_JAR, "--output", dex, jar, runtime)
    with zipfile.ZipFile(base, "a") as out:
        # Add raw assets with consistent ZIP headers and timestamps. Leave
        # ONNX models and native libraries uncompressed for direct access.
        # Only explicit models and notices belong in the APK. Leave the unused detector in the cache.
        for file in sorted([*models, *(assets / "licenses").glob("*.txt")]):
            if file.is_file():
                name = file.relative_to(OCR).as_posix()
                method = zipfile.ZIP_DEFLATED if file.suffix == ".txt" else zipfile.ZIP_STORED
                out.writestr(zipfile.ZipInfo(name), file.read_bytes(), compress_type=method)
        add_portraits(out)
        add_materials(out)
        # Optional reference index. No scripts, links, execution rules or other files.
        reference = BUILD / "tw-reference.tsv"
        if reference.is_file():
            if reference.stat().st_size > 8 * 1024 * 1024:
                raise ValueError("Reference index exceeds 8 MiB")
            payload = reference.read_bytes()
            lines = payload.decode("utf-8").splitlines()
            if not 0 < len(lines) <= 30000 or any(
                len(row) > 2400 or row.count("\t") != 3 or not all(row.split("\t"))
                or row.split("\t", 1)[0] not in {"角色事件", "支援事件", "剧本与通用", "技能", "支援卡"}
                for row in lines
            ):
                raise ValueError("Invalid reference index")
            out.writestr(zipfile.ZipInfo("assets/tw-reference.tsv"), payload, compress_type=zipfile.ZIP_DEFLATED)
        for file in sorted(dex.glob("classes*.dex")):
            out.writestr(zipfile.ZipInfo(file.name), file.read_bytes())
        for file in libraries:
            out.writestr(zipfile.ZipInfo(f"lib/{file.parent.name}/{file.name}"), file.read_bytes())
    signed = sign_and_check(work)
    digest = sha256(signed)
    APK.parent.mkdir(parents=True, exist_ok=True)
    # Copy out of Python's private temporary directory so the published
    # APK inherits the destination's permissions, including on Windows.
    staged = APK.with_suffix(".apk.tmp")
    shutil.copyfile(signed, staged)
    staged.replace(APK)
    APK.with_suffix(".apk.sha256").write_text(f"{digest}  {APK.name}\n", encoding="ascii")
    print(f"{APK}\nSHA-256 {digest}")


if __name__ == "__main__":
    parser = argparse.ArgumentParser(description="Build the UmaFarm Android test APK (Windows x64)")
    parser.add_argument("--setup", action="store_true", help="Install pinned build tools locally and exit")
    parser.add_argument("--abi", choices=("x86_64", "arm64-v8a"), help="Build for just one CPU architecture")
    args = parser.parse_args()
    if args.abi:
        APK = APK.with_name(f"{APK.stem}-{args.abi}.apk")
    if args.setup:
        setup()
        check_tools()
        run(JDK / "bin/java.exe", "-version")
        run(TOOLS / "aapt2.exe", "version")
    else:
        check_tools()
        with tempfile.TemporaryDirectory(dir=BUILD) as temp:
            build(Path(temp), args.abi)
