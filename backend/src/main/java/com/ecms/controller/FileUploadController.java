package com.ecms.controller;

import com.ecms.dto.response.ApiResponse;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.Map;
import java.util.UUID;

// Upload ảnh đại diện cho gói dịch vụ. Lưu file vào thư mục uploads/ và trả về URL
// dạng /api/uploads/<tên-file> (được phục vụ tĩnh bởi WebConfig).
@RestController
@RequestMapping("/api/v1/files")
@RequiredArgsConstructor
public class FileUploadController {

    private static final Path UPLOAD_DIR = Paths.get("uploads");
    private static final long MAX_SIZE = 5L * 1024 * 1024; // 5MB

    @PostMapping("/upload")
    public ResponseEntity<ApiResponse<Map<String, String>>> upload(@RequestParam("file") MultipartFile file)
            throws IOException {
        if (file == null || file.isEmpty()) {
            return ResponseEntity.badRequest().body(ApiResponse.error("Vui lòng chọn ảnh"));
        }
        if (file.getSize() > MAX_SIZE) {
            return ResponseEntity.badRequest().body(ApiResponse.error("Ảnh không được vượt quá 5MB"));
        }

        // Content-Type và tên file do client gửi nên không tin được: nhận dạng ảnh theo nội dung
        // và tự đặt phần mở rộng, tránh việc lưu file .html/.svg chứa mã độc.
        String ext = detectImageExtension(file);
        if (ext == null) {
            return ResponseEntity.badRequest().body(ApiResponse.error("Chỉ nhận ảnh JPG, PNG hoặc WebP"));
        }

        Files.createDirectories(UPLOAD_DIR);

        // Đặt tên ngẫu nhiên để tránh trùng/đè
        String filename = UUID.randomUUID().toString().replace("-", "") + ext;

        Path target = UPLOAD_DIR.resolve(filename).toAbsolutePath();
        file.transferTo(target);

        String url = "/api/uploads/" + filename;
        return ResponseEntity.ok(ApiResponse.success("Tải ảnh thành công", Map.of("url", url)));
    }

    static String detectImageExtension(MultipartFile file) throws IOException {
        byte[] head;
        try (InputStream in = file.getInputStream()) {
            head = in.readNBytes(12);
        }
        String magic = new String(head, StandardCharsets.ISO_8859_1);
        if (magic.startsWith("\u00FF\u00D8\u00FF")) {
            return ".jpg";
        }
        if (magic.startsWith("\u0089PNG\r\n")) {
            return ".png";
        }
        if (magic.startsWith("RIFF") && magic.startsWith("WEBP", 8)) {
            return ".webp";
        }
        return null;
    }
}
