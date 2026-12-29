"""
Zkylight Companion Hub — Bare-Metal Bidirectional Google Keep Bridge
Runs natively via Python + FastAPI + gkeepapi (no Docker required).
"""

from __future__ import annotations

import asyncio
import logging
import os
import threading
import time
from contextlib import asynccontextmanager
from typing import Any, Optional

import gkeepapi
from dotenv import load_dotenv
from fastapi import Depends, FastAPI, Header, HTTPException
from fastapi.middleware.cors import CORSMiddleware
from pydantic import BaseModel

load_dotenv()

logging.basicConfig(
    level=logging.INFO,
    format="%(asctime)s [%(levelname)s] %(name)s: %(message)s",
)
logger = logging.getLogger("zkylight-hub")

KEEP_EMAIL = os.getenv("KEEP_EMAIL", "").strip()
KEEP_MASTER_TOKEN = os.getenv("KEEP_MASTER_TOKEN", "").strip()
KEEP_LABEL = os.getenv("KEEP_LABEL", "").strip()
HUB_API_KEY = os.getenv("HUB_API_KEY", "").strip()
SYNC_INTERVAL_SECONDS = max(15, int(os.getenv("SYNC_INTERVAL_SECONDS", "60")))

# Bidirectional color map between Zkylight pastel card hexes and Google Keep ColorValue
HEX_TO_KEEP_COLOR = {
    0xFFFFF8E1: gkeepapi.node.ColorValue.Yellow,
    0xFFE3F2FD: gkeepapi.node.ColorValue.Blue,
    0xFFE8F5E9: gkeepapi.node.ColorValue.Green,
    0xFFFCE4EC: gkeepapi.node.ColorValue.Pink,
    0xFFF3E5F5: gkeepapi.node.ColorValue.Purple,
    0xFFFFF3E0: gkeepapi.node.ColorValue.Orange,
}

KEEP_COLOR_TO_HEX = {
    gkeepapi.node.ColorValue.White: 0xFFFFF8E1,
    gkeepapi.node.ColorValue.Yellow: 0xFFFFF8E1,
    gkeepapi.node.ColorValue.Blue: 0xFFE3F2FD,
    gkeepapi.node.ColorValue.DarkBlue: 0xFFE3F2FD,
    gkeepapi.node.ColorValue.Teal: 0xFFE8F5E9,
    gkeepapi.node.ColorValue.Green: 0xFFE8F5E9,
    gkeepapi.node.ColorValue.Pink: 0xFFFCE4EC,
    gkeepapi.node.ColorValue.Red: 0xFFFCE4EC,
    gkeepapi.node.ColorValue.Purple: 0xFFF3E5F5,
    gkeepapi.node.ColorValue.Orange: 0xFFFFF3E0,
    gkeepapi.node.ColorValue.Brown: 0xFFFFF3E0,
    gkeepapi.node.ColorValue.Gray: 0xFFEDF1F7,
}


class KeepBridgeManager:
    def __init__(self) -> None:
        self.keep = gkeepapi.Keep()
        self.lock = threading.RLock()
        self.connected = False
        self.last_sync_epoch: float = 0.0
        self.last_error: Optional[str] = None

    def connect(self) -> None:
        with self.lock:
            if not KEEP_EMAIL or not KEEP_MASTER_TOKEN:
                self.connected = False
                self.last_error = "KEEP_EMAIL or KEEP_MASTER_TOKEN is not set in .env"
                logger.warning(self.last_error)
                return
            try:
                logger.info("Authenticating with Google Keep as %s ...", KEEP_EMAIL)
                self.keep.authenticate(KEEP_EMAIL, KEEP_MASTER_TOKEN)
                self.keep.sync()
                self.connected = True
                self.last_sync_epoch = time.time()
                self.last_error = None
                logger.info("Google Keep connected and synced successfully.")
            except Exception as exc:
                self.connected = False
                self.last_error = str(exc)
                logger.exception("Failed to authenticate with Google Keep: %s", exc)

    def ensure_connected(self) -> None:
        if not self.connected:
            self.connect()
        if not self.connected:
            raise HTTPException(
                status_code=503,
                detail=f"Google Keep bridge not connected: {self.last_error or 'check .env'}",
            )

    def sync_now(self) -> None:
        with self.lock:
            self.ensure_connected()
            try:
                self.keep.sync()
                self.last_sync_epoch = time.time()
                self.last_error = None
            except Exception as exc:
                self.last_error = str(exc)
                logger.exception("Google Keep sync error: %s", exc)
                raise HTTPException(status_code=502, detail=f"Google Keep sync failed: {exc}")

    def _find_label(self) -> Optional[gkeepapi.node.Label]:
        if not KEEP_LABEL:
            return None
        return self.keep.findLabel(KEEP_LABEL, create=False)

    def _serialize_list(self, note: gkeepapi.node.List) -> dict[str, Any]:
        sorted_items = sorted(note.items, key=lambda x: x.sort, reverse=True)
        return {
            "id": note.id,
            "title": note.title or "Untitled List",
            "colorHex": KEEP_COLOR_TO_HEX.get(note.color, 0xFFFFF8E1),
            "pinnedToDashboard": bool(note.pinned),
            "items": [
                {
                    "id": item.id,
                    "text": item.text,
                    "checked": bool(item.checked),
                }
                for item in sorted_items
            ],
        }

    def get_lists(self, force_sync: bool = False) -> list[dict[str, Any]]:
        with self.lock:
            self.ensure_connected()
            if force_sync or (time.time() - self.last_sync_epoch > SYNC_INTERVAL_SECONDS):
                self.sync_now()

            label = self._find_label()
            notes = (
                self.keep.find(labels=[label], archived=False, trashed=False)
                if label
                else self.keep.find(archived=False, trashed=False)
            )
            lists = [n for n in notes if isinstance(n, gkeepapi.node.List)]
            # Pinned lists first, then by title
            lists.sort(key=lambda n: (not n.pinned, (n.title or "").lower()))
            return [self._serialize_list(n) for n in lists]

    def _get_list_or_404(self, list_id: str) -> gkeepapi.node.List:
        note = self.keep.get(list_id)
        if note is None or not isinstance(note, gkeepapi.node.List) or note.trashed:
            raise HTTPException(status_code=404, detail=f"Keep list '{list_id}' not found")
        return note

    def create_list(self, title: str, color_hex: int, items: list[str] | None = None) -> dict[str, Any]:
        with self.lock:
            self.ensure_connected()
            glist = self.keep.createList(
                title.strip() or "New List",
                [(text.strip(), False) for text in (items or []) if text.strip()],
            )
            glist.color = HEX_TO_KEEP_COLOR.get(color_hex, gkeepapi.node.ColorValue.Yellow)
            if KEEP_LABEL:
                lbl = self.keep.findLabel(KEEP_LABEL, create=True)
                glist.labels.add(lbl)
            self.keep.sync()
            self.last_sync_epoch = time.time()
            return self._serialize_list(glist)

    def update_list(
        self,
        list_id: str,
        title: Optional[str] = None,
        pinned: Optional[bool] = None,
        color_hex: Optional[int] = None,
    ) -> dict[str, Any]:
        with self.lock:
            self.ensure_connected()
            glist = self._get_list_or_404(list_id)
            if title is not None:
                glist.title = title.strip()
            if pinned is not None:
                glist.pinned = pinned
            if color_hex is not None:
                glist.color = HEX_TO_KEEP_COLOR.get(color_hex, glist.color)
            self.keep.sync()
            self.last_sync_epoch = time.time()
            return self._serialize_list(glist)

    def delete_list(self, list_id: str) -> None:
        with self.lock:
            self.ensure_connected()
            glist = self._get_list_or_404(list_id)
            glist.trash()
            self.keep.sync()
            self.last_sync_epoch = time.time()

    def add_item(self, list_id: str, text: str) -> dict[str, Any]:
        with self.lock:
            self.ensure_connected()
            glist = self._get_list_or_404(list_id)
            glist.add(text.strip(), False, gkeepapi.node.NewListItemPlacementValue.Bottom)
            self.keep.sync()
            self.last_sync_epoch = time.time()
            return self._serialize_list(glist)

    def update_item(
        self,
        list_id: str,
        item_id: str,
        checked: Optional[bool] = None,
        text: Optional[str] = None,
    ) -> dict[str, Any]:
        with self.lock:
            self.ensure_connected()
            glist = self._get_list_or_404(list_id)
            target = next((i for i in glist.items if i.id == item_id), None)
            if target is None:
                raise HTTPException(status_code=404, detail=f"Item '{item_id}' not found")
            if checked is not None:
                target.checked = checked
            if text is not None:
                target.text = text.strip()
            self.keep.sync()
            self.last_sync_epoch = time.time()
            return self._serialize_list(glist)

    def delete_item(self, list_id: str, item_id: str) -> dict[str, Any]:
        with self.lock:
            self.ensure_connected()
            glist = self._get_list_or_404(list_id)
            target = next((i for i in glist.items if i.id == item_id), None)
            if target is None:
                raise HTTPException(status_code=404, detail=f"Item '{item_id}' not found")
            target.delete()
            self.keep.sync()
            self.last_sync_epoch = time.time()
            return self._serialize_list(glist)

    def add_item_by_list_title(self, list_title: str, text: str) -> dict[str, Any]:
        """Helper for Telegram / n8n inbound commands (e.g., add 'Milk' to 'Groceries')."""
        with self.lock:
            self.ensure_connected()
            self.keep.sync()
            notes = self.keep.find(archived=False, trashed=False)
            lists = [n for n in notes if isinstance(n, gkeepapi.node.List)]
            match = next((n for n in lists if (n.title or "").strip().lower() == list_title.strip().lower()), None)
            if match is None:
                return self.create_list(list_title, 0xFFFFF8E1, items=[text])
            match.add(text.strip(), False, gkeepapi.node.NewListItemPlacementValue.Bottom)
            self.keep.sync()
            self.last_sync_epoch = time.time()
            return self._serialize_list(match)


bridge = KeepBridgeManager()


async def background_sync_loop() -> None:
    while True:
        await asyncio.sleep(SYNC_INTERVAL_SECONDS)
        if bridge.connected:
            try:
                await asyncio.to_thread(bridge.sync_now)
            except Exception:
                pass


@asynccontextmanager
async def lifespan(_: FastAPI):
    await asyncio.to_thread(bridge.connect)
    task = asyncio.create_task(background_sync_loop())
    try:
        yield
    finally:
        task.cancel()


app = FastAPI(title="Zkylight Companion Hub", version="1.0.0", lifespan=lifespan)

app.add_middleware(
    CORSMiddleware,
    allow_origins=["*"],
    allow_methods=["*"],
    allow_headers=["*"],
)


def verify_hub_key(x_hub_key: Optional[str] = Header(default=None)) -> None:
    if HUB_API_KEY and x_hub_key != HUB_API_KEY:
        raise HTTPException(status_code=401, detail="Invalid or missing X-Hub-Key header")


# --- Request Schemas ---

class CreateListRequest(BaseModel):
    title: str
    colorHex: int = 0xFFFFF8E1
    items: list[str] = []


class UpdateListRequest(BaseModel):
    title: Optional[str] = None
    pinnedToDashboard: Optional[bool] = None
    colorHex: Optional[int] = None


class AddItemRequest(BaseModel):
    text: str


class UpdateItemRequest(BaseModel):
    checked: Optional[bool] = None
    text: Optional[str] = None


class TelegramInboundRequest(BaseModel):
    list_title: str = "Groceries"
    text: str


class TelegramChoreHookRequest(BaseModel):
    title: str
    stars: int = 75
    category: str = "Telegram"


PENDING_CHORES: list[dict[str, Any]] = []


# --- Routes ---

@app.get("/api/health")
def health(_: None = Depends(verify_hub_key)) -> dict[str, Any]:
    list_count = 0
    if bridge.connected:
        try:
            list_count = len(bridge.get_lists(force_sync=False))
        except Exception:
            pass
    return {
        "status": "ok" if bridge.connected else "degraded",
        "keep_connected": bridge.connected,
        "email": KEEP_EMAIL,
        "label_filter": KEEP_LABEL or "(all checklists)",
        "list_count": list_count,
        "last_sync_epoch": int(bridge.last_sync_epoch),
        "error": bridge.last_error,
    }


@app.get("/api/keep/lists")
def get_keep_lists(sync: bool = False, _: None = Depends(verify_hub_key)) -> dict[str, Any]:
    lists = bridge.get_lists(force_sync=sync)
    return {
        "lists": lists,
        "last_sync_epoch": int(bridge.last_sync_epoch),
    }


@app.post("/api/keep/sync")
def force_sync_keep(_: None = Depends(verify_hub_key)) -> dict[str, Any]:
    lists = bridge.get_lists(force_sync=True)
    return {
        "lists": lists,
        "last_sync_epoch": int(bridge.last_sync_epoch),
    }


@app.post("/api/keep/lists")
def create_keep_list(req: CreateListRequest, _: None = Depends(verify_hub_key)) -> dict[str, Any]:
    return bridge.create_list(req.title, req.colorHex, req.items)


@app.patch("/api/keep/lists/{list_id}")
def update_keep_list(list_id: str, req: UpdateListRequest, _: None = Depends(verify_hub_key)) -> dict[str, Any]:
    return bridge.update_list(
        list_id=list_id,
        title=req.title,
        pinned=req.pinnedToDashboard,
        color_hex=req.colorHex,
    )


@app.delete("/api/keep/lists/{list_id}")
def delete_keep_list(list_id: str, _: None = Depends(verify_hub_key)) -> dict[str, Any]:
    bridge.delete_list(list_id)
    return {"deleted": True, "id": list_id}


@app.post("/api/keep/lists/{list_id}/items")
def add_keep_item(list_id: str, req: AddItemRequest, _: None = Depends(verify_hub_key)) -> dict[str, Any]:
    if not req.text.strip():
        raise HTTPException(status_code=400, detail="Item text cannot be empty")
    return bridge.add_item(list_id, req.text)


@app.patch("/api/keep/lists/{list_id}/items/{item_id}")
def update_keep_item(
    list_id: str,
    item_id: str,
    req: UpdateItemRequest,
    _: None = Depends(verify_hub_key),
) -> dict[str, Any]:
    return bridge.update_item(list_id, item_id, checked=req.checked, text=req.text)


@app.delete("/api/keep/lists/{list_id}/items/{item_id}")
def delete_keep_item(list_id: str, item_id: str, _: None = Depends(verify_hub_key)) -> dict[str, Any]:
    return bridge.delete_item(list_id, item_id)


@app.post("/api/telegram/inbound")
def telegram_inbound_add(req: TelegramInboundRequest, _: None = Depends(verify_hub_key)) -> dict[str, Any]:
    """
    Ready for n8n or Telegram bots:
    POST {"list_title": "Groceries", "text": "Bananas"} to append an item to Google Keep.
    """
    if not req.text.strip():
        raise HTTPException(status_code=400, detail="Item text cannot be empty")
    updated = bridge.add_item_by_list_title(req.list_title, req.text)
    return {"ok": True, "list": updated}


@app.post("/api/telegram/chore")
def telegram_chore_enqueue(req: TelegramChoreHookRequest, _: None = Depends(verify_hub_key)) -> dict[str, Any]:
    """
    Optional n8n / Telegram webhook harness for queuing chores via keepbridge.
    POST {"title": "Empty dishwasher", "stars": 100, "category": "Kitchen"}
    """
    if not req.title.strip():
        raise HTTPException(status_code=400, detail="Chore title cannot be empty")
    entry = {
        "title": req.title.strip(),
        "stars": max(10, req.stars),
        "category": req.category.strip() or "Telegram",
        "created_at": int(time.time()),
    }
    PENDING_CHORES.append(entry)
    return {"ok": True, "queued": entry, "queue_size": len(PENDING_CHORES)}


@app.get("/api/telegram/chores/pending")
def telegram_chores_pop(_: None = Depends(verify_hub_key)) -> dict[str, Any]:
    items = list(PENDING_CHORES)
    PENDING_CHORES.clear()
    return {"chores": items}


if __name__ == "__main__":
    import uvicorn

    host = os.getenv("HOST", "0.0.0.0")
    port = int(os.getenv("PORT", "8080"))
    uvicorn.run("app:app", host=host, port=port, reload=False)
