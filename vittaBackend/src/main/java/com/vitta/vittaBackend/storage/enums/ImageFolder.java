package com.vitta.vittaBackend.storage.enums;

public enum ImageFolder {
    USERS("users"),
    MEDICATIONS("medications");

    private final String path;

    ImageFolder(String path) {
        this.path = path;
    }

    public String getPath() {
        return path;
    }
}
