package com.email.system.utils;

import okhttp3.*;
import org.springframework.stereotype.Component;
import java.io.IOException;
import java.util.concurrent.TimeUnit;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.node.ObjectNode;
import com.fasterxml.jackson.databind.node.ArrayNode;

/** AI接口调用工具类 */
@Component
public class AiEngineUtils {

    // AI接口配置
    private static final String API_KEY = "35345c0c43c54c748e6e2011c55e6763.PlWaDreZ3kbLHGnD";
    private static final String API_URL = "https://open.bigmodel.cn/api/paas/v4/chat/completions";

    private final OkHttpClient client = new OkHttpClient.Builder()
            .connectTimeout(10, TimeUnit.SECONDS)
            .writeTimeout(10, TimeUnit.SECONDS)
            .readTimeout(20, TimeUnit.SECONDS)
            .connectionPool(new ConnectionPool(10, 5, TimeUnit.MINUTES))
            .build();

    private final ObjectMapper mapper = new ObjectMapper();

    public String callAi(String prompt) {
        try {
            // 构建请求体
            ObjectNode rootNode = mapper.createObjectNode();
            rootNode.put("model", "glm-4-flash");
            rootNode.put("max_tokens", 300);

            ArrayNode messages = rootNode.putArray("messages");
            ObjectNode message = messages.addObject();
            message.put("role", "user");
            message.put("content", prompt);

            String jsonBody = mapper.writeValueAsString(rootNode);

            // 构造HTTP请求
            Request request = new Request.Builder()
                    .url(API_URL)
                    .header("Authorization", "Bearer " + API_KEY)
                    .post(RequestBody.create(jsonBody, MediaType.parse("application/json; charset=utf-8")))
                    .build();

            // 执行请求并解析响应
            try (Response response = client.newCall(request).execute()) {
                String responseData = response.body() != null ? response.body().string() : "";

                if (response.isSuccessful() && !responseData.isEmpty()) {
                    JsonNode responseJson = mapper.readTree(responseData);
                    // 提取AI回复内容
                    return responseJson.path("choices")
                            .path(0)
                            .path("message")
                            .path("content")
                            .asText();
                } else {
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