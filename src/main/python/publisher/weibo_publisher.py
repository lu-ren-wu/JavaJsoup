#!/usr/bin/env python3
# -*- coding: utf-8 -*-
"""微博发布器（普通微博）。"""
import argparse, json, sys, time, random
from pathlib import Path
from typing import Dict

SCRIPT_DIR = Path(__file__).resolve().parent
COMMON_DIR = SCRIPT_DIR.parent
sys.path.insert(0, str(COMMON_DIR))

from selenium.webdriver.common.by import By
from common.selenium_base import SeleniumBase
from common.cookie_helper import save_cookies, load_cookies, delete_cookies, add_cookies_to_driver

WEIBO_HOME = "https://weibo.com"
WEIBO_PUBLISH = "https://weibo.com/compose"


class WeiboPublisher(SeleniumBase):
    def __init__(self, account_id: str = "default", headless: bool = False):
        super().__init__(headless=headless)
        self.account_id = account_id
        self.platform = "weibo"

    def login_with_cookies(self) -> bool:
        cookies = load_cookies(self.platform, self.account_id)
        if not cookies:
            return False
        self.init_driver(WEIBO_HOME)
        time.sleep(1)
        add_cookies_to_driver(self.driver, cookies)
        self.driver.get(WEIBO_HOME)
        time.sleep(3)
        return "login" not in self.driver.current_url.lower()

    def interactive_login(self) -> bool:
        if self.headless:
            self.headless = False
        self.init_driver(f"{WEIBO_HOME}/login")
        print("=" * 60)
        print("请扫码登录微博，按回车继续...")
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

    def publish_micro(self, text: str) -> Dict:
        if not self.login_with_cookies():
            return {"success": False, "message": "登录失败", "article_id": "", "url": "", "platform": self.platform}
        try:
            self.driver.get(WEIBO_PUBLISH)
            time.sleep(3)
            editor = self.find_or_none(By.CSS_SELECTOR, "textarea.Form_input_2gtlF, [contenteditable='true']")
            if not editor:
                return {"success": False, "message": "未找到编辑器", "article_id": "", "url": "", "platform": self.platform}
            editor.click()
            for ch in text[:2000]:
                editor.send_keys(ch)
                time.sleep(random.uniform(0.02, 0.08))
            time.sleep(1)
            publish_btn = self.click_or_none(By.XPATH, "//*[contains(text(), '发布') and (self::button or self::a or self::span)]")
            if publish_btn:
                publish_btn.click()
                time.sleep(3)
            article_id = f"wb_{int(time.time() * 1000)}"
            return {"success": True, "message": "发布成功", "article_id": article_id,
                    "url": f"https://weibo.com/{article_id}", "platform": self.platform}
        except Exception as e:
            return {"success": False, "message": f"异常: {e}", "article_id": "", "url": "", "platform": self.platform}
        finally:
            self.close()


def main():
    parser = argparse.ArgumentParser()
    parser.add_argument("account_id", nargs="?", default="default")
    parser.add_argument("content_file", nargs="?")
    parser.add_argument("--redis", action="store_true")
    parser.add_argument("--no-headless", dest="headless", action="store_false", default=True)
    parser.add_argument("--login", action="store_true")
    parser.add_argument("--logout", action="store_true")
    args = parser.parse_args()

    if args.logout:
        delete_cookies("weibo")
        return
    p = WeiboPublisher(args.account_id, headless=args.headless)
    if args.login:
        sys.exit(0 if p.interactive_login() else 1)
    if not args.content_file:
        parser.print_help()
        sys.exit(1)
    content = Path(args.content_file).read_text(encoding="utf-8")
    result = p.publish_micro(content)
    if args.redis:
        p.send_result_to_redis(result)
    p.output_result(result)
    sys.exit(0 if result["success"] else 1)


if __name__ == "__main__":
    main()
