package com.aref.mineral_store.product.image;

import org.springframework.core.io.Resource;

import java.io.InputStream;

public interface ProductImageStorageService {

    String store(InputStream inputStream);

    Resource load(String storageKey);

    void delete(String storageKey);
}