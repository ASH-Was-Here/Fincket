"""WSGI application behind a rate-limiting HTTPS reverse proxy. Single process."""
from collections import deque
from email.message import EmailMessage
from hashlib import sha256
from http import HTTPStatus
from os import environ
import re
import smtplib
import ssl
from threading import Lock
from time import monotonic

SUBJECT = "Fincket Report"
MAX_BYTES = 8192
MAX_CHARS = 2000
LOCK = Lock()
recent = {}
attempts = deque()
pending = set()


def deliver(text):
    message = EmailMessage()
    message["From"] = environ["REPORT_FROM"]
    message["To"] = environ["REPORT_TO"]
    message["Subject"] = SUBJECT
    message.set_content(text, charset="utf-8")
    client = smtplib.SMTP_SSL(environ["SMTP_HOST"], int(environ.get("SMTP_PORT", "465")),
                              timeout=12, context=ssl.create_default_context())
    try:
        client.login(environ["SMTP_USER"], environ["SMTP_PASSWORD"])
        if client.send_message(message, from_addr=environ["REPORT_FROM"],
                               to_addrs=[environ["REPORT_TO"]]):
            raise smtplib.SMTPException("Recipient not accepted")
    finally:
        client.close()


def application(env, start_response):
    def respond(code):
        headers = [("Cache-Control", "no-store")]
        if code == 204:
            headers.append(("X-Fincket-Report", "accepted"))
        if code == 429:
            headers.append(("Retry-After", "60"))
        start_response(f"{code} {HTTPStatus(code).phrase}", headers)
        return [b""]

    if env.get("PATH_INFO") != "/v1/reports":
        return respond(404)
    if env.get("REQUEST_METHOD") != "POST":
        return respond(405)
    if env.get("CONTENT_TYPE", "").split(";")[0].strip().lower() != "text/plain":
        return respond(415)
    rid = env.get("HTTP_X_REPORT_ID", "")
    if not re.fullmatch(r"[a-f0-9]{8}-[a-f0-9]{4}-4[a-f0-9]{3}-[89ab][a-f0-9]{3}-[a-f0-9]{12}", rid):
        return respond(400)
    try:
        size = int(env.get("CONTENT_LENGTH") or "0")
        if size <= 0 or size > MAX_BYTES:
            return respond(413)
        body = env["wsgi.input"].read(size)
        text = body.decode("utf-8").strip()
    except (ValueError, OSError):
        return respond(400)
    if len(body) != size or not text or len(text) > MAX_CHARS or "\x00" in text:
        return respond(400)
    key = sha256(rid.encode("ascii") + body).digest()
    with LOCK:
        now = monotonic()
        for entry, until in list(recent.items()):
            if until <= now:
                del recent[entry]
        if key in recent:
            return respond(204)
        if key in pending:
            return respond(409)
        while attempts and attempts[0] <= now - 60:
            attempts.popleft()
        if len(attempts) >= 20:
            return respond(429)
        attempts.append(now)
        pending.add(key)
    accepted = False
    try:
        deliver(text)
        accepted = True
    except (OSError, KeyError, ValueError, smtplib.SMTPException):
        return respond(503)
    finally:
        with LOCK:
            pending.discard(key)
            if accepted:
                recent[key] = monotonic() + 900
    return respond(204)
