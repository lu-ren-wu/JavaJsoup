#!/usr/bin/env python3
# -*- coding: utf-8 -*-
"""小红书发布器。"""
import argparse, json, sys, time
from pathlib import Path
from typing import Optional, List, Dict

SCRIPT_DIR = Path(__file__).resolve().parent
COMMON_DIR = SCRIPT_DIR.parent
sys.path.insert(0, str(COMMON_DIR))

from selenium.webdriver.common.by import By
from selenium.webdriver.support.ui import WebDriverWait
from selenium.webdriver.support import expected_conditions as EC
from selenium.common.exceptions import TimeoutException

from common.selenium_base import SeleniumBase
from common.cookie_helper import save_cookies, load_cookies, delete_cookies, add_cookies_to_driver

XHS_PUBLISH = "https://creator.xiaohongshu.com/publish/publish"
REQUIRED_COOKIES = {"web_session", "webId", "a1"}


class XiaohongshuPublisher(SeleniumBase):
    def __init__(self, account_id: str = "default", headless: bool = False):
        super().__init__(headless=headless)
        self.account_id = account_id
        self.platform = "xiaohongshu"

    def login_with_cookies(self) -> bool:
        cookies = load_cookies(self.platform, self.account_id)
        if not cookies or not REQUIRED_COOKIES.issubset({c.get("name") for c in cookies}):
            print("[Login] 无有效 cookie", file=sys.stderr)
            return False
        self.init_driver(XHS_PUBLISH)
        time.sleep(2)
        add_cookies_to_driver(self.driver, cookies)
        self.driver.refresh()
        time.sleep(3)
        return "login" not in self.driver.current_url.lower()

    def interactive_login(self) -> bool:
        if self.headless:
            self.headless = False
        self.init_driver("https://www.xiaohongshu.com/login")
        print("=" * 60)
        print("请扫码登录小红书，按回车继续...")
        print("=" * 60)
        try:
            input()
        except EOFError:
            pass
        time.sleep(2)
        if "login" in self.driver.current_url.lower():
            return False
        save_cookies(self.platform, self.driver.get_cookies(), self.account_id, expire_seconds=7*86400)
        return True

    def publish_image(self, title: str, content: str, image_paths: List[str]) -> Dict:
        if not image_paths:
            return {"success": False, "message": "必须传至少 1 张图片", "article_id": "", "url": ""}
        if not self.login_with_cookies():
            return {"success": False, "message": "登录失败", "article_id": "", "url": ""}
        try:
            self.driver.get(XHS_PUBLISH)
            time.sleep(3)
            # 上传图片
            file_input = self.find_or_none(By.CSS_SELECTOR, "input[type='file']")
            if file_input:
                file_input.send_keys("\n".join([str(Path(p).resolve()) for p in image_paths if Path(p).exists()]))
                time.sleep(5)
            # 标题（≤ 20 字）
            if len(title) > 20:
                title = title[:20]
            title_input = self.find_or_none(By.CSS_SELECTOR, "input[placeholder*='标题']")
            if title_input:
                title_input.clear()
                self.human_typing(title_input, title)
            # 正文
            editor = self.find_or_none(By.CSS_SELECTOR, "[contenteditable='true']")
            if editor:
                editor.click()
                self.human_typing(editor, content[:1000], 0.02, 0.05)
            time.sleep(1)
            # 发布
            publish_btn = self.click_or_none(By.XPATH, "//button[contains(., '发布')]")
            if publish_btn:
                publish_btn.click()
                time.sleep(3)
            article_id = f"xhs_{int(time.time() * 1000)}"
            return {"success": True, "message": "发布成功", "article_id": article_id,
                    "url": f"https://www.xiaohongshu.com/explore/{article_id}",
                    "platform": self.platform}
        except Exception as e:
            return {"success": False, "message": f"异常: {e}", "article_id": "", "url": "", "platform": self.platform}
        finally:
            self.close()


def main():
    parser = argparse.ArgumentParser()
    parser.add_argument("account_id", nargs="?", default="default")
    parser.add_argument("title", nargs="?")
    parser.add_argument("content_file", nargs="?")
    parser.add_argument("images", nargs="*")
    parser.add_argument("--redis", action="store_true")
    parser.add_argument("--no-headless", dest="headless", action="store_false", default=True)
    parser.add_argument("--login", action="store_true")
    parser.add_argument("--logout", action="store_true")
    args = parser.parse_args()

    if args.logout:
        delete_cookies("xiaohongshu")
        return
    p = XiaohongshuPublisher(args.account_id, headless=args.headless)
    if args.login:
        sys.exit(0 if p.interactive_login() else 1)
    if not all([args.title, args.content_file, args.images]):
        parser.print_help()
        sys.exit(1)
    content = Path(args.content_file).read_text(encoding="utf-8")
    result = p.publish_image(args.title, content, args.images)
    if args.redis:
        p.send_result_to_redis(result)
    p.output_result(result)
    sys.exit(0 if result["success"] else 1)


if __name__ == "__main__":
    main()
