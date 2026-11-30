package com.chatsystem.backend.config;
import java.io.FileInputStream;
import java.io.IOException;
import java.util.Properties;
public class DatabaseConfig {
    private Properties properties = new Properties();

    public void load(String path) throws IOException {
        try (FileInputStream fis = new FileInputStream(path)) {
            properties.load(fis);
        } 
    }
    public String getProperty(String key) {
        return properties.getProperty(key);
    }
}
