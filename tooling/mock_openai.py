#!/usr/bin/env python3
"""Tiny OpenAI-Chat-Completions-compatible mock for HamDars remote-AI e2e.

Usage:
    python3 tooling/mock_openai.py --port 8080 --mode ok &
    adb reverse tcp:8080 tcp:8080
    # in-app: Base URL = http://127.0.0.1:8080/v1 , key = test-key-123

Modes: ok | auth (401) | ratelimit (429) | server (500) | malformed (200, no choices)
"""
import argparse
import json
from http.server import BaseHTTPRequestHandler, HTTPServer

MODE = "ok"


class Handler(BaseHTTPRequestHandler):
    def log_message(self, *a):
        pass

    def do_POST(self):
        length = int(self.headers.get("Content-Length", 0))
        raw = self.rfile.read(length) if length else b""
        try:
            req = json.loads(raw or b"{}")
        except Exception:
            req = {}
        auth = self.headers.get("Authorization", "")
        if MODE == "auth" or auth != "Bearer test-key-123":
            if MODE == "auth":
                self._send(401, {"error": {"message": "invalid key"}})
                return
        if MODE == "ratelimit":
            self._send(429, {"error": {"message": "slow down"}})
            return
        if MODE == "server":
            self._send(500, {"error": {"message": "boom"}})
            return
        if MODE == "malformed":
            self._send(200, {"unexpected": "shape"})
            return
        last_user = ""
        for m in req.get("messages", []):
            if m.get("role") == "user":
                last_user = m.get("content", "")
        text = '{"title":"%s","type":"EXAM_PREP"}' % last_user[:40].replace('"', "'")
        self._send(200, {"choices": [{"message": {"role": "assistant", "content": text}}]})

    def _send(self, code, obj):
        body = json.dumps(obj).encode()
        self.send_response(code)
        self.send_header("Content-Type", "application/json")
        self.send_header("Content-Length", str(len(body)))
        self.end_headers()
        self.wfile.write(body)


if __name__ == "__main__":
    ap = argparse.ArgumentParser()
    ap.add_argument("--port", type=int, default=8080)
    ap.add_argument("--mode", default="ok")
    args = ap.parse_args()
    MODE = args.mode
    print("mock_openai mode=%s port=%d" % (MODE, args.port), flush=True)
    HTTPServer(("127.0.0.1", args.port), Handler).serve_forever()
