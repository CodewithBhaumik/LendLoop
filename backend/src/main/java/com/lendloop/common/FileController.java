package com.lendloop.common;

import org.springframework.core.io.Resource;
import org.springframework.http.CacheControl;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RestController;

import java.util.concurrent.TimeUnit;

/** Serves listing photos and avatars. File names are random UUIDs, so they cannot be guessed. */
@RestController
public class FileController {

    private final FileStorageService files;

    public FileController(FileStorageService files) {
        this.files = files;
    }

    @GetMapping("/api/files/{name}")
    public ResponseEntity<Resource> file(@PathVariable String name) {
        return files.load(name, FileStorageService.Folder.PUBLIC)
                .map(r -> ResponseEntity.ok()
                        .contentType(MediaType.IMAGE_JPEG)
                        .cacheControl(CacheControl.maxAge(30, TimeUnit.DAYS))
                        .body(r))
                .orElse(ResponseEntity.notFound().build());
    }
}
