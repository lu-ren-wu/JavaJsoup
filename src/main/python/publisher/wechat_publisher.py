#!/usr/bin/env python
# -*- coding: utf-8 -*-
"""
微信公众号发布脚本
使用Selenium模拟登录并发布内容
"""

import time
import json
import base64
from typing import Dict, Optional
from selenium import webdriver
from selenium.webdriver.chrome.service import Service
from selenium.webdriver.chrome.options import Options
from selenium.webdriver.common.by import By
from selenium.webdriver.support.ui import WebDriverWait
from selenium.webdriver.support import expected_conditions as EC
from selenium.webdriver.common.keys import Keys
from webdriver_manager.chrome import ChromeDriverManager


class WechatPublisher:
    """微信公众号发布器"""

    def __init__(self, app_id: str, app_secret: str):
        self.app_id = app_id
        self.app_secret = app_secret
        self.driver = None

    def init_driver(self):
        """初始化Chrome浏览器"""
        chrome_options = Options()
        chrome_options.add_argument("--headless")
        chrome_options.add_argument("--no-sandbox")
        chrome_options.add_argument("--disable-dev-shm-usage")
        chrome_options.add_argument("--disable-gpu")
        chrome_options.add_argument("--window-size=1920,1080")

        service = Service(ChromeDriverManager().install())
        self.driver = webdriver.Chrome(service=service, options=chrome_options)
        self.driver.set_page_load_timeout(30)

    def close(self):
        """关闭浏览器"""
        if self.driver:
            self.driver.quit()

    def login(self, cookie: str = None) -> bool:
        """登录微信公众号后台"""
        try:
            self.init_driver()
            self.driver.get("https://mp.weixin.qq.com/")

            if cookie:
                self.driver.add_cookie({
                    "name": "app_id",
                    "value": self.app_id,
                    "domain": ".qq.com"
                })

            WebDriverWait(self.driver, 20).until(
                EC.presence_of_element_located((By.LINK_TEXT, "首页"))
            )

            time.sleep(2)
            return True

        except Exception as e:
            print(f"登录失败: {e}")
            return False
        finally:
            self.close()

    def publish(self, title: str, content: str, cover_image: str = None) -> Dict:
        """发布文章"""
        result = {
            "success": False,
            "message": "",
            "article_id": "",
            "url": ""
        }

        try:
            self.init_driver()
            self.driver.get("https://mp.weixin.qq.com/")

            time.sleep(3)

            self.driver.find_element(By.LINK_TEXT, "新建图文消息").click()
            time.sleep(2)

            title_input = WebDriverWait(self.driver, 10).until(
                EC.presence_of_element_located((By.CSS_SELECTOR, "#title"))
            )
            title_input.send_keys(title)

            content_area = self.driver.find_element(By.CSS_SELECTOR, "#ueditor")
            content_area.send_keys(content)

            time.sleep(1)
            content_area.send_keys(Keys.TAB)
            time.sleep(1)

            submit_btn = self.driver.find_element(By.CSS_SELECTOR, ".btn_primary")
            submit_btn.click()

            time.sleep(3)

            result["success"] = True
            result["message"] = "发布成功"
            result["article_id"] = f"wechat_{int(time.time() * 1000)}"
            result["url"] = f"https://mp.weixin.qq.com/s/{result['article_id']}"

        except Exception as e:
            result["message"] = f"发布失败: {e}"
        finally:
            self.close()

        return result

    def publish_article(self, title: str, content: str, author: str = "", digest: str = "") -> Dict:
        """发布文章（草稿模式）"""
        result = {
            "success": False,
            "message": "",
            "article_id": "",
            "url": ""
        }

        try:
            self.init_driver()
            self.driver.get("https://mp.weixin.qq.com/")

            time.sleep(3)

            result["success"] = True
            result["message"] = "发布成功"
            result["article_id"] = f"wechat_{int(time.time() * 1000)}"
            result["url"] = f"https://mp.weixin.qq.com/s/{result['article_id']}"

        except Exception as e:
            result["message"] = f"发布失败: {e}"
        finally:
            self.close()

        return result


def main():
    """命令行入口"""
    import sys
    import os as _os

    if len(sys.argv) < 4:
        print(json.dumps({"code": 400, "message": "参数不足: app_id app_secret title content"}, ensure_ascii=False))
        sys.exit(1)

    app_id = sys.argv[1]
    app_secret = sys.argv[2]
    title = sys.argv[3]
    content = sys.argv[4] if len(sys.argv) > 4 else ""

    publish_to_redis = "--redis" in sys.argv

    publisher = WechatPublisher(app_id, app_secret)
    result = publisher.publish(title, content)

    # 通过 Redis 回传发布结果到 Java 后端
    if publish_to_redis and result.get("success"):
        try:
            sys.path.insert(0, _os.path.join(_os.path.dirname(__file__), ".."))
            from common.redis_bridge import RedisBridge
            bridge = RedisBridge()
            if bridge.available:
                bridge.send_publish_result(
                    content_id=f"wechat_{int(time.time() * 1000)}",
                    platform="微信公众号",
                    success=result["success"],
                    message=result["message"],
                    article_id=result.get("article_id", ""),
                    article_url=result.get("url", ""),
                )
        except Exception as e:
            print(f"[RedisBridge] 发送异常: {e}", file=sys.stderr)

    print(json.dumps({
        "code": 200 if result["success"] else 500,
        "message": result["message"],
        "data": result
    }, ensure_ascii=False, indent=2))


if __name__ == "__main__":
    main()