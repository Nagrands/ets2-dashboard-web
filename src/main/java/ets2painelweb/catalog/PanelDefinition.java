package ets2painelweb.catalog;

import com.fasterxml.jackson.databind.node.ObjectNode;

public record PanelDefinition(ObjectNode config) {
    public String id() { return config.path("name").asText(); }
    public int order() { return config.path("order").asInt(Integer.MAX_VALUE); }
    public String category() {
        return switch (config.path("category").asText()) {
            case "modern" -> "modern";
            case "classic" -> "classic";
            default -> "custom";
        };
    }

    public String title(String language) {
        return config.path("titles").path(language).asText(config.path("title").asText(id()));
    }

    public String brand() {
        var value = config.path("brand");
        return value.isTextual() ? value.asText().strip() : "";
    }

    public String collection() {
        if (!brand().isEmpty()) return "brand/" + brand();
        if (category().equals("custom")) return "unknown";
        return id().equals("template") ? "template" : "universal";
    }

    public String credit(String language) {
        return config.path("credits").path(language).asText(config.path("author").asText(""));
    }

    public String description(String language) {
        return config.path("descriptions").path(language).asText(config.path("author").asText(""));
    }
}
