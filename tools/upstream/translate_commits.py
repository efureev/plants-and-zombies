#!/usr/bin/env python3
"""Rewrite commits of the original mod into this fork's layout, ready for `git cherry-pick`.

The original keeps client code in src/client, uses the `plantz` namespace and Fabric's files; here everything is in
src/main under `sproutsquad`. Picked as they are, its commits conflict on almost every line that names an id. This
script makes a copy of each commit (and of its parent) with paths and ids already translated, so that a cherry-pick
conflicts only where both sides really changed the same thing. Author, date and message are kept, with
`(cherry picked from commit <hash>)` added. Files outside src/ and Fabric's own files are left out.

Usage: python3 tools/upstream/translate_commits.py <from>..<to> > commits.txt
       one line per non-merge commit, oldest first: <original hash> <translated hash or "-" when nothing is left>
Then:  git cherry-pick <translated hash>, for each of them.
Structures (.nbt) need nbtlib (see nbt_rename.py); without it they are taken over unchanged, with a warning.
"""
import io
import os
import re
import subprocess
import sys
import tempfile
from pathlib import Path

sys.path.insert(0, str(Path(__file__).parent))
SKIP = re.compile(r"(^(?!src/))|fabric\.mod\.json$|\.accesswidener$|\.classtweaker$|/\.DS_Store$")
TEXT = {".json", ".mcmeta", ".fsh", ".vsh", ".glsl", ".txt", ".toml"}
CODE = {".kt", ".java"}
LITERAL = re.compile(r'"((?:[^"\\\n]|\\.)*)"')

# rename_token is the rule of rename_modid.py, which runs as a script on import
_source = (Path(__file__).parent / "rename_modid.py").read_text(encoding="utf-8")
_scope = {"re": re, "OLD": "plantz", "NEW": "sproutsquad"}
exec(_source[_source.index("def rename_token"):_source.index("def process_resource")], _scope)
rename_token = _scope["rename_token"]


def git(*args, data=None, env=None) -> bytes:
    return subprocess.run(["git", *args], input=data, env=env, check=True, stdout=subprocess.PIPE).stdout


def new_path(path: str) -> str:
    path = path.replace("src/client/", "src/main/", 1)
    path = re.sub(r"^(src/main/resources/(?:assets|data))/plantz/", r"\1/sproutsquad/", path)
    return re.sub(r"^(src/main/resources)/plantz\.", r"\1/sproutsquad.", path)


def literals(line: str) -> str:
    return LITERAL.sub(lambda m: m.group(0) if "joshxviii" in m.group(1) else '"' + rename_token(m.group(1)) + '"', line)


def translate_nbt(data: bytes) -> bytes:
    try:
        import nbtlib
        sys.argv, saved = ["nbt_rename"], sys.argv
        import nbt_rename
        sys.argv = saved
    except ImportError:
        print("warning: nbtlib is missing, a structure keeps the old ids", file=sys.stderr)
        return data
    with tempfile.NamedTemporaryFile(suffix=".nbt") as f:
        f.write(data)
        f.flush()
        file, hits = nbtlib.load(f.name), []
        nbt_rename.walk(file, hits)
        if not hits:
            return data
        file.save(f.name)
        return Path(f.name).read_bytes()


def translate(data: bytes, suffix: str) -> bytes:
    if suffix == ".nbt":
        return translate_nbt(data)
    text = data.decode("utf-8")
    if suffix in CODE:
        return literals(text).encode("utf-8")
    lines = [line if "joshxviii" in line else re.sub("<plantz:", "<sproutsquad:", literals(line)) for line in text.split("\n")]
    return "\n".join(lines).encode("utf-8")


blobs: dict[tuple[str, str], str] = {}
trees: dict[str, str] = {}


def blob(sha: str, suffix: str) -> str:
    if suffix not in TEXT | CODE | {".nbt"}:
        return sha
    if (sha, suffix) not in blobs:
        data = git("cat-file", "blob", sha)
        new = translate(data, suffix)
        blobs[sha, suffix] = sha if new == data else git("hash-object", "-w", "--stdin", data=new).decode().strip()
    return blobs[sha, suffix]


def tree(commit: str) -> str:
    source = git("rev-parse", commit + "^{tree}").decode().strip()
    if source not in trees:
        out = io.StringIO()
        for entry in git("ls-tree", "-r", "-z", source).decode().split("\0"):
            if not entry:
                continue
            meta, path = entry.split("\t", 1)
            mode, _, sha = meta.split()
            if not SKIP.search(path):
                out.write(f"{mode} {blob(sha, Path(path).suffix)}\t{new_path(path)}\0")
        with tempfile.TemporaryDirectory() as folder:
            env = dict(os.environ, GIT_INDEX_FILE=os.path.join(folder, "index"))
            git("update-index", "-z", "--index-info", data=out.getvalue().encode(), env=env)
            trees[source] = git("write-tree", env=env).decode().strip()
    return trees[source]


if __name__ == "__main__":
    for commit in git("rev-list", "--reverse", "--topo-order", "--no-merges", sys.argv[1]).decode().split():
        before, after = tree(commit + "^"), tree(commit)
        if before == after:
            print(commit, "-", flush=True)
            continue
        parent = git("commit-tree", before, "-m", "parent of " + commit).decode().strip()
        name, mail, date = git("show", "-s", "--format=%an%x00%ae%x00%aI", commit).decode().rstrip("\n").split("\0")
        message = git("show", "-s", "--format=%B", commit).decode().rstrip() + f"\n\n(cherry picked from commit {commit})\n"
        env = dict(os.environ, GIT_AUTHOR_NAME=name, GIT_AUTHOR_EMAIL=mail, GIT_AUTHOR_DATE=date)
        print(commit, git("commit-tree", after, "-p", parent, data=message.encode(), env=env).decode().strip(), flush=True)
