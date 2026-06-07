#!/usr/bin/env bash
# ============================================================
# AI 内容创作中台 - 一键部署脚本
# ============================================================
# 用法:  ./deploy.sh [build|up|down|reset|logs|help]
#
# 前提: 已安装 Docker 和 Docker Compose
# ============================================================
set -e

ACTION="${1:-up}"

case "$ACTION" in
  build)
    echo "🔨 构建所有镜像..."
    docker compose build --no-cache
    echo "✅ 构建完成"
    ;;

  up)
    echo "🚀 启动所有服务..."
    docker compose up -d
    echo ""
    echo "✅ 部署完成！"
    echo "   前端: http://localhost"
    echo "   后端: http://localhost:8080/api"
    echo ""
    echo "   查看日志: docker compose logs -f"
    ;;

  down)
    echo "🛑 停止所有服务..."
    docker compose down
    echo "✅ 已停止"
    ;;

  reset)
    echo "⚠️  清除所有数据并重建..."
    docker compose down -v
    docker compose build --no-cache
    docker compose up -d
    echo "✅ 已重置"
    ;;

  logs)
    echo "📋 查看日志 (Ctrl+C 退出)..."
    docker compose logs -f
    ;;

  status)
    echo "📊 服务状态:"
    docker compose ps
    echo ""
    echo "📦 数据卷:"
    docker volume ls | grep contentgen
    ;;

  help|*)
    echo "用法: ./deploy.sh [选项]"
    echo ""
    echo "选项:"
    echo "  build     构建所有 Docker 镜像"
    echo "  up        启动所有服务 (默认)"
    echo "  down      停止所有服务"
    echo "  reset     清除数据并重建"
    echo "  logs      查看实时日志"
    echo "  status    查看服务状态"
    echo "  help      显示此帮助"
    ;;
esac
