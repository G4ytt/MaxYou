"""Entrypoint for a single Railway container with HTTPS termination and a private volume."""
import os
from pathlib import Path

if __package__:
    from .service import Registry, Server, TOTP_POLICY, database_path
else:
    from service import Registry, Server, TOTP_POLICY, database_path


def prepare_database():
    if os.environ.get("RAILWAY_VOLUME_MOUNT_PATH") != "/data" or not os.getenv("RAILWAY_VOLUME_NAME"):
        raise RuntimeError("Attach a persistent Railway volume at /data before starting MaxYou")
    root = Path("/data")
    if not root.is_dir() or root.is_symlink():
        raise RuntimeError("Invalid data volume")
    state = root / "maxyou"
    state.mkdir(mode=0o700, exist_ok=True)
    if state.is_symlink() or not state.is_dir():
        raise RuntimeError("Invalid storage directory")
    if os.getuid() == 0:
        # Railway mounts the volume as root. Drop privileges before opening the database.
        os.chown(state, 10001, 10001)
        os.setgroups([])
        os.setgid(10001)
        os.setuid(10001)
    os.chmod(state, 0o700)
    os.environ["MAXYOU_BADGE_DB"] = str(state / "badges.sqlite")
    return database_path()


def main():
    os.umask(0o077)
    if os.environ.get("MAXYOU_AUTH_MODE") != TOTP_POLICY:
        raise RuntimeError("Set MAXYOU_AUTH_MODE=totp-scoped-v1 for this scoped-only release")
    db = Registry(prepare_database(), os.environ["MAXYOU_ADMIN_ID"],
                  os.environ["MAXYOU_SECOND_DEVELOPER_ID"],
                  totp_secret=os.environ.pop("MAXYOU_TOTP_SECRET"))
    try:
        with Server(int(os.environ.get("PORT", "8080")), db, listen="0.0.0.0") as server:
            print("MaxYou badges ready", flush=True)
            server.serve_forever()
    finally:
        db.db.close()


if __name__ == "__main__":
    main()
