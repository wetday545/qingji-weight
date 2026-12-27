#!/usr/bin/env python3
"""Build the tiny, dependency-free Android APK using only SDK command-line tools.

No Gradle, AndroidX, Kotlin runtime or network libraries end up in the app.
The first run downloads two official Android SDK archives into .android-sdk/.
Run from any directory:  python build.py
"""

from __future__ import annotations

import configparser
import os
import secrets
import shutil
import subprocess
import sys
import urllib.request
import zipfile
from pathlib import Path

ROOT = Path(__file__).resolve().parent
MAIN = ROOT / "app" / "src" / "main"
TEST = ROOT / "app" / "src" / "test" / "java"
BUILD = ROOT / "build"
SDK = ROOT / ".android-sdk"
DIST = ROOT / "dist"
SIGNING = ROOT / "signing"
ANDROID_JAR = SDK / "platforms" / "android-35" / "android.jar"
BUILD_TOOLS = SDK / "build-tools" / "35.0.1"
EXE = ".exe" if os.name == "nt" else ""

VERSION_NAME = "1.0.0"
APK_NAME = f"qingji-weight-v{VERSION_NAME}.apk"

SDK_ARCHIVES = [
    (
        "https://dl.google.com/android/repository/build-tools_r35.0.1_windows.zip",
        BUILD_TOOLS,
    ),
    (
        "https://dl.google.com/android/repository/platform-35_r02.zip",
        SDK / "platforms" / "android-35",
    ),
]


def run(command: list[str], *, env: dict[str, str] | None = None,
        quiet: bool = False) -> subprocess.CompletedProcess[str]:
    if not quiet:
        shown = " ".join(str(part) for part in command[:7])
        if len(command) > 7:
            shown += " ..."
        print("  $ " + shown, flush=True)
    return subprocess.run(
        [str(part) for part in command],
        cwd=ROOT,
        env=env,
        check=True,
        text=True,
        encoding="utf-8",
        errors="replace",
        stdout=subprocess.PIPE if quiet else None,
        stderr=subprocess.STDOUT if quiet else None,
    )


def find_java_tool(name: str) -> str:
    suffix = ".exe" if os.name == "nt" else ""
    candidates: list[Path] = []
    java_home = os.environ.get("JAVA_HOME")
    if java_home:
        candidates.append(Path(java_home) / "bin" / f"{name}{suffix}")
    on_path = shutil.which(name)
    if on_path:
        candidates.append(Path(on_path))
    if os.name == "nt":
        for directory in (
            Path(r"C:\Program Files\Java"),
            Path(r"C:\Program Files\Eclipse Adoptium"),
            Path(r"C:\Program Files\Microsoft"),
        ):
            if directory.is_dir():
                candidates.extend(sorted(directory.glob(f"*/bin/{name}.exe"), reverse=True))
    for candidate in candidates:
        if candidate.is_file():
            return str(candidate)
    raise RuntimeError(
        f"Could not find {name}. Install a JDK (Java 11 or newer) and add its bin folder to PATH."
    )


def download_and_extract(url: str, destination: Path) -> None:
    downloads = SDK / "_downloads"
    downloads.mkdir(parents=True, exist_ok=True)
    archive = downloads / url.rsplit("/", 1)[-1]
    if not archive.is_file() or not zipfile.is_zipfile(archive):
        print(f"Downloading {archive.name} ...", flush=True)
        part = archive.with_suffix(archive.suffix + ".part")
        with urllib.request.urlopen(url, timeout=120) as response, open(part, "wb") as out:
            shutil.copyfileobj(response, out, length=1024 * 1024)
        part.replace(archive)
    print(f"Extracting {archive.name} ...", flush=True)
    with zipfile.ZipFile(archive) as zf:
        names = [name for name in zf.namelist() if name.strip("/")]
        strip_root = 1 if all("/" in name for name in names) else 0
        destination.mkdir(parents=True, exist_ok=True)
        for info in zf.infolist():
            parts = info.filename.split("/")
            relative = "/".join(parts[strip_root:])
            if not relative:
                continue
            target = (destination / relative).resolve()
            if destination.resolve() not in target.parents:
                raise RuntimeError(f"Unsafe path in archive: {info.filename}")
            if info.is_dir():
                target.mkdir(parents=True, exist_ok=True)
            else:
                target.parent.mkdir(parents=True, exist_ok=True)
                with zf.open(info) as source, open(target, "wb") as sink:
                    shutil.copyfileobj(source, sink)


def ensure_sdk() -> None:
    if not (ANDROID_JAR.is_file() and (BUILD_TOOLS / f"aapt2{EXE}").is_file()):
        if os.name != "nt":
            raise RuntimeError(
                "This build script downloads the Windows SDK archives. "
                "On another OS, install Android SDK Platform 35 and Build-Tools 35.0.1, "
                "then link/copy them to .android-sdk/platforms/android-35 and "
                ".android-sdk/build-tools/35.0.1."
            )
        print("Preparing a minimal Android SDK (first run only) ...", flush=True)
        for url, destination in SDK_ARCHIVES:
            if not destination.exists():
                download_and_extract(url, destination)
    if not ANDROID_JAR.is_file():
        raise RuntimeError(f"Missing Android platform jar: {ANDROID_JAR}")
    if not (BUILD_TOOLS / "lib" / "d8.jar").is_file():
        raise RuntimeError(f"Missing build-tools 35.0.1 components in {BUILD_TOOLS}")


def ensure_signing(keytool: str) -> tuple[Path, str, str, str]:
    properties_file = SIGNING / "signing.properties"
    if not properties_file.is_file():
        keystore = SIGNING / "qingji-release.p12"
        if keystore.exists():
            raise RuntimeError(
                "The signing keystore exists but signing/signing.properties is missing. "
                "Restore the properties file so future builds keep the same signature."
            )
        SIGNING.mkdir(parents=True, exist_ok=True)
        password = secrets.token_hex(24)
        alias = "qingji"
        run([
            keytool, "-genkeypair", "-noprompt",
            "-keystore", str(keystore), "-storetype", "PKCS12",
            "-alias", alias, "-keyalg", "RSA", "-keysize", "3072",
            "-validity", "10000",
            "-dname", "CN=Qingji Weight Log, OU=Personal, O=Qingji, C=CN",
            "-storepass", password, "-keypass", password,
        ], quiet=True)
        properties_file.write_text(
            "[signing]\n"
            "storeFile=qingji-release.p12\n"
            "storeType=PKCS12\n"
            f"keyAlias={alias}\n"
            f"storePassword={password}\n"
            f"keyPassword={password}\n",
            encoding="utf-8",
        )

    parser = configparser.ConfigParser(interpolation=None)
    parser.read(properties_file, encoding="utf-8")
    section = parser["signing"]
    keystore = SIGNING / section["storeFile"]
    if not keystore.is_file():
        raise RuntimeError(f"Missing keystore referenced by signing.properties: {keystore}")
    return (keystore, section["keyAlias"], section["storePassword"],
            section.get("keyPassword", section["storePassword"]))


def safe_clean_build() -> None:
    resolved = BUILD.resolve()
    if resolved != (ROOT / "build").resolve() or resolved == ROOT:
        raise RuntimeError(f"Refusing to clean unexpected path: {resolved}")
    if resolved.exists():
        shutil.rmtree(resolved)
    for directory in (
        resolved / "aapt2", resolved / "gen", resolved / "classes",
        resolved / "dex", resolved / "test-classes",
    ):
        directory.mkdir(parents=True, exist_ok=True)


def main() -> int:
    if hasattr(sys.stdout, "reconfigure"):
        sys.stdout.reconfigure(encoding="utf-8", errors="replace")
    print(f"Building Qingji Weight Log v{VERSION_NAME}", flush=True)
    ensure_sdk()
    java = find_java_tool("java")
    javac = find_java_tool("javac")
    keytool = find_java_tool("keytool")
    ensure_signing(keytool)
    safe_clean_build()

    aapt2 = BUILD_TOOLS / f"aapt2{EXE}"
    zipalign = BUILD_TOOLS / f"zipalign{EXE}"
    d8_jar = BUILD_TOOLS / "lib" / "d8.jar"
    apksigner_jar = BUILD_TOOLS / "lib" / "apksigner.jar"

    print("[1/7] Compiling resources", flush=True)
    resources_zip = BUILD / "aapt2" / "resources.zip"
    run([str(aapt2), "compile", "--dir", str(MAIN / "res"), "-o", str(resources_zip)])

    print("[2/7] Linking resources, manifest and R.java", flush=True)
    linked_apk = BUILD / "aapt2" / "linked.apk"
    run([
        str(aapt2), "link",
        "-o", str(linked_apk),
        "-I", str(ANDROID_JAR),
        "--manifest", str(MAIN / "AndroidManifest.xml"),
        "--java", str(BUILD / "gen"),
        "--auto-add-overlay",
        str(resources_zip),
    ])

    print("[3/7] Compiling Java sources", flush=True)
    java_sources = sorted((MAIN / "java").rglob("*.java"))
    java_sources += sorted((BUILD / "gen").rglob("*.java"))
    run([
        javac, "-encoding", "UTF-8", "-source", "8", "-target", "8",
        "-Xlint:-options", "-classpath", str(ANDROID_JAR),
        "-d", str(BUILD / "classes"), *[str(path) for path in java_sources],
    ])

    print("[4/7] Running plain-JVM smoke tests", flush=True)
    test_sources = sorted(TEST.rglob("*.java"))
    test_classpath = os.pathsep.join([str(BUILD / "classes"), str(ANDROID_JAR)])
    run([
        javac, "-encoding", "UTF-8", "-source", "8", "-target", "8",
        "-Xlint:-options", "-classpath", test_classpath,
        "-d", str(BUILD / "test-classes"), *[str(path) for path in test_sources],
    ])
    classpath = os.pathsep.join([str(BUILD / "classes"), str(BUILD / "test-classes")])
    run([java, "-Dfile.encoding=UTF-8", "-cp", classpath,
         "com.qingji.weightlog.SmokeTest"])

    print("[5/7] Converting classes to DEX", flush=True)
    class_files = sorted((BUILD / "classes").rglob("*.class"))
    run([
        java, "-cp", str(d8_jar), "com.android.tools.r8.D8",
        "--release", "--min-api", "23", "--lib", str(ANDROID_JAR),
        "--output", str(BUILD / "dex"), *[str(path) for path in class_files],
    ])

    print("[6/7] Packaging and aligning the APK", flush=True)
    with_dex = BUILD / "with-dex.apk"
    shutil.copyfile(linked_apk, with_dex)
    with zipfile.ZipFile(with_dex, "a", compression=zipfile.ZIP_DEFLATED,
                         compresslevel=9) as apk:
        for dex in sorted((BUILD / "dex").glob("classes*.dex")):
            apk.write(dex, dex.name)
    aligned_apk = BUILD / "aligned.apk"
    run([str(zipalign), "-f", "-p", "4", str(with_dex), str(aligned_apk)])

    print("[7/7] Signing and verifying", flush=True)
    DIST.mkdir(parents=True, exist_ok=True)
    final_apk = DIST / APK_NAME
    keystore, alias, store_password, key_password = ensure_signing(keytool)
    env = os.environ.copy()
    env["QINGJI_STORE_PASS"] = store_password
    env["QINGJI_KEY_PASS"] = key_password
    run([
        java, "-jar", str(apksigner_jar), "sign",
        "--ks", str(keystore), "--ks-type", "PKCS12", "--ks-key-alias", alias,
        "--ks-pass", "env:QINGJI_STORE_PASS", "--key-pass", "env:QINGJI_KEY_PASS",
        "--v1-signing-enabled", "true", "--v2-signing-enabled", "true",
        "--v3-signing-enabled", "true", "--min-sdk-version", "23",
        "--v4-signing-enabled", "false",
        "--out", str(final_apk), str(aligned_apk),
    ], env=env)
    verify = run([
        java, "-jar", str(apksigner_jar), "verify", "--verbose", "--print-certs",
        "--min-sdk-version", "23", str(final_apk),
    ], quiet=True)
    print(verify.stdout.strip())
    if "Verifies" not in verify.stdout:
        raise RuntimeError("APK signature verification did not report success")
    badging = run([
        str(aapt2), "dump", "badging", str(final_apk),
    ], quiet=True).stdout
    (BUILD / "badging.txt").write_text(badging, encoding="utf-8")

    size_kb = final_apk.stat().st_size / 1024
    print(f"\nBuilt {final_apk} ({size_kb:.1f} KiB)")
    for line in badging.splitlines():
        if line.startswith(("package:", "sdkVersion:", "targetSdkVersion:",
                            "uses-permission:", "application-label:")):
            print("  " + line)
    return 0


if __name__ == "__main__":
    raise SystemExit(main())
