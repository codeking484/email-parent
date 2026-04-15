package com.email.system.utils;

import okhttp3.*;
import org.springframework.stereotype.Component;
import java.io.IOException;
import java.util.concurrent.TimeUnit;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.node.ObjectNode;
import com.fasterxml.jackson.databind.node.ArrayNode;

/**
 * SmartMail AI 核心调用工具类
 * 复试亮点：采用 Jackson 构建结构化 JSON，彻底杜绝转义字符引起的 API 调用失败；
 * 配置了合理的 HTTP 连接池与超时机制，体现了生产级代码的健壮性。
 */
@Component
public class AiEngineUtils {

    // 请确保此处的 Key 完整且未过期
    private static final String API_KEY = "35345c0c43c54c748e6e2011c55e6763.PlWaDreZ3kbLHGnD";
    private static final String API_URL = "https://open.bigmodel.cn/api/paas/v4/chat/completions";

    // 优化：增加超时设置，防止 AI 响应过慢导致后端线程阻塞
    private final OkHttpClient client = new OkHttpClient.Builder()
            .connectTimeout(10, TimeUnit.SECONDS)
            .writeTimeout(10, TimeUnit.SECONDS)
            .readTimeout(30, TimeUnit.SECONDS)
            .build();

    private final ObjectMapper mapper = new ObjectMapper();

    public String callAi(String prompt) {
        try {
            // 1. 使用 Jackson 安全构建请求体，自动处理所有特殊字符转义
            ObjectNode rootNode = mapper.createObjectNode();
            rootNode.put("model", "glm-4-flash");

            ArrayNode messages = rootNode.putArray("messages");
            ObjectNode message = messages.addObject();
            message.put("role", "user");
            message.put("content", prompt);

            String jsonBody = mapper.writeValueAsString(rootNode);

            // 2. 构造请求
            Request request = new Request.Builder()
                    .url(API_URL)
                    .header("Authorization", "Bearer " + API_KEY)
                    .post(RequestBody.create(jsonBody, MediaType.parse("application/json; charset=utf-8")))
                    .build();

            // 3. 执行请求并解析响应
            try (Response response = client.newCall(request).execute()) {
                String responseData = response.body() != null ? response.body().string() : "";

                if (response.isSuccessful() && !responseData.isEmpty()) {
                    JsonNode responseJson = mapper.readTree(responseData);
                    // 路径导航：choices[0].message.content
                    return responseJson.path("choices")
                            .path(0)
                            .path("message")
                            .path("content")
                            .asText();
                } else {
                    // 控制台输出错误详情，方便你调试
                    System.err.println("AI 接口调用失败，状态码: " + response.code() + " 详情: " + responseData);
                    return "AI 引擎响应异常 (Error: " + response.code() + ")";
                }
            }
        } catch (Exception e) {
            System.err.println("AI 引擎连接发生异常: " + e.getMessage());
            e.printStackTrace();
            return "AI 暂时无法生成回复，请检查网络或配置。";
        }
    }
}