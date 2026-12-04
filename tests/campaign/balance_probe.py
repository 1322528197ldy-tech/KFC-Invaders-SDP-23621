"""Run an instrumented, headless automated-player comparison; never uses player saves."""
from pathlib import Path
import argparse
import csv
import hashlib
import io
import json
import re
import subprocess
import tarfile
import tempfile

ROOT = Path(__file__).resolve().parents[2]


def build(ref, destination, javac):
    archive = subprocess.run(["git", "archive", ref, "src", "res"], cwd=ROOT,
                             stdout=subprocess.PIPE, check=True).stdout
    digest = hashlib.sha256()
    changed = []
    with tarfile.open(fileobj=io.BytesIO(archive)) as files:
        for member in files.getmembers():
            if not member.isfile():
                continue
            relative = Path(member.name)
            if relative.is_absolute() or ".." in relative.parts:
                raise ValueError("Unexpected archive path")
            data = files.extractfile(member).read()
            if relative.suffix == ".java":
                digest.update(member.name.encode() + b"\0" + data)
                source = data.decode("utf-8")
                instrumented = source.replace("System.currentTimeMillis()", "probe.SimClock.currentTimeMillis()")
                instrumented = instrumented.replace("System.nanoTime()", "probe.SimClock.nanoTime()")
                instrumented = instrumented.replace("Math.random()", "probe.SimClock.random()")
                instrumented = re.sub(r"new (?:java\.util\.)?Random\(\)", "probe.SimClock.newRandom()", instrumented)
                if member.name == "src/entity/EnemyShipFormation.java":
                    instrumented = instrumented.replace("Collections.shuffle(occupied);",
                                                        "Collections.shuffle(occupied, probe.SimClock.newRandom());")
                    instrumented = instrumented.replace("new HashSet<EnemyShip>()",
                                                        "new java.util.LinkedHashSet<EnemyShip>()")
                if member.name == "src/screen/GameScreen.java":
                    marker = "private void draw() {"
                    assert instrumented.count(marker) == 1
                    instrumented = instrumented.replace(marker, marker + "\n        if (probe.SimClock.skipRendering) return;")
                    # Stabilize collision iteration for the probe; no shipped source is edited.
                    instrumented = instrumented.replace("this.bullets = new HashSet<Bullet>();",
                                                        "this.bullets = new java.util.LinkedHashSet<Bullet>();")
                if instrumented != source:
                    changed.append(member.name)
                data = instrumented.encode("utf-8")
            path = destination / relative
            path.parent.mkdir(parents=True, exist_ok=True)
            path.write_bytes(data)
    classes = destination / "classes"
    classes.mkdir()
    sources = sorted((destination / "src").rglob("*.java"))
    sources += [ROOT / "tests/campaign/probe/SimClock.java", ROOT / "tests/campaign/CampaignBalanceProbe.java"]
    arguments = destination / "compile.args"
    arguments.write_text("\n".join('"' + p.as_posix() + '"' for p in sources), encoding="utf-8")
    with (destination / "compile.log").open("w", encoding="utf-8") as log:
        subprocess.run([str(javac), "--release", "17", "-encoding", "UTF-8", "-d", str(classes),
                        "@" + str(arguments)], stdout=log, stderr=subprocess.STDOUT, check=True)
    return {"ref": ref, "sha": subprocess.check_output(["git", "rev-parse", ref], cwd=ROOT, text=True).strip(),
            "source_sha256": digest.hexdigest(), "instrumented_files": changed}


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--java-home", type=Path, required=True)
    parser.add_argument("--output", type=Path, required=True)
    parser.add_argument("--ref", action="append", default=[], help="Git ref; repeat for comparison")
    parser.add_argument("--stages", default="6,7,8,9")
    parser.add_argument("--seeds", default="11,29,47")
    parser.add_argument("--limit-seconds", type=int, default=240)
    args = parser.parse_args()
    output = args.output.resolve()
    output.mkdir(parents=True, exist_ok=True)
    java = args.java_home / "bin/java.exe"
    javac = args.java_home / "bin/javac.exe"
    refs = args.ref or ["HEAD"]
    results, builds = [], []
    for index, ref in enumerate(refs):
        # The generated runtime, classes, working dirs and saves are disposable and isolated.
        build_dir = Path(tempfile.mkdtemp(prefix=f"probe-{index}-", dir=output))
        metadata = build(ref, build_dir, javac)
        builds.append(metadata)
        for stage in map(int, args.stages.split(",")):
            for seed in map(int, args.seeds.split(",")):
                for use_slots in (False, True):
                    name = f"ref{index}-stage{stage}-seed{seed}-slots{int(use_slots)}"
                    working = build_dir / name
                    working.mkdir()
                    # Saves resolve beside code in some managers. One JVM per trial and a
                    # fresh class-path root prevent both persistent and static carry-over.
                    trial_classes = working / "classes"
                    import shutil
                    shutil.copytree(build_dir / "classes", trial_classes)
                    log_path = output / (name + ".log")
                    with log_path.open("w", encoding="utf-8") as log:
                        subprocess.run([str(java), "-Xmx256m", "-Djava.awt.headless=true", "-Duser.language=en",
                                        "-cp", str(trial_classes) + ";" + str(build_dir / "res"),
                                        "CampaignBalanceProbe", str(stage), str(seed), str(use_slots).lower(),
                                        str(args.limit_seconds)], cwd=working, stdout=log, stderr=subprocess.STDOUT,
                                       check=True, timeout=90)
                    lines = log_path.read_text(encoding="utf-8").splitlines()
                    result = json.loads(next(line[7:] for line in lines if line.startswith("RESULT ")))
                    result.update({"ref": ref, "sha": metadata["sha"]})
                    results.append(result)
                    (output / "results.json").write_text(json.dumps(results, indent=2), encoding="utf-8")
                    print(f"{name}: {result['outcome']} {result['seconds']}s, lost {result['lives_lost']}, "
                          f"used {result['items_used']}, coins {result['coins']}", flush=True)
    (output / "builds.json").write_text(json.dumps(builds, indent=2), encoding="utf-8")
    columns = ["ref", "sha", "stage", "seed", "use_slots", "outcome", "seconds", "planned_enemies",
               "initial_health", "kills", "lives_lost", "life_pickups", "lives_remaining", "items_used",
               "coins", "shots", "peak_hostile_bullets"]
    with (output / "results.csv").open("w", encoding="utf-8", newline="") as file:
        writer = csv.DictWriter(file, fieldnames=columns, extrasaction="ignore")
        writer.writeheader()
        writer.writerows(results)
    print(f"Completed {len(results)} automated trials. Not human difficulty approval.")


if __name__ == "__main__":
    main()
