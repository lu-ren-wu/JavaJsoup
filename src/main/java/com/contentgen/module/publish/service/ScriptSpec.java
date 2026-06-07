package com.contentgen.module.publish.service;

import java.io.IOException;
import java.util.List;
import java.util.Map;

/**
 * 平台 Python 发布脚本的参数构造策略。
 *
 * <p>每个平台实现把 {@code (title, content, params)} 翻译成要追加到
 * {@code python <script> } 后面的命令行参数列表。
 *
 * <p>设计目标：让 {@link PythonPublishRunner} 只负责进程管理和输出解析，
 * 具体的参数布局由各平台的 ScriptSpec 决定。
 */
@FunctionalInterface
public interface ScriptSpec {

    /**
     * 构造命令行参数（不含 python 解释器和脚本路径本身）。
     *
     * @param title    内容标题
     * @param content  内容正文
     * @param params   业务参数（accountId/imagePaths/videoPath 等）
     * @return 要传给 ProcessBuilder 的参数列表
     * @throws IOException 当需要把 content 写入临时文件等场景
     */
    List<String> buildArgs(String title, String content, Map<String, Object> params) throws IOException;
}
