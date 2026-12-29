"""
One-time helper to obtain a permanent Google Keep Master Token (aas_et/...)
for gkeepapi without needing Docker.

Usage:
  Interactive:
    .venv/Scripts/python.exe get_keep_token.py
  Non-interactive (auto-updates .env):
    .venv/Scripts/python.exe get_keep_token.py --email you@gmail.com --oauth-token oauth2_4/... --write-env
"""

import argparse
from pathlib import Path
import uuid
import gpsoauth


def update_env_file(env_path: Path, email: str, master_token: str) -> None:
    if env_path.exists():
        lines = env_path.read_text(encoding="utf-8").splitlines()
    else:
        example = env_path.with_name(".env.example")
        lines = example.read_text(encoding="utf-8").splitlines() if example.exists() else []

    out: list[str] = []
    wrote_email = False
    wrote_token = False
    for line in lines:
        if line.startswith("KEEP_EMAIL="):
            out.append(f"KEEP_EMAIL={email}")
            wrote_email = True
        elif line.startswith("KEEP_MASTER_TOKEN="):
            out.append(f"KEEP_MASTER_TOKEN={master_token}")
            wrote_token = True
        else:
            out.append(line)

    if not wrote_email:
        out.append(f"KEEP_EMAIL={email}")
    if not wrote_token:
        out.append(f"KEEP_MASTER_TOKEN={master_token}")

    env_path.write_text("\n".join(out) + "\n", encoding="utf-8")


def main() -> None:
    parser = argparse.ArgumentParser(description="Exchange Google oauth_token cookie for gkeepapi master token.")
    parser.add_argument("--email", help="Google account email")
    parser.add_argument("--oauth-token", help="oauth_token cookie value from accounts.google.com/EmbeddedSetup")
    parser.add_argument("--write-env", action="store_true", help="Write KEEP_EMAIL and KEEP_MASTER_TOKEN into keepbridge/.env")
    args = parser.parse_args()

    print("=== Zkylight Google Keep Master Token Helper ===\n")
    email = (args.email or input("Google account email: ")).strip()
    oauth_token = (args.oauth_token or input("Paste `oauth_token` cookie (starts with oauth2_4/...): ")).strip()
    android_id = uuid.uuid4().hex[:16]

    print("\nExchanging oauth_token for permanent master token...")
    res = gpsoauth.exchange_token(email, oauth_token, android_id)
    token = res.get("Token")
    if token:
        if args.write_env:
            env_path = Path(__file__).resolve().parent / ".env"
            update_env_file(env_path, email, token)
            print(f"\nSUCCESS! Updated {env_path} with KEEP_EMAIL and KEEP_MASTER_TOKEN.")
        else:
            print("\nSUCCESS! Add these lines to your keepbridge/.env file:\n")
            print(f"KEEP_EMAIL={email}")
            print(f"KEEP_MASTER_TOKEN={token}")
    else:
        print("\nFailed to exchange token. Google response:")
        print(res)


if __name__ == "__main__":
    main()
