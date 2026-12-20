package com.aref.mineral_store.product.image;

import org.springframework.core.io.Resource;

import java.io.IOException;
import java.io.InputStream;

public interface ProductImageStorageService {

    String store(InputStream inputStream) throws IOException;

    Resource load(String storageKey);

    void delete(String storageKey) throws IOException;
}