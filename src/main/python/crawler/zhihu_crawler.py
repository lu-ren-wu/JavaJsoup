#!/usr/bin/env python
# -*- coding: utf-8 -*-
"""
知乎热榜爬虫 - 使用Selenium
用于爬取知乎热榜内容，支持JavaScript渲染的页面
"""

import time
import json
import os
from datetime import datetime
from typing import List, Dict
from selenium import webdriver
from selenium.webdriver.chrome.service import Service
from selenium.webdriver.chrome.options import Options
from selenium.webdriver.common.by import By
from selenium.webdriver.support.ui import WebDriverWait
from selenium.webdriver.support import expected_conditions as EC
from webdriver_manager.chrome import ChromeDriverManager
from bs4 import BeautifulSoup


class ZhihuCrawler:
    """知乎热榜爬虫"""

    def __init__(self, cookie: str = None):
        self.cookie = cookie
        self.base_url = "https://www.zhihu.com"
        self.hot_url = "https://www.zhihu.com/api/v4/featured-news-hot-list"
        self.headers = {
            "User-Agent": "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/120.0.0.0 Safari/537.36",
            "Accept": "application/json, text/plain, */*",
            "Referer": "https://www.zhihu.com/",
        }
        self.driver = None

    def init_driver(self):
        """初始化Chrome浏览器"""
        chrome_options = Options()
        chrome_options.add_argument("--headless")
        chrome_options.add_argument("--no-sandbox")
        chrome_options.add_argument("--disable-dev-shm-usage")
        chrome_options.add_argument("--disable-gpu")
        chrome_options.add_argument(f"user-agent={self.headers['User-Agent']}")

        service = Service(ChromeDriverManager().install())
        self.driver = webdriver.Chrome(service=service, options=chrome_options)
        self.driver.set_page_load_timeout(30)
        self.driver.implicitly_wait(10)

    def close(self):
        """关闭浏览器"""
        if self.driver:
            self.driver.quit()

    def crawl_api(self) -> List[Dict]:
        """通过API爬取知乎热榜"""
        import requests

        items = []
        try:
            response = requests.get(self.hot_url, headers=self.headers, timeout=30)
            if response.status_code == 200:
                data = response.json()
                for item in data.get("data", []):
                    items.append({
                        "title": item.get("target", {}).get("title", ""),
                        "url": item.get("target", {}).get("url", ""),
                        "excerpt": item.get("target", {}).get("excerpt", ""),
                        "hot_value": item.get("detail_text", ""),
                        "platform": "知乎",
                        "crawl_time": datetime.now().isoformat()
                    })
        except Exception as e:
            print(f"API爬取失败: {e}")

        return items

    def crawl_with_selenium(self) -> List[Dict]:
        """使用Selenium爬取知乎热榜"""
        items = []

        try:
            self.init_driver()
            self.driver.get("https://www.zhihu.com/hot")

            WebDriverWait(self.driver, 20).until(
                EC.presence_of_element_located((By.CSS_SELECTOR, ".HotItem"))
            )

            time.sleep(2)

            soup = BeautifulSoup(self.driver.page_source, "lxml")
            hot_items = soup.select(".HotItem")

            for item in hot_items:
                title_elem = item.select_one(".HotItem-title")
                metric_elem = item.select_one(".HotItem-metrics")
                link_elem = item.select_one("a")

                title = title_elem.text.strip() if title_elem else ""
                hot_value = metric_elem.text.strip() if metric_elem else ""
                url = ""

                if link_elem and link_elem.get("href"):
                    url = self.base_url + link_elem["href"] if link_elem["href"].startswith("/") else link_elem["href"]

                if title:
                    items.append({
                        "title": title,
                        "url": url,
                        "hot_value": hot_value,
                        "platform": "知乎",
                        "crawl_time": datetime.now().isoformat()
                    })

        except Exception as e:
            print(f"Selenium爬取失败: {e}")
        finally:
            self.close()

        return items

    def crawl(self) -> List[Dict]:
        """主爬取方法"""
        items = self.crawl_api()
        if not items:
            items = self.crawl_with_selenium()
        return items


def main():
    """命令行入口"""
    import sys

    cookie = None
    send_to_redis = False

    for arg in sys.argv[1:]:
        if arg == "--redis":
            send_to_redis = True
        elif arg.startswith("--cookie="):
            cookie = arg.split("=", 1)[1]
        elif cookie is None and not arg.startswith("--"):
            cookie = arg

    crawler = ZhihuCrawler(cookie)
    results = crawler.crawl()

    output = {
        "code": 200,
        "message": "success",
        "data": results,
        "count": len(results)
    }

    # 可选：通过 Redis 发送到 Java 后端
    if send_to_redis and results:
        try:
            sys.path.insert(0, os.path.join(os.path.dirname(__file__), ".."))
            from common.redis_bridge import RedisBridge
            bridge = RedisBridge()
            if bridge.available:
                bridge.send_hotspot(results)
                print("[RedisBridge] 热点数据已发送到 Java 后端队列", file=sys.stderr)
            else:
                print("[RedisBridge] Redis 不可用，跳过队列发送", file=sys.stderr)
        except ImportError as e:
            print(f"[RedisBridge] 导入失败: {e}", file=sys.stderr)
        except Exception as e:
            print(f"[RedisBridge] 发送异常: {e}", file=sys.stderr)

    print(json.dumps(output, ensure_ascii=False, indent=2))


if __name__ == "__main__":
    main()