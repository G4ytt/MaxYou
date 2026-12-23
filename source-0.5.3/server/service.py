"""Loopback HTTP service behind an HTTPS reverse proxy. Python 3.12+."""
import argparse
from collections import deque
import http.client
from http.server import BaseHTTPRequestHandler, ThreadingHTTPServer
import ipaddress
import json
import os
from pathlib import Path
import re
import secrets
import ssl
import sys
import threading
import time

if __package__:
    from .registry import APIError, Registry, TOTP_POLICY, pinned_ids
else:
    from registry import APIError, Registry, TOTP_POLICY, pinned_ids


HOOK = "/max/webhook"
MAX_HOST = "platform-api2.max.ru"


class MaxBot:
    def __init__(self, token):
        self.token = token
        self.tls = ssl.create_default_context()
        if os.getenv("MAXYOU_MAX_CA_FILE"):
            self.tls.load_verify_locations(cafile=os.environ["MAXYOU_MAX_CA_FILE"])
        me = self.request("/me")
        self.user_id = me.get("user_id")
        if (me.get("is_bot") is not True or type(self.user_id) is not int
                or not 0 < self.user_id < 2**63):
            raise ValueError("Invalid bot")

    def request(self, path, data=None):
        # Restrict the destination even on a redirect. Never log response bodies or headers.
        conn = http.client.HTTPSConnection(MAX_HOST, context=self.tls, timeout=8)
        try:
            headers = {"Authorization": self.token, "Content-Type": "application/json"}
            body = json.dumps(data).encode() if data is not None else None
            conn.request("POST" if body else "GET", path, body, headers)
            response = conn.getresponse()
            if response.status != 200:
                raise OSError("MAX API request failed")
            result = json.loads(response.read(65536))
            if not isinstance(result, dict):
                raise ValueError("Invalid MAX response")
            return result
        finally:
            conn.close()

    def subscribe(self, origin, secret):
        if not re.fullmatch(r"https://[a-zA-Z0-9.-]+", origin):
            raise ValueError("Expected HTTPS origin")
        response = self.request("/subscriptions", {
            "url": origin + HOOK, "update_types": ["message_created"], "secret": secret,
        })
        if response.get("success") is not True:
            raise OSError("Subscription failed")

    def send(self, owner, code):
        result = self.request(f"/messages?user_id={owner}", {"text": code, "notify": False})
        if not isinstance(result.get("message"), dict):
            raise OSError("Delivery failed")


class Limits:
    """Bounded per-minute counters, including a global cap for each route."""
    CAPS = {"lookup": (45, 6000), "login": (6, 120), "totp": (5, 20), "admin": (120, 600)}

    def __init__(self):
        self.lock = threading.Lock()
        self.window = None
        self.counts = {}
        self.totp_attempts = deque()

    def check(self, action, client):
        local, total = self.CAPS[action]
        with self.lock:
            now = time.monotonic()
            if action == "totp":
                # Bound attempts across minute boundaries. At most 20 entries.
                attempts = self.totp_attempts
                while attempts and attempts[0][0] <= now - 60:
                    attempts.popleft()
                if len(attempts) >= total or sum(ip == client for _, ip in attempts) >= local:
                    raise APIError(429)
                attempts.append((now, client))
                return
            window = int(now // 60)
            if self.window != window:
                self.window = window
                self.counts.clear()
            key = (action, client)
            if self.counts.get(key, 0) >= local or self.counts.get(action, 0) >= total:
                raise APIError(429)
            self.counts[key] = self.counts.get(key, 0) + 1
            self.counts[action] = self.counts.get(action, 0) + 1


def json_object(pairs):
    obj = dict(pairs)
    if len(obj) != len(pairs):
        raise ValueError("Duplicate JSON field")
    return obj


class Handler(BaseHTTPRequestHandler):
    timeout = 10
    server_version = "MaxYou"
    sys_version = ""

    def log_message(self, *args):
        pass  # No access log, query strings or credentials.

    def one_header(self, name):
        values = self.headers.get_all(name, [])
        if len(values) > 1:
            raise APIError(400)
        return values[0] if values else ""

    def client_key(self):
        # The trusted reverse proxy must overwrite the configured client header.
        try:
            addr = ipaddress.ip_address(self.one_header(self.server.proxy_header)
                                        or self.client_address[0])
        except ValueError:
            raise APIError(400) from None
        return addr if addr.version == 4 else int(addr) >> 64

    def body(self, maximum=1024):
        length = self.one_header("Content-Length")
        mime_type = self.one_header("Content-Type").partition(";")[0].strip().lower()
        if (not re.fullmatch("[0-9]{1,6}", length) or not 0 < int(length) <= maximum
                or mime_type != "application/json"):
            raise APIError(400)
        raw = self.rfile.read(int(length))
        if len(raw) != int(length):
            raise APIError(400)
        try:
            data = json.loads(raw.decode("utf-8"), object_pairs_hook=json_object)
        except (ValueError, RecursionError):
            raise APIError(400) from None
        if not isinstance(data, dict):
            raise APIError(400)
        return data

    def route(self):
        if "Transfer-Encoding" in self.headers or "Content-Encoding" in self.headers:
            raise APIError(400)
        if self.command != "POST" and self.one_header("Content-Length") not in ("", "0"):
            raise APIError(400)
        if self.command == "GET" and self.path == "/health":
            return {"ok": True}
        db = self.server.registry
        if self.command == "POST" and self.path == HOOK:
            if db.totp is not None:
                raise APIError(404)
            provided = self.one_header("X-Max-Bot-Api-Secret")
            if not provided.isascii() or not secrets.compare_digest(provided, self.server.secret):
                raise APIError(401)
            db.receive(self.body(65536), self.server.bot)
            return {"ok": True}
        client = self.client_key()
        if self.command == "POST" and self.path == "/v1/lookup":
            self.server.limits.check("lookup", client)
            return db.lookup(self.body())
        if self.command == "POST" and self.path == "/v1/session":
            self.server.limits.check("totp" if db.totp is not None else "login", client)
            return db.login(self.body())
        path, sep, query = self.path.partition("?")
        action = {
            ("GET", "/v1/badges"): "list",
            ("POST", "/v1/badges"): "set",
            ("DELETE", "/v1/session"): "logout",
            ("POST", "/v1/badge-confirmations"): "prepare",
            ("POST", "/v1/badge-confirmations/confirm"): "confirm",
            ("DELETE", "/v1/badge-confirmations"): "cancel",
        }.get((self.command, path))
        scoped = action in ("prepare", "confirm", "cancel")
        if not action or (scoped and db.totp is None):
            raise APIError(404)
        self.server.limits.check("admin", client)
        bearer = re.fullmatch(r"Bearer ([a-zA-Z0-9_-]{43})", self.one_header("Authorization"))
        if not bearer:
            raise APIError(401)
        if sep and (action != "list" or not re.fullmatch(r"offset=(0|[1-9][0-9]{0,17})", query)):
            raise APIError(400)
        if scoped:
            return db.handoff(bearer[1], action, {} if action == "cancel" else self.body())
        data = self.body() if action == "set" else {"offset": int(query[7:]) if sep else 0}
        return db.admin(bearer[1], action, data)

    def respond(self, status, data):
        body = json.dumps(data, separators=(",", ":")).encode("utf-8")
        self.close_connection = True
        self.send_response(status)
        self.send_header("Content-Type", "application/json")
        self.send_header("Content-Length", str(len(body)))
        self.send_header("Cache-Control", "no-store")
        self.send_header("Connection", "close")
        if status == 429:
            self.send_header("Retry-After", str(getattr(self, "retry_after", 60)))
        self.end_headers()
        self.wfile.write(body)

    def send_error(self, code, message=None, explain=None):
        self.respond(code, {"error": code})

    def handle_api(self):
        try:
            data = self.route()
        except APIError as error:
            self.retry_after = error.retry_after
            self.send_error(error.status)
        except Exception:
            print("Badge service request failed", file=sys.stderr)
            self.send_error(503)
        else:
            self.respond(200, data)

    do_GET = do_POST = do_DELETE = handle_api


class Server(ThreadingHTTPServer):
    daemon_threads = False

    def __init__(self, port, registry, bot=None, secret=None, *,
                 listen="127.0.0.1", proxy_header="X-Real-IP"):
        if registry.totp is not None:
            if bot is not None or secret is not None:
                raise ValueError("Conflicting authentication modes")
        elif bot is None or not secret:
            raise ValueError("Missing MAX bot or webhook secret")
        self.registry, self.bot, self.secret = registry, bot, secret
        self.proxy_header = proxy_header
        self.limits = Limits()
        self.workers = threading.BoundedSemaphore(32)
        super().__init__((listen, port), Handler)

    def process_request(self, request, address):
        self.workers.acquire()
        try:
            super().process_request(request, address)
        except BaseException:
            self.workers.release()
            raise

    def process_request_thread(self, request, address):
        try:
            super().process_request_thread(request, address)
        finally:
            self.workers.release()

    def handle_error(self, request, client_address):
        print("Badge service connection failed", file=sys.stderr)


def database_path():
    path = Path(os.getenv("MAXYOU_BADGE_DB", ""))
    source = Path(__file__).resolve().parent
    root = next((p for p in source.parents if (p / ".git").exists()), source)
    if (not path.is_absolute() or path.resolve().is_relative_to(root)
            or not path.parent.is_dir() or path.is_symlink() or path.is_dir()):
        sys.exit("Укажите в MAXYOU_BADGE_DB абсолютный путь к закрытой БД вне репозитория.")
    if os.name == "posix" and (path.parent.stat().st_mode & 0o077
                               or (path.exists() and path.stat().st_mode & 0o077)):
        sys.exit("Ограничьте доступ к каталогу БД (0700) и самой БД (0600).")
    return path


def main():
    parser = argparse.ArgumentParser(description="MaxYou badges")
    parser.add_subparsers(dest="action").add_parser("subscribe").add_argument("origin")
    args = parser.parse_args()
    os.umask(0o077)
    owner, second = os.getenv("MAXYOU_ADMIN_ID"), os.getenv("MAXYOU_SECOND_DEVELOPER_ID")
    mode = os.getenv("MAXYOU_AUTH_MODE", "max")
    try:
        pinned_ids(owner, second)
    except (ValueError, APIError):
        sys.exit("Проверьте MAXYOU_ADMIN_ID и MAXYOU_SECOND_DEVELOPER_ID.")
    bot = secret = totp_secret = None
    if mode in (TOTP_POLICY, "totp"):  # Standalone legacy spelling selects scoped-only, never legacy writes.
        if args.action == "subscribe":
            sys.exit("Подписка MAX отключена в режиме TOTP.")
        totp_secret = os.getenv("MAXYOU_TOTP_SECRET", "")
    elif mode == "max":
        token, secret = os.getenv("MAX_BOT_TOKEN"), os.getenv("MAX_WEBHOOK_SECRET", "")
        if (not token or token == secret or not re.fullmatch("[a-zA-Z0-9_-]{43,256}", secret)):
            sys.exit("Проверьте MAX_BOT_TOKEN и независимый MAX_WEBHOOK_SECRET.")
    else:
        sys.exit("Укажите MAXYOU_AUTH_MODE=totp-scoped-v1 или max.")
    if args.action != "subscribe":
        path = database_path()
    if mode == "max":
        try:
            bot = MaxBot(token)
            if args.action == "subscribe":
                bot.subscribe(args.origin, secret)
                print("Подписка MAX на message_created настроена.")
                return
        except Exception:
            sys.exit("Ошибка MAX Bot API. Проверьте токен, TLS и адрес подписки.")
    try:
        registry = Registry(path, owner, second, totp_secret=totp_secret)
    except ImportError:
        sys.exit("Установите зависимости из badges/service/requirements.txt.")
    except ValueError:
        sys.exit("Проверьте MAXYOU_TOTP_SECRET. Нужны ровно 32 символа A-Z и 2-7.")
    try:
        with Server(int(os.getenv("MAXYOU_BADGE_PORT", "8787")), registry, bot, secret) as server:
            print(f"MaxYou badges — 127.0.0.1:{server.server_port}", flush=True)
            server.serve_forever()
    finally:
        registry.db.close()


if __name__ == "__main__":
    main()
