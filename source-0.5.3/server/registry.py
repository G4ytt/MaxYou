"""Private badge storage and single-owner authorization for MaxYou."""
import base64
import hashlib
import os
import re
import secrets
import sqlite3
import threading
import time


OWNER_KEY = os.getenv("MAXYOU_OWNER_PIN_SHA256")
SECOND_KEY = os.getenv("MAXYOU_SECOND_PIN_SHA256")
CODE_SECONDS = 120
SESSION_SECONDS = 900
HANDOFF_SECONDS = 90
TOTP_POLICY = "totp-scoped-v1"
PAGE_SIZE = 50


class APIError(Exception):
    def __init__(self, status, retry_after=60):
        self.status = status
        self.retry_after = retry_after


def parse_id(value):
    if (not isinstance(value, str) or not re.fullmatch("[1-9][0-9]{0,18}", value)
            or int(value) >= 2**63):
        raise APIError(400)
    return int(value)


def lookup_key(number):
    return hashlib.sha256(f"maxyou-badge-v1:{number}".encode("ascii")).hexdigest()


def pinned_ids(owner, second):
    ids = parse_id(owner), parse_id(second)
    if tuple(map(lookup_key, ids)) != (OWNER_KEY, SECOND_KEY):
        raise ValueError("Invalid pinned developer IDs")
    return ids


def digest(value):
    return hashlib.sha256(value.encode("ascii")).digest()


def matches(credential, value):
    return (credential is not None and time.monotonic() < credential[1]
            and secrets.compare_digest(credential[0], digest(value)))


def owner_command(update, owner, bot_id):
    """Only accept a fresh, directly typed command addressed to our own bot."""
    if update.get("update_type") != "message_created":
        return None
    message = update.get("message")
    if not isinstance(message, dict):
        return None
    sender, recipient, body = (message.get(k) for k in ("sender", "recipient", "body"))
    if not all(isinstance(item, dict) for item in (sender, recipient, body)):
        return None
    mid = body.get("mid")
    if (type(sender.get("user_id")) is not int or sender["user_id"] != owner
            or sender.get("is_bot") is not False
            or recipient.get("chat_type") != "dialog"
            or type(recipient.get("user_id")) is not int or recipient["user_id"] != bot_id
            or message.get("link") is not None or update.get("scheduled_mid") is not None
            or body.get("text") != "/code" or body.get("attachments")
            or not isinstance(mid, str) or not 1 <= len(mid) <= 256 or not mid.isascii()):
        return None
    now_ms = time.time_ns() // 1_000_000
    for timestamp in (update.get("timestamp"), message.get("timestamp")):
        if type(timestamp) is not int or not -5_000 <= now_ms - timestamp <= 60_000:
            return None
    return mid


class Registry:
    """One local process. Authorization and each protected operation share a lock."""

    def __init__(self, path, owner, second, *, totp_secret=None):
        self.fixed = pinned_ids(owner, second)
        self.totp = None
        if totp_secret is not None:
            if not isinstance(totp_secret, str) or not re.fullmatch("[A-Z2-7]{32}", totp_secret):
                raise ValueError("Invalid MAXYOU_TOTP_SECRET")
            from pyotp import TOTP
            if not hasattr(TOTP, "verify_and_get_timecode"):
                raise ImportError("Install the pinned PyOTP version")
            self.totp = TOTP(totp_secret, digits=6, interval=30, digest=hashlib.sha1)
        self.lock = threading.Lock()
        self.code = self.session = None
        self.db = sqlite3.connect(path, check_same_thread=False)
        if self.totp is not None:
            # One service process; pending confirmations vanish at restart. Neither bare
            # credentials nor pending transactions are written to the persistent volume.
            self.db.execute("PRAGMA temp_store=MEMORY")
            self.db.execute("""CREATE TEMP TABLE pending_badge_write(
                singleton INTEGER PRIMARY KEY CHECK(singleton=1), handle BLOB NOT NULL,
                expires REAL NOT NULL, target INTEGER NOT NULL, role TEXT NOT NULL)""")
        with self.db:
            self.db.execute("""CREATE TABLE IF NOT EXISTS badges(
                id INTEGER PRIMARY KEY CHECK(id > 0),
                lookup_key TEXT UNIQUE NOT NULL,
                role TEXT NOT NULL CHECK(role IN ('developer','supporter')))""")
            self.db.execute("""CREATE TABLE IF NOT EXISTS commands(
                mid TEXT PRIMARY KEY, received INTEGER NOT NULL, created INTEGER NOT NULL)""")
            if self.totp is not None:
                self.db.execute("""CREATE TABLE IF NOT EXISTS totp_state(
                    owner INTEGER PRIMARY KEY CHECK(owner=1), last_step INTEGER NOT NULL)""")
                self.db.execute("""CREATE TABLE IF NOT EXISTS totp_backoff(
                    owner INTEGER PRIMARY KEY CHECK(owner=1), failures INTEGER NOT NULL,
                    failed_at INTEGER NOT NULL, retry_at INTEGER NOT NULL)""")
            for number in self.fixed:
                self._set(number, "developer")

    def _set(self, number, role):
        self.db.execute("""INSERT INTO badges VALUES(?, ?, ?)
            ON CONFLICT(id) DO UPDATE SET role=excluded.role, lookup_key=excluded.lookup_key""",
                        (number, lookup_key(number), role))

    def receive(self, update, bot):
        if self.totp is not None:
            raise APIError(404)
        mid = owner_command(update, self.fixed[0], bot.user_id)
        if mid is None:
            return
        with self.lock:
            now = int(time.time())
            with self.db:
                self.db.execute("DELETE FROM commands WHERE received < ?", (now - 86400,))
                latest, created = self.db.execute(
                    "SELECT MAX(received), MAX(created) FROM commands").fetchone()
                sent = update["message"]["timestamp"]
                recorded = self.db.execute("INSERT OR IGNORE INTO commands VALUES(?, ?, ?)",
                                           (mid, now, sent)).rowcount
                if not recorded or (latest is not None and (now - latest < 3 or sent <= created)):
                    return
            code = base64.b32encode(secrets.token_bytes(16)).decode("ascii").rstrip("=")
            self.code = pending = (digest(code), time.monotonic() + CODE_SECONDS)
        try:
            # Never reply to a supplied chat or user. Do not block the other API routes.
            bot.send(self.fixed[0], code)
        except Exception:
            with self.lock:
                if self.code is pending:
                    self.code = None
            raise

    def _redeem_totp(self, code, *, denied=401, on_verified=None):
        """One shared time-step ledger for login and confirmed writes.

        Run a confirmed write in the same transaction as consuming its step.
        Invalid attempts commit only the existing server-side backoff metadata.
        """
        from pyotp import OTPVerificationError
        if not isinstance(code, str) or not re.fullmatch("[0-9]{6}", code):
            raise APIError(denied)
        # Back off across IPs, operations and restarts. Never store attempted codes.
        with self.db:
            self.db.execute("BEGIN IMMEDIATE")
            now = int(time.time())
            previous = self.db.execute(
                "SELECT failures, failed_at, retry_at FROM totp_backoff WHERE owner=1").fetchone()
            if previous and previous[2] > now:
                raise APIError(429, previous[2] - now)
            try:
                step = self.totp.verify_and_get_timecode(code, for_time=now, valid_window=1)
            except OTPVerificationError:
                failures = previous[0] + 1 if previous and now - previous[1] < 86400 else 1
                delay = min(3600, 60 << min(6, failures - 10)) if failures >= 10 else 0
                self.db.execute("INSERT OR REPLACE INTO totp_backoff VALUES(1, ?, ?, ?)",
                                (failures, now, now + delay))
            else:
                result = self.db.execute("""INSERT INTO totp_state VALUES(1, ?)
                    ON CONFLICT(owner) DO UPDATE SET last_step=excluded.last_step
                    WHERE excluded.last_step > totp_state.last_step""", (step,))
                if result.rowcount != 1:
                    raise APIError(denied)
                self.db.execute("DELETE FROM totp_backoff")
                if on_verified is not None:
                    on_verified()
                return
        raise APIError(denied)

    def login(self, data):
        code = data.get("code")
        if set(data) != {"code"} or not isinstance(code, str) or not code.isascii():
            raise APIError(400)
        with self.lock:
            if self.totp is not None:
                self._redeem_totp(code, on_verified=lambda:
                                  self.db.execute("DELETE FROM temp.pending_badge_write"))
            elif not matches(self.code, code.upper()):
                raise APIError(401)
            self.code = None
            token = secrets.token_urlsafe(32)
            self.session = (digest(token), time.monotonic() + SESSION_SECONDS)
            result = {"token": token, "expires_in": SESSION_SECONDS}
            if self.totp is not None:
                result["mutation_confirmation"] = TOTP_POLICY
                result["badge_write_handoff"] = TOTP_POLICY
            return result

    def lookup(self, data):
        key = data.get("key")
        if (set(data) != {"key"} or not isinstance(key, str)
                or not re.fullmatch("[0-9a-f]{64}", key)):
            raise APIError(400)
        with self.lock:
            row = self.db.execute("SELECT role FROM badges WHERE lookup_key=?", (key,)).fetchone()
            return {"role": row[0] if row else "none"}

    def _badge_target(self, data):
        number, role = parse_id(data["id"]), data["role"]
        if role not in ("none", "supporter", "developer"):
            raise APIError(400)
        if number in self.fixed and role != "developer":
            raise APIError(409)
        return number, role

    def _apply_badge(self, number, role):
        if role == "none":
            self.db.execute("DELETE FROM badges WHERE id=?", (number,))
        else:
            self._set(number, role)

    def handoff(self, token, action, data):
        if self.totp is None:
            raise APIError(404)
        if not isinstance(token, str) or not re.fullmatch(r"[a-zA-Z0-9_-]{43}", token):
            raise APIError(401)
        with self.lock:
            if action == "prepare":
                if not matches(self.session, token):
                    raise APIError(401)
                if set(data) != {"id", "role"}:
                    raise APIError(400)
                number, role = self._badge_target(data)
                now = time.monotonic()
                ttl = min(HANDOFF_SECONDS, int(self.session[1] - now))
                if ttl < 1:
                    raise APIError(401)
                challenge = secrets.token_urlsafe(32)
                with self.db:
                    self.db.execute("INSERT OR REPLACE INTO temp.pending_badge_write "
                                    "VALUES(1, ?, ?, ?, ?)",
                                    (digest(challenge), now + ttl, number, role))
                    # Retire general authority before returning the limited handle.
                    self.session = None
                return {"challenge": challenge, "expires_in": ttl, "id": str(number), "role": role}

            if action not in ("confirm", "cancel"):
                raise APIError(400)
            row = self.db.execute("SELECT handle, expires, target, role "
                                  "FROM temp.pending_badge_write WHERE singleton=1").fetchone()
            if action == "cancel":
                if row and secrets.compare_digest(row[0], digest(token)):
                    with self.db:
                        self.db.execute("DELETE FROM temp.pending_badge_write")
                return {"ok": True}
            if row is None or not matches((row[0], row[1]), token):
                raise APIError(401)
            if not data:
                raise APIError(428)
            if set(data) != {"code"}:
                raise APIError(400)

            def commit_scoped_write():
                if time.monotonic() >= row[1]:
                    raise APIError(401)
                # Same SQLite transaction as the persistent TOTP step. The target
                # and role below come exclusively from the prepared server record.
                deleted = self.db.execute("DELETE FROM temp.pending_badge_write "
                                          "WHERE singleton=1 AND handle=?", (row[0],))
                if deleted.rowcount != 1:
                    raise APIError(401)
                self._apply_badge(row[2], row[3])
            try:
                self._redeem_totp(data["code"], denied=403, on_verified=commit_scoped_write)
            except APIError as error:
                if error.status in (401, 403, 429):
                    with self.db:
                        self.db.execute("DELETE FROM temp.pending_badge_write WHERE handle=?", (row[0],))
                raise
            return {"ok": True}

    def admin(self, token, action, data):
        with self.lock:
            if not token.isascii() or not matches(self.session, token):
                raise APIError(401)
            if action == "logout":
                self.session = self.code = None
                return {"ok": True}
            if action == "list":
                offset = data["offset"]
                rows = self.db.execute("SELECT id, role FROM badges ORDER BY id LIMIT ? OFFSET ?",
                                       (PAGE_SIZE + 1, offset)).fetchall()
                return {
                    "items": [{"id": str(i), "role": r} for i, r in rows[:PAGE_SIZE]],
                    "next": offset + PAGE_SIZE if len(rows) > PAGE_SIZE else None,
                }
            if action != "set":
                raise APIError(400)
            if self.totp is not None:
                # The TOTP release has exactly one mutation capability: consume a
                # scoped handoff with its fresh code. Never redeem codes here.
                raise APIError(410)
            # Separate, explicitly configured MAX-bot service; never used by cloud.py.
            if set(data) != {"id", "role"}:
                raise APIError(400)
            number, role = self._badge_target(data)
            with self.db:
                if not matches(self.session, token):
                    raise APIError(401)
                self._apply_badge(number, role)
            return {"ok": True}
