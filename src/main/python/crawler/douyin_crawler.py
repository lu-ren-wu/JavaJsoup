#!/usr/bin/env python
# -*- coding: utf-8 -*-
"""
抖音爬虫
用于爬取抖音热榜内容，并提交到 Java 后端存储到数据库
"""

import json
import requests
from datetime import datetime
from typing import List, Dict, Optional


class DouyinCrawler:
    """抖音热榜爬虫"""

    # Java 后端 API 地址（从配置文件加载或直接指定）
    API_BASE_URL = "http://localhost:8080/api"
    SAVE_ENDPOINT = "/hotspot/save"

    def __init__(self, cookie: str = None, api_base_url: str = None):
        self.cookie = cookie
        self.api_base_url = api_base_url or self.API_BASE_URL
        self.hot_url = "https://www.douyin.com/aweme/v1/web/hot/search/list/"
        self.headers = {
            "User-Agent": "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/120.0.0.0 Safari/537.36",
            "Referer": "https://www.douyin.com/",
            "Accept": "application/json, text/plain, */*",
            "Accept-Language": "zh-CN,zh;q=0.9,en;q=0.8",
        }
        self.session = requests.Session()
        if cookie:
            self.session.cookies.set("sessionid", cookie)

    def crawl(self) -> List[Dict]:
        """爬取抖音热榜"""
        items = []

        try:
            params = {
                "device_platform": "webapp",
                "aid": "6383",
                "channel": "channel_pc_web",
                "detail_list": "1",
            }

            resp = self.session.get(
                self.hot_url,
                params=params,
                headers=self.headers,
                timeout=10
            )
            resp.raise_for_status()
            data = resp.json()

            word_list = data.get("data", {}).get("word_list", [])
            for idx, item in enumerate(word_list):
                items.append({
                    "title": item.get("word", ""),
                    "description": item.get("desc", ""),
                    "hot_value": item.get("hot_value", 0),
                    "rank": idx + 1,
                    "platform": "抖音",
                    "crawl_time": datetime.now().isoformat()
                })

        except Exception as e:
            print(f"抖音爬取失败: {e}")

        return items

    def save_to_database(self, items: List[Dict]) -> bool:
        """将爬取的数据提交到 Java 后端 API，存入数据库"""
        if not items:
            print("没有数据需要保存")
            return False

        url = f"{self.api_base_url}{self.SAVE_ENDPOINT}"
        payload = {"items": items}

        try:
            print(f"正在提交 {len(items)} 条数据到后端: {url}")
            resp = requests.post(
                url,
                json=payload,
                headers={"Content-Type": "application/json"},
                timeout=15
            )
            resp.raise_for_status()
            result = resp.json()

            if result.get("code") == 200:
                saved = result.get("data", {}).get("saved", 0)
                print(f"✅ 成功保存 {saved} 条热点数据到数据库")
                return True
            else:
                print(f"❌ 后端返回错误: {result.get('message', '未知错误')}")
                return False

        except requests.exceptions.ConnectionError:
            print(f"❌ 无法连接到后端服务: {url}")
            print("   请确保 Java 应用已启动 (默认端口 8080)")
            return False
        except Exception as e:
            print(f"❌ 提交数据失败: {e}")
            return False


def main():
    """命令行入口"""
    import argparse

    parser = argparse.ArgumentParser(description="抖音热榜爬虫")
    parser.add_argument("--cookie", help="抖音 Cookie (sessionid)", default=None)
    parser.add_argument("--api-url", help="Java 后端 API 地址", default="http://localhost:8080/api")
    parser.add_argument("--no-save", action="store_true", help="仅爬取不保存到数据库")
    parser.add_argument("--output", help="保存结果到 JSON 文件", default=None)
    args = parser.parse_args()

    crawler = DouyinCrawler(cookie=args.cookie, api_base_url=args.api_url)

    # 爬取数据
    print("🚀 开始爬取抖音热榜...")
    results = crawler.crawl()

    if not results:
        print("❌ 未爬取到任何数据")
        return

    print(f"✅ 爬取完成，共 {len(results)} 条数据")

    # 输出到控制台
    print(json.dumps({
        "code": 200,
        "message": "success",
        "data": results,
        "count": len(results)
    }, ensure_ascii=False, indent=2))

    # 保存到 JSON 文件
    if args.output:
        with open(args.output, "w", encoding="utf-8") as f:
            json.dump(results, f, ensure_ascii=False, indent=2)
        print(f"✅ 数据已保存到文件: {args.output}")

    # 提交到 Java 后端存储到数据库
    if not args.no_save:
        crawler.save_to_database(results)
    else:
        print("⏭️ 跳过数据库保存（--no-save 标志）")


if __name__ == "__main__":
    main()
