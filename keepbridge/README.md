# Zkylight Companion Hub (Bare-Metal Google Keep Bridge)

Lightweight native Python service (no Docker/containers required) that bridges **Google Keep** checklists bidirectionally with your **Zkylight** tablet over your home LAN—and exposes a ready-to-use endpoint for **Telegram / n8n** commands.

## Prerequisites
- **Python 3.10+** installed directly on your home server (Linux or Windows)
- `python3-venv` (on Debian/Ubuntu: `sudo apt install python3-venv`)

---

## 1. Install on Your Server (Bare-Metal)

Copy the `keepbridge/` folder onto your server (for example `/opt/zkylight-hub`), then set up a virtual environment:

```bash
cd /opt/zkylight-hub
python3 -m venv .venv
source .venv/bin/activate
pip install -r requirements.txt
cp .env.example .env
```

*(On Windows PowerShell: `python -m venv .venv`, `.\.venv\Scripts\Activate.ps1`, `pip install -r requirements.txt`, `copy .env.example .env`.)*

---

## 2. Get Your Google Keep Master Token (One-Time Setup)

Google requires a permanent `aas_et/...` master token for `gkeepapi`:

1. Open an incognito browser window and sign in at:
   `https://accounts.google.com/EmbeddedSetup`
2. Once signed in, open DevTools (`F12`) → **Application** → **Cookies** → `https://accounts.google.com` and copy the value of the **`oauth_token`** cookie.
3. Run the helper script:
   ```bash
   .venv/bin/python get_keep_token.py
   ```
4. Paste the printed `KEEP_EMAIL` and `KEEP_MASTER_TOKEN` into your `.env` file.
   - *(Optional)* Set `KEEP_LABEL=Zkylight` if you only want Keep lists with that label to appear on the tablet; leave blank to sync all active Keep checklists.
   - *(Optional)* Set `HUB_API_KEY=some-secret` if you want to require an API key from the tablet.

---

## 3. Run It

### Test interactively
```bash
.venv/bin/python app.py
```
Verify it is running and connected to Google Keep:
```bash
curl http://localhost:8080/api/health
```

### Run automatically on boot (`systemd` on Linux)
1. Edit `zkylight-hub.service` with your Linux username and path (`/opt/zkylight-hub`).
2. Install and start the service:
   ```bash
   sudo cp zkylight-hub.service /etc/systemd/system/
   sudo systemctl daemon-reload
   sudo systemctl enable --now zkylight-hub
   sudo systemctl status zkylight-hub
   ```

---

## 4. Connect from the Zkylight Tablet App
1. Open **Zkylight → Settings (PIN) → System**.
2. Set **Companion Hub URL** to `http://<YOUR_SERVER_IP>:8080` (and optional Hub API Key if you configured one).
3. Tap **Test & Sync Keep Bridge** — your real Google Keep checklists will load immediately, and checking/adding/deleting items on the tablet syncs right back to Google Keep!

---

## Bonus: Add Items from Telegram / n8n
Send a `POST` request to `http://<YOUR_SERVER_IP>:8080/api/telegram/inbound`:
```json
{
  "list_title": "Groceries",
  "text": "Avocados"
}
```
The bridge appends `"Avocados"` to your Google Keep **Groceries** list, which then syncs to your phone and the Skylight 15 tablet.
