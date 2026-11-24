package com.aref.mineral_store.storage;

import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.nio.file.Path;

public interface ImageStorageService {

    String store(MultipartFile file) throws IOException;

    Path load(String storageKey);

    void delete(String storageKey) throws IOException;

}