package com.ga.gatekeeper.imports.postman;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;

import java.util.List;

@JsonIgnoreProperties(ignoreUnknown = true)
public class PostmanCollection {

    private PostmanInfo info;
    private List<PostmanVariable> variable;
    private List<PostmanItem> item;

    public PostmanInfo getInfo() {
        return info;
    }

    public void setInfo(PostmanInfo info) {
        this.info = info;
    }

    public List<PostmanVariable> getVariable() {
        return variable;
    }

    public void setVariable(List<PostmanVariable> variable) {
        this.variable = variable;
    }

    public List<PostmanItem> getItem() {
        return item;
    }

    public void setItem(List<PostmanItem> item) {
        this.item = item;
    }
}
