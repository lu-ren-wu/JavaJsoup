"""通用 Cookie 工具 - 各平台复用。"""
import json
import time
from pathlib import Path
from typing import Optional, List, Dict

COOKIE_DIR = Path(__file__).resolve().parent.parent.parent.parent / "runtime" / "cookies"


def save_cookies(platform: str, cookies: List[Dict], account_id: str = "default",
                 expire_seconds: int = 30 * 86400) -> None:
    COOKIE_DIR.mkdir(parents=True, exist_ok=True)
    cookie_file = COOKIE_DIR / f"{platform}.json"
    data = {
        "account_id": account_id,
        "cookies": cookies,
        "saved_at": int(time.time()),
        "expires_at": int(time.time()) + expire_seconds,
    }
    with open(cookie_file, "w", encoding="utf-8") as f:
        json.dump(data, f, ensure_ascii=False, indent=2)
    print(f"[Cookie] {platform} 已保存 {len(cookies)} 个 cookie")


def load_cookies(platform: str, account_id: str = "default") -> Optional[List[Dict]]:
    cookie_file = COOKIE_DIR / f"{platform}.json"
    if not cookie_file.exists():
        return None
    try:
        with open(cookie_file, "r", encoding="utf-8") as f:
            data = json.load(f)
        if data.get("account_id") != account_id:
            return None
        if int(time.time()) > data.get("expires_at", 0):
            return None
        return data.get("cookies", [])
    except Exception:
        return None


def delete_cookies(platform: str) -> None:
    cookie_file = COOKIE_DIR / f"{platform}.json"
    if cookie_file.exists():
        cookie_file.unlink()


def add_cookies_to_driver(driver, cookies: List[Dict]) -> None:
    """把 cookies 加到 selenium driver（去除 selenium 不识别的字段）"""
    for c in cookies:
        c_clean = {k: v for k, v in c.items()
                   if k in ("name", "value", "domain", "path", "expiry",
                            "httpOnly", "secure", "sameSite")}
        if "expiry" in c_clean:
            try:
                c_clean["expiry"] = int(float(c_clean["expiry"]))
            except (ValueError, TypeError):
                c_clean.pop("expiry", None)
        try:
            driver.add_cookie(c_clean)
        except Exception:
            pass
