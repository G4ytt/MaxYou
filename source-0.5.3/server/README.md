# MaxYou badge service for 0.5.3 (6864)

This directory contains the project-owned service source used with Android build 6864. The deployed image was built from Dockerfile, requirements.txt, cloud.py, service.py and registry.py. **Privacy difference:** two production account fingerprints from registry.py are intentionally not published. The public copy reads them from MAXYOU_OWNER_PIN_SHA256 and MAXYOU_SECOND_PIN_SHA256 instead. No production data, private key or authentication secret is included. This is not a copy of the running deployment or its database.

The cloud.py entry point uses one private persistent volume mounted at /data, one process, an HTTPS-terminating reverse proxy and MAXYOU_AUTH_MODE=totp-scoped-v1. Configure MAXYOU_ADMIN_ID, MAXYOU_SECOND_DEVELOPER_ID and separately provision the two matching account fingerprints (the hexadecimal outputs of registry.lookup_key for your own numeric IDs) on the trusted server. Both matching fingerprints are required. Store a fresh private MAXYOU_TOTP_SECRET for your own instance in its secret manager, not in this repository. Do not copy production values into source, screenshots or bug reports. The TOTP factor demonstrates possession of the enrolled secret, not a verified MAX login. The reverse proxy must overwrite the trusted client-address header; do not expose the unproxied service. See the Dockerfile and pinned dependency file for runtime setup. The alternate MAX-bot entry point in service.py is not the cloud release mode.

Public snapshot smoke checks (Python 3.12+, no network, no production data):

    python -B -m unittest -v test_public_snapshot

These checks use synthetic IDs and an in-memory SQLite database. They do not exercise an actual production deployment.
