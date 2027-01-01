"""
One-time PC helper to generate a Google Calendar OAuth Refresh Token for Zkylight.
Uses ONLY Python's built-in standard library (no pip install needed!).

Works with a Google Cloud "Desktop App" OAuth Client ID + Client Secret.
After running, copy the printed Refresh Token and paste it into:
  Zkylight -> Settings (PIN) -> Google Calendar -> Paste Refresh Token
"""

import base64
import hashlib
import http.server
import json
import os
import secrets
import urllib.parse
import urllib.request
import webbrowser

AUTH_URL = "https://accounts.google.com/o/oauth2/v2/auth"
TOKEN_URL = "https://oauth2.googleapis.com/token"
SCOPES = "https://www.googleapis.com/auth/calendar https://www.googleapis.com/auth/userinfo.email"


def main() -> None:
    print("=== Zkylight Google Calendar Refresh Token Helper ===\n")
    client_id = input("Google OAuth Client ID (Desktop App): ").strip()
    client_secret = input("Google OAuth Client Secret: ").strip()
    if not client_id:
        print("Client ID is required.")
        return

    # Generate PKCE verifier & challenge
    verifier = base64.urlsafe_b64encode(secrets.token_bytes(32)).rstrip(b"=").decode("ascii")
    challenge = base64.urlsafe_b64encode(
        hashlib.sha256(verifier.encode("ascii")).digest()
    ).rstrip(b"=").decode("ascii")

    auth_result: dict[str, str] = {}

    class CallbackHandler(http.server.BaseHTTPRequestHandler):
        def do_GET(self) -> None:
            parsed = urllib.parse.urlparse(self.path)
            params = urllib.parse.parse_qs(parsed.query)
            if "code" in params:
                auth_result["code"] = params["code"][0]
                body = (
                    "<html><body style='font-family:sans-serif;text-align:center;padding:48px;'>"
                    "<h1 style='color:#0f766e;'>Authorized!</h1>"
                    "<p>Return to your terminal to copy the Refresh Token for Zkylight.</p>"
                    "</body></html>"
                )
            else:
                auth_result["error"] = params.get("error", ["unknown"])[0]
                body = (
                    "<html><body style='font-family:sans-serif;text-align:center;padding:48px;'>"
                    "<h1 style='color:#dc2626;'>Authorization Failed</h1>"
                    f"<p>{auth_result['error']}</p></body></html>"
                )
            data = body.encode("utf-8")
            self.send_response(200)
            self.send_header("Content-Type", "text/html; charset=utf-8")
            self.send_header("Content-Length", str(len(data)))
            self.end_headers()
            self.wfile.write(data)

        def log_message(self, format: str, *args: object) -> None:
            return

    server = http.server.HTTPServer(("127.0.0.1", 0), CallbackHandler)
    port = server.server_address[1]
    redirect_uri = f"http://127.0.0.1:{port}/callback"

    query = urllib.parse.urlencode(
        {
            "client_id": client_id,
            "redirect_uri": redirect_uri,
            "response_type": "code",
            "scope": SCOPES,
            "access_type": "offline",
            "prompt": "consent",
            "code_challenge": challenge,
            "code_challenge_method": "S256",
        }
    )
    full_url = f"{AUTH_URL}?{query}"

    print(f"\nOpening browser for Google sign-in (listening on {redirect_uri})...")
    print(f"If your browser does not open automatically, paste this URL:\n{full_url}\n")
    webbrowser.open(full_url)

    server.handle_request()
    server.server_close()

    if "code" not in auth_result:
        print(f"Sign-in failed: {auth_result.get('error', 'no code received')}")
        return

    form = {
        "client_id": client_id,
        "code": auth_result["code"],
        "code_verifier": verifier,
        "grant_type": "authorization_code",
        "redirect_uri": redirect_uri,
    }
    if client_secret:
        form["client_secret"] = client_secret

    req = urllib.request.Request(
        TOKEN_URL,
        data=urllib.parse.urlencode(form).encode("utf-8"),
        headers={"Content-Type": "application/x-www-form-urlencoded"},
        method="POST",
    )
    try:
        with urllib.request.urlopen(req, timeout=15) as resp:
            payload = json.loads(resp.read().decode("utf-8"))
    except urllib.error.HTTPError as err:
        print(f"Token exchange failed (HTTP {err.code}): {err.read().decode('utf-8', errors='ignore')}")
        return

    refresh_token = payload.get("refresh_token", "")
    granted_scope = payload.get("scope", "")
    if refresh_token:
        print("\n============================================================")
        if "calendar" not in granted_scope.lower():
            print("WARNING: Google Calendar scope was NOT granted!")
            print(f"Granted scopes: {granted_scope or '(none)'}")
            print("Re-run this script and make sure Google Calendar access is approved.")
            print("============================================================\n")
        else:
            print("SUCCESS! Calendar access verified.")
            print("Copy this Refresh Token into Zkylight:")
            print("  Settings (PIN) -> Calendar -> Paste Refresh Token")
            print("============================================================\n")
        print(refresh_token)
        print()
    else:
        print("\nGoogle did not return a refresh_token. Response:")
        print(json.dumps(payload, indent=2))


if __name__ == "__main__":
    main()
