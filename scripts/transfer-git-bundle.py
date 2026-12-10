#!/usr/bin/env python3
"""Resume one verified VANILLA bundle or an ordered manifest with native Git."""

import argparse
import contextlib
from http.client import HTTPException
import ipaddress
import json
import os
from pathlib import Path
import re
import shutil
import signal
import subprocess
import sys
import tempfile
from urllib.parse import unquote, urljoin, urlsplit
from urllib.request import HTTPRedirectHandler, ProxyHandler, Request, build_opener


MAX_NATIVE_OUTPUT = 2 * 1024 * 1024
MAX_PLAN_OUTPUT = 8 * 1024 * 1024
MAX_MANIFEST_BYTES = 256 * 1024
MAX_MANIFEST_ENTRIES = 64
MAX_WEB_OUTPUT = 2 * 1024 * 1024
MAX_BEARER_BYTES = 8192
GIT_TIMEOUT = 300
PLAN_TIMEOUT = 360
INPUT_ERRORS = (OSError, ValueError, KeyError, TypeError, RecursionError, subprocess.TimeoutExpired)


class TransferError(Exception):
    pass


def ssh_destination(value):
    try:
        url = urlsplit(value)
        if (url.scheme == "ssh" and url.username == "git" and url.password is None
                and url.hostname and (url.port is None or url.port > 0)
                and url.path.startswith("/~/") and url.path.endswith(".git")
                and not url.query and not url.fragment and not re.search(r"[\x00-\x20\x7f]", value)):
            return value
    except ValueError:
        pass
    raise argparse.ArgumentTypeError("Use the repository's advertised ssh://git@ destination.")


def source_digest(value):
    if not re.fullmatch(r"[0-9a-f]{64}", value):
        raise argparse.ArgumentTypeError("Use the lowercase SHA-256 from bundle verification.")
    return value


def repository_api(value):
    try:
        uri = urlsplit(value)
        host = uri.hostname
        loopback = host == "localhost"
        if host and not loopback:
            with contextlib.suppress(ValueError):
                loopback = ipaddress.ip_address(host).is_loopback
        if ((uri.scheme == "https" or (uri.scheme == "http" and loopback)) and host
                and uri.username is None and (uri.port is None or uri.port > 0)
                and re.fullmatch(r"/api/repositories/[0-9a-f]{8}(?:-[0-9a-f]{4}){3}-[0-9a-f]{12}", uri.path)
                and not re.search(r"[\x00-\x20\x7f?#]", value)):
            return value
    except ValueError:
        pass
    raise argparse.ArgumentTypeError("Use the repository's advertised HTTPS or loopback HTTP API address.")


def local_bearer_origin(value):
    try:
        uri = urlsplit(value)
        if (uri.hostname and uri.username is None and (uri.port is None or uri.port > 0)
                and uri.path in ("", "/") and not re.search(r"[\x00-\x20\x7f?#%\\]", value)
                and (uri.scheme == "https" or (uri.scheme == "http" and uri.hostname == "127.0.0.1"))):
            return origin_identity(uri)
    except ValueError:
        pass
    raise argparse.ArgumentTypeError("Use the exact HTTPS or 127.0.0.1 HTTP origin for the LOCAL bearer.")


def parse_args():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--java", default="java", help="Java 21 executable")
    parser.add_argument("--jar", type=Path, required=True, help="Packaged Magrathea executable")
    parser.add_argument("--bundle", type=Path, help="Staged standalone SHA-1 bundle")
    parser.add_argument("--bundle-sha256", type=source_digest)
    parser.add_argument("--scratch-dir", type=Path, required=True)
    parser.add_argument("--destination", type=ssh_destination)
    parser.add_argument("--capture-receipt", type=Path, help="Verified source capture receipt for default restoration")
    parser.add_argument("--repository-api", type=repository_api, help="Stable repository detail link for default restoration")
    parser.add_argument("--manifest", type=Path, help="Ordered JSON array of verified VANILLA transfers")
    parser.add_argument("--preflight-only", action="store_true", help="Inspect a manifest without publishing refs or changing HEAD")
    parser.add_argument("--local-bearer-origin", type=local_bearer_origin,
                        help="Read one LOCAL bearer from stdin and send it only to this API origin")
    options = parser.parse_args()
    single = (options.bundle, options.bundle_sha256, options.destination)
    restoration = (options.capture_receipt, options.repository_api)
    if options.manifest is not None and any((*single, *restoration)):
        parser.error("Use --manifest or the three single-bundle arguments.")
    if options.manifest is None and not all(single):
        parser.error("Provide --manifest or --bundle, --bundle-sha256 and --destination.")
    if options.preflight_only and options.manifest is None:
        parser.error("Use --preflight-only with --manifest.")
    if any(restoration) and not all(restoration):
        parser.error("Provide --capture-receipt and --repository-api together.")
    return options


def run(command, cwd, env, output, timeout, limit=None):
    if limit is not None:
        command = ["prlimit", f"--fsize={limit + 1}", "--", *command]
    with contextlib.ExitStack() as stack:
        stdout = stack.enter_context(output.open("wb")) if output else subprocess.DEVNULL
        child = stack.enter_context(subprocess.Popen(
            command, cwd=cwd, env=env, stdin=subprocess.DEVNULL, stdout=stdout,
            stderr=subprocess.DEVNULL, start_new_session=True,
        ))
        try:
            status = child.wait(timeout=timeout)
        except (subprocess.TimeoutExpired, KeyboardInterrupt):
            with contextlib.suppress(ProcessLookupError):
                os.killpg(child.pid, signal.SIGKILL)
            child.wait()
            raise
    if limit is not None and output.stat().st_size > limit:
        raise TransferError("Native Git output exceeded the transfer limit.")
    return status


def git_environment(work, protocol):
    ssh_settings = {"GIT_SSH", "GIT_SSH_COMMAND", "GIT_SSH_VARIANT"}
    env = {key: value for key, value in os.environ.items()
           if not key.startswith("GIT_") or key in ssh_settings}
    env.update(GIT_CONFIG_NOSYSTEM="1", GIT_CONFIG_GLOBAL=os.devnull,
               GIT_ALLOW_PROTOCOL=protocol, GIT_TERMINAL_PROMPT="0",
               GIT_NO_REPLACE_OBJECTS="1", GIT_CEILING_DIRECTORIES=str(work.parent))
    if "GIT_SSH" not in env and "GIT_SSH_COMMAND" not in env:
        env["GIT_SSH_COMMAND"] = "ssh -o BatchMode=yes -o StrictHostKeyChecking=yes -o UpdateHostKeys=no"
    return env


def plan_transfer(options, work, bundle, ssh):
    snapshot = work / "destination.refs"
    observe_refs(options, work, ssh, snapshot)

    plan_file = work / "plan.json"
    status = run([options.java, "-jar", str(options.jar), "git-import", "plan-transfer",
                  "--bundle", str(bundle), "--scratch-dir", str(work), "--bundle-sha256",
                  options.bundle_sha256, "--destination-refs", str(snapshot)],
                 work, os.environ, plan_file, PLAN_TIMEOUT)
    if status not in (0, 5) or plan_file.stat().st_size > MAX_PLAN_OUTPUT:
        raise TransferError("The packaged planner could not verify the source and destination evidence.")
    plan = json.loads(plan_file.read_bytes())
    expected = {"BLOCKED"} if status == 5 else {"READY", "COMPLETE"}
    if plan["status"] not in expected or plan["bundleSha256"] != options.bundle_sha256:
        raise TransferError("The packaged planner returned inconsistent evidence.")
    return plan


def observe_refs(options, work, ssh, snapshot):
    if run(["git", "ls-remote", "--refs", "--sort=refname", "--", options.destination],
           work, ssh, snapshot, GIT_TIMEOUT, MAX_NATIVE_OUTPUT) != 0:
        raise TransferError("Native Git could not read the destination refs.")


class DirectWebRequest(HTTPRedirectHandler):
    def redirect_request(self, request, fp, code, message, headers, newurl):
        return None


def origin_identity(uri):
    return (uri.scheme, uri.hostname, uri.port or (443 if uri.scheme == "https" else 80))


def read_local_bearer(origin, selections):
    if origin is None:
        return None
    apis = [option.repository_api for option in selections if option.repository_api is not None]
    try:
        origins = {local_bearer_origin(urlsplit(api)._replace(path="").geturl()) for api in apis}
    except argparse.ArgumentTypeError as error:
        raise TransferError(str(error)) from error
    if origins != {origin}:
        raise TransferError("All selected default branch settings must use the configured LOCAL bearer origin.")
    token = sys.stdin.buffer.readline(MAX_BEARER_BYTES + 3).rstrip(b"\r\n")
    if len(token) > MAX_BEARER_BYTES or not re.fullmatch(rb"[A-Za-z0-9_-]+(?:\.[A-Za-z0-9_-]+){2}", token):
        raise TransferError("Supply one valid LOCAL bearer on stdin.")
    return token.decode("ascii")


class DefaultBranchRestoration:
    REL = "urn:magrathea-git:rel:"
    BRANCH_TEMPLATE = re.compile(r"([^{}]+)\{\?([A-Za-z][A-Za-z0-9]*(?:,[A-Za-z][A-Za-z0-9]*)*)\}")

    def __init__(self, options, plan, local_bearer):
        receipt = options.capture_receipt
        if receipt.is_symlink() or not receipt.is_file():
            raise TransferError("Use a regular source capture receipt.")
        with receipt.open("rb") as stream:
            payload = stream.read(MAX_PLAN_OUTPUT + 1)
        if len(payload) > MAX_PLAN_OUTPUT:
            raise TransferError("The source capture receipt exceeded the input limit.")
        proof = json.loads(payload, object_pairs_hook=unique_selection_fields)
        head = proof["sourceHead"]
        self.ref, self.object_id = head["symbolicRef"], head["objectId"]
        expected = {entry["name"]: entry["objectId"] for entry in plan["matching"] + plan["pending"]}
        if (proof["payload"]["bundleSha256"] != options.bundle_sha256
                or not isinstance(self.ref, str) or not self.ref.startswith("refs/heads/")
                or not isinstance(self.object_id, str) or expected.get(self.ref) != self.object_id):
            raise TransferError("The capture receipt does not bind a born symbolic branch to the verified bundle.")
        self.api = options.repository_api
        self.uri = urlsplit(self.api)
        self.repository_id = self.uri.path.rsplit("/", 1)[1]
        self.origin = f"{self.uri.scheme}://{self.uri.netloc}"
        self.destination = options.destination
        self.local_bearer = local_bearer
        self.client = build_opener(ProxyHandler({}), DirectWebRequest())

    def document(self, address, selection=None):
        headers = {"Accept": "application/json, application/hal+json"}
        if self.local_bearer is not None:
            if origin_identity(urlsplit(address)) != origin_identity(self.uri):
                raise TransferError("The default branch request leaves the selected LOCAL bearer origin.")
            headers["Authorization"] = "Bearer " + self.local_bearer
        body = None
        if selection is not None:
            headers.update({"Origin": self.origin, "Content-Type": "application/json"})
            body = json.dumps(selection).encode("utf-8")
        request = Request(address, data=body, headers=headers, method="PUT" if body else "GET")
        try:
            with self.client.open(request, timeout=10) as response:
                payload = response.read(MAX_WEB_OUTPUT + 1)
        except (OSError, HTTPException) as error:
            raise TransferError("The admitted default branch resource is unavailable or refused the exact selection.") from error
        if len(payload) > MAX_WEB_OUTPUT:
            raise TransferError("The default branch response exceeded the output limit.")
        document = json.loads(payload, object_pairs_hook=unique_selection_fields)
        if not isinstance(document, dict):
            raise TransferError("The selected repository response did not contain a JSON object.")
        return document

    def link(self, document, name):
        links = document.get("_links")
        entry = links.get(self.REL + name) if isinstance(links, dict) else None
        href = entry.get("href") if isinstance(entry, dict) else None
        return href if isinstance(href, str) else None

    def within_repository(self, href):
        address = urljoin(self.api, href)
        linked = urlsplit(address)
        if (origin_identity(linked) != origin_identity(self.uri) or linked.username is not None
                or not linked.path.startswith(self.uri.path + "/") or linked.query or linked.fragment
                or re.search(r"[\x00-\x20\x7f%\\]", href) or ".." in linked.path.split("/")):
            raise TransferError("The advertised default branch link leaves the selected repository.")
        return address

    def observe(self):
        detail = self.document(self.api)
        if (detail["repositoryId"] != self.repository_id
                or self.link(detail, "clone-ssh") != self.destination):
            raise TransferError("The repository API does not match the selected native Git destination.")
        template = self.BRANCH_TEMPLATE.fullmatch(self.link(detail, "repository-branches") or "")
        if template is None or "branchLimit" not in template[2].split(","):
            raise TransferError("The repository did not advertise the branch inventory template.")
        branches = self.document(self.within_repository(template[1]) + "?branchLimit=1")
        if branches["repositoryId"] != self.repository_id:
            raise TransferError("The advertised branch inventory belongs to another repository.")
        href = self.link(branches, "change-default-branch")
        if not href:
            raise TransferError("The repository did not advertise admitted VANILLA default branch settings.")
        address = self.within_repository(href)
        current = branches["defaultBranch"]
        current_ref, current_oid = current["fullRefName"], current.get("fullCommitOid")
        return current_ref, current_oid, address

    def apply(self, options, work, ssh):
        current_ref, current_oid, address = self.observe()
        changed = current_ref != self.ref
        if changed:
            receipt = self.document(address, {"currentRef": current_ref, "currentObjectId": current_oid,
                                              "targetRef": self.ref, "targetObjectId": self.object_id})
            if (receipt["repositoryId"] != self.repository_id or receipt["defaultRef"] != self.ref
                    or receipt["defaultObjectId"] != self.object_id):
                raise TransferError("The repository did not confirm the exact default branch change.")
        head = work / "default-head"
        if run(["git", "ls-remote", "--symref", "--", options.destination, "HEAD"],
               work, ssh, head, GIT_TIMEOUT, MAX_NATIVE_OUTPUT) != 0:
            raise TransferError("Native Git could not read the destination HEAD.")
        expected_head = [f"ref: {self.ref}\tHEAD".encode("utf-8"), f"{self.object_id}\tHEAD".encode("ascii")]
        actual_head = [line for line in head.read_bytes().split(b"\n") if line.endswith(b"\tHEAD")]
        if actual_head != expected_head:
            raise TransferError("Native Git did not confirm the captured symbolic HEAD.")
        final_refs = work / "default-refs"
        observe_refs(options, work, ssh, final_refs)
        if final_refs.read_bytes() != (work / "destination.refs").read_bytes():
            raise TransferError("The destination refs changed during default restoration.")
        return {"ref": self.ref, "objectId": self.object_id, "changed": changed}


def stage_mirror(work, bundle, plan):
    mirror = work / "source.git"
    local = git_environment(work, "file")
    if run(["git", "clone", "--quiet", "--mirror", "--template=", "--", str(bundle), str(mirror)],
           work, local, None, GIT_TIMEOUT) != 0:
        raise TransferError("Native Git could not stage the verified bundle.")
    native_refs = work / "source.refs"
    if run(["git", "-C", str(mirror), "for-each-ref", "--format=%(objectname)%09%(refname)"],
           work, local, native_refs, GIT_TIMEOUT, MAX_NATIVE_OUTPUT) != 0:
        raise TransferError("Native Git could not read the staged refs.")
    expected = {ref["name"]: ref["objectId"] for ref in plan["matching"] + plan["pending"]}
    observed = {name: oid for oid, name in
                (line.split("\t", 1) for line in native_refs.read_text(encoding="utf-8").split("\n") if line)}
    if observed != expected:
        raise TransferError("The staged mirror does not match the verified plan.")
    return mirror


def push_absent(work, mirror, destination, ref, ssh):
    name, oid = ref["name"], ref["objectId"]
    report = work / "push.status"
    try:
        status = run(["git", "-C", str(mirror), "push", "--porcelain", f"--force-with-lease={name}:",
                      "--", destination, f"{oid}:{name}"], work, ssh, report, GIT_TIMEOUT, MAX_NATIVE_OUTPUT)
    except subprocess.TimeoutExpired:
        raise TransferError("Native Git push timed out. Rerun the transfer to observe what remains.") from None
    if status != 0:
        raise TransferError("A native Git push failed. Rerun the transfer to observe what remains.")
    statuses = [line[0] for line in report.read_text(encoding="utf-8").split("\n") if len(line) > 1 and line[1] == "\t"]
    if statuses not in (["*"], ["="]):
        raise TransferError("Native Git did not confirm an expected-absent publication.")
    return statuses == ["*"]


def transfer(options, apply=True, local_bearer=None):
    if options.bundle.is_symlink() or not options.bundle.is_file() or not options.scratch_dir.is_dir():
        raise TransferError("Use a regular staged bundle and an existing scratch directory.")
    options.jar = options.jar.resolve(strict=True)
    with tempfile.TemporaryDirectory(prefix="magrathea-transfer-", dir=options.scratch_dir.resolve()) as directory:
        work = Path(directory)
        bundle = work / "source.bundle"
        shutil.copyfile(options.bundle, bundle)
        ssh = git_environment(work, "ssh")
        plan = plan_transfer(options, work, bundle, ssh)
        restoration = None
        if options.capture_receipt is not None and plan["status"] != "BLOCKED":
            restoration = DefaultBranchRestoration(options, plan, local_bearer)
            current_ref, current_oid, _ = restoration.observe()
        published = []
        if apply and plan["status"] == "READY":
            mirror = stage_mirror(work, bundle, plan)
            for ref in plan["pending"]:
                if push_absent(work, mirror, options.destination, ref, ssh):
                    published.append(ref)
            plan = plan_transfer(options, work, bundle, ssh)
            if plan["status"] == "READY":
                raise TransferError("The destination still has missing refs after transfer.")
        receipt = {**plan, "published": published}
        if apply and restoration is not None and plan["status"] == "COMPLETE":
            receipt["defaultBranch"] = restoration.apply(options, work, ssh)
        if not apply and restoration is not None:
            receipt["defaultSelection"] = {"currentRef": current_ref, "currentObjectId": current_oid,
                                           "targetRef": restoration.ref, "targetObjectId": restoration.object_id}
        return receipt


def unique_selection_fields(pairs):
    fields = {}
    for key, value in pairs:
        if key in fields:
            raise TransferError("The selected JSON document repeats a field.")
        fields[key] = value
    return fields


def manifest_entries(options):
    manifest = options.manifest.absolute()
    if manifest.is_symlink() or not manifest.is_file():
        raise TransferError("Use a regular transfer manifest file.")
    with manifest.open("rb") as stream:
        payload = stream.read(MAX_MANIFEST_BYTES + 1)
    if len(payload) > MAX_MANIFEST_BYTES:
        raise TransferError("The transfer manifest exceeded the input limit.")
    entries = json.loads(payload, object_pairs_hook=unique_selection_fields)
    if not isinstance(entries, list) or not 1 <= len(entries) <= MAX_MANIFEST_ENTRIES:
        raise TransferError("The transfer manifest must contain between one and 64 entries.")

    selections = []
    destinations = set()
    for entry in entries:
        required = {"bundle", "bundleSha256", "destination"}
        restoration = {"captureReceipt", "repositoryApi"}
        if (not isinstance(entry, dict) or entry.keys() not in (required, required | restoration)
                or any(not isinstance(value, str) or not value for value in entry.values())):
            raise TransferError("Each manifest entry needs a bundle, verified digest and advertised destination.")
        try:
            destination = ssh_destination(entry["destination"])
            digest = source_digest(entry["bundleSha256"])
            api = repository_api(entry["repositoryApi"]) if "repositoryApi" in entry else None
        except argparse.ArgumentTypeError as error:
            raise TransferError(str(error)) from error
        url = urlsplit(destination)
        key = (url.hostname, url.port or 22, unquote(url.path))
        if key in destinations:
            raise TransferError("The transfer manifest repeats an SSH destination.")
        destinations.add(key)
        selections.append(argparse.Namespace(
            java=options.java, jar=options.jar, scratch_dir=options.scratch_dir,
            bundle=manifest.parent / entry["bundle"], bundle_sha256=digest, destination=destination,
            capture_receipt=manifest.parent / entry["captureReceipt"] if api else None, repository_api=api,
        ))
    return selections


def batch_failure(status, phase, entries, selection, position, detail):
    return {
        "status": status, "phase": phase, "entries": entries,
        "failure": {"entry": position, "destination": selection.destination,
                    "bundleSha256": selection.bundle_sha256, **detail},
    }


def transfer_batch(options):
    selections = manifest_entries(options)
    local_bearer = read_local_bearer(options.local_bearer_origin, selections)
    entries = []
    for phase, apply in (("PREFLIGHT", False), ("APPLY", True)):
        for position, selection in enumerate(selections, start=1):
            try:
                receipt = transfer(selection, apply=apply, local_bearer=local_bearer)
            except TransferError as error:
                return batch_failure("INCOMPLETE", phase, entries, selection, position, {"detail": str(error)})
            except INPUT_ERRORS:
                return batch_failure("INCOMPLETE", phase, entries, selection, position,
                                     {"detail": "Git bundle transfer unavailable."})
            if receipt["status"] == "BLOCKED":
                return batch_failure("BLOCKED", phase, entries, selection, position,
                                     {"conflicts": receipt["conflicts"], "published": len(receipt["published"])})
            if not apply and not options.preflight_only:
                continue
            entry = {"entry": position, "destination": selection.destination, "bundleSha256": receipt["bundleSha256"]}
            if apply:
                entry["published"] = len(receipt["published"])
                if "defaultBranch" in receipt:
                    entry["defaultBranch"] = receipt["defaultBranch"]
            else:
                entry.update(refStatus=receipt["status"], matchingRefs=len(receipt["matching"]),
                             pendingRefs=len(receipt["pending"]))
                if "defaultSelection" in receipt:
                    entry["defaultSelection"] = receipt["defaultSelection"]
            entries.append(entry)
        if options.preflight_only:
            return {"status": "CHECKED", "phase": phase, "entries": entries}
    return {"status": "COMPLETE", "phase": "APPLY", "entries": entries}


def main():
    options = parse_args()
    try:
        if options.manifest:
            receipt = transfer_batch(options)
        else:
            local_bearer = read_local_bearer(options.local_bearer_origin, [options])
            receipt = transfer(options, local_bearer=local_bearer)
    except TransferError as error:
        print(error, file=sys.stderr)
        return 4
    except INPUT_ERRORS:
        print("Git bundle transfer unavailable. Check the selected inputs and native Git tools.", file=sys.stderr)
        return 4
    except KeyboardInterrupt:
        return 130
    sys.stdout.buffer.write(json.dumps(receipt, ensure_ascii=False).encode("utf-8") + b"\n")
    return {"COMPLETE": 0, "CHECKED": 0, "BLOCKED": 5, "INCOMPLETE": 4}[receipt["status"]]


if __name__ == "__main__":
    sys.exit(main())
