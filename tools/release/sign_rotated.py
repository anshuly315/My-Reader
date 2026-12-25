"""Signs an APK with Pagewell's private key, with the record that the old public key handed over to it (ADR-0064).

Usage: python -I tools/release/sign_rotated.py <in.apk> <out.apk>

Until 25 December 2026 every sideloaded build was signed with a key kept in this public repository, so anyone could
sign an "update" that Android would accept. A phone that still has such a build only takes an update that proves the
hand-over: it is signed with both keys and carries the rotation record ("lineage"). The result installs over old
installs and new ones; after it, the phone refuses anything signed with the old key alone.

Reads keystore.properties in the owner's pagewell-signing folder, or the file PAGEWELL_SIGNING names. No password is
printed or put on a command line.
"""
import os
import pathlib
import subprocess
import sys

NEW_CERT = "368cd0616520b445f5ec78d3a1727d8996148d7775ea42c9cd7235ac279a1d0d"


def read(path):
    lines = (line.strip() for line in path.read_text(encoding="utf-8").splitlines())
    return dict(line.split("=", 1) for line in lines if "=" in line and not line.startswith("#"))


def apksigner():
    sdk = os.environ.get("ANDROID_HOME") or os.path.join(os.environ.get("LOCALAPPDATA", ""), "Android", "Sdk")
    versions = (pathlib.Path(sdk) / "build-tools").iterdir()
    newest = max(versions, key=lambda v: [int(x) if x.isdigit() else 0 for x in v.name.split(".")])
    return str(newest / ("apksigner.bat" if os.name == "nt" else "apksigner"))


def run(env, *command):
    done = subprocess.run(command, env=env, capture_output=True, text=True)
    if done.returncode:
        sys.exit(f"{command[1]} failed:\n{(done.stdout + done.stderr)[-1500:]}")
    return done.stdout


def main():
    if len(sys.argv) != 3:
        sys.exit(__doc__)
    source, target = (pathlib.Path(a).resolve() for a in sys.argv[1:])
    settings = pathlib.Path(
        os.environ.get("PAGEWELL_SIGNING") or pathlib.Path.home() / "pagewell-signing" / "keystore.properties"
    )
    if not settings.is_file():
        sys.exit(f"The private signing key is not set up on this computer ({settings}).")
    p = read(settings)
    new, old, lineage = (settings.parent / p[k] for k in ("storeFile", "oldStoreFile", "lineageFile"))
    for needed in (source, new, old, lineage):
        if not needed.is_file():
            sys.exit(f"Missing: {needed}")
    env = dict(os.environ, SIGN_OLD=p["oldStorePassword"], SIGN_STORE=p["storePassword"], SIGN_KEY=p["keyPassword"])
    env.setdefault("JAVA_HOME", "C:/Program Files/Android/Android Studio1/jbr")
    tool = apksigner()
    run(
        env, tool, "sign",
        "--ks", str(old), "--ks-key-alias", p["oldKeyAlias"], "--ks-pass", "env:SIGN_OLD", "--key-pass", "env:SIGN_OLD",
        "--next-signer",
        "--ks", str(new), "--ks-key-alias", p["keyAlias"], "--ks-pass", "env:SIGN_STORE", "--key-pass", "env:SIGN_KEY",
        "--lineage", str(lineage),
        # The new key counts from Android 9, the first to understand a hand-over; apksigner's own default is 13.
        "--rotation-min-sdk-version", "28", "--v4-signing-enabled", "false",
        "--out", str(target), str(source)
    )
    certs = run(env, tool, "verify", "--print-certs", "--min-sdk-version", "29", str(target))
    if NEW_CERT not in certs:
        target.unlink()
        sys.exit("The signed APK does not carry Pagewell's own key.")
    print(f"Signed {target}")


if __name__ == "__main__":
    main()
