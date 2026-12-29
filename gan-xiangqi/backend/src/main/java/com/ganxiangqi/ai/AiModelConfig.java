package com.ganxiangqi.ai;

import dev.langchain4j.model.chat.ChatModel;
import dev.langchain4j.model.openai.OpenAiChatModel;
import dev.langchain4j.service.AiServices;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.time.Duration;

/**
 * LangChain4j 装配：ChatModel -> AiServices 代理。
 *
 * <p>使用标准 OpenAI 兼容接口，DeepSeek / 通义兼容模式 / Ollama / vLLM 等只需切换
 * XIANGQI_AI_BASE_URL 与 XIANGQI_AI_MODEL。没有密钥时也创建模型 Bean（占位密钥），
 * 但不会发起网络请求，由本地棋力引擎兜底。</p>
 */
@Configuration
public class AiModelConfig {

    @Bean
    public ChatModel xiangqiChatModel(AiProperties props) {
        int timeoutSeconds = props.getTimeoutSeconds() > 0 ? props.getTimeoutSeconds() : 25;
        double temperature = Math.max(0.0, Math.min(2.0, props.getTemperature()));
        return OpenAiChatModel.builder()
                .baseUrl(props.getBaseUrl())
                .apiKey(props.hasLlmKey() ? props.getApiKey() : "not-configured")
                .modelName(props.getModel())
                .temperature(temperature)
                .timeout(Duration.ofSeconds(timeoutSeconds))
                .maxRetries(Math.max(0, props.getMaxRetries()))
                .logRequests(false)
                .logResponses(false)
                .build();
    }

    @Bean
    public XiangqiAiAssistant xiangqiAiAssistant(ChatModel xiangqiChatModel) {
        return AiServices.builder(XiangqiAiAssistant.class)
                .chatModel(xiangqiChatModel)
                .build();
    }
}
