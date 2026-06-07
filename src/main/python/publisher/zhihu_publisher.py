#!/usr/bin/env python3
# -*- coding: utf-8 -*-
"""知乎发布器。"""
import argparse, json, sys, time
from pathlib import Path
from typing import Dict

SCRIPT_DIR = Path(__file__).resolve().parent
COMMON_DIR = SCRIPT_DIR.parent
sys.path.insert(0, str(COMMON_DIR))

from selenium.webdriver.common.by import By
from selenium.common.exceptions import TimeoutException

from common.selenium_base import SeleniumBase
from common.cookie_helper import save_cookies, load_cookies, delete_cookies, add_cookies_to_driver

ZHIHU_WRITE_ARTICLE = "https://zhuanlan.zhihu.com/p/edit"
ZHIHU_HOME = "https://www.zhihu.com"


class ZhihuPublisher(SeleniumBase):
    def __init__(self, account_id: str = "default", headless: bool = False):
        super().__init__(headless=headless)
        self.account_id = account_id
        self.platform = "zhihu"

    def login_with_cookies(self) -> bool:
        cookies = load_cookies(self.platform, self.account_id)
        if not cookies:
            return False
        self.init_driver(ZHIHU_HOME)
        time.sleep(1)
        add_cookies_to_driver(self.driver, cookies)
        self.driver.get(ZHIHU_HOME)
        time.sleep(3)
        return "login" not in self.driver.current_url.lower() and "signin" not in self.driver.current_url.lower()

    def interactive_login(self) -> bool:
        if self.headless:
            self.headless = False
        self.init_driver(f"{ZHIHU_HOME}/signin")
        print("=" * 60)
        print("请扫码登录知乎，按回车继续...")
        print("=" * 60)
        try:
            input()
        except EOFError:
            pass
        time.sleep(2)
        if "signin" in self.driver.current_url.lower():
            return False
        save_cookies(self.platform, self.driver.get_cookies(), self.account_id, expire_seconds=7*86400)
        return True

    def publish_article(self, title: str, content: str) -> Dict:
        if not self.login_with_cookies():
            return {"success": False, "message": "登录失败", "article_id": "", "url": "", "platform": self.platform}
        try:
            self.driver.get(ZHIHU_WRITE_ARTICLE)
            time.sleep(3)
            # 标题（≤ 50 字）
            if len(title) > 50:
                title = title[:50]
            title_input = self.find_or_none(By.CSS_SELECTOR, "input[placeholder*='标题'], .WriteIndex-titleInput input")
            if not title_input:
                return {"success": False, "message": "未找到标题输入框", "article_id": "", "url": "", "platform": self.platform}
            title_input.clear()
            self.human_typing(title_input, title)
            # 正文
            editor = self.find_or_none(By.CSS_SELECTOR, ".RichText, [data-zh-prose-editor], [contenteditable='true']")
            if not editor:
                return {"success": False, "message": "未找到正文编辑器", "article_id": "", "url": "", "platform": self.platform}
            for line in content.split("\n"):
                if line.startswith("### "):
                    self.driver.execute_script("arguments[0].innerHTML += '<h3>' + arguments[1] + '</h3>';", editor, line[4:].replace("'", "\\'"))
                elif line.startswith("## "):
                    self.driver.execute_script("arguments[0].innerHTML += '<h2>' + arguments[1] + '</h2>';", editor, line[3:].replace("'", "\\'"))
                elif line.startswith("# "):
                    self.driver.execute_script("arguments[0].innerHTML += '<h1>' + arguments[1] + '</h1>';", editor, line[2:].replace("'", "\\'"))
                elif line.strip() == "":
                    self.driver.execute_script("arguments[0].innerHTML += '<p><br></p>';", editor)
                else:
                    self.driver.execute_script("arguments[0].innerHTML += '<p>' + arguments[1] + '</p>';", editor, line.replace("'", "\\'"))
                time.sleep(0.05)
            time.sleep(1)
            # 发布
            publish_btn = self.click_or_none(By.XPATH, "//button[contains(., '发布') or contains(., '发表')]")
            if publish_btn:
                publish_btn.click()
                time.sleep(3)
            article_id = f"zh_{int(time.time() * 1000)}"
            return {"success": True, "message": "发布成功", "article_id": article_id,
                    "url": f"https://zhuanlan.zhihu.com/p/{article_id}", "platform": self.platform}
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
        delete_cookies("zhihu")
        return
    p = ZhihuPublisher(args.account_id, headless=args.headless)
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
