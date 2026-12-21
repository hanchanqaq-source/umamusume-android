"""Stage the Android CPU libraries, PP-OCRv4 and PP-OCRv6 models and notices under .build/ocr."""

import hashlib
import importlib.metadata
import importlib.util
import struct
import urllib.request
import tarfile
import yaml
import zipfile
from pathlib import Path

import onnxruntime as ort


OUT = Path(__file__).resolve().parents[1] / ".build" / "ocr"
ORT = "1.23.2"
AAR = f"onnxruntime-android-{ORT}.aar"
REPO = f"https://raw.githubusercontent.com/microsoft/onnxruntime/v{ORT}"
DOWNLOADS = {
    AAR: (
        f"https://repo.maven.apache.org/maven2/com/microsoft/onnxruntime/onnxruntime-android/{ORT}/{AAR}",
        "82048d1f462218adae4ba76477089ab0ba76093d84f733540066db1a8ba6b827",
    ),
    "onnxruntime-LICENSE.txt": (
        f"{REPO}/LICENSE",
        "2f07c72751aed99790b8a4869cf2311df85a860b22ded05fa22803587a48922c",
    ),
    "ThirdPartyNotices.txt": (
        f"{REPO}/ThirdPartyNotices.txt",
        "e9e90971a8e75a9a8ac0c6412e29c1202d079998389915aa485f46c816c3b4cc",
    ),
    "Apache-2.0.txt": (
        "https://www.apache.org/licenses/LICENSE-2.0.txt",
        "cfc7749b96f63bd31c3c42b5c471bf756814053e847c10f3eb003417bc523d30",
    ),
}
MODELS = {
    "rec": "48fc40f24f6d2a207a2b1091d3437eb3cc3eb6b676dc3ef9c37384005483683b",
    "det": "d2a7720d45a54257208b1e13e36a8479894cb74155a5efe29462512d42f49da9",
}


def verify(name, data, expected):
    if hashlib.sha256(data).hexdigest() != expected:
        raise ValueError(f"SHA-256 mismatch for {name}")


def prepare_runtime():
    notices = OUT / "assets" / "licenses"
    notices.mkdir(parents=True, exist_ok=True)
    for name, (url, digest) in DOWNLOADS.items():
        cache = OUT / name
        if cache.is_file():
            data = cache.read_bytes()
        else:
            print(f"Fetching {url}", flush=True)
            with urllib.request.urlopen(url, timeout=120) as stream:
                data = stream.read()
        verify(name, data, digest)
        if not cache.is_file():
            cache.write_bytes(data)
        if name != AAR:
            (notices / name).write_bytes(data)

    (notices / "OCR.txt").write_text(
        f"ONNX Runtime Android {ORT}, Copyright (c) Microsoft Corporation, MIT.\n"
        "https://github.com/microsoft/onnxruntime\n"
        "Chinese PP-OCRv4 models and dictionary, PaddlePaddle Authors, Apache-2.0.\n"
        "https://github.com/PaddlePaddle/PaddleOCR\n"
        "PP-OCRv6 small recognition model, PaddlePaddle Authors, Apache-2.0.\n"
        "https://huggingface.co/PaddlePaddle/PP-OCRv6_small_rec_onnx\n"
        "Unmodified weights, dictionary extracted from inference.yml.\n"
        "ONNX models from rapidocr-onnxruntime 1.4.4, RapidAI, Apache-2.0.\n"
        "https://github.com/RapidAI/RapidOCR\n"
        "Model weights unchanged. Dictionary extracted from recognition metadata.\n",
        encoding="utf-8",
    )
    with zipfile.ZipFile(OUT / AAR) as aar:
        aar.extract("classes.jar", OUT)
        for abi in ("arm64-v8a", "x86_64"):
            for library in ("libonnxruntime.so", "libonnxruntime4j_jni.so"):
                name = f"jni/{abi}/{library}"
                data = aar.read(name)
                # ELF64 little endian program headers. Inspect PT_LOAD only.
                start, = struct.unpack_from("<Q", data, 32)
                stride, count = struct.unpack_from("<HH", data, 54)
                alignments = [
                    struct.unpack_from("<Q", data, pos + 48)[0]
                    for pos in range(start, start + stride * count, stride)
                    if struct.unpack_from("<I", data, pos)[0] == 1
                ]
                if not alignments or min(alignments) < 16384:
                    raise ValueError(f"{name} lacks 16 KiB alignment")
                aar.extract(name, OUT)


def prepare_captions():
    # Only read the two pinned regular files, never unpack paths from the archive.
    name = "PP-OCRv6_small_rec_onnx_infer"
    archive = OUT / (name + ".tar")
    expected = "d267ab077a44a0eedb1ea8f8c542d263f211de8e9d7a029bf9fcfff7e5a88fb1"
    if not archive.exists():
        url = "https://paddle-model-ecology.bj.bcebos.com/paddlex/official_inference_model/paddle3.0.0/"
        with urllib.request.urlopen(url + archive.name, timeout=120) as response:
            data = response.read(24 * 1024 * 1024)
        verify(name, data, expected)
        archive.write_bytes(data)
    verify(name, archive.read_bytes(), expected)
    with tarfile.open(archive, "r:") as tar:
        model = tar.extractfile(name + "/inference.onnx").read()
        config = yaml.safe_load(tar.extractfile(name + "/inference.yml").read())
    verify(name, model, "5435fd747c9e0efe15a96d0b378d5bd157e9492ed8fd80edf08f30d02fa24634")
    chars = config["PostProcess"]["character_dict"]
    if len(chars) != 18708 or not all(isinstance(c, str) and c and "\n" not in c and "\r" not in c for c in chars):
        raise ValueError("Unexpected caption dictionary")
    assets = OUT / "assets" / "ocr"
    assets.mkdir(parents=True, exist_ok=True)
    (assets / "caption.onnx").write_bytes(model)
    (assets / "caption.txt").write_bytes(("\n".join(chars) + "\n").encode("utf-8"))


def prepare_models():
    if importlib.metadata.version("rapidocr-onnxruntime") != "1.4.4":
        raise ValueError("Install the rapidocr-onnxruntime version from requirements.txt")
    package = importlib.util.find_spec("rapidocr_onnxruntime")
    source = Path(package.origin).parent / "models"
    assets = OUT / "assets" / "ocr"
    assets.mkdir(parents=True, exist_ok=True)
    for kind, digest in MODELS.items():
        model = source / f"ch_PP-OCRv4_{kind}_infer.onnx"
        data = model.read_bytes()
        verify(model, data, digest)
        (assets / f"{kind}.onnx").write_bytes(data)

    session = ort.InferenceSession(str(assets / "rec.onnx"), providers=["CPUExecutionProvider"])
    chars = session.get_modelmeta().custom_metadata_map["character"].split("\n")
    # CTC blank at index zero and a space after the dictionary are implicit.
    if not all(chars) or len(chars) + 2 != session.get_outputs()[0].shape[-1]:
        raise ValueError("Recognition dictionary does not match the model")
    (assets / "keys.txt").write_bytes(("\n".join(chars) + "\n").encode("utf-8"))
    print(f"PP-OCRv4: {len(chars)} characters")


if __name__ == "__main__":
    prepare_runtime()
    prepare_models()
    prepare_captions()
    print(f"PP-OCRv6 Small: 18708 characters. Android OCR assets ready in {OUT}")
