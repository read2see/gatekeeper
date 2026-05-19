package com.ga.gatekeeper.imports.postman;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;

import java.util.List;

@JsonIgnoreProperties(ignoreUnknown = true)
public class PostmanItem {

    private String name;
    private List<PostmanItem> item;
    private PostmanRequest request;

    public String getName() {
        return name;
    }

    public void setName(String name) {
        this.name = name;
    }

    public List<PostmanItem> getItem() {
        return item;
    }

    public void setItem(List<PostmanItem> item) {
        this.item = item;
    }

    public PostmanRequest getRequest() {
        return request;
    }

    public void setRequest(PostmanRequest request) {
        this.request = request;
    }
}
