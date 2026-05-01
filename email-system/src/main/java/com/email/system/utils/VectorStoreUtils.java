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

/** RAG向量知识库工具类 */
@Component
public class VectorStoreUtils implements InitializingBean {

    // 智谱API密钥
    @Value("${zhipu.api.key:35345c0c43c54c748e6e2011c55e6763.PlWaDreZ3kbLHGnD}")
    private String apiKey;

    private EmbeddingModel embeddingModel;
    private EmbeddingStore<TextSegment> embeddingStore;

    // 初始化向量模型和存储
    @Override
    public void afterPropertiesSet() throws Exception {
        // 初始化Embedding模型
        this.embeddingModel = ZhipuAiEmbeddingModel.builder()
                .apiKey(apiKey)
                .build();

        // 初始化内存向量数据库
        this.embeddingStore = new InMemoryEmbeddingStore<>();
        System.out.println("====== RAG 内存向量知识库组件初始化成功 ======");
    }

    /** 将文档存入向量知识库 */
    public void addDocument(String emailContent) {
        TextSegment segment = TextSegment.from(emailContent);
        Embedding embedding = embeddingModel.embed(segment).content();
        embeddingStore.add(embedding, segment);
    }

    /** 检索最相似的向量文档 */
    public List<EmbeddingMatch<TextSegment>> searchSimilar(String query, int maxResults) {
        String shortQuery = query.length() > 500 ? query.substring(0, 500) : query;
        Embedding queryEmbedding = embeddingModel.embed(shortQuery).content();
        return embeddingStore.findRelevant(queryEmbedding, maxResults);
    }
}