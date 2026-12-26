package com.ecms.controller;

import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockMultipartFile;

import java.io.IOException;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

class FileUploadControllerTest {

    @Test
    void detectsRealImagesByContent() throws IOException {
        assertEquals(".jpg", detect(0xFF, 0xD8, 0xFF, 0xE0));
        assertEquals(".png", detect(0x89, 'P', 'N', 'G', '\r', '\n', 0x1A, '\n'));
        assertEquals(".webp", detect('R', 'I', 'F', 'F', 1, 2, 3, 4, 'W', 'E', 'B', 'P'));
    }

    @Test
    void rejectsFakeImages() throws IOException {
        assertNull(detect('<', 'h', 't', 'm', 'l', '>'));
        assertNull(detect('<', 's', 'v', 'g', '>'));
        assertNull(detect());
    }

    private static String detect(int... content) throws IOException {
        byte[] bytes = new byte[content.length];
        for (int i = 0; i < content.length; i++) {
            bytes[i] = (byte) content[i];
        }
        return FileUploadController.detectImageExtension(
                new MockMultipartFile("file", "anh.jpg", "image/jpeg", bytes));
    }
}
