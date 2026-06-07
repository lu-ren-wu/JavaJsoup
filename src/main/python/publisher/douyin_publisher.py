#!/usr/bin/env python3
# -*- coding: utf-8 -*-
"""抖音发布器（图文 + 视频）。"""
import argparse, json, sys, time, random
from pathlib import Path
from typing import Dict, List

SCRIPT_DIR = Path(__file__).resolve().parent
COMMON_DIR = SCRIPT_DIR.parent
sys.path.insert(0, str(COMMON_DIR))

from selenium.webdriver.common.by import By
from selenium.webdriver.common.keys import Keys
from common.selenium_base import SeleniumBase
from common.cookie_helper import save_cookies, load_cookies, delete_cookies, add_cookies_to_driver

DOUYIN_HOME = "https://www.douyin.com"
DOUYIN_PUBLISH_VIDEO = "https://creator.douyin.com/creator-micro/content/upload"
DOUYIN_PUBLISH_IMAGE = "https://creator.douyin.com/creator-micro/content/publish/image-text"


class DouyinPublisher(SeleniumBase):
    def __init__(self, account_id: str = "default", headless: bool = False):
        super().__init__(headless=headless)
        self.account_id = account_id
        self.platform = "douyin"

    def login_with_cookies(self) -> bool:
        cookies = load_cookies(self.platform, self.account_id)
        if not cookies:
            return False
        self.init_driver(DOUYIN_HOME)
        time.sleep(1)
        add_cookies_to_driver(self.driver, cookies)
        self.driver.get(DOUYIN_HOME)
        time.sleep(3)
        return "login" not in self.driver.current_url.lower()

    def interactive_login(self) -> bool:
        if self.headless:
            self.headless = False
        self.init_driver(f"{DOUYIN_HOME}/login")
        print("=" * 60)
        print("请扫码登录抖音创作者中心，按回车继续...")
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
            return {"success": False, "message": "必须传至少 1 张图片", "article_id": "", "url": "", "platform": self.platform}
        if not self.login_with_cookies():
            return {"success": False, "message": "登录失败", "article_id": "", "url": "", "platform": self.platform}
        try:
            self.driver.get(DOUYIN_PUBLISH_IMAGE)
            time.sleep(3)
            file_input = self.find_or_none(By.CSS_SELECTOR, "input[type='file']")
            if file_input:
                file_input.send_keys("\n".join([str(Path(p).resolve()) for p in image_paths if Path(p).exists()]))
                time.sleep(5)
            if len(title) > 30:
                title = title[:30]
            title_input = self.find_or_none(By.CSS_SELECTOR, "input[placeholder*='标题']")
            if title_input:
                title_input.clear()
                self.human_typing(title_input, title)
            editor = self.find_or_none(By.CSS_SELECTOR, "[contenteditable='true']")
            if editor:
                editor.click()
                self.human_typing(editor, content[:2000], 0.02, 0.05)
            time.sleep(1)
            publish_btn = self.click_or_none(By.XPATH, "//button[contains(., '发布')]")
            if publish_btn:
                publish_btn.click()
                time.sleep(3)
            article_id = f"dy_{int(time.time() * 1000)}"
            return {"success": True, "message": "发布成功", "article_id": article_id,
                    "url": "https://www.douyin.com/user/self", "platform": self.platform}
        except Exception as e:
            return {"success": False, "message": f"异常: {e}", "article_id": "", "url": "", "platform": self.platform}
        finally:
            self.close()

    def publish_video(self, title: str, content: str, video_path: str,
                     cover_path: str = "", tags: str = "") -> Dict:
        if not Path(video_path).exists():
            return {"success": False, "message": f"视频不存在: {video_path}", "article_id": "", "url": "", "platform": self.platform}
        if not self.login_with_cookies():
            return {"success": False, "message": "登录失败", "article_id": "", "url": "", "platform": self.platform}
        try:
            self.driver.get(DOUYIN_PUBLISH_VIDEO)
            time.sleep(3)
            file_input = self.find_or_none(By.CSS_SELECTOR, "input[type='file'][accept*='video']")
            if not file_input:
                file_input = self.find_or_none(By.CSS_SELECTOR, "input[type='file']")
            if not file_input:
                return {"success": False, "message": "未找到视频上传输入框", "article_id": "", "url": "", "platform": self.platform}
            file_input.send_keys(str(Path(video_path).resolve()))
            print(f"[Upload] 视频已发送，等待上传+转码（可能 1-10 分钟）")
            # 等待上传+转码（最多 10 分钟）
            deadline = time.time() + 600
            while time.time() < deadline:
                time.sleep(3)
                try:
                    page_text = self.driver.find_element(By.TAG_NAME, "body").text
                    if "重新上传" in page_text or "更换视频" in page_text:
                        print("[Upload] 上传转码完成")
                        break
                    if "上传失败" in page_text or "转码失败" in page_text:
                        return {"success": False, "message": "上传/转码失败", "article_id": "", "url": "", "platform": self.platform}
                except Exception:
                    pass
            else:
                return {"success": False, "message": "上传超时", "article_id": "", "url": "", "platform": self.platform}
            # 标题
            if len(title) > 30:
                title = title[:30]
            title_input = self.find_or_none(By.CSS_SELECTOR, "input[placeholder*='标题']")
            if title_input:
                title_input.clear()
                self.human_typing(title_input, title)
            # 简介
            desc_input = self.find_or_none(By.CSS_SELECTOR, ".video-desc, [contenteditable='true']:not(:first-child)")
            if desc_input:
                desc_input.click()
                self.human_typing(desc_input, content[:300], 0.02, 0.04)
            time.sleep(1)
            # 发布
            publish_btn = self.click_or_none(By.XPATH, "//button[contains(., '发布')]")
            if publish_btn:
                publish_btn.click()
                time.sleep(3)
            article_id = f"dy_v_{int(time.time() * 1000)}"
            return {"success": True, "message": "视频发布成功", "article_id": article_id,
                    "url": "https://www.douyin.com/user/self", "platform": self.platform}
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
    parser.add_argument("--video", help="视频模式：视频文件路径")
    parser.add_argument("--cover", help="视频封面")
    parser.add_argument("--tags", help="逗号分隔标签")
    parser.add_argument("--type", choices=["image", "video"], default="image")
    parser.add_argument("--redis", action="store_true")
    parser.add_argument("--no-headless", dest="headless", action="store_false", default=True)
    parser.add_argument("--login", action="store_true")
    parser.add_argument("--logout", action="store_true")
    args = parser.parse_args()

    if args.logout:
        delete_cookies("douyin")
        return
    p = DouyinPublisher(args.account_id, headless=args.headless)
    if args.login:
        sys.exit(0 if p.interactive_login() else 1)
    if not all([args.title, args.content_file]):
        parser.print_help()
        sys.exit(1)
    content = Path(args.content_file).read_text(encoding="utf-8")
    if args.video or args.type == "video":
        if not args.video:
            print("[ERROR] 视频模式必须传 --video", file=sys.stderr)
            sys.exit(1)
        result = p.publish_video(args.title, content, args.video, args.cover or "", args.tags or "")
    else:
        if not args.images:
            print("[ERROR] 图文模式必须传图片", file=sys.stderr)
            sys.exit(1)
        result = p.publish_image(args.title, content, args.images)
    if args.redis:
        p.send_result_to_redis(result)
    p.output_result(result)
    sys.exit(0 if result["success"] else 1)


if __name__ == "__main__":
    main()
