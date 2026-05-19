package com.ga.gatekeeper.imports.postman;

import com.ga.gatekeeper.exception.InvalidPostmanCollectionException;
import org.springframework.stereotype.Component;
import tools.jackson.core.JacksonException;
import tools.jackson.databind.json.JsonMapper;

import java.io.InputStream;
import java.util.ArrayList;
import java.util.List;

@Component
public class PostmanCollectionParser {

    private final JsonMapper jsonMapper;

    public PostmanCollectionParser() {
        this(JsonMapper.builder().build());
    }

    public PostmanCollectionParser(JsonMapper jsonMapper) {
        this.jsonMapper = jsonMapper;
    }

    public PostmanCollection parse(byte[] json) {
        try {
            PostmanCollection collection = jsonMapper.readValue(json, PostmanCollection.class);
            validate(collection);
            return collection;
        } catch (JacksonException ex) {
            throw new InvalidPostmanCollectionException("Invalid Postman collection JSON", ex);
        }
    }

    public PostmanCollection parse(InputStream inputStream) {
        try {
            PostmanCollection collection = jsonMapper.readValue(inputStream, PostmanCollection.class);
            validate(collection);
            return collection;
        } catch (JacksonException ex) {
            throw new InvalidPostmanCollectionException("Invalid Postman collection JSON", ex);
        }
    }

    public List<ParsedPostmanRequest> flattenRequests(PostmanCollection collection) {
        List<ParsedPostmanRequest> requests = new ArrayList<>();
        if (collection.getItem() != null) {
            flattenItems(collection.getItem(), requests);
        }
        return requests;
    }

    public List<ParsedPostmanRequest> parseAndFlatten(byte[] json) {
        PostmanCollection collection = parse(json);
        return flattenRequests(collection);
    }

    private void validate(PostmanCollection collection) {
        if (collection == null) {
            throw new InvalidPostmanCollectionException("Postman collection is empty");
        }

        if (collection.getInfo() == null || collection.getInfo().getSchema() == null) {
            throw new InvalidPostmanCollectionException("Postman collection schema is required");
        }

        String schema = collection.getInfo().getSchema();
        if (!schema.contains("v2")) {
            throw new InvalidPostmanCollectionException("Unsupported Postman collection schema: " + schema);
        }

        if (flattenRequests(collection).isEmpty()) {
            throw new InvalidPostmanCollectionException("Postman collection must contain at least one HTTP request");
        }
    }

    private void flattenItems(List<PostmanItem> items, List<ParsedPostmanRequest> requests) {
        if (items == null) {
            return;
        }

        for (PostmanItem item : items) {
            if (item.getRequest() != null) {
                requests.add(new ParsedPostmanRequest(
                        item.getName(),
                        item.getRequest().getMethod(),
                        item.getRequest().getUrl()
                ));
            }

            if (item.getItem() != null && !item.getItem().isEmpty()) {
                flattenItems(item.getItem(), requests);
            }
        }
    }
}
