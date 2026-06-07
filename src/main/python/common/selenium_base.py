"""Selenium 浏览器基类 - 减少重复代码。"""
import sys
import time
import json
import random
from pathlib import Path
from typing import Optional

SCRIPT_DIR = Path(__file__).resolve().parent
COMMON_DIR = SCRIPT_DIR.parent
sys.path.insert(0, str(COMMON_DIR))

from selenium import webdriver
from selenium.webdriver.chrome.service import Service
from selenium.webdriver.chrome.options import Options

try:
    from webdriver_manager.chrome import ChromeDriverManager
except ImportError:
    print("[ERROR] 缺少依赖: pip install selenium webdriver-manager", file=sys.stderr)
    sys.exit(2)


class SeleniumBase:
    """Selenium 浏览器基类，处理通用初始化和反检测。"""

    def __init__(self, headless: bool = False):
        self.headless = headless
        self.driver: Optional[webdriver.Chrome] = None

    def init_driver(self, url: str = None) -> webdriver.Chrome:
        opts = Options()
        if self.headless:
            opts.add_argument("--headless=new")
        opts.add_argument("--no-sandbox")
        opts.add_argument("--disable-dev-shm-usage")
        opts.add_argument("--disable-blink-features=AutomationControlled")
        opts.add_argument(
            "user-agent=Mozilla/5.0 (Windows NT 10.0; Win64; x64) "
            "AppleWebKit/537.36 (KHTML, like Gecko) Chrome/120.0 Safari/537.36"
        )
        opts.add_argument("--window-size=1440,900")
        opts.add_experimental_option("excludeSwitches", ["enable-automation"])
        opts.add_experimental_option("useAutomationExtension", False)

        service = Service(ChromeDriverManager().install())
        driver = webdriver.Chrome(service=service, options=opts)
        # 反检测：隐藏 webdriver 标识
        driver.execute_cdp_command(
            "Page.addScriptToEvaluateOnNewDocument",
            {"source": "Object.defineProperty(navigator, 'webdriver', {get: () => undefined})"}
        )
        driver.set_page_load_timeout(30)
        self.driver = driver
        if url:
            driver.get(url)
            time.sleep(1)
        return driver

    def close(self):
        if self.driver:
            try:
                self.driver.quit()
            except Exception:
                pass
            self.driver = None

    def human_delay(self, min_s: float = 0.5, max_s: float = 1.5):
        time.sleep(random.uniform(min_s, max_s))

    def human_typing(self, element, text: str, min_delay: float = 0.04, max_delay: float = 0.12):
        """模拟人类逐字输入。"""
        for ch in text:
            element.send_keys(ch)
            time.sleep(random.uniform(min_delay, max_delay))

    def find_or_none(self, by, selector, timeout: float = 3.0):
        """短超时查找元素，找不到返回 None。"""
        try:
            from selenium.webdriver.support.ui import WebDriverWait
            from selenium.webdriver.support import expected_conditions as EC
            return WebDriverWait(self.driver, timeout).until(
                EC.presence_of_element_located((by, selector))
            )
        except Exception:
            return None

    def click_or_none(self, by, selector, timeout: float = 3.0):
        """短超时查找可点击元素。"""
        try:
            from selenium.webdriver.support.ui import WebDriverWait
            from selenium.webdriver.support import expected_conditions as EC
            return WebDriverWait(self.driver, timeout).until(
                EC.element_to_be_clickable((by, selector))
            )
        except Exception:
            return None

    def send_result_to_redis(self, result: dict, content_id: str = ""):
        """把结果通过 Redis 回传给 Java 后端。"""
        try:
            sys.path.insert(0, str(COMMON_DIR))
            from common.redis_bridge import RedisBridge
            bridge = RedisBridge()
            if bridge.available:
                bridge.send_publish_result(
                    content_id=content_id,
                    platform=result.get("platform", ""),
                    success=result.get("success", False),
                    message=result.get("message", ""),
                    article_id=result.get("article_id", ""),
                    article_url=result.get("url", ""),
                )
        except Exception as e:
            print(f"[Redis] 回传失败: {e}", file=sys.stderr)

    def output_result(self, result: dict):
        """输出 JSON 给 Java 解析。"""
        print(json.dumps({
            "code": 200 if result.get("success") else 500,
            "message": result.get("message", ""),
            "data": result,
        }, ensure_ascii=False))
