"""Puts a build made on this laptop on the project's public releases page, where the app looks for updates.

Usage: python tools/release/publish-update.py android/build/updates/pagewell-<version>-<number>.apk notes.txt
       python tools/release/publish-update.py --last      (prints the highest build number published)

Run it after the commit the build was made from is pushed. It replaces the files of the "latest" release, new ones
first, so a phone never finds the page empty, and moves the "latest" tag to the pushed commit. It signs in with the
GitHub login git already has on this computer, which is never printed.
"""
import json
import pathlib
import re
import subprocess
import sys
import urllib.request

REPO = "https://api.github.com/repos/anshuly315/My-Reader"
NAME = re.compile(r"-(\d+)\.apk$")


def call(method, url, token=None, data=None, kind="application/json"):
    headers = {"Accept": "application/vnd.github+json", "Content-Type": kind}
    if token:
        headers["Authorization"] = f"Bearer {token}"
    request = urllib.request.Request(url, data=data, method=method, headers=headers)
    with urllib.request.urlopen(request, timeout=900) as answer:
        body = answer.read()
        return json.loads(body) if body else None


def published():
    """The highest build number among the published files."""
    codes = [int(m.group(1)) for r in call("GET", f"{REPO}/releases?per_page=10")
             for a in r["assets"] if (m := NAME.search(a["name"]))]
    if not codes:
        # Never guess: a build numbered below the installed one would not update the app.
        sys.exit("No published build found on the releases page; check the page before building.")
    return max(codes)


def main():
    if sys.argv[1:] == ["--last"]:
        print(published())
        return
    apk, notes = pathlib.Path(sys.argv[1]), pathlib.Path(sys.argv[2]).read_text(encoding="utf-8").strip()
    code = int(NAME.search(apk.name).group(1))
    if code <= published():
        sys.exit(f"Build {code} is not newer than what is published; the app would not offer it.")
    run = lambda *a: subprocess.run(a, capture_output=True, text=True, check=True).stdout.strip()
    head = run("git", "rev-parse", "HEAD")
    if run("git", "rev-parse", "origin/flowfolio-ai-reader") != head:
        sys.exit("Push this commit to flowfolio-ai-reader first: the published app must match the published code.")
    if run("git", "status", "--porcelain"):
        sys.exit("There are uncommitted changes; the build may not match the pushed code.")
    login = subprocess.run(["git", "credential", "fill"], input="protocol=https\nhost=github.com\n\n",
                           capture_output=True, text=True, check=True).stdout
    token = dict(line.split("=", 1) for line in login.splitlines() if "=" in line)["password"]

    release = call("GET", f"{REPO}/releases/tags/latest", token)
    old = release["assets"]
    upload = release["upload_url"].split("{")[0]
    data = apk.read_bytes()
    for name in (apk.name, f"my-reader-{code}.tmp"):
        asset = call("POST", f"{upload}?name={name}", token, data, "application/vnd.android.package-archive")
        print("uploaded", asset["name"], asset["size"])
        fresh = asset
    for a in old:
        call("DELETE", f"{REPO}/releases/assets/{a['id']}", token)
    # The old name stays too, so existing download links keep working.
    call("PATCH", f"{REPO}/releases/assets/{fresh['id']}", token, json.dumps({"name": "my-reader.apk"}).encode())
    call("PATCH", f"{REPO}/git/refs/tags/latest", token, json.dumps({"sha": head, "force": True}).encode())
    # The app shows this text as "What's new", so it is the reader's notes and nothing else.
    done = call("PATCH", f"{REPO}/releases/{release['id']}", token, json.dumps({"body": notes}).encode())
    print("Published", done["html_url"])


if __name__ == "__main__":
    main()
