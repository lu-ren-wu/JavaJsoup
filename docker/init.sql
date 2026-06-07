-- ============================================================
-- AI 内容创作中台 - 数据库初始化
-- ============================================================
-- JPA 的 ddl-auto=update 会自动建表，此脚本只做数据库和用户创建。
-- 以下表结构在生产环境可作为 DDL 备份。

CREATE DATABASE IF NOT EXISTS content_gen
  CHARACTER SET utf8mb4
  COLLATE utf8mb4_unicode_ci;

CREATE USER IF NOT EXISTS 'contentgen'@'%' IDENTIFIED BY 'contentgen123';
GRANT ALL PRIVILEGES ON content_gen.* TO 'contentgen'@'%';
FLUSH PRIVILEGES;

USE content_gen;

-- ============================================================
-- 数据修复：根据 keywords 推断 platform
-- 把误存为 prompt 文本的 platform 字段纠正
-- ============================================================
UPDATE tb_content
SET platform = CASE
    WHEN title LIKE '%小红书%' OR body LIKE '%小红书%' OR body LIKE '%种草%' OR body LIKE '%笔记%' THEN 'xiaohongshu'
    WHEN title LIKE '%知乎%' OR body LIKE '%知乎%' OR body LIKE '%回答%' THEN 'zhihu'
    WHEN title LIKE '%微博%' OR body LIKE '%微博%' THEN 'weibo'
    WHEN title LIKE '%头条%' OR body LIKE '%头条%' OR body LIKE '%陈卓璇%' OR body LIKE '%夯%' THEN 'toutiao'
    WHEN title LIKE '%百家%' OR body LIKE '%百家%' THEN 'baijia'
    ELSE 'general'
END
WHERE platform LIKE '请为%' OR LENGTH(platform) > 50 OR platform IS NULL;
