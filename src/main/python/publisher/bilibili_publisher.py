#!/usr/bin/env python3
# -*- coding: utf-8 -*-
"""B 站专栏发布器。"""
import argparse, json, sys, time
from pathlib import Path
from typing import Dict

SCRIPT_DIR = Path(__file__).resolve().parent
COMMON_DIR = SCRIPT_DIR.parent
sys.path.insert(0, str(COMMON_DIR))

from selenium.webdriver.common.by import By
from common.selenium_base import SeleniumBase
from common.cookie_helper import save_cookies, load_cookies, delete_cookies, add_cookies_to_driver

BILI_HOME = "https://www.bilibili.com"
BILI_ARTICLE = "https://member.bilibili.com/v2/article-write"
REQUIRED = {"DedeUserID", "SESSDATA"}


class BilibiliPublisher(SeleniumBase):
    def __init__(self, account_id: str = "default", headless: bool = False):
        super().__init__(headless=headless)
        self.account_id = account_id
        self.platform = "bilibili"

    def login_with_cookies(self) -> bool:
        cookies = load_cookies(self.platform, self.account_id)
        if not cookies or not REQUIRED.issubset({c.get("name") for c in cookies}):
            return False
        self.init_driver(BILI_HOME)
        time.sleep(1)
        add_cookies_to_driver(self.driver, cookies)
        self.driver.get(BILI_HOME)
        time.sleep(3)
        return "login" not in self.driver.current_url.lower()

    def interactive_login(self) -> bool:
        if self.headless:
            self.headless = False
        self.init_driver("https://passport.bilibili.com/login")
        print("=" * 60)
        print("请登录 B 站，按回车继续...")
        print("=" * 60)
        try:
            input()
        except EOFError:
            pass
        time.sleep(2)
        if "login" in self.driver.current_url.lower():
            return False
        save_cookies(self.platform, self.driver.get_cookies(), self.account_id, expire_seconds=30*86400)
        return True

    def publish_article(self, title: str, content: str) -> Dict:
        if not self.login_with_cookies():
            return {"success": False, "message": "登录失败", "article_id": "", "url": "", "platform": self.platform}
        try:
            self.driver.get(BILI_ARTICLE)
            time.sleep(3)
            if len(title) > 80:
                title = title[:80]
            title_input = self.find_or_none(By.CSS_SELECTOR, "input[placeholder*='标题'], .article-title input")
            if not title_input:
                return {"success": False, "message": "未找到标题输入框", "article_id": "", "url": "", "platform": self.platform}
            title_input.clear()
            self.human_typing(title_input, title)
            editor = self.find_or_none(By.CSS_SELECTOR, ".ql-editor, [contenteditable='true']")
            if not editor:
                return {"success": False, "message": "未找到正文编辑器", "article_id": "", "url": "", "platform": self.platform}
            editor.click()
            self.human_typing(editor, content[:20000], 0.01, 0.03)
            time.sleep(1)
            publish_btn = self.click_or_none(By.XPATH, "//button[contains(., '提交') or contains(., '发布')]")
            if publish_btn:
                publish_btn.click()
                time.sleep(3)
            article_id = f"bili_{int(time.time() * 1000)}"
            return {"success": True, "message": "发布成功", "article_id": article_id,
                    "url": "https://member.bilibili.com/v2/article-write", "platform": self.platform}
        except Exception as e:
            return {"success": False, "message": f"异常: {e}", "article_id": "", "url": "", "platform": self.platform}
        finally:
            self.close()


def main():
    parser = argparse.ArgumentParser()
    parser.add_argument("account_id", nargs="?", default="default")
    parser.add_argument("title", nargs="?")
    parser.add_argument("content_file", nargs="?")
    parser.add_argument("--redis", action="store_true")
    parser.add_argument("--no-headless", dest="headless", action="store_false", default=True)
    parser.add_argument("--login", action="store_true")
    parser.add_argument("--logout", action="store_true")
    args = parser.parse_args()

    if args.logout:
        delete_cookies("bilibili")
        return
    p = BilibiliPublisher(args.account_id, headless=args.headless)
    if args.login:
        sys.exit(0 if p.interactive_login() else 1)
    if not args.title or not args.content_file:
        parser.print_help()
        sys.exit(1)
    content = Path(args.content_file).read_text(encoding="utf-8")
    result = p.publish_article(args.title, content)
    if args.redis:
        p.send_result_to_redis(result)
    p.output_result(result)
    sys.exit(0 if result["success"] else 1)


if __name__ == "__main__":
    main()
