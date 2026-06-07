# ============================================================
# AI 内容创作中台 - 一键部署脚本 (PowerShell)
# ============================================================
# 用法:  .\deploy.ps1 [build|up|down|reset|logs|help]
# ============================================================

param(
    [string]$Action = "up"
)

switch ($Action) {
    "build" {
        Write-Host "🔨 构建所有镜像..." -ForegroundColor Yellow
        docker compose build --no-cache
        Write-Host "✅ 构建完成" -ForegroundColor Green
    }
    "up" {
        Write-Host "🚀 启动所有服务..." -ForegroundColor Yellow
        docker compose up -d
        Write-Host "`n✅ 部署完成！" -ForegroundColor Green
        Write-Host "   前端: http://localhost"
        Write-Host "   后端: http://localhost:8080/api"
        Write-Host "`n   查看日志: docker compose logs -f"
    }
    "down" {
        Write-Host "🛑 停止所有服务..." -ForegroundColor Yellow
        docker compose down
        Write-Host "✅ 已停止" -ForegroundColor Green
    }
    "reset" {
        Write-Host "⚠️  清除所有数据并重建..." -ForegroundColor Red
        docker compose down -v
        docker compose build --no-cache
        docker compose up -d
        Write-Host "✅ 已重置" -ForegroundColor Green
    }
    "logs" {
        Write-Host "📋 查看日志 (Ctrl+C 退出)..." -ForegroundColor Yellow
        docker compose logs -f
    }
    "status" {
        Write-Host "📊 服务状态:" -ForegroundColor Yellow
        docker compose ps
    }
    default {
        Write-Host @"
用法: .\deploy.ps1 [选项]

选项:
  build     构建所有 Docker 镜像
  up        启动所有服务 (默认)
  down      停止所有服务
  reset     清除数据并重建
  logs      查看实时日志
  status    查看服务状态
  help      显示此帮助
"@
    }
}
