"""Run the offline contract and JVM suites in a fresh temporary directory."""
from pathlib import Path
import os
import shutil
import subprocess
import sys
from tempfile import TemporaryDirectory

ROOT = Path(__file__).resolve().parents[1]
PACKAGE = "io.github.umafarm.local"
SOURCE = ROOT / "android" / "src"
TESTS = ROOT / "tests" / "android"


def tool(name):
    home = os.environ.get("JAVA_HOME")
    if home:
        binary = Path(home) / "bin" / (name + (".exe" if os.name == "nt" else ""))
        if binary.is_file():
            return str(binary)
    found = shutil.which(name)
    if not found:
        raise SystemExit("JDK 17 required. Set JAVA_HOME or put java and javac on PATH.")
    return found


def run(*args):
    subprocess.run(args, cwd=ROOT, check=True)


def main():
    suites = sorted(TESTS.glob("*Test.java"))
    if not suites:
        raise SystemExit("No JVM tests found")
    run(sys.executable, "-B", "-X", "utf8", "docs/research/verify_research_contract.py")
    with TemporaryDirectory(prefix="umafarm-check-") as classes:
        run(tool("javac"), "-encoding", "UTF-8", "--release", "8", "-proc:none",
            "-d", classes, "-sourcepath", str(SOURCE), *map(str, suites))
        for suite in suites:
            run(tool("java"), "-Dfile.encoding=UTF-8", "-cp", classes, PACKAGE + "." + suite.stem)
    # Run frame fixtures separately so the JVM-only pixel source cannot shadow
    # the real Android UraFrame in another suite or in the application.
    frames = TESTS / "frames"
    with TemporaryDirectory(prefix="umafarm-frames-") as classes:
        run(tool("javac"), "-encoding", "UTF-8", "--release", "8", "-proc:none",
            "-d", classes, "-sourcepath", str(frames),
            str(SOURCE.joinpath(*PACKAGE.split("."), "UraTeam.java")),
            str(frames / "UraDeckPageTest.java"))
        run(tool("java"), "-cp", classes, PACKAGE + ".UraDeckPageTest")
    print(f"PASS: {len(suites)+1} JVM suites + synthetic contract. No Android device test.")


if __name__ == "__main__":
    main()
