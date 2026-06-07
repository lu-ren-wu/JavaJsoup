#!/usr/bin/env python
# -*- coding: utf-8 -*-
"""
Redis 消息桥接模块 —— Python ↔ Java 解耦通信层。

本模块是 README 所述"两者通过 Redis 消息队列进行解耦通信"的具体实现。

Python 端（爬虫/发布器）通过此模块将结果发送到 Redis 队列，
Java 端（MessageConsumer）从相同队列消费并处理。

队列命名约定（与 Java MessageProducer/MessageConsumer 保持一致）：
  - contentgen:hotspot:queue   热点数据队列
  - contentgen:content:queue   内容生成队列
  - contentgen:publish:queue   发布结果队列

使用方式：
    from common.redis_bridge import RedisBridge
    bridge = RedisBridge()
    # 发送热点数据
    bridge.send_hotspot([{"title": "热点标题", "platform": "知乎"}])
    # 发送发布结果
    bridge.send_publish_result("content_123", "百家号", True, "发布成功")

依赖：pip install redis
"""

import json
import time
import logging
from typing import List, Dict, Optional, Any

logger = logging.getLogger(__name__)

try:
    import redis
except ImportError:
    redis = None
    logger.warning("redis 库未安装，RedisBridge 不可用。使用: pip install redis")


class RedisBridge:
    """
    与 Java 后端共享 Redis 消息队列的桥接层。

    使用与 Java 端完全一致的队列 Key：
      MessageProducer.HOTSPOT_QUEUE_KEY  = "contentgen:hotspot:queue"
      MessageProducer.CONTENT_QUEUE_KEY  = "contentgen:content:queue"
      MessageProducer.PUBLISH_QUEUE_KEY  = "contentgen:publish:queue"
    """

    # 队列 Key（与 Java 端常量保持一致）
    HOTSPOT_QUEUE_KEY = "contentgen:hotspot:queue"
    CONTENT_QUEUE_KEY = "contentgen:content:queue"
    PUBLISH_QUEUE_KEY = "contentgen:publish:queue"

    def __init__(self, host: str = "localhost", port: int = 6379,
                 db: int = 0, password: str = None, decode_responses: bool = True):
        """
        初始化 Redis 连接。

        Args:
            host: Redis 主机地址（与 application.yml 中 spring.data.redis.host 一致）
            port: Redis 端口
            db:   数据库编号
            password: 密码
            decode_responses: 自动解码为字符串
        """
        self.redis_client = None
        if redis is not None:
            try:
                pool = redis.ConnectionPool(
                    host=host,
                    port=port,
                    db=db,
                    password=password or None,
                    decode_responses=decode_responses,
                    max_connections=10,
                    socket_timeout=5,
                    socket_connect_timeout=3,
                )
                self.redis_client = redis.Redis(connection_pool=pool)
                self.redis_client.ping()
                logger.info(f"RedisBridge 连接成功: {host}:{port}/{db}")
            except Exception as e:
                logger.warning(f"RedisBridge 连接失败（队列功能不可用）: {e}")
                self.redis_client = None
        else:
            logger.warning("redis 库未安装，RedisBridge 不可用")

    @property
    def available(self) -> bool:
        """检查 Redis 连接是否可用"""
        if self.redis_client is None:
            return False
        try:
            return self.redis_client.ping()
        except Exception:
            return False

    # ============================================================
    #  热点数据
    # ============================================================

    def send_hotspot(self, items: List[Dict]) -> bool:
        """
        发送热点数据到 Java 热点队列。

        Args:
            items: 热点条目列表，每项包含 title, platform, url 等字段

        Java 端消费：MessageConsumer.consumeHotspotQueue()
        """
        if not self.available:
            logger.warning("Redis 不可用，热点数据未发送")
            return False

        try:
            message = json.dumps(items, ensure_ascii=False)
            self.redis_client.rpush(self.HOTSPOT_QUEUE_KEY, message)
            self.redis_client.expire(self.HOTSPOT_QUEUE_KEY, 86400)  # 24h TTL
            logger.info(f"发送 {len(items)} 条热点数据到队列 {self.HOTSPOT_QUEUE_KEY}")
            return True
        except Exception as e:
            logger.error(f"发送热点数据失败: {e}")
            return False

    # ============================================================
    #  内容生成
    # ============================================================

    def send_content(self, content_id: str, content: str) -> bool:
        """
        发送生成的内容到 Java 内容队列。

        Args:
            content_id: 内容 ID（与数据库对应）
            content:    生成的文案

        Java 端消费：MessageConsumer.consumeContentQueue()
        """
        if not self.available:
            return False

        try:
            message = json.dumps({
                "contentId": content_id,
                "content": content,
                "timestamp": int(time.time() * 1000),
            }, ensure_ascii=False)
            self.redis_client.rpush(self.CONTENT_QUEUE_KEY, message)
            logger.info(f"发送内容到队列: contentId={content_id}, 长度={len(content)}")
            return True
        except Exception as e:
            logger.error(f"发送内容失败: {e}")
            return False

    # ============================================================
    #  发布结果
    # ============================================================

    def send_publish_result(self, content_id: str, platform: str,
                            success: bool, message: str,
                            article_id: str = "", article_url: str = "",
                            schedule_time: int = 0) -> bool:
        """
        发送发布结果到 Java 发布队列。

        Args:
            content_id:   内容 ID
            platform:     平台名称（如"百家号"）
            success:      是否成功
            message:      结果消息
            article_id:   文章 ID
            article_url:  文章 URL
            schedule_time: 定时发布时间戳（0=立即）

        Java 端消费：MessageConsumer.consumePublishQueue()
        """
        if not self.available:
            return False

        try:
            msg = {
                "contentId": content_id,
                "platform": platform,
                "success": success,
                "message": message,
                "articleId": article_id,
                "articleUrl": article_url,
                "scheduleTime": schedule_time,
                "timestamp": int(time.time() * 1000),
            }
            self.redis_client.rpush(self.PUBLISH_QUEUE_KEY, json.dumps(msg, ensure_ascii=False))
            logger.info(f"发送发布结果到队列: platform={platform}, success={success}")
            return True
        except Exception as e:
            logger.error(f"发送发布结果失败: {e}")
            return False

    # ============================================================
    #  通用方法
    # ============================================================

    def send_to_queue(self, queue_key: str, data: Any) -> bool:
        """通用：发送任意数据到指定队列。"""
        if not self.available:
            return False
        try:
            message = json.dumps(data, ensure_ascii=False) if not isinstance(data, str) else data
            self.redis_client.rpush(queue_key, message)
            return True
        except Exception as e:
            logger.error(f"发送到队列 {queue_key} 失败: {e}")
            return False

    def get_queue_length(self, queue_key: str = None) -> Dict[str, int]:
        """获取各队列长度。"""
        if not self.available:
            return {}
        keys = queue_key or [self.HOTSPOT_QUEUE_KEY, self.CONTENT_QUEUE_KEY, self.PUBLISH_QUEUE_KEY]
        if isinstance(keys, str):
            keys = [keys]
        result = {}
        for key in keys:
            try:
                result[key] = self.redis_client.llen(key)
            except Exception:
                result[key] = -1
        return result

    def close(self):
        """关闭连接池。"""
        if self.redis_client:
            try:
                self.redis_client.close()
            except Exception:
                pass


# ============================================================
#  便捷函数
# ============================================================

def create_bridge(host: str = "localhost", port: int = 6379,
                  db: int = 0, password: str = None) -> RedisBridge:
    """创建 RedisBridge 快捷工厂函数。"""
    return RedisBridge(host=host, port=port, db=db, password=password)


# ============================================================
#  集成示例：改造 crawler/publisher 使用
# ============================================================

def integrate_with_zhihu_crawler():
    """
    集成示例：将 zhihu_crawler.py 的结果通过 Redis 送入 Java 队列。

    在 zhihu_crawler.py 的 main() 中调用此函数替代直接 print。
    """
    bridge = create_bridge()

    # 模拟爬虫结果
    items = [
        {
            "title": "示例热点标题",
            "url": "https://www.zhihu.com/question/123",
            "platform": "知乎",
            "hot_value": "1000 万热度",
            "crawl_time": time.strftime("%Y-%m-%dT%H:%M:%S"),
        }
    ]

    if bridge.send_hotspot(items):
        print("热点数据已发送到 Java 处理队列")
    else:
        print("发送失败，请检查 Redis 连接")


def integrate_with_publisher():
    """
    集成示例：将 publisher 的发布结果通过 Redis 送入 Java 队列。
    """
    bridge = create_bridge()

    result = bridge.send_publish_result(
        content_id="content_001",
        platform="微信公众号",
        success=True,
        message="发布成功",
        article_id="wx_20260601123456",
        article_url="https://mp.weixin.qq.com/s/example",
    )

    if result:
        print("发布结果已回传 Java 后端")
    else:
        print("回传失败")


if __name__ == "__main__":
    # 测试连接
    bridge = create_bridge()
    if bridge.available:
        print("Redis 连接正常")
        print("队列状态:", bridge.get_queue_length())
    else:
        print("Redis 不可用，请确认 Redis 服务已启动")
