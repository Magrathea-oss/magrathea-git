#!/usr/bin/env python3
"""Same-origin HAL fixture for the independent REQ-WEB-020 browser gate.

The server serves the immutable Vite dist output and performs exactly one
validation-only substitution in the JavaScript response: the module-local
null bearer is replaced by a clearly non-secret in-memory test bearer. The
dist files on disk are never modified. API request logs redact bearer values.
"""

from __future__ import annotations

import argparse
import hashlib
import json
import mimetypes
import re
import sys
import time
from datetime import datetime, timezone
from http import HTTPStatus
from http.server import BaseHTTPRequestHandler, ThreadingHTTPServer
from pathlib import Path
from urllib.parse import parse_qs, urlparse

TOKEN_MARKER = b"var e=null;function t(){return e}"
TEST_ONLY_REPLACEMENT = b'var e="TEST_ONLY_NON_SECRET_BROWSER_GATE_BEARER";function t(){return e}'
REPOSITORY_REL = "urn:magrathea-git:rel:repositories-navigation"
REPOSITORY_REL_HREF = "/hal/engineering/repository-summaries?view=controlled"


def sha256(data: bytes) -> str:
    return hashlib.sha256(data).hexdigest()


def page(groups: list[dict], *, complete: bool = True, truncated: bool = False) -> dict:
    return {
        "groups": groups,
        "page": {"limit": len(groups), "complete": complete, "truncated": truncated},
        "_links": {"self": {"href": "/api/groups"}},
    }


def group(slug: str, href: str | None = None) -> dict:
    return {
        "slug": slug.split("/")[-1],
        "route": slug,
        "_links": {"self": {"href": href or f"/api/groups/{slug.replace('/', '-')}"}},
    }


ROOT_GROUPS = [
    group("engineering", "/api/groups/engineering"),
    group("product-design", "/api/groups/product-design"),
    group("research-lab", "/api/groups/research-lab"),
    group("developer-experience", "/api/groups/developer-experience"),
]

ENGINEERING = {
    "slug": "engineering",
    "route": "engineering",
    "children": [
        group("engineering/platform", "/api/groups/engineering-platform"),
        group("engineering/security", "/api/groups/engineering-security"),
        group("engineering/data-systems", "/api/groups/engineering-data-systems"),
    ],
    "page": {"limit": 3, "complete": True, "truncated": False},
    "_links": {
        "self": {"href": "/api/groups/engineering"},
        REPOSITORY_REL: {"href": REPOSITORY_REL_HREF},
    },
}

REPOSITORIES = {
    "repositories": [
        {
            "name": "road-runner",
            "canonicalPath": "engineering/road-runner",
            "kind": "VANILLA",
            "_links": {
                "self": {"href": "/api/repositories/road-runner"},
                "governance": {"href": "/api/repositories/road-runner/governance"},
                "policy": {"href": "/api/repositories/road-runner/policy"},
                "pull-requests": {"href": "/api/repositories/road-runner/pull-requests"},
            },
        },
        {
            "name": "event-horizon",
            "canonicalPath": "engineering/event-horizon",
            "kind": "VANILLA",
            "_links": {"self": {"href": "/api/repositories/event-horizon"}},
        },
        {
            "name": "deep-thought-runtime",
            "canonicalPath": "engineering/deep-thought-runtime",
            "kind": "VANILLA",
            "_links": {"self": {"href": "/api/repositories/deep-thought-runtime"}},
        },
    ],
    "page": {"limit": 3, "complete": True, "truncated": False},
    "_links": {"self": {"href": REPOSITORY_REL_HREF}},
}


class FixtureState:
    def __init__(self, dist: Path):
        self.dist = dist.resolve()
        scripts = sorted((self.dist / "assets").glob("*.js"))
        if len(scripts) != 1:
            raise RuntimeError(f"expected one Vite JavaScript bundle, found {len(scripts)}")
        self.bundle = scripts[0]
        self.original_bundle = self.bundle.read_bytes()
        marker_count = self.original_bundle.count(TOKEN_MARKER)
        if marker_count != 1:
            raise RuntimeError(f"expected one in-memory bearer marker, found {marker_count}")
        self.injected_bundle = self.original_bundle.replace(TOKEN_MARKER, TEST_ONLY_REPLACEMENT, 1)
        self.requests: list[dict] = []
        self.started_at = datetime.now(timezone.utc).isoformat().replace("+00:00", "Z")

    def record(self, handler: BaseHTTPRequestHandler, status: int) -> None:
        authorization = handler.headers.get("Authorization")
        self.requests.append({
            "method": handler.command,
            "path": handler.path,
            "status": status,
            "refererPath": self.safe_referer(handler.headers.get("Referer")),
            "authorizationPresent": authorization is not None,
            "authorizationScheme": authorization.split(" ", 1)[0] if authorization else None,
            "authorizationValue": "REDACTED" if authorization else None,
        })

    @staticmethod
    def safe_referer(value: str | None) -> str | None:
        if not value:
            return None
        parsed = urlparse(value)
        return parsed.path + (f"?{parsed.query}" if parsed.query else "")


class Handler(BaseHTTPRequestHandler):
    server_version = "REQWEB020Fixture/1.0"

    @property
    def fixture(self) -> FixtureState:
        return self.server.fixture  # type: ignore[attr-defined]

    def log_message(self, _format: str, *_args: object) -> None:
        return

    def scenario(self) -> str:
        direct = parse_qs(urlparse(self.path).query).get("scenario", [])
        if direct:
            return direct[0]
        referer = self.headers.get("Referer")
        if referer:
            values = parse_qs(urlparse(referer).query).get("scenario", [])
            if values:
                return values[0]
        return "useful"

    def send_bytes(self, body: bytes, content_type: str, status: int = 200) -> None:
        self.send_response(status)
        self.send_header("Content-Type", content_type)
        self.send_header("Content-Length", str(len(body)))
        self.send_header("Cache-Control", "no-store")
        self.send_header("X-Content-Type-Options", "nosniff")
        self.end_headers()
        self.wfile.write(body)
        self.fixture.record(self, status)

    def send_json(self, value: object, status: int = 200) -> None:
        self.send_bytes(
            json.dumps(value, sort_keys=True).encode("utf-8"),
            "application/hal+json; charset=utf-8",
            status,
        )

    def serve_static(self, request_path: str) -> None:
        relative = "index.html" if request_path in ("/", "/index.html") else request_path.lstrip("/")
        candidate = (self.fixture.dist / relative).resolve()
        if self.fixture.dist not in candidate.parents and candidate != self.fixture.dist:
            self.send_json({"title": "Not found"}, HTTPStatus.NOT_FOUND)
            return
        if candidate == self.fixture.bundle:
            self.send_bytes(self.fixture.injected_bundle, "text/javascript; charset=utf-8")
            return
        if not candidate.is_file():
            self.send_json({"title": "Not found"}, HTTPStatus.NOT_FOUND)
            return
        content_type = mimetypes.guess_type(candidate.name)[0] or "application/octet-stream"
        if content_type.startswith("text/") or content_type in {"application/javascript", "application/json"}:
            content_type += "; charset=utf-8"
        self.send_bytes(candidate.read_bytes(), content_type)

    def do_GET(self) -> None:  # noqa: N802
        parsed = urlparse(self.path)
        path = parsed.path
        scenario = self.scenario()

        if path == "/_fixture/metadata":
            self.send_json({
                "fixture": "REQ-WEB-020 controlled same-origin HAL fixture",
                "bearerInjection": "TEST_ONLY_NON_SECRET_IN_MEMORY_SINGLE_SUBSTITUTION",
                "bundleRelativePath": str(self.fixture.bundle.relative_to(self.fixture.dist)),
                "originalBundleSha256": sha256(self.fixture.original_bundle),
                "servedInjectedBundleSha256": sha256(self.fixture.injected_bundle),
                "substitutionCount": 1,
                "startedAt": self.fixture.started_at,
            })
            return
        if path == "/_fixture/requests":
            self.send_json({"requests": self.fixture.requests})
            return

        if path == "/api/groups":
            if scenario == "loading":
                time.sleep(4.0)
            if scenario == "offline":
                self.send_json({"title": "Fixture service unavailable"}, HTTPStatus.SERVICE_UNAVAILABLE)
            elif scenario == "empty":
                self.send_json(page([]))
            elif scenario == "truncated":
                self.send_json(page(ROOT_GROUPS[:2], complete=False, truncated=True))
            elif scenario == "cross-origin":
                self.send_json(page([
                    group("untrusted-advertised-group", "https://cross-origin.invalid/api/groups/untrusted")
                ]))
            elif scenario == "single":
                self.send_json(page(ROOT_GROUPS[:1]))
            else:
                self.send_json(page(ROOT_GROUPS))
            return

        if path == "/api/groups/engineering":
            body = json.loads(json.dumps(ENGINEERING))
            if scenario == "truncated-group":
                body["page"] = {"limit": 3, "complete": False, "truncated": True}
            self.send_json(body)
            return

        if path == "/hal/engineering/repository-summaries":
            body = json.loads(json.dumps(REPOSITORIES))
            if scenario == "truncated-group":
                body["page"] = {"limit": 3, "complete": False, "truncated": True}
            if scenario == "repository-unavailable":
                self.send_json({"title": "Fixture repository service unavailable"}, HTTPStatus.SERVICE_UNAVAILABLE)
            else:
                self.send_json(body)
            return

        if path.startswith("/api/groups/"):
            slug = path.removeprefix("/api/groups/")
            self.send_json({
                "slug": slug,
                "route": slug.replace("-", "/", 1),
                "children": [],
                "_links": {"self": {"href": path}},
            })
            return

        self.serve_static(path)


def main() -> int:
    parser = argparse.ArgumentParser()
    parser.add_argument("--dist", required=True, type=Path)
    parser.add_argument("--port", type=int, default=0)
    args = parser.parse_args()

    fixture = FixtureState(args.dist)
    server = ThreadingHTTPServer(("127.0.0.1", args.port), Handler)
    server.fixture = fixture  # type: ignore[attr-defined]
    port = server.server_address[1]
    print(json.dumps({
        "event": "fixture-ready",
        "host": "127.0.0.1",
        "port": port,
        "originalBundleSha256": sha256(fixture.original_bundle),
        "servedInjectedBundleSha256": sha256(fixture.injected_bundle),
        "substitutionCount": 1,
    }), flush=True)
    try:
        server.serve_forever()
    except KeyboardInterrupt:
        pass
    finally:
        server.server_close()
    return 0


if __name__ == "__main__":
    sys.exit(main())
