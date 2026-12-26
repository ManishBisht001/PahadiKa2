package com.pahadika.api.media;

import java.io.IOException;
import java.io.InputStream;

public interface MediaStorage {
    void store(String key, InputStream content) throws IOException;
    InputStream open(String key) throws IOException;
    void delete(String key) throws IOException;
}
