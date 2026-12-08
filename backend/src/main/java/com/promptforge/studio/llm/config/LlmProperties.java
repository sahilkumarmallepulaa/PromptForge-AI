package com.promptforge.studio.llm.config;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;
import org.springframework.boot.context.properties.ConfigurationProperties;

@ConfigurationProperties(prefix = "app.llm")
public class LlmProperties {

    private String provider = "mock";
    private String baseUrl = "https://api.openai.com/v1";
    private String apiKey = "";
    private String defaultModel = "gpt-4o-mini";
    private int connectTimeoutSeconds = 5;
    private int readTimeoutSeconds = 45;
    private MockProperties mock = new MockProperties();
    private List<ModelProperties> models = new ArrayList<>();

    public String getProvider() {
        return provider;
    }

    public void setProvider(String provider) {
        this.provider = provider;
    }

    public String getBaseUrl() {
        return baseUrl;
    }

    public void setBaseUrl(String baseUrl) {
        this.baseUrl = baseUrl;
    }

    public String getApiKey() {
        return apiKey;
    }

    public void setApiKey(String apiKey) {
        this.apiKey = apiKey;
    }

    public String getDefaultModel() {
        return defaultModel;
    }

    public void setDefaultModel(String defaultModel) {
        this.defaultModel = defaultModel;
    }

    public int getConnectTimeoutSeconds() {
        return connectTimeoutSeconds;
    }

    public void setConnectTimeoutSeconds(int connectTimeoutSeconds) {
        this.connectTimeoutSeconds = connectTimeoutSeconds;
    }

    public int getReadTimeoutSeconds() {
        return readTimeoutSeconds;
    }

    public void setReadTimeoutSeconds(int readTimeoutSeconds) {
        this.readTimeoutSeconds = readTimeoutSeconds;
    }

    public MockProperties getMock() {
        return mock;
    }

    public void setMock(MockProperties mock) {
        this.mock = mock;
    }

    public List<ModelProperties> getModels() {
        return models;
    }

    public void setModels(List<ModelProperties> models) {
        this.models = models;
    }

    public static class MockProperties {

        private boolean includeUsage = true;

        public boolean isIncludeUsage() {
            return includeUsage;
        }

        public void setIncludeUsage(boolean includeUsage) {
            this.includeUsage = includeUsage;
        }
    }

    public static class ModelProperties {

        private String name;
        private String displayName;
        private String providerLabel;
        private BigDecimal inputCostPer1m = new BigDecimal("0.15");
        private BigDecimal outputCostPer1m = new BigDecimal("0.60");

        public String getName() {
            return name;
        }

        public void setName(String name) {
            this.name = name;
        }

        public String getDisplayName() {
            return displayName;
        }

        public void setDisplayName(String displayName) {
            this.displayName = displayName;
        }

        public String getProviderLabel() {
            return providerLabel;
        }

        public void setProviderLabel(String providerLabel) {
            this.providerLabel = providerLabel;
        }

        public BigDecimal getInputCostPer1m() {
            return inputCostPer1m;
        }

        public void setInputCostPer1m(BigDecimal inputCostPer1m) {
            this.inputCostPer1m = inputCostPer1m;
        }

        public BigDecimal getOutputCostPer1m() {
            return outputCostPer1m;
        }

        public void setOutputCostPer1m(BigDecimal outputCostPer1m) {
            this.outputCostPer1m = outputCostPer1m;
        }
    }
}
