"""Run from the repository root with Python 3, JDK 17, psql and a PostgreSQL test role with CREATEDB."""
import email
from email import policy
import os
from pathlib import Path
import re
import shutil
import socket
import socketserver
import subprocess
import tempfile
import threading
import time
from urllib.parse import urlsplit
from uuid import uuid4

ROOT = Path(__file__).resolve().parents[2]
GRADLE = str(ROOT / ("gradlew.bat" if os.name == "nt" else "gradlew"))


class Mailbox(socketserver.StreamRequestHandler):
    """Loopback SMTP inbox, accepts only this scenario's test address."""
    def handle(self):
        def reply(line):
            self.wfile.write((line + "\r\n").encode())
        reply("220 localhost")
        recipient = False
        while raw := self.rfile.readline(8192):
            line = raw.decode("ascii", "replace").strip()
            verb = line.split(" ", 1)[0].upper()
            if verb in ("EHLO", "HELO", "MAIL", "RSET"):
                recipient = False
                reply("250 localhost")
            elif verb == "RCPT":
                recipient = "<acceptance@example.test>" in line.lower()
                reply("250 OK" if recipient else "550 Unknown test recipient")
            elif verb == "DATA" and recipient:
                reply("354 End with dot")
                lines = []
                while (part := self.rfile.readline(8192)) and part != b".\r\n":
                    lines.append(part[1:] if part.startswith(b"..") else part)
                message = email.message_from_bytes(b"".join(lines), policy=policy.default)
                if message["Subject"] == "Password Reset":
                    body = message.get_body().get_content()
                    password = re.search(r"Your new password is: (\S+)", body).group(1)
                    self.server.inbox.write_text(password, encoding="utf-8")
                reply("250 Message stored")
            elif verb == "QUIT":
                reply("221 Bye")
                break
            else:
                reply("502 Unsupported")


def run():
    os.chdir(ROOT)
    psql = os.environ.get("PSQL") or shutil.which("psql")
    if not psql:
        raise SystemExit("Set PSQL to the psql executable.")
    source = Path(os.environ.get("CHAT_DB_CONFIG", "Backend/config/database.properties"))
    props = dict(line.strip().split("=", 1) for line in source.read_text().splitlines()
                 if "=" in line and not line.lstrip().startswith("#"))
    props = {key.strip(): value.strip() for key, value in props.items()}
    uri = urlsplit(props["db.url"].removeprefix("jdbc:"))
    pg = [psql, "-X", "-w", "-q", "-v", "ON_ERROR_STOP=1", "-h", uri.hostname,
          "-p", str(uri.port or 5432), "-U", props["db.username"]]
    db_env = dict(os.environ, PGCLIENTENCODING="UTF8", PGPASSWORD=props["db.password"])
    db = "relay_accept_" + uuid4().hex
    def sql(database, *args, capture=False):
        return subprocess.run(pg + ["-d", database, *args], env=db_env, check=True,
                              text=True, stdout=subprocess.PIPE if capture else subprocess.DEVNULL).stdout
    subprocess.run([GRADLE, ":backend:installDist"], check=True)
    sql("postgres", "-c", "CREATE DATABASE " + db)
    try:
        with tempfile.TemporaryDirectory(prefix="relay-accept-") as temp:
            out = Path(temp)
            sql(db, "-f", "Database/scripts/00_install.sql")
            sql(db, "-f", "Database/scripts/16_seed_demo.sql")
            jdbc = f"jdbc:postgresql://{uri.netloc}/{db}"
            (out / "db.properties").write_text(source.read_text().replace(props["db.url"], jdbc))
            with socketserver.ThreadingTCPServer(("127.0.0.1", 0), Mailbox) as mail:
                mail.inbox = out / "received.txt"
                threading.Thread(target=mail.serve_forever, daemon=True).start()
                with socket.socket() as reserve:
                    reserve.bind(("127.0.0.1", 0))
                    port = reserve.getsockname()[1]
                (out / "client.properties").write_text(f"host=127.0.0.1\nport={port}\n")
                (out / "mail.properties").write_text(f"mail.smtp.host=127.0.0.1\nmail.smtp.port={mail.server_address[1]}\n"
                                                      "mail.smtp.auth=false\nmail.from=relay@example.test\n")
                env = dict(os.environ, CHAT_DB_CONFIG=str(out / "db.properties"),
                           CHAT_TEST_DB_CONFIG=str(out / "db.properties"), CHAT_MAIL_CONFIG=str(out / "mail.properties"),
                           CHAT_SERVER_PORT=str(port), CHAT_SERVER_TLS="false", CHAT_CLIENT_CONFIG=str(out / "client.properties"),
                           CHAT_ACCEPTANCE_INBOX=str(mail.inbox))
                libs = next((ROOT / "Backend/build/install").glob("*/lib"))
                server = subprocess.Popen(["java", "-cp", str(libs / "*"), "com.chatsystem.backend.BackendMain"], env=env)
                try:
                    for _ in range(100):
                        if server.poll() is not None: raise RuntimeError("Backend exited during startup")
                        try:
                            with socket.create_connection(("127.0.0.1", port), .15): break
                        except OSError: time.sleep(.1)
                    else: raise RuntimeError("Backend did not start")
                    for module, case in [("user", "LiveAccountAcceptanceTest.createAndEdit"),
                                         ("user", "LiveAccountAcceptanceTest.reopenAndRecoverFromMailbox"),
                                         ("admin", "LiveAdminAcceptanceTest")]:
                        subprocess.run([GRADLE, f":{module}-client:test", "--rerun", "--tests", "*." + case],
                                       env=env, check=True)
                    counts = sql(db, "-Atc", """SELECT email,
                        (SELECT count(*) FROM chat.login_history h WHERE h.user_id=u.user_id),
                        (SELECT count(*) FROM chat.activity_logs a WHERE a.user_id=u.user_id AND event_type='APP_OPEN')
                        FROM chat.users u WHERE email IN ('acceptance@example.test','admin@relay.example','alex.morgan@example.com')
                        ORDER BY email""", capture=True).splitlines()
                    expected = ["acceptance@example.test|3|2", "admin@relay.example|2|1", "alex.morgan@example.com|1|1"]
                    if counts != expected: raise AssertionError(f"Unexpected audit counts: {counts}")
                    print("PASS: restarted User JVM, SMTP credential, Admin authorization and PostgreSQL audit counts.")
                finally:
                    server.terminate()
                    server.wait(timeout=15)
                    mail.shutdown()
    finally:
        sql("postgres", "-c", "DROP DATABASE " + db)


if __name__ == "__main__":
    run()
