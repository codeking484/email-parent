package com.email.system.utils;

import dev.langchain4j.data.embedding.Embedding;
import dev.langchain4j.data.segment.TextSegment;
import dev.langchain4j.model.embedding.EmbeddingModel;
import dev.langchain4j.model.zhipu.ZhipuAiEmbeddingModel;
import dev.langchain4j.store.embedding.EmbeddingMatch;
import dev.langchain4j.store.embedding.EmbeddingStore;
import dev.langchain4j.store.embedding.inmemory.InMemoryEmbeddingStore;
import org.springframework.beans.factory.InitializingBean;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import java.util.List;

/**
 * RAG 核心组件：负责历史邮件的向量化与检索
 */
@Component
public class VectorStoreUtils implements InitializingBean {

    // 在 application.yml 里配置了智谱的 key
    @Value("${zhipu.api.key:35345c0c43c54c748e6e2011c55e6763.PlWaDreZ3kbLHGnD}")
    private String apiKey;

    private EmbeddingModel embeddingModel;
    private EmbeddingStore<TextSegment> embeddingStore;

    // 替代 @PostConstruct 的方案
    @Override
    public void afterPropertiesSet() throws Exception {
        // 1. 初始化智谱的 Embedding 模型 (专门用来把文字转换为高维向量)
        this.embeddingModel = ZhipuAiEmbeddingModel.builder()
                .apiKey(apiKey)
                .build();

        // 2. 初始化一个基于服务器内存的轻量级向量数据库
        this.embeddingStore = new InMemoryEmbeddingStore<>();
        System.out.println("====== RAG 内存向量知识库组件初始化成功 ======");
    }

    /**
     * 方法 1：将历史邮件存入知识库
     */
    public void addDocument(String emailContent) {
        TextSegment segment = TextSegment.from(emailContent);
        Embedding embedding = embeddingModel.embed(segment).content();
        embeddingStore.add(embedding, segment);
    }

    /**
     * 方法 2：根据新邮件，检索出最相似的历史回复（截断query加速embedding）
     */
    public List<EmbeddingMatch<TextSegment>> searchSimilar(String query, int maxResults) {
        String shortQuery = query.length() > 500 ? query.substring(0, 500) : query;
        Embedding queryEmbedding = embeddingModel.embed(shortQuery).content();
        return embeddingStore.findRelevant(queryEmbedding, maxResults);
    }
}