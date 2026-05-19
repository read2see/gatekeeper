package com.ga.gatekeeper.imports.postman;

import tools.jackson.core.JsonParser;
import tools.jackson.databind.DeserializationContext;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ValueDeserializer;

import java.util.ArrayList;
import java.util.List;

public class PostmanUrlDeserializer extends ValueDeserializer<PostmanUrl> {

    @Override
    public PostmanUrl deserialize(JsonParser parser, DeserializationContext context) {
        JsonNode node = context.readTree(parser);
        if (node == null || node.isNull()) {
            return null;
        }

        PostmanUrl url = new PostmanUrl();
        if (node.isString()) {
            url.setRaw(node.asString());
            return url;
        }

        if (node.isObject()) {
            if (node.hasNonNull("raw")) {
                url.setRaw(node.get("raw").asString());
            }
            if (node.has("path") && node.get("path").isArray()) {
                url.setPath(readStringList(node.get("path")));
            }
            if (node.has("host") && node.get("host").isArray()) {
                url.setHost(readStringList(node.get("host")));
            }
            return url;
        }

        return null;
    }

    private static List<String> readStringList(JsonNode arrayNode) {
        List<String> values = new ArrayList<>();
        arrayNode.forEach(element -> values.add(element.asString()));
        return values;
    }
}
